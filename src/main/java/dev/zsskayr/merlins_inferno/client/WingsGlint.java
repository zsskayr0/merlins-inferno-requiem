package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The "ready" cue of the wings: a puff of their own feathers, the moment they are ready to boost again. It reads the
 * cooldown the server already sends the player, so it is for the local player's own wings.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WingsGlint {
    private static final float RISE = 2F, LENGTH = 14F;
        private static boolean cooling;
    private static float started = -1000F;

    private WingsGlint() {}

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        Player player = Minecraft.getInstance().player;
        if (player == null) { cooling = false; return; }
        var stack = WingsItem.find(player);
        boolean now = stack.getItem() instanceof WingsItem wings && player.getCooldowns().isOnCooldown(wings);
        if (cooling && !now && stack.getItem() instanceof WingsItem wings) {
            started = player.tickCount;
            if (player.isFallFlying()) {
                burst(player, wings);
                player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                        dev.zsskayr.merlins_inferno.registry.ModSounds.WINGS_READY.get(), net.minecraft.sounds.SoundSource.PLAYERS, 2.0F,
                        wings.soundPitch(true), false);
            }
        }
        cooling = now;
        pullOut(player, stack);
    }

    private static int diveTicks;

    /** Coming out of a long, fast dive: the rush of the wings catching the air, as in the reference's pull-out sound. */
    private static void pullOut(Player player, net.minecraft.world.item.ItemStack stack) {
        boolean diving = player.isFallFlying() && stack.getItem() instanceof WingsItem
                && player.getXRot() > 30 && player.getDeltaMovement().length() * 20 > 35;
        if (diving) { diveTicks++; return; }
        if (diveTicks >= 12 && player.isFallFlying() && stack.getItem() instanceof WingsItem wings
                && player.getXRot() < 15 && player.getDeltaMovement().length() * 20 > 30) {
            player.level().playLocalSound(player.getX(), player.getY(), player.getZ(),
                    dev.zsskayr.merlins_inferno.registry.ModSounds.WINGS_PULLOUT.get(), net.minecraft.sounds.SoundSource.PLAYERS, 2.0F,
                    wings.soundPitch(false), false);
        }
        diveTicks = 0;
    }

    /** A puff of the wings' own trail particle off the shoulders, once, as they come ready. */
    private static void burst(Player player, WingsItem wings) {
        var level = player.level();
        double yaw = Math.toRadians(player.yBodyRot);
        double backX = Math.sin(yaw) * 0.35, backZ = -Math.cos(yaw) * 0.35;
        for (int i = 0; i < 14; i++) {
            double side = (i % 2 == 0 ? 1 : -1) * (0.15 + level.random.nextDouble() * 0.5);
            double x = player.getX() + backX + Math.cos(yaw) * side, z = player.getZ() + backZ + Math.sin(yaw) * side;
            level.addParticle(wings.trail(), x, player.getY() + 0.9 + level.random.nextDouble() * 0.5, z,
                    Math.cos(yaw) * side * 0.06, 0.02, Math.sin(yaw) * side * 0.06);
        }
    }
}
