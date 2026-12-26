package dev.zsskayr.merlins_inferno.menu;

import dev.zsskayr.merlins_inferno.entity.Trader;
import dev.zsskayr.merlins_inferno.registry.ModMenuTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.ClientSideMerchant;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;

/** The game's own trading with its slots on the mod's sheets; what is bought goes straight to the inventory. */
public class TraderMenu extends MerchantMenu {
    public static final int RESULT = RESULT_SLOT, PACK = 3;

    /** Client: a trade just made. The price of one, what came of it, and the slot that took it in, or -1; bare if nothing lay there. */
    public record Deal(ItemStack first, ItemStack second, ItemStack goods, int slot, boolean bare) {}

    /** Null on the client when it is not in sight. */
    public final @Nullable Trader trader;
    private final Inventory inventory;
    private final MerchantContainer payment;
    private MerchantOffer struck;
    private @Nullable Deal deal;
    private int told;

    public TraderMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, new ClientSideMerchant(inventory.player), inventory.player.level().getEntity(buf.readVarInt()) instanceof Trader t ? t : null);
    }

    public TraderMenu(int id, Inventory inventory, Trader trader) { this(id, inventory, trader, trader); }

    TraderMenu(int id, Inventory inventory, Merchant merchant, @Nullable Trader trader) {
        super(id, inventory, merchant);
        this.trader = trader;
        this.inventory = inventory;
        payment = (MerchantContainer) slots.get(0).container;
        put(0, new Slot(payment, 0, TradePlaces.FIRST_X, TradePlaces.DEAL_Y));
        put(1, new Slot(payment, 1, TradePlaces.SECOND_X, TradePlaces.DEAL_Y));
        put(RESULT, new MerchantResultSlot(inventory.player, merchant, payment, RESULT, TradePlaces.RESULT_X, TradePlaces.DEAL_Y) {
            @Override public void onTake(Player player, ItemStack stack) {
                struck = payment.getActiveOffer();
                super.onTake(player, stack);
            }
        });
        for (int i = PACK; i < slots.size(); i++) {
            int at = slots.get(i).getContainerSlot(), row = at < 9 ? 3 : at / 9 - 1;
            put(i, new Slot(inventory, at, TradePlaces.SLOTS_X + at % 9 * 18, row == 3 ? TradePlaces.HOTBAR_Y : TradePlaces.SLOTS_Y + row * 18));
        }
    }
    private void put(int index, Slot slot) {
        slot.index = index;
        slots.set(index, slot);
    }

    @Override public MenuType<?> getType() { return ModMenuTypes.TRADER.get(); }

    /** The offers may have come anew: what is on the counter is looked at again. */
    @Override public void setOffers(MerchantOffers offers) {
        super.setOffers(offers);
        payment.updateSellItem();
    }

    /** One click makes one trade and puts it away; only with no slot free is it left at the cursor, as the game does. */
    @Override public void clicked(int id, int button, ClickType type, Player player) {
        if (id != RESULT) {
            super.clicked(id, button, type, player);
            return;
        }
        boolean client = player.level().isClientSide;
        ItemStack[] before = new ItemStack[slots.size()];
        if (client) for (int i = PACK; i < before.length; i++) before[i] = slots.get(i).getItem().copy();
        struck = null;
        if (type == ClickType.PICKUP && getCarried().isEmpty() && inventory.getFreeSlot() >= 0) quickMoveStack(player, RESULT);
        else super.clicked(id, button, type, player);
        if (!client || struck == null) return;
        int slot = -1;
        for (int i = before.length - 1; i >= PACK && slot < 0; i--) {
            ItemStack now = slots.get(i).getItem();
            if (ItemStack.isSameItemSameComponents(now, struck.getResult()) && now.getCount() > (ItemStack.isSameItemSameComponents(now, before[i]) ? before[i].getCount() : 0)) slot = i;
        }
        deal = new Deal(struck.getCostA().copy(), struck.getCostB().copy(), struck.getResult().copy(), slot, slot >= 0 && before[slot].isEmpty());
    }
    /** Client: the trade made since this was last asked. */
    public @Nullable Deal takeDeal() {
        Deal made = deal;
        deal = null;
        return made;
    }

    // ---- server: the screen is told whenever the offers, their uses or the trader's level have changed

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (trader != null && inventory.player instanceof ServerPlayer && told != 0 && told != state()) tell();
    }

    public void tell() {
        if (trader == null || !(inventory.player instanceof ServerPlayer player)) return;
        told = state();
        player.sendMerchantOffers(containerId, trader.getOffers(), trader.tradeLevel(), trader.getVillagerXp(), trader.showProgressBar(), trader.canRestock());
    }

    private int state() {
        int state = 31 * trader.tradeLevel() + trader.getVillagerXp();
        for (MerchantOffer offer : trader.getOffers()) state = 31 * state + offer.getUses() + 1;
        return state == 0 ? 1 : state;
    }
}
