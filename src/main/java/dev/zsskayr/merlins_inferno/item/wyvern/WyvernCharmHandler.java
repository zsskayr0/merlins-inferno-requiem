package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.network.WyvernCharmPayload;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** What happens round the things made of a wyvern: the orb's parry, the vine held by, and what ends the Moss Mantle's hiding. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WyvernCharmHandler {
    private WyvernCharmHandler() {}

    @SubscribeEvent static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) VerdantVineItem.hanging(player);
    }
    /** A parry raised just in time sends what flies at them back where they look. */
    @SubscribeEvent static void flew(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player player) || !FrostLantern.parrying(player)) return;
        var thrown = event.getProjectile();
        if (player.getTicksUsingItem() > FrostLantern.PARRIES || thrown.getDeltaMovement().dot(player.getLookAngle()) >= 0) return;
        event.setCanceled(true);
        if (player.level().isClientSide) return;
        thrown.setDeltaMovement(player.getLookAngle().scale(Math.max(1, thrown.getDeltaMovement().length())));
        thrown.setOwner(player);
        thrown.hurtMarked = true;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ORB_PARRY.get(), SoundSource.PLAYERS, 1, 1);
    }
    @SubscribeEvent static void blow(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide || !FrostLantern.parrying(player)) return;
        var from = event.getSource().getSourcePosition();
        if (from == null || from.subtract(player.position()).dot(player.getLookAngle()) <= 0) return;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ORB_PARRY.get(), SoundSource.PLAYERS, player.getTicksUsingItem() > FrostLantern.PARRIES ? .45F : 1, player.getTicksUsingItem() > FrostLantern.PARRIES ? .8F : 1);
        if (player.getTicksUsingItem() > FrostLantern.PARRIES) {
            event.setAmount(event.getAmount() * .75F);
            return;
        }
        event.setCanceled(true);
        if (event.getSource().getDirectEntity() instanceof LivingEntity attacker && Foes.fair(player, attacker)) {
            for (int i = 0; i < 3; i++) FrostLantern.frosts(player, attacker);
        }
    }
    @SubscribeEvent static void struck(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof Player player && player != event.getEntity() && !player.level().isClientSide) MossMantleItem.reveal(player);
    }
    /** Whoever comes near while somebody is out of sight does not see them either. */
    @SubscribeEvent static void met(PlayerEvent.StartTracking event) {
        int left = MossMantleItem.left(event.getTarget());
        if (left > 0 && event.getEntity() instanceof ServerPlayer looking) PacketDistributor.sendToPlayer(looking, WyvernCharmPayload.mantle(event.getTarget(), left));
    }
}
