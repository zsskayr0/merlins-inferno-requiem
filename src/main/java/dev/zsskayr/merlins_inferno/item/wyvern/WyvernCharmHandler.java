package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.network.WyvernCharmPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** What the Frost Lantern does while it is held, and what ends the Moss Mantle. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WyvernCharmHandler {
    private WyvernCharmHandler() {}

    @SubscribeEvent static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity().level() instanceof ServerLevel level) FrostLantern.tick(level, event.getEntity());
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
