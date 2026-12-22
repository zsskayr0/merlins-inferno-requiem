package dev.zsskayr.merlins_inferno.block;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.blockentity.DivineAltarBlockEntity;
import dev.zsskayr.merlins_inferno.celestial.CelestialPursuit;
import dev.zsskayr.merlins_inferno.celestial.SinCounterData;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarRules;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarRules.Angel;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarRules.Refusal;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarSettings.Offering;
import dev.zsskayr.merlins_inferno.registry.ModBlockEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * The divine altar (final name open): one altar for both angels of the celestial pursuit. Laying a halo on it calls that halo's
 * angel again - the Halo of the Messenger, Gevri'el; the Halo of the Unanswered, Mikha'el - once the world's pursuit has
 * defeated it. The halo is not spent: it floats over the altar during the encounter and goes back to whoever laid it. An
 * offering may be asked too (config, none by default). See {@link DivineAltarBlockEntity} for the encounter.
 * <p>
 * It shares the celestial altar's model, 3 x 3 x 2 hitbox, facing and mining (a Luminite pickaxe) with the Virtue Altar.
 */
public class DivineAltarBlock extends SacredAltarBlock {
    public DivineAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected Block partBlock() {
        return ModBlocks.DIVINE_ALTAR_PART.get();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DivineAltarBlockEntity(pos, state);
    }

    @Override
    @Nullable
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntityTypes.DIVINE_ALTAR.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<DivineAltarBlockEntity>) (l, pos, st, altar) -> altar.serverTick((ServerLevel) l);
    }

    /** The angel a halo calls, or {@code null} for anything else. */
    @Nullable
    static Angel angelOf(ItemStack stack) {
        if (stack.is(ModItems.HALO_OF_THE_MESSENGER.get())) {
            return Angel.GEVRIEL;
        }
        if (stack.is(ModItems.HALO_OF_THE_UNANSWERED.get())) {
            return Angel.MIKHAEL;
        }
        return null;
    }

    @Override
    ItemInteractionResult interact(ItemStack stack, Level level, BlockPos pos, Player player) {
        Angel angel = angelOf(stack);
        if (angel == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)
                || !(level.getBlockEntity(pos) instanceof DivineAltarBlockEntity altar)) {
            return ItemInteractionResult.CONSUME;
        }
        CelestialPursuit pursuit = SinCounterData.get(serverLevel.getServer()).pursuit();
        Offering offering = DivineAltarBlockEntity.settings().offering(angel);
        Item offeringItem = offeringItem(offering);
        boolean free = player.getAbilities().instabuild || offering.isNone();
        boolean hasOffering = free || (offeringItem != null && player.getInventory().countItem(offeringItem) >= offering.count());
        long now = level.getGameTime();
        Refusal refusal = DivineAltarRules.check(angel, pursuit.gevrielDefeated(), pursuit.mikhaelDefeated(), altar.isBusy(now), now,
                altar.readyAt(), hasOffering, altar.roomClear(serverLevel));
        switch (refusal) {
            case NOT_YET_DEFEATED -> say(player, "message.merlins_inferno.divine_altar.unheard");
            case BUSY -> say(player, "message.merlins_inferno.divine_altar.busy");
            case COOLDOWN -> say(player, Component.translatable("message.merlins_inferno.divine_altar.cooldown", altar.remainingMinutes(now)));
            case NO_OFFERING -> say(player, Component.translatable("message.merlins_inferno.divine_altar.offering",
                    offering.count(), offeringItem == null ? Component.literal(offering.itemId()) : offeringItem.getDescription()));
            case NO_ROOM -> say(player, "message.merlins_inferno.divine_altar.no_room");
            case NONE -> {
                ItemStack paid = free ? ItemStack.EMPTY : take(player.getInventory(), offeringItem, offering.count());
                ItemStack halo = stack.copyWithCount(1);
                stack.shrink(1);
                altar.invoke(serverLevel, angel, halo, paid, serverPlayer);
                say(player, "message.merlins_inferno.divine_altar.invoked");
            }
        }
        return ItemInteractionResult.CONSUME;
    }

    @Nullable
    private static Item offeringItem(Offering offering) {
        if (offering.isNone()) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(offering.itemId());
        Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? null : item;
    }

    /** Takes {@code count} of {@code item} from the inventory, returning what was taken (one stack, to give back if the encounter fails). */
    private static ItemStack take(Inventory inventory, Item item, int count) {
        ItemStack taken = ItemStack.EMPTY;
        int left = count;
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            ItemStack here = inventory.getItem(slot);
            if (!here.is(item)) {
                continue;
            }
            int n = Math.min(left, here.getCount());
            if (taken.isEmpty()) {
                taken = here.copyWithCount(n);
            } else {
                taken.grow(n);
            }
            here.shrink(n);
            left -= n;
        }
        return taken;
    }

    private static void say(Player player, String key) {
        say(player, Component.translatable(key));
    }

    private static void say(Player player, Component message) {
        player.displayClientMessage(message, true);
    }

    @Override
    InteractionResult hint(Level level, BlockPos pos, Player player) {
        if (!level.isClientSide) {
            say(player, "message.merlins_inferno.divine_altar.hint");
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Breaking the altar mid-encounter fails it: the angel ascends and the halo and the offering go back to the invoker. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && state.getBlock() != newState.getBlock() && level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof DivineAltarBlockEntity altar) {
            altar.onBroken(serverLevel);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
