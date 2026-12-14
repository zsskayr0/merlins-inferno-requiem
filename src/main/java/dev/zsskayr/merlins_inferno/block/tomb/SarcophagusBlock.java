package dev.zsskayr.merlins_inferno.block.tomb;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import dev.zsskayr.merlins_inferno.registry.ModBlockEntityTypes;

/**
 * A Gloommire sarcophagus: a coffin of several blocks running back from its head end, with one inventory in its origin
 * cell (27 slots for the standard size, 54 for the grand and monumental ones). Like a chest it can carry a
 * {@code LootTable}; like a tomb it can carry an epitaph on its plaque and candles on its wax stubs. A sealed one opens
 * its heavy lid before showing what is inside (see {@link SarcophagusBlockEntity}).
 */
public abstract class SarcophagusBlock extends FuneraryBlock {
    protected SarcophagusBlock(FuneraryLayout layout, Properties properties) {
        super(layout, properties);
    }

    @Override
    protected boolean headAway() {
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isOrigin(state) ? new SarcophagusBlockEntity(pos, state) : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        InteractionResult candle = useCandleHand(state, level, pos, player, hitResult);
        if (candle != InteractionResult.PASS) {
            return candle;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server && level.getBlockEntity(originOf(pos, state)) instanceof SarcophagusBlockEntity sarcophagus) {
            sarcophagus.use(server);
            PiglinAi.angerNearbyPiglins(player, true);
        }
        return InteractionResult.CONSUME;
    }

    /** Only the origin of a sarcophagus whose lid is off the rim ticks: it moves the lid. */
    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!isOrigin(state) || !isOpen(state) || type != ModBlockEntityTypes.SARCOPHAGUS.get()) {
            return null;
        }
        BlockEntityTicker<SarcophagusBlockEntity> ticker = level.isClientSide ? SarcophagusBlockEntity::clientTick
                : SarcophagusBlockEntity::serverTick;
        return (BlockEntityTicker<T>) ticker;
    }

    // --- with Lootr, everyone's loot is inside: only a sneaking player breaks it ---

    private boolean guarded(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(originOf(pos, state)) instanceof SarcophagusBlockEntity sarcophagus && sarcophagus.isGuarded();
    }

    /** It does not even crack unless the player sneaks (creative builders are not held up). */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (!player.isCreative() && !player.isShiftKeyDown() && guarded(level, pos, state)) {
            return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    /** A hit that will not break it says why. */
    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!level.isClientSide && !player.isCreative() && !player.isShiftKeyDown() && guarded(level, pos, state)) {
            player.displayClientMessage(Component.translatable("block.merlins_inferno.sarcophagus.sneak_to_break"), true);
        }
        super.attack(state, level, pos, player);
    }

    /** The contents spill out of the origin, wherever the sarcophagus was broken. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && isOrigin(state) && level.getBlockEntity(pos) instanceof SarcophagusBlockEntity sarcophagus) {
            Containers.dropContents(level, pos, sarcophagus);
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Scheduled by the openers counter to notice players who walked away with the lid open. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof SarcophagusBlockEntity sarcophagus) {
            sarcophagus.recheckOpen();
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(originOf(pos, state)));
    }

    // --- one class per size, because each size has its own set of properties ---

    public static class Standard extends SarcophagusBlock {
        public Standard(Properties properties) {
            super(FuneraryLayout.SARCOPHAGUS_STANDARD, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.SARCOPHAGUS_STANDARD.define(builder);
        }
    }

    public static class Grand extends SarcophagusBlock {
        public Grand(Properties properties) {
            super(FuneraryLayout.SARCOPHAGUS_GRAND, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.SARCOPHAGUS_GRAND.define(builder);
        }
    }

    public static class Monumental extends SarcophagusBlock {
        public Monumental(Properties properties) {
            super(FuneraryLayout.SARCOPHAGUS_MONUMENTAL, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.SARCOPHAGUS_MONUMENTAL.define(builder);
        }
    }
}
