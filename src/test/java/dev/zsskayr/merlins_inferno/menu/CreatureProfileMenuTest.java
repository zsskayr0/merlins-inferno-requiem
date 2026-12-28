package dev.zsskayr.merlins_inferno.menu;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.authlib.GameProfile;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.registry.ModMenuTypes;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Moving things between the player and what a creature carries: none is lost, none is made, and nothing goes where it is not seen. */
class CreatureProfileMenuTest {
    private static final int FIRST = 2, PACK = CreatureProfileMenu.PACK_START;
    private static Object unsafe;

    /** A creature with only what the menu asks of it. */
    static class Beast extends KrandalEntity {
        SimpleContainer load;
        ItemStack chest, saddle;
        int rows, most;
        Beast() { super(null, null); }
        @Override public Level level() { return LEVEL; }
        @Override public boolean isAlive() { return true; }
        @Override public boolean mayRide(Player player) { return true; }
        @Override public ItemStack getBodyArmorItem() { return chest; }
        @Override public void setBodyArmorItem(ItemStack stack) { chest = stack; }
        @Override public boolean isBodyArmorItem(ItemStack stack) { return stack.is(Items.CHEST); }
        @Override public boolean isSaddleItem(ItemStack stack) { return stack.is(Items.SADDLE); }
        @Override public boolean hasSaddle() { return !saddle.isEmpty(); }
        @Override public ItemStack getSaddleItem() { return saddle; }
        @Override public void setSaddleItem(ItemStack stack) { saddle = stack; }
        @Override public boolean packed() { return chest.is(Items.CHEST); }
        @Override public SimpleContainer loadContainer() { return load; }
        @Override public int loadRows() { return packed() ? rows : 0; }
        @Override public int mostLoadRows() { return most; }
        @Override public boolean female() { return false; }
        @Override public int youthSeconds() { return 0; }
        @Override public int armorYouthSeconds() { return 0; }
    }
    static class Rider extends Player {
        Beast mount;
        Inventory bag;
        @Override public Inventory getInventory() { return bag; }
        Rider() { super(null, null, 0, new GameProfile(null, "")); }
        @Override public Level level() { return LEVEL; }
        @Override public Entity getVehicle() { return mount; }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
    }
    static class World extends ServerLevel {
        World() { super(null, null, null, null, null, null, null, false, 0, null, false, null); }
        @Override public FeatureFlagSet enabledFeatures() { return FeatureFlags.VANILLA_SET; }
    }
    private static World LEVEL;

    private static <T> T blank(Class<T> type) throws Exception { return type.cast(((sun.misc.Unsafe) unsafe).allocateInstance(type)); }

