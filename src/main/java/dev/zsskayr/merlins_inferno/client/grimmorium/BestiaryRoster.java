package dev.zsskayr.merlins_inferno.client.grimmorium;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Pen;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The bestiary's other sheet, standing right of the creature as the Hyde's gear does on its profile: every creature the
 * reader may open, by kind, each by its icon, the one shown marked by the highlighter's corners, which slide to it. One
 * not yet found is only the shadow of its icon. A narrow cut of the book's own sheet, its two edges kept.
 */
final class BestiaryRoster {
    /** The sheet's width, and how far in its writing begins. */
    static final int WIDTH = 124;
    /** How much of it stands in from the window's edge when it is put away, in a narrow window. */
    static final int PEEK = 24;
    private static final int IN = 13, CELL = 24, TOP = 46;
    /** The highlighter's place as drawn, easing to the chosen cell. */
    private float hx = -1, hy = -1;
    private long lastFrame;
    private int lastHeight = 200;
    /** The creature under the pointer, as last drawn. */
    Entry over;

    private static String t(String key, Object... args) { return I18n.get("gui.merlins_inferno.grimmorium." + key, args); }

    private static int columns() { return (WIDTH - 2 * IN) / CELL; }

    /** How tall the sheet runs for these groups, at least as tall as a short sheet. */
    static int height(Map<String, List<Entry>> groups, int most) {
        int h = TOP;
        for (List<Entry> group : groups.values()) {
            if (group.isEmpty()) continue;
            h += 13 + (group.size() + columns() - 1) / columns() * CELL + 4;
        }
        return Mth.clamp(h + 16, 140, most);
    }

    /**
     * The sheet with its top left at (x, y) in the window's measure, at {@code scale}, {@code h} tall in the book's measure,
     * the creature {@code shown} marked, or none. {@code out} is how far it is drawn out in a narrow window, where only
     * its edge shows otherwise, 0 to 1; negative in a wide one, where it always stands whole.
     */
    void draw(GuiGraphics g, Font font, float x, float y, float scale, int h, Map<String, List<Entry>> groups, Entry shown,
              double mx, double my, float alpha, float out) {
        over = null;
        lastHeight = h;
        if (alpha <= .01F) return;
        long now = Util.getMillis();
        float dt = Math.min(100, now - lastFrame);
        lastFrame = now;

        // A narrow sheet: the left half of the book's sheet, then its right half, each cut where they meet.
        int sx = Math.round(x), sy = Math.round(y), sw = Math.round(WIDTH * scale), sh = Math.round(h * scale);
        // Drawn out over the stage, it throws a soft shadow on it.
        if (out > 0) for (int i = 0; i < 10; i++)
            g.fill(sx - Math.round((10 - i) * scale), sy + Math.round(6 * scale), sx - Math.round((9 - i) * scale),
                    sy + sh - Math.round(2 * scale), Math.round(9 * i * out * alpha) << 24);
        int mid = sx + sw / 2;
        g.enableScissor(sx - 20, sy - 20, mid, sy + sh + 20);
        sheet(g, x, y, scale, h, 0, alpha);
        g.disableScissor();
        g.enableScissor(mid, sy - 20, sx + sw + 20, sy + sh + 20);
        sheet(g, x, y, scale, h, WIDTH - PaperPiece.SHEET.width, alpha);
        g.disableScissor();

        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        PaperArt a = new PaperArt(g, font, (mx - x) / scale, (my - y) / scale, alpha);
        int found = 0, total = 0;
        for (List<Entry> group : groups.values())
            for (Entry e : group) {
                total++;
                if (Known.found(e)) found++;
            }
        if (out >= 0 && out < .5F) {
            edge(a, h, shown, found, total, mx >= x && my >= y && my < y + h * scale);
            hx = hy = -1;
            g.pose().popPose();
            return;
        }
        if (out >= 0) a.text("\u203a", 17, 24, 18, a.over(9, 20, 20, 20) ? 0xff6e1512 : RED, false, 20);
        a.centered(t("chapter.bestiary"), WIDTH / 2, 14, 13, INK, false, WIDTH - 2 * IN);
        a.centered(t("bestiary.recorded", found, total), WIDTH / 2, 29, 9, MUTED, true, WIDTH - 2 * IN);
        Pen.rule(a, IN, 40, WIDTH - 2 * IN);

        int cy = TOP, cols = columns(), left = (WIDTH - cols * CELL) / 2;
        float tx = -1, ty = -1;
        for (Map.Entry<String, List<Entry>> group : groups.entrySet()) {
            if (group.getValue().isEmpty()) continue;
            if (cy + 13 + CELL > h - 14) break;
            a.text(t("category." + group.getKey()), IN, cy, 9, MUTED, true, WIDTH - 2 * IN);
            cy += 13;
            List<Entry> list = group.getValue();
            for (int i = 0; i < list.size(); i++) {
                int cx = left + i % cols * CELL, ry = cy + i / cols * CELL;
                if (ry + CELL > h - 12) break;
                Entry e = list.get(i);
                boolean hovered = a.over(cx, ry, CELL, CELL);
                if (hovered) over = e;
                if (e == shown) {
                    tx = cx;
                    ty = ry;
                }
                icon(a, e, cx + 4, ry + 4 - (hovered ? 1 : 0), hovered);
            }
            cy += (list.size() + cols - 1) / cols * CELL + 4;
        }
        if (tx >= 0) {
            float k = PaperMotion.weight() == 0 || hx < 0 ? 1 : 1 - (float) Math.exp(-dt / 70);
            hx = Mth.lerp(k, hx, tx);
            hy = Mth.lerp(k, hy, ty);
            PaperPiece.highlight(g, Math.round(hx), Math.round(hy), CELL, CELL, alpha);
        } else hx = hy = -1;
        g.pose().popPose();
    }

