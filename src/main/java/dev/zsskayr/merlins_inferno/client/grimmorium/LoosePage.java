package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumNetwork;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;

/** The client's half of reading a Loose Page: which entry it fills in. */
public final class LoosePage {
    /** The entry the last page read was sent to fill in, until the book opens on it. */
    private static ResourceLocation pending;
    /** When it was sent; a page the server never answered is forgotten rather than opened on later. */
    private static long pendingAt;
    private static final long ANSWER_MS = 5000;

    private LoosePage() {}

    /** The entry a page was just read into, once: the book opens on it. */
    static ResourceLocation take() {
        ResourceLocation id = pending;
        pending = null;
        return id != null && net.minecraft.Util.getMillis() - pendingAt < ANSWER_MS ? id : null;
    }

    /**
     * Picks an entry the reader has not written, of the world's Circle or one before it, and asks the server to fill it in.
     * False, with a word on screen, when there is nothing left it could hold.
     */
    public static boolean read(InteractionHand hand) {
        List<Entry> open = unwritten();
        var player = Minecraft.getInstance().player;
        if (open.isEmpty()) {
            if (player != null) player.displayClientMessage(Component.translatable("item.merlins_inferno.loose_page.nothing"), true);
            return false;
        }
        Entry chosen = open.get(player == null ? 0 : player.getRandom().nextInt(open.size()));
        pending = chosen.id();
        pendingAt = net.minecraft.Util.getMillis();
        PacketDistributor.sendToServer(new GrimmoriumNetwork.ReadPage(chosen.id().toString(), hand));
        return true;
    }

    /**
     * What a page may hold: an entry of the written chapters, not secret, found by meeting something rather than there from
     * the start, not yet known (a creature only seen still counts), and not of a Circle the world has not reached.
     */
    static List<Entry> unwritten() {
        return EntryRegistry.shown().stream()
                .filter(e -> e.chapter().written() && !e.secret())
                .filter(e -> e.discover().kind() != Entry.Discover.Kind.ALWAYS && e.discover().kind() != Entry.Discover.Kind.FRAGMENT)
                .filter(e -> !Known.sealed(e) && Known.level(e) < Known.KNOWN)
                .toList();
    }
}