    @BeforeAll static void start() throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        unsafe = f.get(null);
        LEVEL = blank(World.class);
        Field holder = DeferredHolder.class.getDeclaredField("holder");
        holder.setAccessible(true);
        if (holder.get(ModMenuTypes.PROFILE) == null)
            holder.set(ModMenuTypes.PROFILE, Holder.direct(new MenuType<CreatureProfileMenu>((id, inv) -> null, FeatureFlags.VANILLA_SET)));
    }

    private Beast beast;
    private Rider rider;
    private Inventory bag;

    @BeforeEach void fresh() throws Exception {
        beast = blank(Beast.class);
        rider = blank(Rider.class);
        rider.mount = beast;
        bag = rider.bag = new Inventory(rider);
        beast.chest = new ItemStack(Items.CHEST);
        beast.saddle = ItemStack.EMPTY;
    }
    private CreatureProfileMenu menu(int rows, int most) {
        beast.rows = rows;
        beast.most = most;
        beast.load = new SimpleContainer(54);
        return new CreatureProfileMenu(1, bag, beast);
    }
    private int inBag(net.minecraft.world.item.Item item) { return bag.countItem(item); }

    @Test void theLoadComesAfterThePlayersSlotsAndEndsWhereTheGearDid() {
        for (int most : new int[]{3, 4, 6}) {
            var menu = menu(most, most);
            assertEquals(PACK + most * 9, menu.slots.size());
            assertEquals(most, menu.packRows());
            assertEquals(73, menu.getSlot(PACK + most * 9 - 1).y);
            assertEquals(112, menu.getSlot(FIRST).y);
        }
    }
    @Test void oneThatCarriesNothingHasTheSlotsItAlwaysHad() {
        var menu = menu(0, 0);
        beast.chest = ItemStack.EMPTY;
        assertEquals(PACK, menu.slots.size());
        assertFalse(menu.clickMenuButton(rider, CreatureProfileMenu.PACK));
    }
    @Test void aShiftClickGoesToTheLoadAndBackWhole() {
        var menu = menu(3, 3);
        bag.setItem(9, new ItemStack(Items.DIRT, 40));
        beast.load.setItem(5, new ItemStack(Items.DIRT, 50));
        assertTrue(menu.clickMenuButton(rider, CreatureProfileMenu.PACK));
        menu.clicked(FIRST, 0, ClickType.QUICK_MOVE, rider);
        assertEquals(90, beast.load.countItem(Items.DIRT));
        assertEquals(0, inBag(Items.DIRT));
        for (int i = PACK; i < menu.slots.size(); i++) menu.clicked(i, 0, ClickType.QUICK_MOVE, rider);
        assertEquals(0, beast.load.countItem(Items.DIRT));
        assertEquals(90, inBag(Items.DIRT));
    }
    @Test void onTheGearsPageNothingReachesTheLoad() {
        var menu = menu(3, 3);
        bag.setItem(0, new ItemStack(Items.DIRT, 64));
        beast.load.setItem(0, new ItemStack(Items.DIRT, 10));
        menu.clicked(PACK - 9, 0, ClickType.QUICK_MOVE, rider);
        assertEquals(10, beast.load.countItem(Items.DIRT));
        assertEquals(64, inBag(Items.DIRT));
        menu.clicked(PACK, 0, ClickType.QUICK_MOVE, rider);
        menu.clicked(PACK, 0, ClickType.PICKUP, rider);
        assertEquals(10, beast.load.countItem(Items.DIRT));
        assertTrue(menu.getCarried().isEmpty());
    }
    @Test void rowsOfAnAgeToComeTakeNothing() {
        var menu = menu(2, 4);
        menu.clickMenuButton(rider, CreatureProfileMenu.PACK);
        for (int i = 0; i < 36; i++) bag.setItem(i, new ItemStack(Items.STONE, 64));
        for (int i = FIRST; i < PACK; i++) menu.clicked(i, 0, ClickType.QUICK_MOVE, rider);
        assertEquals(18 * 64, beast.load.countItem(Items.STONE));
        assertEquals(18 * 64, inBag(Items.STONE));
        for (int i = 18; i < 54; i++) assertTrue(beast.load.getItem(i).isEmpty());
        menu.setCarried(new ItemStack(Items.DIRT));
        menu.clicked(PACK + 18, 0, ClickType.PICKUP, rider);
        assertTrue(beast.load.getItem(18).isEmpty());
        beast.rows = 3;
        menu.clicked(PACK + 18, 0, ClickType.PICKUP, rider);
        assertTrue(beast.load.getItem(18).is(Items.DIRT));
    }
    @Test void withTheChestOffTheLoadIsClosed() {
        var menu = menu(3, 3);
        menu.clickMenuButton(rider, CreatureProfileMenu.PACK);
        beast.load.setItem(0, new ItemStack(Items.DIAMOND, 5));
        bag.setItem(9, new ItemStack(Items.DIRT, 5));
        beast.chest = ItemStack.EMPTY;
        menu.clicked(PACK, 0, ClickType.QUICK_MOVE, rider);
        menu.clicked(PACK, 0, ClickType.PICKUP, rider);
        menu.clicked(PACK, 0, ClickType.SWAP, rider);
        menu.clicked(FIRST, 0, ClickType.QUICK_MOVE, rider);
        assertEquals(5, beast.load.countItem(Items.DIAMOND));
        assertEquals(0, inBag(Items.DIAMOND));
        assertEquals(5, inBag(Items.DIRT));
        assertEquals(0, beast.load.countItem(Items.DIRT));
    }
    @Test void aDoubleClickLeavesTheChestOnItsBack() {
        var menu = menu(3, 3);
        beast.load.setItem(0, new ItemStack(Items.CHEST, 3));
        menu.setCarried(new ItemStack(Items.CHEST));
        menu.clicked(FIRST, 0, ClickType.PICKUP_ALL, rider);
        assertEquals(1, menu.getCarried().getCount());
        menu.clickMenuButton(rider, CreatureProfileMenu.PACK);
        menu.clicked(FIRST, 0, ClickType.PICKUP_ALL, rider);
        assertEquals(4, menu.getCarried().getCount());
        assertTrue(beast.packed());
    }
    @Test void whoOnlyLooksHasNothingToTake() {
        beast.rows = beast.most = 3;
        beast.load = new SimpleContainer(54);
        beast.load.setItem(0, new ItemStack(Items.DIRT, 8));
        bag.setItem(9, new ItemStack(Items.DIRT, 40));
        var menu = new CreatureProfileMenu(1, bag, beast, true);
        assertEquals(0, menu.slots.size());
        assertEquals(0, menu.packRows());
        assertFalse(menu.clickMenuButton(rider, CreatureProfileMenu.PACK));
        for (ClickType type : ClickType.values()) menu.clicked(0, 0, type, rider);
        assertTrue(menu.quickMoveStack(rider, 0).isEmpty());
        assertEquals(8, beast.load.countItem(Items.DIRT));
        assertEquals(40, inBag(Items.DIRT));
    }
}
