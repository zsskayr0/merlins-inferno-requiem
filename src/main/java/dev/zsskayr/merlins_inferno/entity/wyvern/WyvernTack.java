package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What a wyvern wears: a saddle for one or for two, and with either a chest, which is its load. It is ridden without any of it. */
public final class WyvernTack {
    /** The most rows a load ever has, and the share of its speed a full one costs. */
    private static final int MOST_ROWS = 6;
    private static final double HEAVY = .06;
    private static MenuType<ChestMenu> menu(int rows) {
        return switch (rows) { case 1 -> MenuType.GENERIC_9x1; case 2 -> MenuType.GENERIC_9x2; case 3 -> MenuType.GENERIC_9x3; case 4 -> MenuType.GENERIC_9x4; case 5 -> MenuType.GENERIC_9x5; default -> MenuType.GENERIC_9x6; };
    }

    private final WyvernEntity mob;
    /** Open to whoever rides it and is near, and to nobody once the chest is off. */
    final SimpleContainer pack = new SimpleContainer(MOST_ROWS * 9) {
        @Override public boolean stillValid(Player player) {
            return mob.isAlive() && mob.packed() && mob.mayRide(player) && player.distanceToSqr(mob) < 12 * 12;
        }
    };

    WyvernTack(WyvernEntity mob) {
        this.mob = mob;
        pack.addListener(all -> mob.loaded(share()));
    }

    static boolean saddle(ItemStack stack) { return stack.is(ModItems.MONSTER_SADDLE.get()) || great(stack); }
    static boolean great(ItemStack stack) { return stack.is(ModItems.GREAT_MONSTER_SADDLE.get()); }
    /** The great one needs a longer back. */
    static boolean fits(ItemStack stack, double days) { return great(stack) ? days >= WyvernAge.Stage.MATURE.fromDay : saddle(stack) && days >= WyvernAge.ADULT; }

    /** Rows of nine its load has at that age; two for an adult and one more with each age, and a Boreal two over that. */
    public static int rows(WyvernSpecies kind, double days) { return WyvernAge.grown(days) ? WyvernAge.packs(days) + (kind.steady() ? 3 : 1) : 0; }
    /** What is left of its speed under a load that fills this much of what it has room for. */
    public static double pace(WyvernSpecies kind, double share) { return kind.steady() ? 1 : 1 - HEAVY * Math.clamp(share, 0, 1); }

    private double share() {
        int room = Math.max(1, rows(mob.kind(), mob.ageDays()) * 9), used = 0;
        for (int i = 0; i < pack.getContainerSize(); i++) if (!pack.getItem(i).isEmpty()) used++;
        return Math.min(1, used / (double) room);
    }

    void open(Player player) {
        int rows = rows(mob.kind(), mob.ageDays());
        if (rows > 0 && player instanceof ServerPlayer) player.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(menu(rows), id, inv, pack, rows), mob.getDisplayName()));
    }

    /** Puts on what the player holds. Null when that is nothing it wears, or it wears one already; otherwise what to tell them, or "" when it is on. */
    String wear(Player player, ItemStack stack) {
        if (saddle(stack)) {
            if (stack.is(mob.getSaddleItem().getItem())) return null;
            if (!fits(stack, mob.ageDays())) return great(stack) ? "great_saddle_young" : "saddle_young";
            if (!mob.level().isClientSide) {
                ItemStack old = mob.getSaddleItem();
                mob.setSaddleItem(stack);
                stack.consume(1, player);
                if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
                mob.playSound(SoundEvents.HORSE_SADDLE, .75F, .8F);
            }
            return "";
        }
        if (!stack.is(Items.CHEST) || mob.packed()) return null;
        if (!mob.hasSaddle()) return "load_saddle";
        if (!mob.level().isClientSide) {
            mob.setBodyArmorItem(stack.copyWithCount(1));
            stack.consume(1, player);
            mob.playSound(SoundEvents.DONKEY_CHEST, .9F, .8F);
        }
        return "";
    }

    /** Once a tick: nothing hangs from a saddle that is off, nor lies in a chest that is, and nobody sits where there is no seat. */
    void tick() {
        if (mob.packed() && !mob.hasSaddle()) {
            mob.spawnAtLocation(mob.getBodyArmorItem());
            mob.setBodyArmorItem(ItemStack.EMPTY);
        }
        if (!mob.packed()) spill();
        if (!mob.twoSeats() || !mob.owned()) for (Entity passenger : java.util.List.copyOf(mob.getPassengers())) if (mob.behind(passenger)) letDown(passenger);
    }
    /** At an age it does not fit any more. */
    void outgrown() {
        if (mob.hasSaddle() && !fits(mob.getSaddleItem(), mob.ageDays())) drop();
    }
    private void drop() {
        mob.spawnAtLocation(mob.getSaddleItem());
        mob.setSaddleItem(ItemStack.EMPTY);
    }
    void spill() {
        if (!pack.isEmpty()) Containers.dropContents(mob.level(), mob, pack);
    }
    void dropAll() {
        spill();
        if (mob.hasSaddle()) drop();
    }
    /** One who leaves the game does not take it with them out of the world, unless they are its owner and alone on it. */
    static void left(Player player) {
        if (player.getVehicle() instanceof WyvernEntity mob && (mob.behind(player) || mob.getPassengers().size() > 1)) mob.letDown(player);
    }
    /** Off its back without a choice in it, they come down gently. */
    void letDown(Entity passenger) {
        double high = passenger.getY() - mob.floorUnder(passenger.getX(), passenger.getZ());
        passenger.stopRiding();
        if (high > 3 && passenger instanceof LivingEntity one) one.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, Math.min(3600, 100 + (int) (high * 2.5)), 0, true, false, true));
    }
}
