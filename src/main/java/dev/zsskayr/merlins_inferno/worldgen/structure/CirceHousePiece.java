package dev.zsskayr.merlins_inferno.worldgen.structure;

import java.util.EnumSet;
import java.util.List;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.circe.CirceHouse;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;
import dev.zsskayr.merlins_inferno.worldgen.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * Circe's house and its grounds: a round of level ground {@link #RADIUS} blocks about the middle, pasted from the
 * {@code circe_house} template, whose y = 0 layer is the ground itself. The template holds no air, so the ground is
 * cleared first; round it the land is graded back to its own height. Then come the chests' contents, the robes by the
 * door, and those who live there ({@link CirceHouse}).
 */
public class CirceHousePiece extends TemplateStructurePiece {
    public static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "circe_house");
    public static final int RADIUS = 27;
    /** The template's cells reach a little past the radius, so that the round has no single blocks sticking out. */
    private static final double EDGE = RADIUS + .3;
    /** How far out the land is graded, how steeply at most, and how deep a hollow under the house is filled. */
    private static final int BLEND = 16, DEPTH = 14;
    private static final double SLOPE = .5;
    /** From the middle of an ashwood to the end of its boughs. */
    private static final int BOUGHS = 8;

    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "chests/circe_house"));
    private static final List<BlockPos> CHESTS = List.of(new BlockPos(1, 2, 4), new BlockPos(2, 8, -3), new BlockPos(-9, 8, -1));
    /** The druids' robes: x, z and the way each stand is turned. */
    private static final double[][] ROBES = {{-3.5, 3.6, 180}, {-4.9, 3.6, 170}, {-6.3, 3.5, 190}};

    private final CirceHouse house;

    public CirceHousePiece(StructureTemplateManager templates, CirceHouse house) {
        super(ModStructurePieceTypes.CIRCE_HOUSE.get(), 0, templates, TEMPLATE, TEMPLATE.toString(), settings(house.rotation()), house.centre().offset(-RADIUS, 0, -RADIUS));
        this.house = house;
    }

    public CirceHousePiece(StructureTemplateManager templates, CompoundTag tag) {
        super(ModStructurePieceTypes.CIRCE_HOUSE.get(), tag, templates, id -> settings(CirceHouse.rotation(tag.getString("Rot"))));
        this.house = new CirceHouse(this.templatePosition.offset(RADIUS, 0, RADIUS), CirceHouse.rotation(tag.getString("Rot")));
    }

    /** Turned about its own middle, so the corner is the same whichever way it looks. */
    private static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setMirror(Mirror.NONE).setRotationPivot(new BlockPos(RADIUS, 0, RADIUS))
                .setIgnoreEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
                .setKnownShape(true); // drawn joined up already; else a bed cut by a chunk border loses the half laid first
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Rot", this.house.rotation().name());
    }

    @Override
    protected void handleDataMarker(String name, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox box) {}

    /** The graded land belongs to it too: the chunks it covers have to ask for this piece. */
    @Override
    public BoundingBox getBoundingBox() {
        return super.getBoundingBox().inflatedBy(BLEND);
    }

    private double fromMiddle(int x, int z) {
        return Math.sqrt(Math.pow(x - this.house.centre().getX(), 2) + Math.pow(z - this.house.centre().getZ(), 2));
    }

    /** Whether a tree grown at {@code at} would reach into the grounds of a house. */
    public static boolean keepsClear(WorldGenLevel level, BlockPos at) {
        if (!(level instanceof WorldGenRegion region)) return false;
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ModStructures.CIRCE_HOUSE);
        if (structure == null) return false;
        for (StructureStart start : level.getLevel().structureManager().forWorldGenRegion(region).startsForStructure(SectionPos.of(at), structure)) {
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof CirceHousePiece house && house.fromMiddle(at.getX(), at.getZ()) < RADIUS + BOUGHS) return true;
            }
        }
        return false;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
        ground(level, chunkBox);
        super.postProcess(level, structures, generator, random, chunkBox, chunkPos, pos);
        for (BlockPos cell : CHESTS) {
            BlockPos chest = this.house.cell(cell.getX(), cell.getY(), cell.getZ());
            if (chunkBox.isInside(chest)) RandomizableContainer.setBlockEntityLootTable(level, random, chest, LOOT);
        }
        for (double[] robe : ROBES) hang(level, chunkBox, this.house.point(robe[0], 2, robe[1]), this.house.yaw((float) robe[2]));
        this.house.settle(level, chunkBox);
        // grass and flowers come later and look for the ground in these, which setBlock does not keep up
        Heightmap.primeHeightmaps(level.getChunk(chunkPos.x, chunkPos.z), EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
    }

    private void ground(WorldGenLevel level, BoundingBox chunkBox) {
        int floor = this.house.centre().getY();
        BoundingBox reach = getBoundingBox();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Math.max(chunkBox.minX(), reach.minX()); x <= Math.min(chunkBox.maxX(), reach.maxX()); x++) {
            for (int z = Math.max(chunkBox.minZ(), reach.minZ()); z <= Math.min(chunkBox.maxZ(), reach.maxZ()); z++) {
                double out = fromMiddle(x, z) - EDGE;
                if (out <= 0) level(level, at, x, z, floor);
                else if (out <= BLEND) grade(level, at, x, z, floor, (int) (out * SLOPE));
            }
        }
    }

    /** Clears everything over the grounds and fills whatever is hollow beneath; the template lays the ground itself. */
    private static void level(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int floor) {
        clear(level, at, x, z, floor);
        for (int y = floor - 1; y >= floor - DEPTH; y--) {
            BlockState there = level.getBlockState(at.set(x, y, z));
            if (!there.isAir() && there.getFluidState().isEmpty() && !there.canBeReplaced()) break;
            level.setBlock(at, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Moves the column towards the house's floor until it is at most {@code reach} blocks off it. */
    private static void grade(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int floor, int reach) {
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        if (surface != level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z)) return; // water
        int natural = surface - 1, target = Math.clamp(natural, floor - reach, floor + reach);
        if (target == natural) return;
        BlockState top = level.getBlockState(at.set(x, natural, z)), filling = top.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : top;
        clear(level, at, x, z, target);
        for (int y = natural; y < target; y++) level.setBlock(at.set(x, y, z), filling, Block.UPDATE_CLIENTS);
        level.setBlock(at.set(x, target, z), top, Block.UPDATE_CLIENTS);
    }

    private static void clear(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int above) {
        int top = Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z));
        for (int y = top; y > above; y--) {
            if (!level.getBlockState(at.set(x, y, z)).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** One of the robes she kept, on its stand. It is there to be seen: nobody takes it or breaks it. */
    private static void hang(WorldGenLevel level, BoundingBox chunkBox, Vec3 at, float yaw) {
        if (!chunkBox.isInside(BlockPos.containing(at))) return;
        ArmorStand stand = EntityType.ARMOR_STAND.create(level.getLevel());
        if (stand == null) return;
        CompoundTag tag = new CompoundTag();
        tag.putInt("DisabledSlots", 0x3F3F3F);
        stand.readAdditionalSaveData(tag);
        stand.setInvulnerable(true);
        stand.setItemSlot(EquipmentSlot.HEAD, ModItems.SYLVAN_HELMET.get().getDefaultInstance());
        stand.setItemSlot(EquipmentSlot.CHEST, ModItems.SYLVAN_CHESTPLATE.get().getDefaultInstance());
        stand.setItemSlot(EquipmentSlot.LEGS, ModItems.SYLVAN_LEGGINGS.get().getDefaultInstance());
        stand.setItemSlot(EquipmentSlot.FEET, ModItems.SYLVAN_BOOTS.get().getDefaultInstance());
        stand.moveTo(at.x, at.y, at.z, yaw, 0);
        level.addFreshEntityWithPassengers(stand);
    }
}
