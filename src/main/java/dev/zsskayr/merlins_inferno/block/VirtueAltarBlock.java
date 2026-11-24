package dev.zsskayr.merlins_inferno.block;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.blockentity.VirtueAltarBlockEntity;
import dev.zsskayr.merlins_inferno.item.GraciousHaloItem;
import dev.zsskayr.merlins_inferno.registry.ModBlockEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;

/**
 * The Virtue Altar: the church's altar, remade in Luminite. Where the Sacred Altar keeps a vigil, this one only gives its grace:
 * it slowly feeds the Gracious Halos of whoever stands near it (see {@link VirtueAltarBlockEntity}). It shares the church altar's
 * model, 3 x 3 x 2 hitbox and facing, but unlike it can be mined - with a Luminite pickaxe, and only with one - and drops itself.
 * Its parts have the altar's own hardness, so it can be broken from any cell (see {@link SacredAltarPartBlock#playerWillDestroy}).
 */
public class VirtueAltarBlock extends SacredAltarBlock {
    public VirtueAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected Block partBlock() {
        return ModBlocks.VIRTUE_ALTAR_PART.get();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VirtueAltarBlockEntity(pos, state);
    }

    @Override
    @Nullable
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntityTypes.VIRTUE_ALTAR.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<VirtueAltarBlockEntity>) (l, pos, st, altar) -> altar.serverTick((ServerLevel) l);
    }

    /** A halo held to the altar says how full it is; nothing else is asked of the altar. */
    @Override
    ItemInteractionResult interact(ItemStack stack, Level level, BlockPos pos, Player player) {
        if (!(stack.getItem() instanceof GraciousHaloItem)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.merlins_inferno.virtue_altar.charge", GraciousHaloItem.percent(stack)), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    InteractionResult hint(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.merlins_inferno.virtue_altar.hint"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
