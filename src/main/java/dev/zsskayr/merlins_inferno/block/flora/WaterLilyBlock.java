package dev.zsskayr.merlins_inferno.block.flora;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Floats on still water and carries what steps on it, as vanilla's lily pad does. */
public class WaterLilyBlock extends FloraBlock {
    public static final MapCodec<WaterLilyBlock> CODEC = simpleCodec(WaterLilyBlock::new);
    private static final VoxelShape PADS = box(1, 0, 1, 15, 1.5, 15);

    public WaterLilyBlock(Properties properties) {
        super(properties, CODEC);
    }

    @Override
    public EnumProperty<FloraSpecies> species() {
        return FloraSpecies.WATER_LILY;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getFluidState(pos).is(Fluids.WATER) && level.getFluidState(pos.above()).isEmpty();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return PADS;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (level instanceof ServerLevel && entity instanceof Boat) level.destroyBlock(pos.immutable(), true, entity);
    }

    /** Goes on the water in sight, not on the block behind it. */
    public static class LilyItem extends FloraItem {
        public LilyItem(Properties properties, Block lily) {
            super(properties, lily);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            return InteractionResult.PASS;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            InteractionResult result = super.useOn(new UseOnContext(player, hand, hit.withPosition(hit.getBlockPos().above())));
            return new InteractionResultHolder<>(result, player.getItemInHand(hand));
        }
    }
}