    /** What the edge of a list put away says: that it can be drawn out, the creature shown, and how many are found. */
    private static void edge(PaperArt a, int h, Entry shown, int found, int total, boolean hovered) {
        int mid = h / 2;
        // The sheet's own frame would run through it.
        a.g.fill(7, 40, PEEK, h - 40, a.tint(Paper.SHEET));
        a.text("\u2039", 10 - (hovered ? 1 : 0), mid - 36, 18, hovered ? 0xff6e1512 : RED, false, 20);
        if (shown != null) icon(a, shown, 5, mid - 8, hovered);
        a.centered(Integer.toString(found), 13, mid + 16, 10, INK, true, 18);
        a.g.fill(8, mid + 29, 18, mid + 30, a.tint(Pen.RULE));
        a.centered(Integer.toString(total), 13, mid + 31, 10, MUTED, true, 18);
    }

    private static void sheet(GuiGraphics g, float x, float y, float scale, int h, int dx, float alpha) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        PaperPiece.SHEET.drawTall(g, dx, 0, h, alpha);
        g.pose().popPose();
    }

    /** A creature's icon; one not yet found is its shadow, faint. */
    private static void icon(PaperArt a, Entry e, int x, int y, boolean hovered) {
        var item = BuiltInRegistries.ITEM.getOptional(e.icon());
        if (item.isEmpty()) return;
        boolean found = Known.found(e);
        if (!found) {
            a.g.flush();
            RenderSystem.setShaderColor(0, 0, 0, (hovered ? .55F : .37F) * a.opacity);
        }
        a.g.renderItem(new ItemStack(item.get()), x, y);
        if (!found) {
            a.g.flush();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    /** What the pointer is over, written for the tooltip. */
    static String name(Entry e) {
        return Known.found(e) ? I18n.get(e.titleKey()) : t("unknown.title");
    }

    int lastHeight() { return lastHeight; }
}
