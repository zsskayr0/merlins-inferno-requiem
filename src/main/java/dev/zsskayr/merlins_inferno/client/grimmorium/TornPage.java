package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryBlock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * An entry written only from Torn Notes: which of its blocks each note brings back, and how the rest is lost. Headings,
 * links and what is always shown are never lost; the other blocks come back a share at a time, in an order fixed for each
 * entry, and {@link #NOTES} notes make the page whole. A lost block of words is struck through, its words left in the
 * route's hand ({@link LostScript}); the rest is torn away.
 */
public final class TornPage {
    /** Notes of the same entry that make its page whole. */
    public static final int NOTES = dev.zsskayr.merlins_inferno.item.TornNoteItem.NOTES;

    /** How a block stands on a torn page: written, struck through, torn away, or left off altogether. */
    public enum Loss { NONE, STRUCK, TORN, HIDDEN }

    private TornPage() {}

    /** Whether a note can lose the block at all. */
    static boolean loseable(EntryBlock b) {
        return !(b instanceof EntryBlock.Heading || b instanceof EntryBlock.Gate || b instanceof EntryBlock.Related
                || b instanceof EntryBlock.Step || b instanceof EntryBlock.Rewards);
    }

    /**
     * The entry's loseable blocks, by index, in the order notes bring them back. Past a gate a torn page does not open (a
     * creature only mastered tells the rest) nothing is counted: the gate keeps it either way.
     */
    static List<Integer> order(Entry e) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < e.blocks().size(); i++) {
            EntryBlock b = e.blocks().get(i);
            if (b instanceof EntryBlock.Gate g && g.level() > Known.KNOWN) break;
            if (loseable(b)) out.add(i);
        }
        Collections.shuffle(out, new Random(e.id().toString().hashCode()));
        return out;
    }

    /** How many of {@code units} blocks are back after {@code notes} notes: at least one for each note read. */
    static int back(int units, int notes) {
        if (notes <= 0) return 0;
        if (notes >= NOTES) return units;
        return Math.min(units, Math.max(notes, Math.round(units * notes / (float) NOTES)));
    }

    /** The page after {@code notes} notes, block by block. */
    public static Loss[] page(Entry e, int notes) {
        Loss[] out = new Loss[e.blocks().size()];
        Arrays.fill(out, Loss.NONE);
        List<Integer> order = order(e);
        for (int k = back(order.size(), notes); k < order.size(); k++) out[order.get(k)] = lost(e, order.get(k));
        return out;
    }

    /** Only what the {@code note}th note (from 1) brought back, the rest left off: what is read on the note itself. */
    public static Loss[] note(Entry e, int note) {
        Loss[] out = new Loss[e.blocks().size()];
        Arrays.fill(out, Loss.HIDDEN);
        List<Integer> order = order(e);
        for (int k = back(order.size(), note - 1); k < back(order.size(), note); k++) out[order.get(k)] = Loss.NONE;
        // A heading comes along with what it heads.
        for (int i = 0; i < out.length; i++) {
            if (!(e.blocks().get(i) instanceof EntryBlock.Heading)) continue;
            for (int j = i + 1; j < out.length && !(e.blocks().get(j) instanceof EntryBlock.Heading); j++)
                if (out[j] == Loss.NONE && loseable(e.blocks().get(j))) out[i] = Loss.NONE;
        }
        return out;
    }

    /** Words are mostly struck through and now and then torn; anything else is torn. */
    private static Loss lost(Entry e, int index) {
        EntryBlock b = e.blocks().get(index);
        boolean words = b instanceof EntryBlock.Prose || b instanceof EntryBlock.Rubric;
        return words && Math.floorMod((e.id().toString() + "#" + index).hashCode(), 3) != 0 ? Loss.STRUCK : Loss.TORN;
    }
}
