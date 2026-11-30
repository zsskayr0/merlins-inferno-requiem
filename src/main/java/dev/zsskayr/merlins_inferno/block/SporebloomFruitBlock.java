package dev.zsskayr.merlins_inferno.block;

import dev.zsskayr.merlins_inferno.registry.SporebloomFlora;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class SporebloomFruitBlock extends CocoaBlock {
    private final SporebloomFlora species;

    public SporebloomFruitBlock(SporebloomFlora species, Properties properties) {
        super(properties);
        this.species = species;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var support = level.getBlockState(pos.relative(state.getValue(FACING)));
        return support.is(Blocks.MUSHROOM_STEM) || support.is(species.cap());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(AGE) != MAX_AGE) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(AGE, 0), UPDATE_CLIENTS);
            popResource(level, pos, new ItemStack(species.food.get()));
            if (level.random.nextInt(5) == 0)
                popResource(level, pos, new ItemStack(species.sporeling.get()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
