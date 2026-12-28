package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.authlib.GameProfile;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeDiet;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDiet;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** One that lies fallen is fed by whoever is there; on its feet, it takes food from its owner's hand alone. */
class WyvernRescueTest {
    private static ServerLevel level;
    private static Object unsafe;

    static class Fallen extends WyvernEntity {
        boolean lies, takes;
        Player keeper, friend;
        int meals;
        Fallen() { super(null, null); }
        @Override public Level level() { return level; }
        @Override public boolean isAlive() { return true; }
        @Override public boolean isVehicle() { return false; }
        @Override public boolean owned() { return true; }
        @Override public boolean isOwnedBy(LivingEntity one) { return one == keeper; }
        @Override public boolean mayRide(Player player) { return player == keeper; }
        @Override public boolean down() { return lies; }
        @Override public boolean ridden() { return false; }
        @Override public boolean emerging() { return false; }
        @Override boolean offerFood(ItemStack stack, Player by) {
            if (!takes || !stack.is(Items.BEEF)) return false;
            meals++;
            friend = by;
            return true;
        }
    }
    static class Hand extends Player {
        ItemStack held;
        String told;
        Hand() { super(null, null, 0, new GameProfile(null, "")); }
        @Override public Level level() { return level; }
        @Override public boolean isAlive() { return true; }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
        @Override public boolean hasInfiniteMaterials() { return false; }
        @Override public ItemStack getItemInHand(InteractionHand hand) { return held; }
        @Override public void displayClientMessage(Component what, boolean bar) { told = ((TranslatableContents) what.getContents()).getKey(); }
    }
    @SuppressWarnings("unchecked") private static <T> T bare(Class<T> type) throws Exception {
        return (T) unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, type);
    }
    @SuppressWarnings("unchecked") @BeforeAll static void start() throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        field.setAccessible(true);
        unsafe = field.get(null);
        level = bare(ServerLevel.class);
        var food = net.neoforged.neoforge.registries.BaseMappedRegistry.class.getDeclaredField("dataMaps"); // no data is read here: this is what counts as food
        food.setAccessible(true);
        ((Map<Object, Object>) food.get(BuiltInRegistries.ITEM)).put(KrandalDiet.FOOD, Map.of(BuiltInRegistries.ITEM.getResourceKey(Items.BEEF).orElseThrow(), new HydeDiet.Food(4)));
    }

    private Fallen mount;
    private Hand owner, other;
    @BeforeEach void anew() throws Exception {
        mount = bare(Fallen.class);
        owner = bare(Hand.class);
        other = bare(Hand.class);
        mount.keeper = owner;
        mount.lies = mount.takes = true;
        owner.held = new ItemStack(Items.BEEF, 3);
        other.held = new ItemStack(Items.BEEF, 3);
    }

    @Test void anotherPlayerFeedsTheFallenOne() {
        assertTrue(mount.mobInteract(other, InteractionHand.MAIN_HAND).consumesAction());
        assertEquals(1, mount.meals);
        assertSame(other, mount.friend);
        assertEquals(2, other.held.getCount());
    }
    @Test void itsOwnersHandIsNotTakenForAFriends() {
        assertTrue(mount.mobInteract(owner, InteractionHand.MAIN_HAND).consumesAction());
        assertEquals(1, mount.meals);
        assertNull(mount.friend);
        assertEquals(2, owner.held.getCount());
    }
    @Test void withNothingToGiveTheyAreToldWhatItNeeds() {
        other.held = ItemStack.EMPTY;
        mount.mobInteract(other, InteractionHand.MAIN_HAND);
        assertEquals(0, mount.meals);
        assertEquals("message.merlins_inferno.wyvern.fallen", other.told);
    }
    @Test void foodItDoesNotTakeIsKept() {
        mount.takes = false;
        mount.mobInteract(other, InteractionHand.MAIN_HAND);
        assertEquals(3, other.held.getCount());
    }
    @Test void onItsFeetItIsItsOwnersAlone() {
        mount.lies = false;
        assertEquals(InteractionResult.PASS, mount.mobInteract(other, InteractionHand.MAIN_HAND));
        assertEquals(0, mount.meals);
        assertEquals(3, other.held.getCount());
        assertNull(other.told);
    }
}
