package dev.zsskayr.merlins_inferno.menu;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.authlib.GameProfile;
import dev.zsskayr.merlins_inferno.entity.SacredPriestEntity;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.ClientSideMerchant;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Trading on the mod's own sheets: a click is one trade, put away, and what is paid and got is the game's own reckoning. */
class TraderMenuTest {
    private static sun.misc.Unsafe unsafe;
    private static World level;

    static class World extends ServerLevel {
        World() { super(null, null, null, null, null, null, null, false, 0, null, false, null); }
        @Override public FeatureFlagSet enabledFeatures() { return FeatureFlags.VANILLA_SET; }
    }
    static class Customer extends Player {
        Inventory bag;
        Customer() { super(null, null, 0, new GameProfile(null, "")); }
        @Override public Inventory getInventory() { return bag; }
        @Override public Level level() { return TraderMenuTest.level; }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
    }
    static class Priest extends SacredPriestEntity {
        Priest() { super(null, null); }
        @Override public Level level() { return TraderMenuTest.level; }
    }

    private static <T> T blank(Class<T> type) throws Exception { return type.cast(unsafe.allocateInstance(type)); }

    @BeforeAll static void start() throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        unsafe = (sun.misc.Unsafe) f.get(null);
        level = blank(World.class);
        // the client's side of it, which is what tells the screen of a trade
        unsafe.putBoolean(level, unsafe.objectFieldOffset(Level.class.getDeclaredField("isClientSide")), true);
    }

    private Inventory bag;
    private Customer customer;
    private TraderMenu menu;

    @BeforeEach void fresh() throws Exception {
        customer = blank(Customer.class);
        bag = customer.bag = new Inventory(customer);
        menu = new TraderMenu(1, bag, new ClientSideMerchant(customer), null);
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.CHERRY_SAPLING, 2), 5, 5, 0));
        offers.add(new MerchantOffer(new ItemCost(Items.DIAMOND, 4), Optional.of(new ItemCost(Items.IRON_INGOT, 3)), new ItemStack(Items.BEACON), 4, 5, 0));
        menu.setOffers(offers);
    }
    private void choose(int offer) {
        menu.setSelectionHint(offer);
        menu.tryMoveItems(offer);
    }

    @Test void theSlotsLieOnTheirSheets() {
        assertEquals(39, menu.slots.size());
        for (int i = 0; i < 39; i++) {
            var slot = menu.getSlot(i);
            assertEquals(i, slot.index);
            boolean offers = slot.x >= 11 && slot.x + 16 <= TradePlaces.OFFERS_W - 11 && slot.y + 16 < TradePlaces.HEIGHT;
            boolean sheet = slot.x >= TradePlaces.BAG_X + 9 && slot.x + 16 <= TradePlaces.WIDTH - 9 && slot.y >= TradePlaces.BAG_Y && slot.y + 16 <= TradePlaces.BAG_Y + TradePlaces.BAG_H - 9;
            assertTrue(i < TraderMenu.PACK ? offers : sheet, "slot " + i);
        }
        assertEquals(TradePlaces.HOTBAR_Y, menu.getSlot(38).y);
    }

    @Test void aClickIsOneTradePutAway() {
        bag.setItem(9, new ItemStack(Items.EMERALD, 10));
        choose(0);
        menu.clicked(TraderMenu.RESULT, 0, ClickType.PICKUP, customer);
        assertTrue(menu.getCarried().isEmpty());
        assertEquals(2, bag.countItem(Items.CHERRY_SAPLING));
        assertEquals(7, menu.getSlot(0).getItem().getCount());
        assertEquals(1, menu.getOffers().get(0).getUses());
        var deal = menu.takeDeal();
        assertNotNull(deal);
        assertNull(menu.takeDeal());
        assertEquals(3, deal.first().getCount());
        assertTrue(deal.bare());
        assertTrue(menu.getSlot(deal.slot()).getItem().is(Items.CHERRY_SAPLING));
        // the next one joins the first
        menu.clicked(TraderMenu.RESULT, 0, ClickType.PICKUP, customer);
        var next = menu.takeDeal();
        assertEquals(deal.slot(), next.slot());
        assertFalse(next.bare());
    }

    @Test void aShiftClickTradesForAllThereIs() {
        bag.setItem(9, new ItemStack(Items.EMERALD, 11));
        choose(0);
        menu.clicked(TraderMenu.RESULT, 0, ClickType.QUICK_MOVE, customer);
        assertEquals(6, bag.countItem(Items.CHERRY_SAPLING));
        assertEquals(2, menu.getSlot(0).getItem().getCount());
        assertNotNull(menu.takeDeal());
        menu.clicked(TraderMenu.RESULT, 0, ClickType.PICKUP, customer);
        assertNull(menu.takeDeal());
    }

    @Test void withNoSlotFreeItIsLeftAtTheCursor() {
        for (int i = 0; i < 36; i++) bag.setItem(i, new ItemStack(Items.STONE, 64));
        menu.getSlot(0).set(new ItemStack(Items.DIAMOND, 4));
        menu.getSlot(1).set(new ItemStack(Items.IRON_INGOT, 3));
        menu.clicked(TraderMenu.RESULT, 0, ClickType.PICKUP, customer);
        assertTrue(menu.getCarried().is(Items.BEACON));
        assertEquals(-1, menu.takeDeal().slot());
        assertEquals(36 * 64, bag.countItem(Items.STONE));
    }

    @Test void thePriestCountsATradeOnce() throws Exception {
        Priest priest = blank(Priest.class);
        Field at = SacredPriestEntity.class.getDeclaredField("priestLevel");
        at.setAccessible(true);
        at.setInt(priest, 1);
        MerchantOffer offer = new MerchantOffer(new ItemCost(Items.DIAMOND, 3), new ItemStack(Items.EXPERIENCE_BOTTLE, 16), 2, 5, 0);
        priest.notifyTrade(offer);
        // as the game's own result slot does after every trade
        priest.overrideXp(priest.getVillagerXp() + offer.getXp());
        assertEquals(5, priest.getVillagerXp());
        assertEquals(1, priest.tradeLevel());
    }
}
