package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * An egg is carried under one arm. It is in one of the hands or it falls; the other hand may strike with what takes no more than
 * one hand, and is good for food, a drink, a shield or a Soul Vessel. A blow of the body knocks it out of their arm, a breath does not.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class EggCarrying {
    private EggCarrying() {}

    public static boolean carries(Player player) { return egg(player.getMainHandItem()) || egg(player.getOffhandItem()); }
    private static boolean egg(ItemStack stack) { return stack.getItem() instanceof WyvernEggItem; }
    /** What the other hand may still do. */
    static boolean handy(ItemStack stack) {
        return stack.isEmpty() || egg(stack) || stack.has(DataComponents.FOOD) || stack.getItem() instanceof PotionItem || stack.getItem() instanceof ShieldItem
                || stack.is(ModItems.SOUL_VESSEL.get()) || stack.is(ModTags.Items.EGG_FREE_HAND);
    }

    /** Whether another mod has what somebody holds as a weapon for both hands. */
    public static Predicate<Player> bothHands = player -> false;
    /** Whether the egg keeps them from striking: it is no weapon itself, and leaves one hand to hold one. */
    public static boolean hindered(Player player) {
        ItemStack weapon = player.getMainHandItem();
        return carries(player) && (egg(weapon) || weapon.is(ModTags.Items.TWO_HANDED) || bothHands.test(player));
    }

    @SubscribeEvent static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        // in Creative they may lie about in the inventory, as anything else to build with
        if (player.level().isClientSide || player.isCreative() || player.isSpectator()) return;
        Inventory all = player.getInventory();
        boolean held = egg(player.getMainHandItem());
        for (int i = 0; i < all.getContainerSize(); i++) {
            if (!egg(all.getItem(i)) || i == all.selected) continue;
            if (i == Inventory.SLOT_OFFHAND && !held) continue;
            letGo(player, all.removeItemNoUpdate(i));
        }
        if (egg(player.containerMenu.getCarried())) {
            letGo(player, player.containerMenu.getCarried());
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
        if (player.containerMenu != player.inventoryMenu) for (Slot slot : player.containerMenu.slots)
            if (slot.container != all && egg(slot.getItem())) {
                letGo(player, slot.getItem().copy());
                slot.set(ItemStack.EMPTY);
            }
    }
    private static void letGo(Player player, ItemStack egg) {
        player.level().addFreshEntity(LooseEgg.at(player.level(), player.position().add(player.getLookAngle().multiply(.6, 0, .6)).add(0, .6, 0), egg.copy()));
    }
    /** Out of their arm, wherever it was. */
    static boolean drop(Player player) {
        boolean any = false;
        for (var hand : net.minecraft.world.InteractionHand.values()) if (egg(player.getItemInHand(hand))) {
            letGo(player, player.getItemInHand(hand));
            player.setItemInHand(hand, ItemStack.EMPTY);
            any = true;
        }
        return any;
    }

    @SubscribeEvent static void struck(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide && event.getNewDamage() > 0 && bodily(event.getSource())) drop(player);
    }
    /** A blow by somebody's own body, and no breath. */
    private static boolean bodily(DamageSource source) {
        Entity by = source.getDirectEntity();
        return by instanceof LivingEntity && by == source.getEntity() && !source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)
                && !(by instanceof WyvernEntity wyvern && (wyvern.blowing() || wyvern.breathing()));
    }
    @SubscribeEvent static void leaves(PlayerEvent.PlayerLoggedOutEvent event) { if (!event.getEntity().isCreative()) drop(event.getEntity()); }
    @SubscribeEvent static void crosses(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide && !player.isCreative()) drop(player);
        for (Entity rider : event.getEntity().getIndirectPassengers()) if (rider instanceof Player player && !player.level().isClientSide && !player.isCreative()) drop(player);
    }

    @SubscribeEvent static void attacks(AttackEntityEvent event) { if (hindered(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent static void digs(PlayerInteractEvent.LeftClickBlock event) {
        if (carries(event.getEntity()) && !event.getEntity().isCreative()) event.setCanceled(true);
    }
    @SubscribeEvent static void uses(PlayerInteractEvent.RightClickItem event) {
        if (!carries(event.getEntity()) || handy(event.getItemStack())) return;
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }
    @SubscribeEvent static void uses(PlayerInteractEvent.RightClickBlock event) {
        if (carries(event.getEntity()) && !handy(event.getItemStack())) event.setUseItem(TriState.FALSE);
        else if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && WyvernEggBlock.crouches(event.getLevel(), event.getPos(), event.getEntity())) event.setUseBlock(TriState.TRUE);
    }
}
