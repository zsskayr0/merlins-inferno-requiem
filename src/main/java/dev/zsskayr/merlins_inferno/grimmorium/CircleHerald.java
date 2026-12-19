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
 * Puts the Circle's title on a player's screen once for each Circle they reach: the First when they first enter a world,
 * each later one as it opens, or at their next login if they were away when it did.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CircleHerald {
    /** The highest Circle whose title this player has been shown. */
    private static final String SHOWN = "merlins_inferno.circle_title";

    private CircleHerald() {}

    @SubscribeEvent static void rose(CircleChangedEvent event) {
        if (!event.isIncrease()) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) announce(player, event.getNewCircle());
    }

    @SubscribeEvent static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) announce(player, ProgressionHelper.circle(player.server));
    }

    private static void announce(ServerPlayer player, int circle) {
        var data = GrimmoriumSheet.kept(player);
        if (circle <= data.getInt(SHOWN)) return;
        data.putInt(SHOWN, circle);
        PacketDistributor.sendToPlayer(player, new GrimmoriumNetwork.CircleOpened(circle));
    }
}
