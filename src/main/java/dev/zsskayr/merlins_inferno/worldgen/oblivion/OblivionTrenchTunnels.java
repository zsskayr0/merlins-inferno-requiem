package dev.zsskayr.merlins_inferno.worldgen.oblivion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.storage.loot.LootTable;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModFluids;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.TrenchTunnels;

/**
 * Lays the tunnels of the Scalding Deep ({@link TrenchTunnels} plans and shapes them) as the land is laid, after the
 * road ruins: a station's stair comes up inside a ruin's pier. Heightmaps are left alone, so the trench floor stays
 * what features and spawning take for the ground.
 */
final class OblivionTrenchTunnels {
    private static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath("merlins_inferno", "chests/trench_tunnel"));

    /** Read on first use, once the blocks are registered. */
    private static final class States {
        static final BlockState[] OF = new BlockState[TrenchTunnels.Block.values().length];
        static final BlockState CRACKED = ModBlocks.CRACKED_BLIGHTSTONE_BRICKS.get().defaultBlockState();

        static {
            for (TrenchTunnels.Block block : TrenchTunnels.Block.values()) {
                OF[block.ordinal()] = switch (block) {
                    case AIR -> Blocks.AIR.defaultBlockState();
                    case BRICKS -> ModBlocks.BLIGHTSTONE_BRICKS.get().defaultBlockState();
                    case SMALL_BRICKS -> ModBlocks.BLIGHTSTONE_SMALL_BRICKS.get().defaultBlockState();
                    case POLISHED -> ModBlocks.POLISHED_BLIGHTSTONE.get().defaultBlockState();
                    case CHISELED -> ModBlocks.CHISELED_POLISHED_BLIGHTSTONE.get().defaultBlockState();
                    case CARMITE -> ModBlocks.POLISHED_CARMITE.get().defaultBlockState();
                    case CARMITE_BRICKS -> ModBlocks.CARMITE_BRICKS.get().defaultBlockState();
                    case RAW_CARMITE -> ModBlocks.CARMITE.get().defaultBlockState();
                    case HELLGLASS -> ModBlocks.HELLGLASS.get().defaultBlockState();
                    case SOUL_MAGMA -> ModBlocks.SOUL_MAGMA.get().defaultBlockState();
                    case SOUL_LAVA -> ModFluids.SOUL_LAVA_BLOCK.get().defaultBlockState();
                    case STAIRS_NORTH -> stairs(Direction.NORTH);
                    case STAIRS_EAST -> stairs(Direction.EAST);
                    case STAIRS_SOUTH -> stairs(Direction.SOUTH);
                    case STAIRS_WEST -> stairs(Direction.WEST);
                    case HANG_NORTH -> stairs(Direction.NORTH).setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
                    case HANG_EAST -> stairs(Direction.EAST).setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
                    case HANG_SOUTH -> stairs(Direction.SOUTH).setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
                    case HANG_WEST -> stairs(Direction.WEST).setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
                    case CHAIN -> Blocks.CHAIN.defaultBlockState();
                    case LANTERN -> Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
                    case LANTERN_UP -> Blocks.SOUL_LANTERN.defaultBlockState();
                    case CHEST -> Blocks.CHEST.defaultBlockState();
                    case LOG -> ModBlocks.STRIPPED_HAUNTED_LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
                    case PLANKS -> ModBlocks.HAUNTED_PLANKS.get().defaultBlockState();
                    case RAIL_X -> Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST);
                    case RAIL_Z -> Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH);
                    case EBONY -> ModBlocks.EBONY_DEBRIS.get().defaultBlockState();
                    case RUBBLE -> CRACKED;
                    case SLAB -> ModBlocks.BLIGHTSTONE_BRICK_SLAB.get().defaultBlockState();
                    case ROCK -> ModBlocks.BLIGHTSTONE.get().defaultBlockState();
                    case WALL -> ModBlocks.BLIGHTSTONE_BRICK_WALL.get().defaultBlockState();
                    case GATE -> ModBlocks.DEVIL_GATE.get().defaultBlockState();
                    case PIER -> ModBlocks.BLIGHTSTONE_BRICKS.get().defaultBlockState();
                    case TARMAC -> ModBlocks.TARMAC.get().defaultBlockState();
                    case TARMAC_SLAB -> ModBlocks.TARMAC_SLAB.get().defaultBlockState();
                };
            }
        }

        /** A stair that climbs the way given. */
        private static BlockState stairs(Direction up) {
            return ModBlocks.BLIGHTSTONE_BRICK_STAIRS.get().defaultBlockState().setValue(StairBlock.FACING, up);
        }
    }

    private OblivionTrenchTunnels() {
    }

    static void place(ChunkAccess chunk) {
        OblivionTerrain.Core core = OblivionTerrain.core();
        ChunkPos pos = chunk.getPos();
        int low = chunk.getMinBuildHeight(), high = chunk.getMaxBuildHeight();
        long seed = core.seed();
        core.tunnels().paint(pos.getMinBlockX(), pos.getMinBlockZ(), pos.getMaxBlockX(), pos.getMaxBlockZ(), (x, z) -> OblivionTerrain.column(x, z).top, (x, y, z, block) -> {
            if (y < low || y >= high) {
                return;
            }
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
            BlockState state = States.OF[block.ordinal()];
            switch (block) {
                // worn in patches, as the road of a ruin is
                case TARMAC -> state = RuinedTarmac.lay(state, x, z, seed);
                // the same mix, by the same draw, as the foot of a road ruin's pier
                case PIER -> state = OblivionRoadRuins.foot(x, y, z);
                // a rail joins its neighbours once the chunk is whole
                case WALL -> chunk.markPosForPostprocessing(new BlockPos(x, y, z));
                case BRICKS -> {
                    long h = (x * 73428767L ^ y * 912931L ^ z * 438289L ^ seed) * 0x9E3779B97F4A7C15L;
                    if ((h >>> 60) == 0) {
                        state = States.CRACKED;
                    }
                }
                case CHEST -> {
                    section.setBlockState(x & 15, y & 15, z & 15, state, false);
                    ChestBlockEntity entity = new ChestBlockEntity(new BlockPos(x, y, z), state);
                    entity.setLootTable(CHEST_LOOT, (x * 73428767L ^ y * 912931L ^ z * 438289L) + seed);
                    chunk.setBlockEntity(entity);
                    return;
                }
                default -> {
                }
            }
            if (chunk.getBlockEntity(new BlockPos(x, y, z)) != null) {
                chunk.removeBlockEntity(new BlockPos(x, y, z));
            }
            section.setBlockState(x & 15, y & 15, z & 15, state, false);
        });
    }
}
