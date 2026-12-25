package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.wyvern.Measure;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernHome;
import dev.zsskayr.merlins_inferno.network.WyvernCallPayload;
import dev.zsskayr.merlins_inferno.network.WyvernHomePayload;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A mount's home, on the slip its call is told on, under the orders' banners: how far it is and how far from it the animal
 * goes. The mouse on how far it is brings out the button that sends it there. While it stands still on the ground the little house is red, and a click on it brings out the button that makes this its home.
 */
final class HomeSlip {
    static final int W = PaperPiece.WINGS_SLIP.width, H = PaperPiece.WINGS_SLIP.height;
    /** Where its top is under the middle of the board. */
    static final int TOP = 94;
    static final int[] HOUSE = {8, 3, 16, 12}, SET = {77, 3, 78, 12}, SCALE = {52, 15, 68, 12};
    private static final int FROM = 56, LONG = 60, WORDS = 28, END = W - 12;
    private static final int INK = PaperArt.INK & 0xffffff, MUTED = PaperArt.MUTED & 0xffffff, RED = PaperArt.RED & 0xffffff, PALE = 0xa8967e, CREAM = 0xf3e6c8, LIT = 0xbb3a34, SHADE = 0xceb990;
    private static final String[] ROOF = {"....#....", "...###...", "..#####..", ".#######.", "#########", ".#######.", ".###.###.", ".###.###."};

    private final CreatureMount mob;
    /** The house was clicked, and the button is out. */
    private boolean asks, drags;
    /** The mark it was last set to here, until the server has said the same. */
    private int mark = -1;

    HomeSlip(CreatureMount mob) { this.mob = mob; }

    static boolean over(int[] r, double x, double y) { return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]; }
    static boolean on(double x, double y) { return x >= 0 && x < W && y >= 0 && y < H; }
    /** The mark of the scale nearest to a column of the slip. */
    static int mark(double x) { return WyvernHome.clamp((int) Math.round((x - FROM) / LONG * (WyvernHome.MARKS - 1))); }
    static int knob(int mark) { return FROM + Math.round(LONG * mark / (float) (WyvernHome.MARKS - 1)); }
    private int mark() {
        if (mark == mob.range()) mark = -1;
        return mark < 0 ? mob.range() : mark;
    }
    private boolean set(int to) {
        if (to == mark()) return false;
        mark = to;
        PacketDistributor.sendToServer(new WyvernHomePayload(mob.getId(), to));
        return true;
    }

    /** The mouse from the slip's own corner. True when something came of it. */
    boolean clicked(double x, double y) {
        if (!mob.settled()) asks = false;
        if (asks && over(SET, x, y)) {
            PacketDistributor.sendToServer(new WyvernHomePayload(mob.getId(), WyvernHomePayload.HERE));
            asks = false;
            return true;
        }
        if (over(HOUSE, x, y)) {
            if (!mob.settled()) return false;
            asks = !asks;
            return true;
        }
        if (!over(SCALE, x, y)) return false;
        drags = true;
        return set(mark(x));
    }
    /** It has a home it can go to from here, and is not there. */
    private boolean sends() {
        var home = mob.home();
        return !asks && home != null && home.dimension().equals(mob.level().dimension()) && Math.hypot(home.pos().getX() + .5 - mob.getX(), home.pos().getZ() + .5 - mob.getZ()) > 12;
    }
    /** The button that sends it there was clicked. */
    boolean sent(double x, double y) {
        if (!sends() || !over(SET, x, y)) return false;
        PacketDistributor.sendToServer(WyvernCallPayload.home(mob.getUUID()));
        return true;
    }
    boolean dragged(double x) { return drags && set(mark(x)); }
    void released() { drags = false; }
    boolean scrolled(double by) { return by != 0 && set(WyvernHome.clamp(mark() + (by > 0 ? 1 : -1))); }

    /** How far its home is, as it is written on the slip. */
    private String far() {
        var home = mob.home();
        if (home == null) return "None yet";
        if (!home.dimension().equals(mob.level().dimension())) return "In another dimension";
        double away = Math.hypot(home.pos().getX() + .5 - mob.getX(), home.pos().getZ() + .5 - mob.getZ());
        return away < 3 ? "Here" : Measure.distance(away) + " away";
    }

    void draw(GuiGraphics g, Font font, double x, double y, float shown) {
        int opacity = Math.round(255 * shown);
        if (opacity < 8) return;
        boolean still = mob.settled();
        if (!still) asks = false;
        var paper = PaperPiece.WINGS_SLIP;
        if (paper.present()) MountHud.shadow(g, paper.texture, 2, 3, W, H, .3F * shown);
        paper.draw(g, 0, 0, 0, shown);
        RenderSystem.enableBlend();
        boolean house = over(HOUSE, x, y);
        if (still && (house || asks)) box(g, HOUSE[0], HOUSE[1], HOUSE[2], HOUSE[3], SHADE, opacity * 3 / 4);
        for (int row = 0; row < ROOF.length; row++) for (int at = 0; at < ROOF[row].length(); at++) if (ROOF[row].charAt(at) == '#') box(g, HOUSE[0] + 4 + at, HOUSE[1] + 2 + row, 1, 1, still ? RED : PALE, opacity);
        write(g, font, "Home", WORDS, 13, 13, false, INK, opacity);
        if (asks) {
            button(g, font, "Set Home Here", SET, over(SET, x, y), opacity);
        } else if (sends() && over(SET, x, y)) button(g, font, "Send Home", SET, true, opacity);
        else right(g, font, far(), 13, 11, true, MUTED, opacity);
        int mark = mark(), knob = knob(mark);
        write(g, font, "Range", WORDS, 24, 10, true, MUTED, opacity);
        box(g, FROM, 21, LONG, 1, Paper.LINE & 0xffffff, opacity);
        box(g, FROM, 21, knob - FROM, 1, RED, opacity);
        box(g, knob - 1, 18, 3, 7, RED, opacity);
        box(g, knob, 19, 1, 5, CREAM, opacity);
        right(g, font, Measure.distance(WyvernHome.reach(mark, mob.individuality())), 24, 11, false, RED, opacity);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    static void button(GuiGraphics g, Font font, String said, int[] at, boolean lit, int opacity) {
        int l = at[0], t = at[1], w = at[2], h = at[3];
        box(g, l + 1, t, w - 2, h, RED, opacity);
        box(g, l, t + 1, w, h - 2, RED, opacity);
        if (lit) box(g, l + 1, t + 1, w - 2, h - 2, LIT, opacity);
        Component word = MountHud.styled(said, MountHud.ROMAN);
        MountHud.write(g, font, word, l + (w - font.width(word) * 11F / 16) / 2, t + (h + 8) / 2, 11, opacity, CREAM);
    }
    private static void box(GuiGraphics g, int x, int y, int w, int h, int rgb, int opacity) { g.fill(x, y, x + w, y + h, Mth.clamp(opacity, 0, 255) << 24 | rgb); }
    private static void write(GuiGraphics g, Font font, String text, float x, int baseline, float size, boolean italic, int ink, int opacity) {
        MountHud.write(g, font, MountHud.styled(text, italic ? MountHud.ITALIC : MountHud.ROMAN), x, baseline, size, opacity, ink);
    }
    private static void right(GuiGraphics g, Font font, String text, int baseline, float size, boolean italic, int ink, int opacity) {
        Component word = MountHud.styled(text, italic ? MountHud.ITALIC : MountHud.ROMAN);
        MountHud.write(g, font, word, END - font.width(word) * size / 16, baseline, size, opacity, ink);
    }
}
