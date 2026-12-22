package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.resources.ResourceLocation;

/**
 * Where the book is open: a chapter, and in it either its index ({@code entry} null) or an entry, at one of its pages.
 */
public record Location(Entry.Chapter chapter, ResourceLocation entry, int page) {
    public static Location of(Entry.Chapter chapter) { return new Location(chapter, null, 0); }

    public static Location of(Entry entry) { return new Location(entry.chapter(), entry.id(), 0); }

    public Location page(int page) { return new Location(chapter, entry, page); }

    public boolean index() { return entry == null; }

    /** Pages gone back through and forward again, as a browser keeps them, at most {@link #LIMIT} each way. */
    public static final class History {
        public static final int LIMIT = 30;
        private final Deque<Location> back = new ArrayDeque<>(), forward = new ArrayDeque<>();

        /** Notes the page being left for a new one; whatever was forward of it is dropped. */
        public void left(Location from) {
            push(back, from);
            forward.clear();
        }

        public Location back(Location here) {
            if (back.isEmpty()) return null;
            push(forward, here);
            return back.pop();
        }

        public Location forward(Location here) {
            if (forward.isEmpty()) return null;
            push(back, here);
            return forward.pop();
        }

        private static void push(Deque<Location> to, Location l) {
            if (l.equals(to.peek())) return;
            to.push(l);
            while (to.size() > LIMIT) to.removeLast();
        }
    }
}
