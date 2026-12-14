package dev.zsskayr.merlins_inferno.block.witchlight;

import java.util.function.Predicate;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * Adaptive Dawn lighting: Dawn torches and lanterns burn only where it is dark, as if the flame appeared out of the absence
 * of light. The light they judge by never includes Dawn lights (tag {@link #DAWN_LIGHTS}), so one cannot keep another dark.
 *
 * <p>Ambient light = max of two terms:
 * <ul>
 * <li>Effective sky light (sky light minus the time-of-day darkening). Dawn lights emit no sky light, so it is free of them.</li>
 * <li>Conventional block light, estimated as (emission - Manhattan distance) of the non-Dawn emitters within
 * {@value #RADIUS} blocks, like vanilla's falloff but ignoring walls. Only asked when the sky already says dark. Sections are
 * first asked through their palette whether they can hold such an emitter at all, so the usual section is skipped without
 * reading a block; the emitters of a section that has some are cached for {@value #CACHE_TICKS} ticks and shared.</li>
 * </ul>
 * Lights turn on at ambient &lt;= {@value #ON_AT} and off at &gt;= {@value #OFF_AT}; in between they keep their state.
 */
public final class DawnLighting {
    public static final TagKey<Block> DAWN_LIGHTS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "dawn_lights"));
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final int ON_AT = 6;
    public static final int OFF_AT = 9;
    private static final int RADIUS = 8;
    private static final int CACHE_TICKS = 100;
    private static final int MIN_DELAY = 80;
    private static final int DELAY_SPREAD = 41;
    private static final Predicate<BlockState> CONVENTIONAL = DawnLighting::isConventionalEmitter;

    /** Emitters of one section: packed block positions and their emission, valid until {@code until}. */
    private record Emitters(long until, long[] positions, byte[] emission) {}
    private static final Emitters NONE = new Emitters(Long.MAX_VALUE, new long[0], new byte[0]);

    private static final java.util.Map<net.minecraft.resources.ResourceKey<Level>, Long2ObjectOpenHashMap<Emitters>> CACHE =
            new java.util.HashMap<>();

    private DawnLighting() {}

    /** Delay to the next check: 4 to 6 seconds, drawn per check so lights never tick in step. */
    public static int nextDelay(RandomSource random) {
        return MIN_DELAY + random.nextInt(DELAY_SPREAD);
    }

    /** Whether a light that is {@code lit} now should be lit after this check. */
    public static boolean shouldBeLit(ServerLevel level, BlockPos pos, boolean lit) {
        int sky = effectiveSky(level, pos);
        if (sky >= OFF_AT) return false;
        if (!lit && sky > ON_AT) return false;
        int ambient = Math.max(sky, conventional(level, pos));
        return lit ? ambient < OFF_AT : ambient <= ON_AT;
    }

    /** State for a freshly placed light: the full check on the server, sky only on the client (the server corrects it). */
    public static boolean litOnPlacement(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) return shouldBeLit(server, pos, false);
        return effectiveSky(level, pos) <= ON_AT;
    }

    /** Re-evaluates a Dawn light, flips its LIT state if needed and books the next check. */
    public static void check(BlockState state, ServerLevel level, BlockPos pos) {
        boolean lit = state.getValue(LIT);
        boolean want = shouldBeLit(level, pos, lit);
        if (want != lit) level.setBlock(pos, state.setValue(LIT, want), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), nextDelay(level.random));
    }

    /** First check soon after placement; lights placed by worldgen or older saves get theirs from {@link #bootstrap}. */
    public static void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState) {
        if (!level.isClientSide && !oldState.is(state.getBlock())) level.scheduleTick(pos, state.getBlock(), 2 + level.random.nextInt(20));
    }

    /** Random tick: start the check cycle of a light that has none booked (worldgen, older saves). */
    public static void bootstrap(BlockState state, ServerLevel level, BlockPos pos) {
        if (!level.getBlockTicks().hasScheduledTick(pos, state.getBlock())) level.scheduleTick(pos, state.getBlock(), nextDelay(level.random));
    }

    private static int effectiveSky(Level level, BlockPos pos) {
        return Math.max(0, level.getBrightness(LightLayer.SKY, pos) - level.getSkyDarken());
    }

    private static boolean isConventionalEmitter(BlockState state) {
        return state.getLightEmission() > 0 && !state.is(DAWN_LIGHTS);
    }

    private static int conventional(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        Long2ObjectOpenHashMap<Emitters> cache = CACHE.computeIfAbsent(level.dimension(), key -> new Long2ObjectOpenHashMap<>());
        if (cache.size() > 4096) cache.values().removeIf(e -> e.until() < now);

        int best = 0;
        int minY = level.getMinSection();
        int maxY = level.getMaxSection() - 1;
        for (int sx = SectionPos.blockToSectionCoord(pos.getX() - RADIUS); sx <= SectionPos.blockToSectionCoord(pos.getX() + RADIUS); sx++) {
            for (int sz = SectionPos.blockToSectionCoord(pos.getZ() - RADIUS); sz <= SectionPos.blockToSectionCoord(pos.getZ() + RADIUS); sz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
                if (chunk == null) continue;
                for (int sy = Math.max(minY, SectionPos.blockToSectionCoord(pos.getY() - RADIUS));
                        sy <= Math.min(maxY, SectionPos.blockToSectionCoord(pos.getY() + RADIUS)); sy++) {
                    Emitters emitters = emitters(cache, chunk, sx, sy, sz, now);
                    for (int i = 0; i < emitters.positions().length; i++) {
                        long p = emitters.positions()[i];
                        int distance = Math.abs(BlockPos.getX(p) - pos.getX()) + Math.abs(BlockPos.getY(p) - pos.getY())
                                + Math.abs(BlockPos.getZ(p) - pos.getZ());
                        best = Math.max(best, emitters.emission()[i] - distance);
                        if (best >= OFF_AT) return best;
                    }
                }
            }
        }
        return best;
    }

    private static Emitters emitters(Long2ObjectOpenHashMap<Emitters> cache, LevelChunk chunk, int sx, int sy, int sz, long now) {
        long key = SectionPos.asLong(sx, sy, sz);
        Emitters cached = cache.get(key);
        if (cached != null && cached.until() >= now) return cached;

        LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
        Emitters found;
        if (section.hasOnlyAir() || !section.maybeHas(CONVENTIONAL)) {
            found = new Emitters(now + CACHE_TICKS, NONE.positions(), NONE.emission());
        } else {
            it.unimi.dsi.fastutil.longs.LongArrayList positions = new it.unimi.dsi.fastutil.longs.LongArrayList();
            it.unimi.dsi.fastutil.bytes.ByteArrayList emission = new it.unimi.dsi.fastutil.bytes.ByteArrayList();
            int baseX = SectionPos.sectionToBlockCoord(sx);
            int baseY = SectionPos.sectionToBlockCoord(sy);
            int baseZ = SectionPos.sectionToBlockCoord(sz);
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (isConventionalEmitter(state)) {
                            positions.add(BlockPos.asLong(baseX + x, baseY + y, baseZ + z));
                            emission.add((byte) state.getLightEmission());
                        }
                    }
                }
            }
            found = new Emitters(now + CACHE_TICKS, positions.toLongArray(), emission.toByteArray());
        }
        cache.put(key, found);
        return found;
    }
}
