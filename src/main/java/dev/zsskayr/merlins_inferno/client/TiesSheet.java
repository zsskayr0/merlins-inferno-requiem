package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import dev.zsskayr.merlins_inferno.entity.creature.ties.Tie;
import dev.zsskayr.merlins_inferno.entity.creature.ties.TiesPage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/** A mount among the others it knows, its owner's and other players': what each of them is to it, in a word, or what has happened of late. Two words at the top turn from one to the other. */
final class TiesSheet {
    static final ResourceLocation MARK = ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "textures/gui/creature_profile/ties.png");
    private static final int IN = 13, OUT = 151, TEXT = 33, FOOT = 303, STEP = 18, HEAD = 18, PALE = 0xffa8967e, AMBER = 0xffb26828;

    private boolean lately;
    /** The first line shown of each. */
    private final int[] from = new int[2];
    /** What the cursor is on, if there is more to say of it. */
    String tip;

    private static String word(String key) { return Component.translatable("gui.merlins_inferno.ties." + key).getString(); }
    private static int tone(Tie.Word word) {
        return switch (word) {
            case FRIENDS -> GREEN;
            case FAMILIAR -> INK;
            case WARY -> MUTED;
            case STRANGERS -> PALE;
            case STRAINED -> AMBER;
            case RIVALS, FEUDING -> RED;
        };
    }
    private static String head(int i) { return word(i == 0 ? "mounts" : "lately"); }
    /** Its owner's own first, then those of each other player together. */
    static List<TiesPage.Other> byKeeper(List<TiesPage.Other> others) {
        var of = new LinkedHashMap<String, List<TiesPage.Other>>();
        of.put("", new ArrayList<>());
        for (var other : others) of.computeIfAbsent(other.keeper(), k -> new ArrayList<>()).add(other);
        return of.values().stream().flatMap(List::stream).toList();
    }
    private static boolean empty(TiesPage page) { return page.others().isEmpty() && page.lately().isEmpty(); }

    /** Where the two words stand, under what it is to its owner and how it is just now. */
    private static int top(TiesPage page) {
        int lines = (page.favourite() || page.manner().isPresent() ? 1 : 0) + (page.grief().isEmpty() ? 0 : 1) + (page.left() ? 1 : 0);
        return lines == 0 ? 50 : 58 + 14 * lines;
    }
    /** The word under the cursor, or -1. */
    private int over(ProfileArt a, TiesPage page) {
        int x = IN;
        for (int i = 0; i < 2; i++) {
            int w = a.width(head(i), 13, false);
            if (a.over(x - 3, top(page) - 3, w + 6, 19)) return i;
            x += w + 12;
        }
        return -1;
    }
    /** How many of its lines, from this one on, there is room for. */
    private int room(ProfileArt a, TiesPage page, int first) {
        int y = top(page) + 21;
        int n = 0, day = -1;
        if (!lately) {
            String of = "";
            for (var other : byKeeper(page.others()).subList(first, page.others().size())) {
                y += STEP + (other.keeper().equals(of) ? 0 : HEAD);
                if (y > FOOT) break;
                of = other.keeper();
                n++;
            }
            return n;
        }
        for (var told : page.lately().subList(first, page.lately().size())) {
            y += (told.day() == day ? 0 : 11) + 10 * a.count(told.sentence().getString(), OUT - IN - 4);
            if (y > FOOT) break;
            y += 2;
            day = told.day();
            n++;
        }
        return n;
    }
    private int most(ProfileArt a, TiesPage page) {
        int all = lately ? page.lately().size() : page.others().size(), first = 0;
        while (first < all - 1 && first + room(a, page, first) < all) first++;
        return first;
    }

    void draw(ProfileArt a, TiesPage page) {
        tip = null;
        if (page == null) return;
        int y = 50;
        if (page.favourite()) a.text(word("favourite"), IN, y, 12, INK, false, OUT - IN);
        page.manner().ifPresent(m -> a.right(word("manner." + m.name().toLowerCase(Locale.ROOT)), OUT, 51, 11, MUTED, true, OUT - IN - (page.favourite() ? a.width(word("favourite"), 12, false) + 5 : 0)));
        if (page.favourite() || page.manner().isPresent()) y += 14;
        if (!page.grief().isEmpty()) {
            a.text(cut(a, Component.translatable("gui.merlins_inferno.ties.mourning", page.grief()).getString(), 12, OUT - IN), IN, y, 12, RED, true, OUT - IN);
            y += 14;
        }
        if (page.left()) {
            a.text(word("left_out"), IN, y, 12, RED, true, OUT - IN);
            y += 14;
        }
        if (y > 50) a.rule(IN, y + 1, OUT - IN, 0xff8f7a64);
        if (empty(page)) {
            a.icon(MARK, 82, 144, 32, PALE);
            a.centered(word("none"), 82, 172, 11, MUTED, true, OUT - IN);
            return;
        }
        y = top(page);
        int x = IN, on = over(a, page);
        for (int i = 0; i < 2; i++) {
            boolean open = lately == (i == 1);
            int w = a.width(head(i), 13, false), color = open ? RED : on == i ? INK : PALE;
            a.text(head(i), x, y, 13, color, false, 99);
            if (open) a.g.fill(x, y + 13, x + w, y + 14, a.tint(RED));
            x += w + 12;
        }
        int most = most(a, page), at = lately ? 1 : 0, first = from[at] = Math.clamp(from[at], 0, most), shown = room(a, page, first), start = y += 21;
        if (lately) told(a, page.lately().subList(first, first + shown), y);
        String of = "";
        if (!lately) for (var other : byKeeper(page.others()).subList(first, first + shown)) {
            if (!other.keeper().equals(of)) {
                of = other.keeper();
                String whose = cut(a, of, 11, OUT - IN - 20);
                int w = a.width(whose, 11, true);
                a.text(whose, IN, y + 3, 11, MUTED, true, OUT - IN);
                a.rule(IN + w + 4, y + 8, OUT - IN - w - 4, 0xff8f7a64);
                y += HEAD;
            }
            boolean faint = other.word() == Tie.Word.STRANGERS;
            String how = word(other.word().name().toLowerCase(Locale.ROOT)), name = other.name().getString();
            a.icon(ResourceLocation.fromNamespaceAndPath(MARK.getNamespace(), "textures/gui/mount_hud/symbol/" + other.symbol() + ".png"), 21, y + 6, 14, faint ? PALE : INK, 256);
            String fits = cut(a, name, 13, OUT - TEXT - 6 - a.width(how, 11, false) - (other.mate() ? 12 : 0));
            a.text(fits, TEXT, y, 13, faint ? MUTED : INK, false, OUT - TEXT);
            a.right(how, OUT, y + 1, 11, tone(other.word()), false, OUT - TEXT);
            if (!fits.equals(name) && a.over(IN, y - 2, OUT - IN, STEP - 1)) tip = name;
            if (other.mate()) {
                int heart = TEXT + a.width(fits, 13, false) + 5;
                heart(a, heart, y + 3);
                if (a.over(heart - 2, y, 11, 12)) tip = word("couple");
            }
            y += STEP;
        }
        if (most > 0) {
            int tall = FOOT - start, thumb = Math.max(14, tall * shown / (most + shown));
            a.g.fill(153, start, 154, FOOT, a.tint(0xffb4a794));
            a.g.fill(152, start + (tall - thumb) * first / most, 155, start + (tall - thumb) * first / most + thumb, a.tint(MUTED));
        }
    }
    /** By the name of its mate; how the two get on just now is still told in the word. */
    private static void heart(ProfileArt a, int x, int y) {
        int red = a.tint(RED);
        a.g.fill(x + 1, y, x + 3, y + 1, red);
        a.g.fill(x + 4, y, x + 6, y + 1, red);
        a.g.fill(x, y + 1, x + 7, y + 3, red);
        for (int i = 1; i < 4; i++) a.g.fill(x + i, y + 2 + i, x + 7 - i, y + 3 + i, red);
    }
    /** The newest first, under the day they are of. */
    static void told(ProfileArt a, List<TiesPage.Told> lines, int y) {
        int day = -1;
        for (var told : lines) {
            if (told.day() != day) {
                a.text(Component.translatable("gui.merlins_inferno.ties.day", told.day()).getString(), IN, y, 10, RED, false, 99);
                y += 11;
                day = told.day();
            }
            y += 10 * a.lines(told.sentence().getString(), IN + 4, y, OUT - IN - 4, MUTED) + 2;
        }
    }
    /** Cut short, never squeezed: every name is written in one size. */
    private static String cut(ProfileArt a, String name, int size, int room) {
        if (a.width(name, size, false) <= room) return name;
        while (name.length() > 1 && a.width(name + "\u2026", size, false) > room) name = name.substring(0, name.length() - 1).stripTrailing();
        return name + "\u2026";
    }

    boolean click(ProfileArt a, TiesPage page) {
        int word = page == null || empty(page) ? -1 : over(a, page);
        if (word < 0) return false;
        if (lately != (word == 1)) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.15F, .7F));
        lately = word == 1;
        return true;
    }
    void scroll(ProfileArt a, TiesPage page, double by) {
        if (page != null && by != 0) from[lately ? 1 : 0] = Math.clamp(from[lately ? 1 : 0] - (int) Math.signum(by), 0, most(a, page));
    }
}
