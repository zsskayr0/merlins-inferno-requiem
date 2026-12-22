package dev.zsskayr.merlins_inferno.grimmorium.knowledge;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What one player knows, as the book reads it: the world's Circle, whether everything is open, the mod's items obtained,
 * how many of each of the mod's creatures they killed, and the lists of {@link KnowledgeData}. Built on the server and sent
 * to that player alone; the client only maps it onto entries.
 */
public record Knowledge(int circle, boolean revealed, Set<String> items, Map<String, Integer> kills, Set<String> seen,
                        Set<String> faced, Set<String> mastered, Set<String> places, Set<String> pages,
                        Map<String, Integer> notes) {
    public static final Knowledge NONE = new Knowledge(1, false, Set.of(), Map.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Map.of());

    private static final StreamCodec<ByteBuf, Set<String>> SET =
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).map(Set::copyOf, List::copyOf);
    private static final StreamCodec<ByteBuf, Map<String, Integer>> COUNTS =
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT);

    public static final StreamCodec<ByteBuf, Knowledge> CODEC = new StreamCodec<>() {
        @Override public Knowledge decode(ByteBuf buf) {
            int circle = ByteBufCodecs.VAR_INT.decode(buf);
            boolean revealed = ByteBufCodecs.BOOL.decode(buf);
            return new Knowledge(circle, revealed, SET.decode(buf), Map.copyOf(COUNTS.decode(buf)), SET.decode(buf),
                    SET.decode(buf), SET.decode(buf), SET.decode(buf), SET.decode(buf), Map.copyOf(COUNTS.decode(buf)));
        }

        @Override public void encode(ByteBuf buf, Knowledge k) {
            ByteBufCodecs.VAR_INT.encode(buf, k.circle);
            ByteBufCodecs.BOOL.encode(buf, k.revealed);
            SET.encode(buf, k.items);
            COUNTS.encode(buf, k.kills);
            SET.encode(buf, k.seen);
            SET.encode(buf, k.faced);
            SET.encode(buf, k.mastered);
            SET.encode(buf, k.places);
            SET.encode(buf, k.pages);
            COUNTS.encode(buf, k.notes);
        }
    };

    /** Whether this knows anything {@code before} did not, other than creatures only seen (which never announce). */
    public boolean addsTo(Knowledge before) {
        return circle != before.circle || revealed != before.revealed || !before.items.containsAll(items)
                || !before.faced.containsAll(faced) || !before.mastered.containsAll(mastered)
                || !before.places.containsAll(places) || !before.pages.containsAll(pages) || newKill(before)
                || notes.entrySet().stream().anyMatch(e -> before.notes.getOrDefault(e.getKey(), 0) < e.getValue());
    }

    private boolean newKill(Knowledge before) {
        for (var e : kills.entrySet()) if (before.kills.getOrDefault(e.getKey(), 0) < e.getValue()) return true;
        return false;
    }

    /** Whether the two differ in anything at all, seen creatures included. */
    public boolean differs(Knowledge other) { return !equals(other); }

    static Set<String> union(Set<String> a, Set<String> b) {
        Set<String> out = new HashSet<>(a);
        out.addAll(b);
        return Set.copyOf(out);
    }
}
