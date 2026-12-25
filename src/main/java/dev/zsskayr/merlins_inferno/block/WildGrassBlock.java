package dev.zsskayr.merlins_inferno.block;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.mixin.BlockPropertiesAccessor;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.IShearable;

/**
 * Low ground cover. Behaves as vanilla short grass; its shapes are only weighted models, never block states, but for the moor
 * of Drownveil, which has shapes of its own beside them. World generation
 * gives it snow where snow covers the ground: such a plant brings the snow layer of its own block, since the game lays none under it.
 */
public class WildGrassBlock extends BushBlock implements BonemealableBlock, IShearable {
    public static final MapCodec<WildGrassBlock> CODEC = simpleCodec(WildGrassBlock::new);
    /** 0 is a plain plant, 1 carries a few flakes, 4 is almost white. */
    public static final IntegerProperty SNOW = IntegerProperty.create("snow", 0, 4);
    /** Grown on the moor of Drownveil, where shapes of its own mix with the common ones. */
    public static final BooleanProperty MOOR = BooleanProperty.create("moor");
    /** The low carpet between the patches: three or four faces a plant, where the others have eight to twelve. Only world generation lays it. */
    public static final BooleanProperty THIN = BooleanProperty.create("thin");
    private static final ResourceKey<Biome> DROWNVEIL = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "drownveil"));
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 12, 14), LOW = Block.box(1, 0, 1, 15, 6, 15);

    public WildGrassBlock(Properties properties) {
        super(squareInSnow(properties));
        registerDefaultState(stateDefinition.any().setValue(SNOW, 0).setValue(MOOR, false).setValue(THIN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SNOW, MOOR, THIN);
    }

    /** The plant as it grows at a place. */
    public BlockState grownAt(LevelReader level, BlockPos pos) {
        return defaultBlockState().setValue(MOOR, level.getBiome(pos).is(DROWNVEIL));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return grownAt(context.getLevel(), context.getClickedPos());
    }

    /** A snowy plant stands square on its block, not off centre as the plain ones: the snow round its foot has to meet the snow beside it. */
    static Properties squareInSnow(Properties properties) {
        BlockPropertiesAccessor place = (BlockPropertiesAccessor) properties;
        OffsetFunction loose = place.merlins_inferno$getOffset();
        place.merlins_inferno$setOffset((state, level, pos) -> isSnowy(state) ? Vec3.ZERO : loose.evaluate(state, level, pos));
        return properties;
    }

    /** Whether this is a wild grass, low or tall, with snow on it. */
    public static boolean isSnowy(BlockState state) {
        return state.hasProperty(SNOW) && state.getValue(SNOW) > 0;
    }

    @Override
    protected MapCodec<WildGrassBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(THIN) && !isSnowy(state) ? LOW : SHAPE;
    }

    /** Vanilla lets grass sink by up to 0.2 blocks, which would bury the leaves that lie on the ground. */
    @Override
    protected float getMaxVerticalOffset() {
        return 0.06F;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || state.is(ModBlocks.MIRE_SOIL.get());
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        BlockState tall = ModBlocks.TALL_WILD_GRASS.get().defaultBlockState().setValue(SNOW, state.getValue(SNOW));
        if (tall.canSurvive(level, pos) && level.isEmptyBlock(pos.above())) {
            DoublePlantBlock.placeAt(level, tall, pos, Block.UPDATE_CLIENTS);
        }
    }
}
