package dev.zsskayr.merlins_inferno.entity.wyvern.spring;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernGrief;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** The real world, for as long as one growth lasts: what was found built in it is remembered, so ask for a new one each time. */
public final class WorldGround implements SpringGround {
    /** Metres from anything built that it leaves alone. */
    public static final int NEAR = 4;
    /** From an open block, whose own neighbours are what changes. */
    private static final int LOOKS = NEAR + 1;
    /** To the watchers alone: thousands of blocks that each woke their neighbours would be felt. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final BitSet NONE = new BitSet(0);

    private final ServerLevel level;
    private final Entity grower;
    private final Player rider;
    private final Long2ObjectOpenHashMap<BitSet> built = new Long2ObjectOpenHashMap<>();
    private final Long2BooleanOpenHashMap spared = new Long2BooleanOpenHashMap();
    private final Long2ObjectOpenHashMap<List<BoundingBox>> ruins = new Long2ObjectOpenHashMap<>();
    private final List<Block> flowers;
    private int put;
    private boolean may;

    public WorldGround(ServerLevel level, Entity grower, Player rider) {
        this.level = level;
        this.grower = grower;
        this.rider = rider;
        flowers = BuiltInRegistries.BLOCK.getTag(ModTags.Blocks.SPRING_FLOWERS).map(all -> all.stream().map(Holder::value).toList()).orElse(List.of());
    }
    /** Whether it may change anything at all just now, by the world's own rules. */
    public boolean allowed() { return may = (!(grower instanceof WyvernEntity) || WyvernGrief.allowed(WyvernSpecies.VERDANT)) && EventHooks.canEntityGrief(level, grower) && (rider == null || rider.mayBuild()); }

    @Override public BlockState at(BlockPos at) { return level.getBlockState(at); }
    @Override public boolean there(BlockPos at) { return level.isInWorldBounds(at) && level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null && level.getWorldBorder().isWithinBounds(at); }
    @Override public boolean open(BlockPos at, BlockState state) { return state.isAir() || state.getFluidState().isEmpty() && state.getCollisionShape(level, at).isEmpty(); }
    @Override public boolean is(BlockState state, TagKey<Block> tag) { return state.is(tag); }
    @Override public boolean sturdy(BlockPos at, BlockState state, Direction face) { return state.isFaceSturdy(level, at, face); }
    @Override public boolean lives(BlockPos at, BlockState plant) { return plant.canSurvive(level, at); }
    @Override public int light(BlockPos at) { return level.getRawBrightness(at, 0); }
    @Override public boolean sky(BlockPos at) { return level.canSeeSky(at); }
    @Override public List<Block> flowers() { return flowers; }

    // ---- what was built

    @Override public boolean spared(BlockPos at) {
        long key = at.asLong();
        if (spared.containsKey(key)) return spared.get(key);
        boolean is = !ruin(at) && beside(at);
        spared.put(key, is);
        return is;
    }
    private boolean beside(BlockPos at) {
        int x0 = at.getX() - LOOKS, y0 = at.getY() - LOOKS, z0 = at.getZ() - LOOKS, x1 = at.getX() + LOOKS, y1 = at.getY() + LOOKS, z1 = at.getZ() + LOOKS;
        for (int sx = x0 >> 4; sx <= x1 >> 4; sx++) for (int sy = y0 >> 4; sy <= y1 >> 4; sy++) for (int sz = z0 >> 4; sz <= z1 >> 4; sz++) {
            BitSet all = built(sx, sy, sz);
            if (all.isEmpty()) continue;
            for (int x = Math.max(x0, sx << 4); x <= Math.min(x1, (sx << 4) + 15); x++) for (int y = Math.max(y0, sy << 4); y <= Math.min(y1, (sy << 4) + 15); y++)
                for (int z = Math.max(z0, sz << 4); z <= Math.min(z1, (sz << 4) + 15); z++)
                    if (all.get(index(x, y, z)) && at.distSqr(new BlockPos(x, y, z)) <= LOOKS * LOOKS) return true;
        }
        return false;
    }
    private static int index(int x, int y, int z) { return (x & 15) << 8 | (y & 15) << 4 | z & 15; }
    private BitSet built(int sx, int sy, int sz) {
        long key = SectionPos.asLong(sx, sy, sz);
        BitSet known = built.get(key);
        if (known != null) return known;
        LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
        int i = level.getSectionIndexFromSectionY(sy);
        LevelChunkSection section = chunk == null || i < 0 || i >= chunk.getSectionsCount() ? null : chunk.getSection(i);
        BitSet all = NONE;
        // a look at the kinds of block in it settles most of them
        if (section != null && !section.hasOnlyAir() && section.maybeHas(state -> state.is(ModTags.Blocks.SPRING_WORKED))) {
            all = new BitSet(4096);
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) if (section.getBlockState(x, y, z).is(ModTags.Blocks.SPRING_WORKED)) all.set(index(x, y, z));
        }
        built.put(key, all);
        return all;
    }
    @Override public boolean ruin(BlockPos at) {
        for (BoundingBox box : ruins.computeIfAbsent(ChunkPos.asLong(at), key -> ruins(new ChunkPos(key)))) if (box.isInside(at)) return true;
        return false;
    }
    /** The pieces of every structure that reaches near a chunk, with as much round them as they would otherwise have been spared. */
    private List<BoundingBox> ruins(ChunkPos chunk) {
        List<BoundingBox> all = new ArrayList<>();
        BoundingBox here = new BoundingBox(chunk.getMinBlockX() - LOOKS, level.getMinBuildHeight(), chunk.getMinBlockZ() - LOOKS, chunk.getMaxBlockX() + LOOKS, level.getMaxBuildHeight(), chunk.getMaxBlockZ() + LOOKS);
        java.util.Set<StructureStart> starts = new java.util.HashSet<>();
        for (int x = chunk.x - 1; x <= chunk.x + 1; x++) for (int z = chunk.z - 1; z <= chunk.z + 1; z++)
            if (level.getChunkSource().getChunkNow(x, z) != null) starts.addAll(level.structureManager().startsForStructure(new ChunkPos(x, z), structure -> true));
        for (StructureStart start : starts) for (StructurePiece piece : start.getPieces()) if (piece.getBoundingBox().intersects(here)) all.add(piece.getBoundingBox().inflatedBy(LOOKS));
        return all;
    }

    // ---- change

    /** Announced as if they had been placed by hand, so that whatever guards a place can refuse. */
    @Override public boolean put(List<Change> all) {
        if (!may) return false;
        if (rider != null) for (Change one : all) if (!level.mayInteract(rider, one.at())) return false;
        List<BlockSnapshot> before = new ArrayList<>(all.size());
        for (Change one : all) {
            before.add(BlockSnapshot.create(level.dimension(), level, one.at()));
            level.setBlock(one.at(), one.to(), QUIET);
        }
        Entity by = rider == null ? grower : rider;
        if (all.size() == 1 ? EventHooks.onBlockPlace(by, before.getFirst(), Direction.UP) : EventHooks.onMultiBlockPlace(by, before, Direction.UP)) {
            for (int i = before.size() - 1; i >= 0; i--) before.get(i).restore(QUIET);
            return false;
        }
        BlockPos at = all.getFirst().at();
        if (put % 5 == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + .5, at.getY() + .8, at.getZ() + .5, 2, .4, .4, .4, 0);
        if (put++ % 24 == 0) level.playSound(null, at, SoundEvents.MOSS_PLACE, SoundSource.NEUTRAL, 1, .8F + level.random.nextFloat() * .3F);
        return true;
    }
}
