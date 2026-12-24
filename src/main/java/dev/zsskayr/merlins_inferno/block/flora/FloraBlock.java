package dev.zsskayr.merlins_inferno.block.flora;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.IShearable;

/** A family of decorative plants that fit one block. */
public abstract class FloraBlock extends BushBlock implements FloraFamily {
    private static final VoxelShape[] SHAPES = new VoxelShape[17];

    static {
        for (int height = 1; height <= 16; height++) SHAPES[height] = box(2, 0, 2, 14, height, 14);
    }

    private final MapCodec<? extends FloraBlock> codec;

    protected FloraBlock(Properties properties, MapCodec<? extends FloraBlock> codec) {
        super(properties);
        this.codec = codec;
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return codec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(species());
    }

    static VoxelShape outline(FloraSpecies species) {
        return SHAPES[species.height];
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outline(speciesOf(state));
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || state.is(ModBlocks.MIRE_SOIL.get());
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return stackOf(state);
    }

    public static class Wildflowers extends FloraBlock {
        public static final MapCodec<Wildflowers> CODEC = simpleCodec(Wildflowers::new);

        public Wildflowers(Properties properties) {
            super(properties, CODEC);
        }

        @Override
        public EnumProperty<FloraSpecies> species() {
            return FloraSpecies.WILDFLOWERS;
        }
    }

    public static class WildFern extends FloraBlock implements IShearable {
        public static final MapCodec<WildFern> CODEC = simpleCodec(WildFern::new);

        public WildFern(Properties properties) {
            super(properties, CODEC);
        }

        @Override
        public EnumProperty<FloraSpecies> species() {
            return FloraSpecies.WILD_FERN;
        }
    }

    public static class WildShrub extends FloraBlock implements IShearable {
        public static final MapCodec<WildShrub> CODEC = simpleCodec(WildShrub::new);

        public WildShrub(Properties properties) {
            super(properties, CODEC);
        }

        @Override
        public EnumProperty<FloraSpecies> species() {
            return FloraSpecies.WILD_SHRUB;
        }
    }
}
