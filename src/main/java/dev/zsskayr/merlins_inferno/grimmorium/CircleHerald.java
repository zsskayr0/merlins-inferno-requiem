package dev.zsskayr.merlins_inferno.grimmorium;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.CircleChangedEvent;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Puts the Circle's title on a player's screen whenever the world's Circle changes: the First when they first enter a
 * world, then each Circle the world moves to, as it happens, or at their next login if they were away when it did.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CircleHerald {
    /** The Circle whose title this player was last shown. */
    private static final String SHOWN = "merlins_inferno.circle_title";

    private CircleHerald() {}

    @SubscribeEvent static void rose(CircleChangedEvent event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) announce(player, event.getNewCircle());
    }

    @SubscribeEvent static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int circle = ProgressionHelper.circle(player.server);
        if (circle != GrimmoriumSheet.kept(player).getInt(SHOWN)) announce(player, circle);
    }

    private static void announce(ServerPlayer player, int circle) {
        var data = GrimmoriumSheet.kept(player);
        data.putInt(SHOWN, circle);
        PacketDistributor.sendToPlayer(player, new GrimmoriumNetwork.CircleOpened(circle));
    }
}
