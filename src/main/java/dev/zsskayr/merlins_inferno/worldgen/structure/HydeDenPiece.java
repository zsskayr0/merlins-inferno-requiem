package dev.zsskayr.merlins_inferno.worldgen.structure;

import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeDenApron;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeDenCategory;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeDenKind;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeDenSites;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeEcology;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.ProtectedBlockProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Pastes a den template, then makes it read from a distance: trees in and around it and in front of the way in are
 * cleared, rock is propped under any edge the terrain left hanging, any fluid the hollow now touches is walled off, the
 * ground around it swells up against the rock in its own blocks (see {@link HydeDenApron}), and bones are strewn along
 * the way in (from the mouth, or from the foot of the cliff below a ledge). The template never
 * overwrites containers, spawners or bedrock. The first residents arrive when the chunk holding the resting spot
 * is decorated; the outcome is kept on the piece ({@link Status#BUILT} dens become territories when a player comes near).
 */
public final class HydeDenPiece extends TemplateStructurePiece {
    public enum Status { PENDING, BUILT, FAILED }

    private static final int APPROACH = 14, FOUNDATION = 24;

    private final HydeDenKind kind;
    private final HydeDenCategory category;
    private final Direction facing;
    private final BlockPos rest, mouth, foot;
    /** The height of the template layer laid on the outside ground. */
    private final int groundY;
    private final long seed;
    private Status status = Status.PENDING;
    private String reason = "";
    private boolean settle = true;
    /** Per column the template touches: its highest rock, or {@link #HOLLOW} where it only carves. Built on first use. */
    private volatile Long2IntOpenHashMap crowns;
    private static final int HOLLOW = Integer.MIN_VALUE + 1;

    public HydeDenPiece(StructureTemplateManager manager, HydeDenSites.Site site, long seed) {
        super(ModStructurePieceTypes.HYDE_DEN.get(), 0, manager, ResourceLocation.parse(site.template().id()), site.template().id(),
                settings(site.rotation(), site.pivot()), site.corner());
        this.kind = site.kind();
        this.category = site.category();
        this.facing = site.facing();
        this.rest = site.rest().immutable();
        this.mouth = site.mouth().immutable();
        this.foot = site.foot().immutable();
        this.groundY = site.corner().getY() + site.template().ground();
        this.seed = seed;
    }

    public HydeDenPiece(StructureTemplateManager manager, CompoundTag tag) {
        super(ModStructurePieceTypes.HYDE_DEN.get(), tag, manager, location -> settings(rotation(tag), BlockPos.of(tag.getLong("Pivot"))));
        kind = HydeDenKind.of(tag.getString("Kind"));
        category = HydeDenCategory.of(tag.getString("Category"));
        Direction d = Direction.byName(tag.getString("Facing"));
        facing = d == null || !d.getAxis().isHorizontal() ? Direction.NORTH : d;
        rest = BlockPos.of(tag.getLong("Rest"));
        mouth = BlockPos.of(tag.getLong("Mouth"));
        foot = tag.contains("Foot") ? BlockPos.of(tag.getLong("Foot")) : mouth;
        groundY = tag.contains("Ground") ? tag.getInt("Ground") : foot.getY() - 1;
        seed = tag.getLong("Seed");
        try { status = Status.valueOf(tag.getString("Status")); } catch (IllegalArgumentException e) { status = Status.PENDING; }
        reason = tag.getString("Reason");
    }

    private static Rotation rotation(CompoundTag tag) {
        try { return Rotation.valueOf(tag.getString("Rot")); } catch (IllegalArgumentException e) { return Rotation.NONE; }
    }

    private static StructurePlaceSettings settings(Rotation rotation, BlockPos pivot) {
        // The template's interior air carves the hollow; cells it leaves out keep whatever the terrain has there.
        return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setRotationPivot(pivot)
                .setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
                .addProcessor(new ProtectedBlockProcessor(BlockTags.FEATURES_CANNOT_REPLACE));
    }

    public HydeDenKind kind() { return kind; }
    public HydeDenCategory category() { return category; }
    /** What the territory records as its site: category and size. */
    public String siteId() { return category.id() + "_" + kind.id(); }
    /** Where the way in starts on the outside ground. */
    public BlockPos foot() { return foot; }
    public Direction facing() { return facing; }
    public BlockPos origin() { return mouth; }
    public BlockPos mouth() { return mouth; }
    public Status status() { return status; }
    public String reason() { return reason; }
    /** The resting spot, which is also the territory's anchor. */
    public BlockPos rest() { return rest; }
    public long seed() { return seed; }

    /** Commands settle their own residents. */
    public HydeDenPiece withoutSettlers() { settle = false; return this; }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", placeSettings.getRotation().name());
        tag.putLong("Pivot", placeSettings.getRotationPivot().asLong());
        tag.putString("Kind", kind.id());
        tag.putString("Category", category.id());
        tag.putLong("Foot", foot.asLong());
        tag.putInt("Ground", groundY);
        tag.putString("Facing", facing.getName());
        tag.putLong("Rest", rest.asLong());
        tag.putLong("Mouth", mouth.asLong());
        tag.putLong("Seed", seed);
        tag.putString("Status", status.name());
        tag.putString("Reason", reason);
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {}

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        clearTrees(level, chunkBox);
        super.postProcess(level, structures, generator, random, chunkBox, chunkPos, pivot);
        seal(level, chunkBox);
        prop(level, chunkBox);
        apron(level, chunkBox);
        strewBones(level, chunkBox);
        if (status == Status.PENDING && chunkBox.isInside(rest)) {
            status = Status.BUILT;
            if (settle) HydeEcology.populateDen(level, this, RandomSource.create(seed ^ 0x5DEECE66DL));
        }
    }

    public void markBuilt() { status = Status.BUILT; }

    // ---- making it read

    private static boolean tree(BlockState s) {
        return s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.is(BlockTags.WART_BLOCKS) || s.is(Blocks.SHROOMLIGHT)
                || s.is(ModBlocks.HAUNTED_SHELF_SHROOM.get());
    }

    private static boolean cover(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && (s.canBeReplaced() || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.FLOWERS));
    }

    /**
     * Trees anywhere over the den and its rim, and everything standing in a widening wedge in front of the mouth: from
     * outside, the den is a bare rock mass with an open approach. Ground cover around the den is kept.
     */
    private void clearTrees(WorldGenLevel level, BoundingBox chunkBox) {
        BoundingBox den = boundingBox.inflatedBy(3);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = Math.min(chunkBox.maxY(), Math.max(den.maxY(), mouth.getY() + 24));
        int from = Math.min(mouth.getY(), foot.getY()) - 2;
        for (int x = chunkBox.minX(); x <= chunkBox.maxX(); x++) for (int z = chunkBox.minZ(); z <= chunkBox.maxZ(); z++) {
            boolean over = x >= den.minX() && x <= den.maxX() && z >= den.minZ() && z <= den.maxZ();
            boolean ahead = inApproach(x, z);
            if (!over && !ahead) continue;
            for (int y = Math.max(chunkBox.minY(), from); y <= top; y++) {
                p.set(x, y, z);
                BlockState s = level.getBlockState(p);
                if (tree(s) || ahead && cover(s) && y <= foot.getY() + 2) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private boolean inApproach(int x, int z) {
        int dx = x - foot.getX(), dz = z - foot.getZ();
        int along = dx * facing.getStepX() + dz * facing.getStepZ();
        int across = Math.abs(dx * facing.getStepZ() - dz * facing.getStepX());
        return along >= -1 && along <= APPROACH && across <= 3 + along / 2;
    }

    /**
     * Lava or any other fluid beside the template's hollow is walled off with rock, so a cavern dug next to a pocket or
     * a shelter seated by a pool does not flood. The template's own lava is left alone.
     */
    private void seal(WorldGenLevel level, BoundingBox chunkBox) {
        var hollow = template.filterBlocks(templatePosition, placeSettings, Blocks.AIR);
        if (hollow.isEmpty()) return;
        Set<BlockPos> pools = new HashSet<>();
        for (var info : template.filterBlocks(templatePosition, placeSettings, Blocks.LAVA)) pools.add(info.pos());
        BlockState rock = ModBlocks.BLIGHTSTONE.get().defaultBlockState();
        for (var info : hollow) {
            BlockPos p = info.pos();
            if (!chunkBox.isInside(p)) continue;
            for (Direction d : Direction.values()) {
                if (d == Direction.DOWN) continue;
                BlockPos q = p.relative(d);
                if (!chunkBox.isInside(q) || pools.contains(q)) continue;
                if (!level.getFluidState(q).isEmpty()) level.setBlock(q, rock, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Rock under any part of the den's bottom layer that the ground does not reach, down to the ground. */
    private void prop(WorldGenLevel level, BoundingBox chunkBox) {
        BlockState rock = ModBlocks.BLIGHTSTONE.get().defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int bottom = boundingBox.minY();
        for (int x = Math.max(chunkBox.minX(), boundingBox.minX()); x <= Math.min(chunkBox.maxX(), boundingBox.maxX()); x++) {
            for (int z = Math.max(chunkBox.minZ(), boundingBox.minZ()); z <= Math.min(chunkBox.maxZ(), boundingBox.maxZ()); z++) {
                p.set(x, bottom, z);
                BlockState base = level.getBlockState(p);
                if (base.isAir() || !base.getFluidState().isEmpty() || base.canBeReplaced()) continue;
                for (int k = 1; k <= FOUNDATION && bottom - k > level.getMinBuildHeight(); k++) {
                    p.set(x, bottom - k, z);
                    BlockState below = level.getBlockState(p);
                    if (!below.isAir() && below.getFluidState().isEmpty() && !below.canBeReplaced()) break;
                    level.setBlock(p, rock, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private Long2IntOpenHashMap crowns() {
        var known = crowns;
        if (known != null) return known;
        Long2IntOpenHashMap map = new Long2IntOpenHashMap();
        map.defaultReturnValue(Integer.MIN_VALUE);
        for (Block b : new Block[] {Blocks.AIR, Blocks.CAVE_AIR}) {
            for (var info : template.filterBlocks(templatePosition, placeSettings, b)) map.putIfAbsent(column(info.pos().getX(), info.pos().getZ()), HOLLOW);
        }
        for (Block b : new Block[] {ModBlocks.BLIGHTSTONE.get(), ModBlocks.CRACKED_BLIGHTSTONE_BRICKS.get(), Blocks.NETHERRACK,
                ModBlocks.BLIGHTSTONE_NYLIUM.get(), Blocks.SOUL_SOIL, Blocks.GRAVEL}) {
            for (var info : template.filterBlocks(templatePosition, placeSettings, b)) {
                long key = column(info.pos().getX(), info.pos().getZ());
                map.put(key, Math.max(map.get(key), info.pos().getY()));
            }
        }
        return crowns = map;
    }

    private static long column(int x, int z) { return ((long) x << 32) ^ (z & 0xFFFFFFFFL); }

    /**
     * The skirt: around the footprint, each column of natural ground is raised towards the den rock near it, laid with
     * that column's own surface block over its own subsoil, and whatever grew on it moves up. Columns the template
     * touches, the way in, fluids and trees are left alone. Every column depends only on the template and its own
     * ground, so chunks agree at their borders. Then the ground's surface block creeps up the den's lowest ledges (see
     * {@link #skin}).
     */
    private void apron(WorldGenLevel level, BoundingBox chunkBox) {
        var crowns = crowns();
        if (crowns.isEmpty()) return;
        int radius = HydeDenApron.radius(Math.max(boundingBox.getXSpan(), boundingBox.getZSpan()));
        BoundingBox reach = boundingBox.inflatedBy(radius);
        int top = Math.min(chunkBox.maxY(), boundingBox.maxY());
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        java.util.Map<BlockState, Integer> surfaces = new java.util.HashMap<>();
        for (int x = Math.max(chunkBox.minX(), reach.minX()); x <= Math.min(chunkBox.maxX(), reach.maxX()); x++) {
            for (int z = Math.max(chunkBox.minZ(), reach.minZ()); z <= Math.min(chunkBox.maxZ(), reach.maxZ()); z++) {
                if (crowns.containsKey(column(x, z)) || inApproach(x, z)) continue;
                // This column's ground: the first solid block under the den's top, if nothing grows or flows there.
                int g = Integer.MIN_VALUE;
                boolean blocked = false;
                for (int y = top; y > boundingBox.minY() - radius - 2; y--) {
                    BlockState s = level.getBlockState(p.set(x, y, z));
                    if (!s.getFluidState().isEmpty() || tree(s)) { blocked = true; break; }
                    if (!s.isAir() && !s.canBeReplaced()) { g = y; break; }
                }
                if (blocked || g == Integer.MIN_VALUE) continue;
                BlockState ground = level.getBlockState(p.set(x, g, z));
                if (!(ground.getBlock() instanceof net.minecraft.world.level.block.FallingBlock)) surfaces.merge(ground, 1, Integer::sum);
                double lift = 0;
                for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                    int crown = crowns.get(column(x + dx, z + dz));
                    if (crown < g + 1) continue;
                    double d = Math.sqrt(dx * dx + dz * dz);
                    lift = Math.max(lift, HydeDenApron.rise(crown - g, d, radius, ahead(x, z)));
                }
                if (lift <= 0) continue;
                int rise = (int) Math.round(lift + 1.5 * HydeDenApron.noise(x, z, seed, 5) * Math.min(1, lift / 3));
                if (rise <= 0) continue;
                BlockState surface = level.getBlockState(p.set(x, g, z));
                BlockState under = level.getBlockState(p.set(x, g - 1, z));
                if (under.isAir() || !under.getFluidState().isEmpty() || under.canBeReplaced()) under = ModBlocks.BLIGHTSTONE.get().defaultBlockState();
                BlockState plant = level.getBlockState(p.set(x, g + 1, z));
                boolean grows = !plant.isAir() && cover(plant) && !(plant.getBlock() instanceof DoublePlantBlock);
                for (int y = g + 1; y <= g + 2; y++) if (cover(level.getBlockState(p.set(x, y, z)))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = g; y < g + rise; y++) level.setBlock(p.set(x, y, z), under, Block.UPDATE_CLIENTS);
                level.setBlock(p.set(x, g + rise, z), surface, Block.UPDATE_CLIENTS);
                if (grows && level.getBlockState(p.set(x, g + rise + 1, z)).isAir()) level.setBlock(p, plant, Block.UPDATE_CLIENTS);
            }
        }
        surfaces.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).ifPresent(e -> skin(level, chunkBox, e.getKey()));
    }

    /**
     * The surrounding ground's top block over the den rock that faces the sky within a few blocks of the ground layer,
     * so the mass grows out of the soil instead of standing on it. How high it climbs wanders with noise. The block is
     * the one most of this chunk's outside ground wears; a chunk with no outside ground is left bare.
     */
    private void skin(WorldGenLevel level, BoundingBox chunkBox, BlockState surface) {
        var crowns = crowns();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Math.max(chunkBox.minX(), boundingBox.minX()); x <= Math.min(chunkBox.maxX(), boundingBox.maxX()); x++) {
            for (int z = Math.max(chunkBox.minZ(), boundingBox.minZ()); z <= Math.min(chunkBox.maxZ(), boundingBox.maxZ()); z++) {
                int crown = crowns.get(column(x, z));
                if (crown <= HOLLOW || inApproach(x, z)) continue;
                double band = 3.5 + 2 * HydeDenApron.noise(x, z, seed ^ 0x51CE, 6);
                if (crown > groundY + band || crown < groundY - 1) continue;
                BlockState top = level.getBlockState(p.set(x, crown, z));
                if (!(top.is(ModBlocks.BLIGHTSTONE.get()) || top.is(ModBlocks.CRACKED_BLIGHTSTONE_BRICKS.get()) || top.is(Blocks.NETHERRACK))) continue;
                if (!level.getBlockState(p.set(x, crown + 1, z)).isAir()) continue;
                level.setBlock(p.set(x, crown, z), surface, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** On the side the den opens to: past the mouth, along its facing. */
    private boolean ahead(int x, int z) {
        return (x - mouth.getX()) * facing.getStepX() + (z - mouth.getZ()) * facing.getStepZ() > 0;
    }

    /** Bones and a skull or two along the way in, and a few by the bed; the path itself is trodden to gravel and soul soil. */
    private void strewBones(WorldGenLevel level, BoundingBox chunkBox) {
        RandomSource r = RandomSource.create(seed ^ 0x2545F4914F6CDD1DL);
        Direction side = facing.getClockWise();
        for (int k = -2; k <= APPROACH - 2; k++) {
            for (int a = -3; a <= 3; a++) {
                BlockPos column = foot.relative(facing, k).relative(side, a);
                float roll = r.nextFloat();
                if (!chunkBox.isInside(column)) continue;
                BlockPos floor = ground(level, column);
                if (floor == null) continue;
                BlockState top = level.getBlockState(floor.above());
                if (!top.isAir()) continue;
                int spread = Math.abs(a);
                if (spread <= 1 && roll < .45f) {
                    level.setBlock(floor, (roll < .25f ? Blocks.GRAVEL : Blocks.SOUL_SOIL).defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (spread >= 1 && roll > .86f) {
                    level.setBlock(floor.above(), Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                            r.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z), Block.UPDATE_CLIENTS);
                } else if (roll > .965f) {
                    level.setBlock(floor.above(), Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, r.nextInt(16)),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
        // The bed: worn ground, a gnawed bone beside it.
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            BlockPos floor = rest.offset(dx, -1, dz);
            float roll = r.nextFloat();
            if (!chunkBox.isInside(floor) || dx * dx + dz * dz > 10) continue;
            BlockState f = level.getBlockState(floor), above = level.getBlockState(floor.above());
            if (!above.isAir() || f.isAir() || !f.getFluidState().isEmpty() || f.canBeReplaced()) continue;
            boolean bed = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
            if (bed || roll < .5f) level.setBlock(floor, Blocks.SOUL_SOIL.defaultBlockState(), Block.UPDATE_CLIENTS);
            else if (roll > .9f) level.setBlock(floor.above(), Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                    r.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z), Block.UPDATE_CLIENTS);
        }
    }

    /** The top solid block within a few blocks of the foot of the way in, or null on a drop or in lava. */
    private BlockPos ground(WorldGenLevel level, BlockPos column) {
        for (int dy = 4; dy >= -5; dy--) {
            BlockPos p = new BlockPos(column.getX(), foot.getY() + dy - 1, column.getZ());
            BlockState s = level.getBlockState(p);
            if (!s.getFluidState().isEmpty()) return null;
            if (!s.isAir() && !s.canBeReplaced() && s.isCollisionShapeFullBlock(level, p)) return p;
        }
        return null;
    }
}
