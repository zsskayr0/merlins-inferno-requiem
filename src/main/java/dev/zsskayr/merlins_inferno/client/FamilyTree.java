package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage;
import dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage.Relative;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** A mount's family as a tree on one wide sheet over its profile: its eldest above, itself among its brothers and sisters, its young below. A row too long for the sheet is drawn aside with the mouse. */
final class FamilyTree {
    static final int W = 560, H = 320, STEP = 96, LEFT = 14, RIGHT = W - 14;
    private static final int C = W / 2, EDGE = 70, NAME = 90;
    /** Each generation's top, and the bars its young hang from. */
    private static final int ELDEST = 50, PARENTS = 112, OWN = 178, YOUNG = 246, OWN_BAR = 170, YOUNG_BAR = 238;
    private static final int[] CLOSE = {W - 34, 12, 20, 20};
    private static final float IN_MS = 320, OUT_MS = 180;

    private final long opened = Util.getMillis();
    private long closing;
    /** How far the rows of its own and of its young are drawn aside, and which of them is held. */
    private final float[] aside = new float[2];
    private int held = -1;
    String tip;

    FamilyTree() { sound(1.1F); }
    private static void sound(float pitch) { Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, pitch, .8F)); }
    void close() {
        if (closing != 0) return;
        closing = Util.getMillis();
        sound(.95F);
    }
    boolean gone() { return closing != 0 && (PaperMotion.weight() == 0 || Util.getMillis() - closing >= OUT_MS * PaperMotion.weight()); }

    private static float scale(int width, int height) { return Math.min(1, Math.min((width - 12) / (float) W, (height - 12) / (float) H)); }
    private static ProfileArt art(GuiGraphics g, Font font, int width, int height, double x, double y) {
        float s = scale(width, height);
        return new ProfileArt(g, font, (x - (width - W * s) / 2) / s, (y - (height - H * s) / 2) / s, 1);
    }

    /** Where each of so many stands, the one {@code mine} in the middle, or all of them about it when that is -1. */
    static int[] places(int n, int mine) {
        int[] all = new int[n];
        for (int i = 0; i < n; i++) all[i] = mine < 0 ? C + STEP * i - (n - 1) * STEP / 2 : C + STEP * (i - mine);
        return all;
    }
    /** As far aside as it may be: until the last on either side is on the sheet. */
    static float kept(int[] places, float aside) {
        if (places.length == 0) return 0;
        return Math.clamp(aside, Math.min(0, W - EDGE - places[places.length - 1]), Math.max(0, EDGE - places[0]));
    }
    private static List<Relative> whole(LineagePage page) { return page.siblings().stream().filter(one -> !one.half()).toList(); }
    private static int[] row(LineagePage page, int i) { return i == 0 ? places(page.siblings().size() + 1, whole(page).size()) : places(page.young().size(), -1); }

    void draw(GuiGraphics g, Font font, int width, int height, int x, int y, LineagePage page, Component name, String symbol) {
        tip = null;
        float s = scale(width, height), weight = PaperMotion.weight(), left = (width - W * s) / 2, top = (height - H * s) / 2;
        float leaving = closing == 0 ? 0 : weight == 0 ? 1 : PaperMotion.unit((Util.getMillis() - closing) / (OUT_MS * weight));
        float away = Math.max(1 - PaperMotion.out(PaperMotion.since(Util.getMillis(), opened, 0, IN_MS)), leaving * leaving);
        g.pose().pushPose();
        // over the items on the sheets beneath
        g.pose().translate(0, 0, 400);
        g.fill(0, 0, width, height, Math.round(150 * (1 - away)) << 24 | 0x06050a);
        g.pose().translate(left, top + away * (height - top), 0);
        g.pose().scale(s, s, 1);
        PaperPiece.SHEET.drawWide(g, 0, 0, W, 1);
        var a = art(g, font, width, height, closing == 0 ? x : -1e4, closing == 0 ? y : -1e4);
        a.centered(name.getString(), C, 14, 17, INK, false, 300);
        a.centered(LineageSheet.word("family"), C, 31, 11, MUTED, true, 200);
        boolean close = a.over(CLOSE[0], CLOSE[1], CLOSE[2], CLOSE[3]);
        a.icon(Mark.CLOSE, W - 24, 22, 14, close ? INK : MUTED);
        if (page != null) {
            var parents = page.parents();
            boolean known = LineageSheet.known(page);
            if (known) {
                for (int i = 0; i < 2; i++) {
                    int from = i == 0 ? 90 : 330;
                    if (parents.get(i).isPresent()) {
                        pair(a, from, from + 140, ELDEST, PARENTS - 3);
                        for (int j = 0; j < 2; j++) one(a, parents.get(2 + 2 * i + j).orElse(null), from + 140 * j, ELDEST, 118);
                    }
                }
                pair(a, 160, 400, PARENTS, OWN_BAR);
                for (int i = 0; i < 2; i++) one(a, parents.get(i).orElse(null), 160 + 240 * i, PARENTS, 140);
            }
            // cut at the sheet's own frame, in the window's measure
            g.flush();
            g.enableScissor(Math.round(left + LEFT * s), 0, Math.round(left + RIGHT * s), height);
            int[] own = row(page, 0), young = row(page, 1);
            for (int i = 0; i < 2; i++) aside[i] = kept(i == 0 ? own : young, aside[i]);
            var whole = whole(page);
            var half = page.siblings().stream().filter(Relative::half).toList();
            int mine = whole.size(), self = own[mine] + Math.round(aside[0]);
            if (known) bar(a, own, Math.round(aside[0]), OWN_BAR, OWN - 3, C);
            for (int i = 0; i < own.length; i++) {
                int at = own[i] + Math.round(aside[0]);
                if (i == mine) {
                    a.icon(LineageSheet.symbol(symbol), at, OWN + 11, 26, RED, 256);
                    a.centered(LineageSheet.cut(a, name.getString(), 13, NAME), at, OWN + 23, 13, RED, false, NAME);
                } else one(a, i < mine ? whole.get(i) : half.get(i - mine - 1), at, OWN, NAME);
            }
            if (!page.young().isEmpty()) {
                a.g.fill(self, OWN + 38, self + 1, YOUNG_BAR, a.tint(LineageSheet.THIN));
                bar(a, young, Math.round(aside[1]), YOUNG_BAR, YOUNG - 3, self);
                for (int i = 0; i < young.length; i++) one(a, page.young().get(i), young[i] + Math.round(aside[1]), YOUNG, NAME);
            }
            g.flush();
            g.disableScissor();
        }
        g.pose().popPose();
        if (close) tip = LineageSheet.word("close");
    }
    private static void bar(ProfileArt a, int[] places, int aside, int y, int foot, int from) {
        int color = a.tint(LineageSheet.THIN);
        a.g.fill(Math.min(from, places[0] + aside), y, Math.max(from, places[places.length - 1] + aside) + 1, y + 1, color);
        for (int x : places) a.g.fill(x + aside, y, x + aside + 1, foot, color);
    }
    /** The two joined, and down from between them. */
    private static void pair(ProfileArt a, int from, int to, int y, int foot) {
        int color = a.tint(LineageSheet.THIN), middle = (from + to) / 2;
        a.g.fill(from + 18, y + 11, to - 18, y + 12, color);
        a.g.fill(middle, y + 11, middle + 1, foot, color);
    }
    private void one(ProfileArt a, Relative one, int x, int y, int room) {
        if (one == null) {
            a.centered("?", x, y + 4, 17, LineageSheet.PALE, false, 30);
            a.centered(LineageSheet.word("unknown"), x, y + 23, 13, LineageSheet.PALE, false, room);
            return;
        }
        boolean gone = one.died() > 0;
        String name = one.name().getString(), fits = LineageSheet.cut(a, name, 13, room), note = LineageSheet.note(one, true), told = LineageSheet.cut(a, note, 11, room);
        a.icon(LineageSheet.symbol(one.symbol()), x, y + 11, 22, gone ? LineageSheet.PALE : INK, 256);
        a.centered(fits, x, y + 23, 13, gone ? MUTED : INK, false, room);
        if (!note.isEmpty()) a.centered(told, x, y + 36, 11, MUTED, true, room);
        if (a.mx > LEFT && a.mx < RIGHT && a.over(x - room / 2, y, room, 48) && !(fits.equals(name) && told.equals(note))) tip = note.isEmpty() ? name : name + " \u00b7 " + note;
    }

    // ---- input: all of it while it is open

    private static int held(ProfileArt a) { return a.mx < 0 || a.mx >= W ? -1 : a.my >= OWN - 6 && a.my < YOUNG_BAR ? 0 : a.my >= YOUNG_BAR && a.my < H ? 1 : -1; }
    void click(int width, int height, double x, double y) {
        var a = art(null, null, width, height, x, y);
        held = -1;
        if (!a.over(0, 0, W, H) || a.over(CLOSE[0], CLOSE[1], CLOSE[2], CLOSE[3])) close();
        else held = held(a);
    }
    void release() { held = -1; }
    void drag(int width, int height, double dx) { if (held >= 0) aside[held] += (float) dx / scale(width, height); }
    void scroll(int width, int height, double x, double y, double by) {
        int row = held(art(null, null, width, height, x, y));
        if (row >= 0) aside[row] += (float) (STEP / 2 * by);
    }
}
