package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import dev.zsskayr.merlins_inferno.entity.creature.Coat;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Blood;
import dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage;
import dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage.Relative;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * Where a mount comes from and who came from it, written down; what is in its blood; and what it hides. The words at the top turn from one to the other, and a mark
 * beside them opens the family out as a tree. Until its blood was read there is nothing of it to be seen, and what it hides only the glasses tell.
 */
final class LineageSheet {
    static final ResourceLocation MARK = ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "textures/gui/creature_profile/lineage.png");
    static final int PALE = 0xffa8967e, THIN = 0xff8f7a64;
    private static final int IN = 13, OUT = 151, TOP = 72, FOOT = 303, STEP = 16, HEAD = 15, GAP = 3, AMBER = 0xffb26828, BAR = 0xffb4a794;
    private static final int[] OPEN = {138, 49, 15, 15};
    /** Where one of {@link Blood.Word}'s ends and the next begins, of the most there can be; and the two ends. */
    static final double[] EDGES = {-1, -.5, -.13, .13, .45, .75, 1};
    private static final int MIDDLE = 82, HALF = 68;

    /** Anything written in a column that may be longer than the sheet. */
    interface Line {
        int tall();
        /** It begins a part of its own, and stands a little off what is above it. */
        boolean heads();
    }
    /** A line of the family: a {@code title}, or one of them, {@code of} being null for one nobody knows; {@code under} the one before it, as its parent. */
    record Row(String title, Relative of, boolean under) implements Line {
        @Override public int tall() { return title == null ? STEP : HEAD; }
        @Override public boolean heads() { return title != null; }
    }
    /** A line of what it hides: a {@code title}, plain {@code text}, or a {@code colour}. */
    record Secret(String title, String text, Coat.Hidden colour) implements Line {
        @Override public int tall() { return title == null ? STEP : HEAD; }
        @Override public boolean heads() { return title != null; }
    }

    private static final String[] HEADS = {"family", "blood", "hidden"};
    private static final int FAMILY = 0, BLOOD = 1, HIDDEN = 2;
    private static final ResourceLocation LENS = ResourceLocation.fromNamespaceAndPath(MARK.getNamespace(), "textures/item/collectors_lens.png");
    private int part;
    /** The first line shown. */
    private int from;
    /** What the cursor is on, if there is more to say of it. */
    String tip;

    static String word(String key, Object... with) { return Component.translatable("gui.merlins_inferno.lineage." + key, with).getString(); }
    private static String head(int i) { return word(HEADS[i]); }
    /** How many of the words there are for one: none until its blood was read, and the last only with the glasses. */
    static int parts(LineagePage page) { return page.blood().map(blood -> blood.by() == Blood.Reader.GLASSES ? 3 : 2).orElse(0); }
    static boolean known(LineagePage page) { return page.parents().stream().anyMatch(java.util.Optional::isPresent); }
    /** There is a tree to be shown. */
    static boolean grows(LineagePage page) { return known(page) || !page.siblings().isEmpty() || !page.young().isEmpty(); }

    static List<Row> rows(LineagePage page) {
        List<Row> all = new ArrayList<>();
        if (known(page)) for (int i = 0; i < 2; i++) {
            all.add(new Row(i == 0 ? "mother" : "father", null, false));
            var parent = page.parents().get(i);
            all.add(new Row(null, parent.orElse(null), false));
            if (parent.isPresent()) for (int j = 0; j < 2; j++) all.add(new Row(null, page.parents().get(2 + 2 * i + j).orElse(null), true));
        }
        for (int i = 0; i < 2; i++) {
            var them = i == 0 ? page.siblings() : page.young();
            if (them.isEmpty()) continue;
            all.add(new Row(i == 0 ? "siblings" : "young", null, false));
            for (var one : them) all.add(new Row(null, one, false));
        }
        return all;
    }
    static List<Secret> secrets(Blood blood) {
        List<Secret> all = new ArrayList<>();
        if (!blood.hidden().isEmpty()) {
            all.add(new Secret("flaws", null, null));
            for (var flaw : blood.hidden()) all.add(new Secret(null, Blood.key(flaw), null));
        }
        if (!blood.pigments().isEmpty()) {
            all.add(new Secret("pigment", null, null));
            for (var pigment : blood.pigments()) all.add(new Secret(null, pigment.translationKey(), null));
        }
        if (!blood.colours().isEmpty()) {
            all.add(new Secret("colours", null, null));
            for (var colour : blood.colours()) all.add(new Secret(null, null, colour));
        }
        return all;
    }
    /** How many of them, from this one on, there is room for in so much height. */
    static int room(List<? extends Line> rows, int first, int tall) {
        int n = 0;
        for (int i = first; i < rows.size(); i++, n++) {
            tall -= rows.get(i).tall() + (rows.get(i).heads() && i > first ? GAP : 0);
            if (tall < 0) break;
        }
        return n;
    }
    static int most(List<? extends Line> rows, int tall) {
        int first = 0;
        while (first < rows.size() - 1 && first + room(rows, first, tall) < rows.size()) first++;
        return first;
    }
    private static int top(LineagePage page) { return known(page) ? TOP : 130; }

    /** What there is to say of one beside its name, the most telling first. */
    static String note(Relative one, boolean whole) {
        if (one.died() > 0) return word("died", one.died());
        if (!one.keeper().isEmpty()) return one.keeper();
        if (one.wild()) return word("wild");
        return !one.half() ? "" : word(!whole ? "half" : one.female() ? "half_sister" : "half_brother");
    }
    static ResourceLocation symbol(String name) { return ResourceLocation.fromNamespaceAndPath(MARK.getNamespace(), "textures/gui/mount_hud/symbol/" + name + ".png"); }
    /** Cut short, never squeezed: every name is written in one size. */
    static String cut(ProfileArt a, String name, float size, int room) { return cut(a, name, size, room, false); }
    private static String cut(ProfileArt a, String name, float size, int room, boolean italic) {
        if (a.width(name, size, italic) <= room) return name;
        while (name.length() > 1 && a.width(name + "\u2026", size, italic) > room) name = name.substring(0, name.length() - 1).stripTrailing();
        return name + "\u2026";
    }

    /** The word under the cursor, or -1. */
    private static int over(ProfileArt a, LineagePage page) {
        int x = IN;
        for (int i = 0; i < parts(page); i++) {
            int w = a.width(head(i), 13, false);
            if (a.over(x - 3, 47, w + 6, 19)) return i;
            x += w + 12;
        }
        return -1;
    }
    private boolean opens(ProfileArt a, LineagePage page) { return part == FAMILY && parts(page) > 0 && grows(page) && a.over(OPEN[0], OPEN[1], OPEN[2], OPEN[3]); }

    void draw(ProfileArt a, LineagePage page, String own) {
        tip = null;
        if (page == null) return;
        if (parts(page) == 0) {
            unread(a);
            return;
        }
        part = Math.min(part, parts(page) - 1);
        int x = IN, on = over(a, page);
        for (int i = 0; i < parts(page); i++) {
            boolean open = part == i;
            int w = a.width(head(i), 13, false);
            a.text(head(i), x, 50, 13, open ? RED : on == i ? INK : PALE, false, 99);
            if (open) a.g.fill(x, 63, x + w, 64, a.tint(RED));
            x += w + 12;
        }
        if (part != FAMILY) {
            if (part == BLOOD) blood(a, page.blood().get());
            else hidden(a, page.blood().get());
            return;
        }
        if (grows(page)) {
            boolean here = opens(a, page);
            corners(a, 141, 52, here ? INK : RED);
            if (here) tip = word("open");
        }
        if (!known(page)) {
            a.icon(symbol(own), 82, 90, 24, RED, 256);
            a.centered(word("nobody"), 82, 108, 11, MUTED, true, OUT - IN);
        }
        family(a, page);
    }
    private static void corners(ProfileArt a, int x, int y, int color) {
        int c = a.tint(color);
        for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
            a.g.fill(x + 6 * i, y + 8 * j, x + 6 * i + 3, y + 8 * j + 1, c);
            a.g.fill(x + 8 * i, y + 1 + 5 * j, x + 8 * i + 1, y + 3 + 5 * j, c);
        }
    }

    private void family(ProfileArt a, LineagePage page) {
        var rows = rows(page);
        int start = top(page), tall = FOOT - start, most = most(rows, tall), y = start;
        from = Math.clamp(from, 0, most);
        int shown = room(rows, from, tall), end = most > 0 ? 147 : OUT;
        for (int i = from; i < from + shown; i++) {
            Row row = rows.get(i);
            if (row.title != null) {
                if (i > from) y += GAP;
                title(a, row.title, y);
            } else {
                int left = row.under ? 29 : IN;
                if (row.under) {
                    boolean second = i > from && rows.get(i - 1).under;
                    a.g.fill(21, y - (second ? 9 : i > from ? 1 : 0), 22, y + 7, a.tint(THIN));
                    a.g.fill(21, y + 6, 27, y + 7, a.tint(THIN));
                }
                String more = one(a, row.of, left, y, end);
                if (more != null) tip = more;
            }
            y += row.tall();
        }
        bar(a, start, tall, shown, most);
    }
    /** How much of it is seen, at the sheet's edge, if that is not all. */
    private void bar(ProfileArt a, int start, int tall, int shown, int most) {
        if (most > 0) {
            int thumb = Math.max(14, tall * shown / (most + shown)), at = start + (tall - thumb) * from / most;
            a.g.fill(153, start, 154, FOOT, a.tint(BAR));
            a.g.fill(152, at, 155, at + thumb, a.tint(MUTED));
        }
    }
    /** Gives back the whole of it when the cursor is on it and it was cut short. */
    static String one(ProfileArt a, Relative one, int x, int y, int end) {
        if (one == null) {
            a.text(word("unknown"), x + 20, y, 13, PALE, false, 99);
            return null;
        }
        boolean gone = one.died() > 0;
        a.icon(symbol(one.symbol()), x + 8, y + 6, 14, gone ? PALE : INK, 256);
        String note = cut(a, note(one, false), 11, 62), name = one.name().getString();
        int w = note.isEmpty() ? 0 : a.width(note, 11, true) + 5;
        String fits = cut(a, name, 13, end - x - 20 - w);
        a.text(fits, x + 20, y, 13, gone ? MUTED : INK, false, 138);
        if (w > 0) a.right(note, end, y + 1, 11, MUTED, true, 99);
        if (a.over(x, y - 2, end - x, STEP) && (!fits.equals(name) || !note.equals(note(one, false)))) return note(one, false).isEmpty() ? name : name + " \u00b7 " + note(one, false);
        return null;
    }

    // ---- blood

    private static int tone(Blood.Word word) {
        return switch (word) {
            case POOR -> RED;
            case WEAK -> AMBER;
            case PLAIN -> MUTED;
            case GOOD -> INK;
            case STRONG, SUPERB -> GREEN;
        };
    }
    /** How far from the middle of its bar one mark goes, in the sheet's pixels. */
    static int reach(Blood.Mark mark) { return (int) Math.round(Math.clamp(mark.tenths() / 1000.0 / mark.gift().most(), -1, 1) * HALF); }
    private static int at(double share) { return MIDDLE + (int) Math.round(share * HALF); }
    /** From where to where on its bar a word goes. */
    static int[] stretch(Blood.Word word) { return new int[]{at(EDGES[word.ordinal()]), at(EDGES[word.ordinal() + 1])}; }
    /** The middle is what its kind has, and the short marks are where the word for it changes. */
    private static void blood(ProfileArt a, Blood blood) {
        boolean exact = blood.by() == Blood.Reader.GLASSES;
        int y = 74;
        for (var mark : blood.marks()) {
            String name = Component.translatable(Blood.key(mark.gift())).getString();
            int tone = tone(mark.word()), bar = y + 19, by = reach(mark);
            a.text(name, IN, y, 13, INK, false, 80);
            if (exact) a.text(mark.percent(), IN + a.width(name, 13, false) + 6, y + 1, 11, MUTED, false, 60);
            a.right(Component.translatable(mark.word().key()).getString(), OUT, y + 1, 11, tone, false, 60);
            if (!exact) {
                // no more is told than the word: it is somewhere on that stretch
                int[] on = stretch(mark.word());
                a.g.fill(on[0], bar - 2, on[1], bar + 3, a.tint(tone & 0xffffff | 0x73000000));
            }
            a.g.fill(IN, bar, OUT, bar + 1, a.tint(THIN));
            if (exact) a.g.fill(MIDDLE + Math.min(0, by), bar - 1, MIDDLE + Math.max(0, by), bar + 2, a.tint(tone));
            for (double edge : EDGES) {
                int x = at(edge);
                a.g.fill(x, bar - 2, x + 1, bar + 3, a.tint(THIN));
            }
            a.g.fill(MIDDLE, bar - 4, MIDDLE + 1, bar + 5, a.tint(INK));
            y += 31;
        }
        if (blood.flaws().isEmpty()) return;
        title(a, "flaws", y += 3);
        a.text(blood.flaws().stream().map(f -> Component.translatable(Blood.key(f)).getString()).collect(Collectors.joining(", ")), IN, y + HEAD, 13, RED, false, OUT - IN);
    }
    private static void title(ProfileArt a, String key, int y) { heading(a, word(key), y); }
    static void heading(ProfileArt a, String title, int y) {
        a.text(title, IN, y, 11, RED, false, 99);
        int w = a.width(title, 11, false);
        a.rule(IN + w + 4, y + 5, OUT - IN - w - 4, THIN);
    }
    private static void unread(ProfileArt a) {
        a.icon(LENS, 82, 140, 32, 0xffffffff);
        a.centered(word("unread"), 82, 164, 11, MUTED, true, OUT - IN);
    }

    // ---- what it hides

    private void hidden(ProfileArt a, Blood blood) {
        var all = secrets(blood);
        if (all.isEmpty()) {
            a.centered(word("nothing"), 82, 160, 11, MUTED, true, OUT - IN);
            return;
        }
        int tall = FOOT - TOP, most = most(all, tall), y = TOP;
        from = Math.clamp(from, 0, most);
        int shown = room(all, from, tall), end = most > 0 ? 147 : OUT;
        for (int i = from; i < from + shown; i++) {
            Secret one = all.get(i);
            if (one.heads()) title(a, one.title, y += i > from ? GAP : 0);
            else if (one.text != null) a.text(Component.translatable(one.text).getString(), IN, y, 13, INK, false, OUT - IN);
            else {
                var last = i > from ? all.get(i - 1).colour : null;
                colour(a, one.colour, last != null && last.part().equals(one.colour.part()), y, end);
            }
            y += one.tall();
        }
        bar(a, TOP, tall, shown, most);
    }
    /** A dab of it, what it is called, and of which part it is, unless that is the one above. */
    private void colour(ProfileArt a, Coat.Hidden one, boolean again, int y, int end) {
        dab(a, IN, y + 1, one.rgb());
        String name = Component.translatable(one.colour()).getString(), part = Component.translatable(one.part()).getString();
        a.text(name, IN + 14, y, 13, INK, false, 99);
        if (again) return;
        String fits = cut(a, part, 11, end - IN - 20 - a.width(name, 13, false), true);
        a.right(fits, end, y + 1, 11, MUTED, true, 99);
        if (!fits.equals(part) && a.over(IN, y - 2, end - IN, STEP)) tip = part;
    }
    /** How far in from its box each row of a dab begins. */
    private static final int[] ROUND = {2, 1, 0, 0, 0, 0, 0, 1, 2};
    private static final int RIM = 0xff5c4a3a, FADED = 0xff968064;
    /** Of paint, or in bands for what is a pattern and no colour. */
    private static void dab(ProfileArt a, int x, int y, int rgb) {
        for (int i = 0; i < 9; i++) {
            int in = ROUND[i];
            a.g.fill(x + in, y + i, x + 9 - in, y + i + 1, a.tint(RIM));
            if (i > 0 && i < 8) a.g.fill(x + in + 1, y + i, x + 8 - in, y + i + 1, a.tint(rgb != -1 ? rgb | 0xff000000 : i / 2 % 2 == 0 ? FADED : RIM));
        }
    }

    // ---- input

    /** What a click there does: nothing, or it has turned the page, or the tree is to be opened. */
    enum Click { NONE, TURNED, OPENS }
    Click click(ProfileArt a, LineagePage page) {
        if (page == null) return Click.NONE;
        if (opens(a, page)) return Click.OPENS;
        int word = over(a, page);
        if (word < 0) return Click.NONE;
        if (part != word) {
            from = 0;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.15F, .7F));
        }
        part = word;
        return Click.TURNED;
    }
    void scroll(LineagePage page, double by) {
        if (page == null || by == 0 || part == BLOOD || parts(page) == 0) return;
        int most = part == FAMILY ? most(rows(page), FOOT - top(page)) : page.blood().map(blood -> most(secrets(blood), FOOT - TOP)).orElse(0);
        from = Math.clamp(from - (int) Math.signum(by), 0, most);
    }
}
