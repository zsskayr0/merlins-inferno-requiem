package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Keeps a wings boost pulling the player every tick for as long as it lasts, and keeps firework rockets off the wings. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WingsBoostHandler {
    private WingsBoostHandler() {}
    @SubscribeEvent static void tick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide) return;
        boolean flying = player.getAbilities().flying && !player.isSpectator();
        if (player.getData(ModAttachments.WINGS_ABILITY_FLIGHT) != flying)
            player.setData(ModAttachments.WINGS_ABILITY_FLIGHT, flying);
        WingsItem.tickBoost(player);
        WingsItem.tickGroundRecharge(player);
    }

    /** The Seraph Wings take most of the sting out of falls and of flying into a wall. */
    @SubscribeEvent static void cushion(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player player)) return;
        var source = event.getSource();
        if (!source.is(net.minecraft.world.damagesource.DamageTypes.FALL) && !source.is(net.minecraft.world.damagesource.DamageTypes.FLY_INTO_WALL)) return;
        if (WingsItem.find(player).getItem() == dev.zsskayr.merlins_inferno.registry.ModItems.SERAPH_WINGS.get()) {
            event.setAmount(event.getAmount() * 0.4F);
        }
    }

    /** The mod's wings fly on their own boost only: a firework rocket does nothing while gliding on them. */
    @SubscribeEvent static void noRockets(PlayerInteractEvent.RightClickItem event) {
        var player = event.getEntity();
        if (event.getItemStack().getItem() instanceof net.minecraft.world.item.FireworkRocketItem
                && player.isFallFlying() && WingsItem.usesModWings(player)) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
        }
    }
}
