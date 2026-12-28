package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Stuff;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Which block of the game each stuff of a wild nest is. */
final class NestBlocks {
    private static final Map<Stuff, BlockState> STATES = new EnumMap<>(Stuff.class);
    static { for (Stuff b : Stuff.values()) STATES.put(b, state(b)); }

    private NestBlocks() {}

    /** Under the height 0 plain stone is deepslate, as everywhere. */
    static BlockState of(Stuff b, int y) { return STATES.get(y < 0 && (b == Stuff.STONE || b == Stuff.ROCK) ? Stuff.DEEPSLATE : b); }

    private static BlockState state(Stuff b) {
        return switch (b) {
            case AIR -> plain(Blocks.AIR);
            case CALCITE -> plain(Blocks.CALCITE);
            case DIORITE -> plain(Blocks.DIORITE);
            case WHITE_TERRACOTTA -> plain(Blocks.WHITE_TERRACOTTA);
            case TUFF -> plain(Blocks.TUFF);
            case ANDESITE -> plain(Blocks.ANDESITE);
            case STONE, ROCK -> plain(Blocks.STONE);
            case COBBLESTONE -> plain(Blocks.COBBLESTONE);
            case MOSSY_COBBLESTONE -> plain(Blocks.MOSSY_COBBLESTONE);
            case SMOOTH_BASALT -> plain(Blocks.SMOOTH_BASALT);
            case BLACKSTONE -> plain(Blocks.BLACKSTONE);
            case OBSIDIAN -> plain(Blocks.OBSIDIAN);
            case DEEPSLATE -> plain(Blocks.DEEPSLATE);
            case DIRT -> plain(Blocks.DIRT);
            case MOSS_BLOCK -> plain(Blocks.MOSS_BLOCK);
            case SNOW -> plain(Blocks.SNOW_BLOCK);
            case PACKED_ICE -> plain(Blocks.PACKED_ICE);
            case BLUE_ICE -> plain(Blocks.BLUE_ICE);
            case BASALT -> plain(Blocks.BASALT);
            case PODZOL -> plain(Blocks.PODZOL);
            case MAGMA -> plain(Blocks.MAGMA_BLOCK);
            case LAVA -> plain(Blocks.LAVA);
            case GLASS -> plain(Blocks.TINTED_GLASS);
            case WATER, SEA, SHOAL -> plain(Blocks.WATER);
            case SAND -> plain(Blocks.SAND);
            case GRASS_SUMMER, GRASS_AUTUMN, GRASS_SPRING -> plain(Blocks.GRASS_BLOCK);
            case BLADE_SUMMER, BLADE_AUTUMN, BLADE_SPRING -> plain(ModBlocks.WILD_GRASS.get());
            case FERN_AUTUMN, FERN_SPRING -> plain(ModBlocks.WILD_FERN.get());
            case SPRUCE_Y, SPRUCE_X, SPRUCE_Z -> log(Blocks.SPRUCE_LOG, b, Stuff.SPRUCE_Y);
            case DARK_OAK_Y, DARK_OAK_X, DARK_OAK_Z -> log(Blocks.DARK_OAK_LOG, b, Stuff.DARK_OAK_Y);
            case STRIPPED_DARK_OAK_Y, STRIPPED_DARK_OAK_X, STRIPPED_DARK_OAK_Z -> log(Blocks.STRIPPED_DARK_OAK_LOG, b, Stuff.STRIPPED_DARK_OAK_Y);
            case OAK_Y, OAK_X, OAK_Z -> log(Blocks.OAK_LOG, b, Stuff.OAK_Y);
            case ROWANWOOD_Y, ROWANWOOD_X, ROWANWOOD_Z -> log(ModBlocks.ROWANWOOD_WOOD.get(), b, Stuff.ROWANWOOD_Y);
            case LEAF_ROWAN -> leaves(ModBlocks.ROWANWOOD_LEAVES.get());
            case LEAF_AMBERWOOD, LEAF_AMBER -> leaves(ModBlocks.AMBER_LEAVES.get());
            case LEAF_RED -> leaves(ModBlocks.SCARLET_LEAVES.get());
            case LEAF_RUST -> leaves(ModBlocks.RUSSET_LEAVES.get());
            case LEAF_OLIVE -> leaves(Blocks.OAK_LEAVES);
            case LEAF_CYPRESS, LEAF_FIR -> leaves(Blocks.SPRUCE_LEAVES);
            case PINK_TULIP -> plain(Blocks.PINK_TULIP);
            case ALLIUM -> plain(Blocks.ALLIUM);
            case AZURE_BLUET -> plain(Blocks.AZURE_BLUET);
            case OXEYE_DAISY -> plain(Blocks.OXEYE_DAISY);
            case POPPY -> plain(Blocks.POPPY);
            case VINE -> plain(Blocks.CAVE_VINES).setValue(GrowingPlantHeadBlock.AGE, GrowingPlantHeadBlock.MAX_AGE); // it has done growing
            case FIRE -> plain(Blocks.FIRE);
        };
    }
    private static BlockState plain(Block block) { return block.defaultBlockState(); }
    private static BlockState leaves(Block block) { return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true); }
    /** {@code upright}: the first of the three of that log; then come those along x and along z. */
    private static BlockState log(Block block, Stuff b, Stuff upright) {
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, new Direction.Axis[]{Direction.Axis.Y, Direction.Axis.X, Direction.Axis.Z}[b.ordinal() - upright.ordinal()]);
    }
}
