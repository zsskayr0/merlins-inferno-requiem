package dev.zsskayr.merlins_inferno.client.grimmorium;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.client.grimmorium.content.Cosmology;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Requirement;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Hover;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Pen;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;

/**
 * The Atlas's first page: the world drawn as three floors, El'ysium's islands in the sky, the Evergarden's hills in the
 * middle, and the Oblivion hanging upside down from the Evergarden's underside, each beside the vanilla world it answers
 * to. A floor is in pencil until visited and
 * in ink after; one whose Circle has not opened is pencil under its seal. Visited places are named on it, the ones with
 * a page underlined in red; portals rise from it as red dashes. Clicking a floor opens its page.
 */
final class CosmologyPage {
    private static final int L = 22, R = 274;
    /** Each floor's band: its top and height, from the sky down. */
    private static final int[][] BANDS = {{50, 80}, {136, 70}, {206, 82}};
    /** How far the upside-down Oblivion hangs below the seam it shares with the Evergarden. */
    private static final int DEPTH = 46;
    private static final int LINK = 0xff6e1512;

    private CosmologyPage() {}

    private static String t(String key, Object... args) { return I18n.get("gui.merlins_inferno.grimmorium." + key, args); }

    static void draw(PaperArt a, int pageW, Hover hover) {
        int cx = pageW / 2;
        a.centered(t("chapter.atlas"), cx, 14, 17, INK, false, 200);
        a.centered(t("atlas.subtitle"), cx, 31, 11, MUTED, true, 220);
        a.rule(13, 44, pageW - 26, 0xff8f7a64);
        List<Cosmology.Floor> floors = EntryRegistry.cosmology().floors();
        var level = Minecraft.getInstance().level;
        ResourceLocation here = level == null ? null : level.dimension().location();
        for (int i = 0; i < floors.size() && i < BANDS.length; i++) floor(a, floors.get(i), BANDS[i][0], BANDS[i][1], here, hover);

        int found = 0, all = 0;
        for (List<Entry> group : EntryRegistry.index(Entry.Chapter.ATLAS).values())
            for (Entry e : group) {
                if (!Known.listed(e)) continue;
                all++;
                if (Known.found(e)) found++;
            }
        a.rule(13, 290, pageW - 26, 0x66a89a86);
        a.text(t("atlas.found", found, all), 16, 294, 9, MUTED, true, 140);
        a.right(t("atlas.click"), pageW - 16, 294, 9, MUTED, true, 140);
    }

    private static boolean openable(ResourceLocation id) {
        Entry e = id == null ? null : EntryRegistry.get(id);
        return e != null && EntryRegistry.shown(e) && Known.listed(e) && !Known.sealed(e);
    }

    private static boolean visited(Requirement.Kind kind, ResourceLocation id) {
        return Known.met(new Requirement(kind, List.of(id), 0));
    }

    private static void floor(PaperArt a, Cosmology.Floor f, int top, int h, ResourceLocation here, Hover hover) {
        boolean sealed = f.circle() > Known.circle();
        boolean visited = !sealed && visited(Requirement.Kind.DIMENSION, f.dimension());
        boolean opens = !sealed && openable(f.opens());
        int nameW = a.width(I18n.get(f.nameKey()), 14, false);
        // The Oblivion hangs head down, so its name sits under it rather than over it.
        boolean under = f.drawing().equals("pit");
        int nameY = under ? top - 2 + DEPTH + 18 : top;
        // Hovering a place link wins over the floor itself, so the places are drawn (and hovered) first.
        ResourceLocation before = hover.link;
        int ink = sealed ? 0xffc9bba3 : visited ? INK : Pen.PENCIL;
        switch (f.drawing()) {
            case "isles" -> isles(a, top, h, ink);
            case "hills" -> hills(a, top, h, ink, 16 + nameW + 8);
            default -> pit(a, top, h, ink);
        }
        if (!sealed) {
            for (Cosmology.Place p : f.places()) {
                if (!visited(p.kind(), p.id())) continue;
                int x = L + Math.round(p.at() * (R - L)), y = top + placeY(f.drawing(), h);
                String name = I18n.get(p.nameKey());
                int w = a.width(name, 9, true);
                boolean link = openable(p.opens());
                boolean over = link && a.over(x - w / 2 - 2, y - 2, w + 4, 12);
                if (over) hover.link = p.opens();
                int color = link ? over ? LINK : RED : INK;
                a.centered(name, x, y, 9, color, true, 120);
                if (link) a.g.fill(x - w / 2, y + 9, x - w / 2 + w, y + 10, a.tint(color));
            }
            for (Cosmology.Portal p : f.portals()) {
                int x = L + Math.round(p.at() * (R - L)), from = top + topY(f.drawing());
                int color = visited ? RED : Pen.PENCIL;
                if (under) for (int y = from + 3; y < from + 15; y += 4) a.g.fill(x, y, x + 1, y + 2, a.tint(color));
                else for (int y = from - 2; y > from - 20; y -= 4) a.g.fill(x, y - 2, x + 1, y, a.tint(color));
                String name = I18n.get(p.nameKey());
                int labelY = under ? from + 4 : from - 21;
                boolean link = openable(p.opens());
                boolean over = link && a.over(x, labelY - 1, a.width(name, 9, true) + 8, 12);
                if (over) hover.link = p.opens();
                a.text(name, x + 5, labelY, 9, over ? LINK : color, true, 140);
            }
        }
        boolean overFloor = hover.link == before && opens && a.over(L - 6, top, R - L + 12, h);
        if (overFloor) hover.link = f.opens();
        a.text(I18n.get(f.nameKey()), 16, nameY, 14, overFloor ? LINK : sealed ? 0xffb4a794 : visited ? INK : Pen.PENCIL, false, 160);
        if (sealed) CircleSeal.small(a, 16 + nameW + 12, nameY + 6, f.circle(), 0xffb4a794);
        else if (f.dimension().equals(here)) {
            cross(a, 16 + nameW + 8, nameY + 6);
            a.text(t("atlas.here"), 16 + nameW + 14, nameY + 2, 8, RED, true, 80);
        }
        boolean besideHere = f.beside().equals(here);
        a.right(I18n.get(f.besideKey()), R, nameY + 2, 9, besideHere ? RED : 0xffc9bba3, true, 80);
        if (besideHere) cross(a, R - a.width(I18n.get(f.besideKey()), 9, true) - 7, nameY + 6);
    }

    /** Where a floor's places are written, down from its band's top. */
    private static int placeY(String drawing, int h) {
        return switch (drawing) {
            case "isles" -> h - 14;
            case "hills" -> 46;
            default -> 24;
        };
    }

    /** Where a floor's ground begins, for its portals to rise from (or, for the Oblivion, hang from). */
    private static int topY(String drawing) {
        return switch (drawing) {
            case "isles" -> 30;
            case "hills" -> 20;
            default -> DEPTH;
        };
    }

    // ---- the drawings, in single-pixel strokes

    private static void line(PaperArt a, int x0, int y0, int x1, int y1, int color) {
        int c = a.tint(color), dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0), sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, err = dx + dy;
        while (true) {
            a.g.fill(x0, y0, x0 + 1, y0 + 1, c);
            if (x0 == x1 && y0 == y1) return;
            int e2 = 2 * err;
            if (e2 >= dy) { err += dy; x0 += sx; }
            if (e2 <= dx) { err += dx; y0 += sy; }
        }
    }

    private static int faint(int color) { return (color & 0xffffff) | 0x70 << 24; }

    private static void cross(PaperArt a, int x, int y) {
        line(a, x - 2, y - 2, x + 2, y + 2, RED);
        line(a, x - 2, y + 2, x + 2, y - 2, RED);
    }

    /** Islands hanging in the sky, trees on their backs, a few clouds between. */
    private static void isles(PaperArt a, int top, int h, int ink) {
        float[][] isles = {{.30F, 26, 66, 3}, {.56F, 16, 48, 2}, {.44F, 50, 30, 1}, {.82F, 36, 74, 3}};
        for (float[] i : isles) {
            int cx = L + Math.round(i[0] * (R - L)), y = top + (int) i[1], half = (int) i[2] / 2;
            line(a, cx - half, y, cx + half, y, ink);
            line(a, cx - half, y, cx - 2, y + Math.round(half * .7F), ink);
            line(a, cx + half, y, cx + 2, y + Math.round(half * .7F), ink);
            int trees = (int) i[3];
            for (int k = 0; k < trees; k++) {
                int tx = cx - half + Math.round((k + 1) * 2F * half / (trees + 1));
                line(a, tx, y - 1, tx, y - 6, ink);
                ring(a, tx, y - 9, ink);
            }
        }
        cloud(a, L + 8, top + 18, ink);
        cloud(a, R - 46, top + 6, ink);
        cloud(a, L + Math.round(.66F * (R - L)), top + 58, ink);
    }

    private static void ring(PaperArt a, int cx, int cy, int ink) {
        int c = a.tint(ink);
        a.g.fill(cx - 1, cy - 3, cx + 2, cy - 2, c);
        a.g.fill(cx - 1, cy + 2, cx + 2, cy + 3, c);
        a.g.fill(cx - 3, cy - 1, cx - 2, cy + 2, c);
        a.g.fill(cx + 2, cy - 1, cx + 3, cy + 2, c);
        a.g.fill(cx - 2, cy - 2, cx - 1, cy - 1, c);
        a.g.fill(cx + 1, cy - 2, cx + 2, cy - 1, c);
        a.g.fill(cx - 2, cy + 1, cx - 1, cy + 2, c);
        a.g.fill(cx + 1, cy + 1, cx + 2, cy + 2, c);
    }

    private static void cloud(PaperArt a, int x, int y, int ink) {
        int c = faint(ink);
        for (int k = 0; k < 3; k++) {
            int cx = x + k * 9;
            for (int d = -4; d <= 4; d++) {
                int dy = (int) Math.round(Math.sqrt(16 - d * d));
                a.g.fill(cx + d, y - dy, cx + d + 1, y - dy + 1, a.tint(c));
            }
        }
    }

    private static int ground(int x, int top) {
        return top + 22 + (int) Math.round(5 * Math.sin(x * .045) + 3 * Math.sin(x * .11 + 1));
    }

    /** Rolling hills with pines along the crest, the earth hatched beneath. */
    private static void hills(PaperArt a, int top, int h, int ink, int clearOfName) {
        int bottom = top + h - 2;
        for (int x = L; x < R; x += 2) line(a, x, ground(x, top), x + 2, ground(x + 2, top), ink);
        line(a, L, ground(L, top), L + 6, bottom, ink);
        line(a, R, ground(R, top), R - 6, bottom, ink);
        line(a, L + 6, bottom, R - 6, bottom, ink);
        for (int x = L + 18; x < R - 26; x += 24) line(a, x, top + 40, x + 12, top + 58, faint(ink));
        for (int x = L + 12; x < R - 6; x += 23) {
            int g = ground(x, top);
            if (x - 6 < clearOfName && g - 16 < top + 14) continue;
            line(a, x, g - 16, x - 5, g - 4, ink);
            line(a, x, g - 16, x + 5, g - 4, ink);
            line(a, x - 5, g - 4, x + 5, g - 4, ink);
            line(a, x, g - 4, x, g, ink);
        }
    }

    /**
     * The Oblivion, upside down: its floor is the Evergarden's underside (the seam the hills already drew), lava pooled
     * against it, dead trees hanging from it, and its ragged lip open below.
     */
    private static void pit(PaperArt a, int top, int h, int ink) {
        int seam = top - 2, lip = seam + DEPTH;
        for (int x = L; x < R; x += 3) {
            int y0 = lip + (int) Math.round(2 * Math.sin(x * .07)), y1 = lip + (int) Math.round(2 * Math.sin((x + 3) * .07));
            line(a, x, y0, x + 3, y1, ink);
        }
        line(a, L + 22, seam, L + 4, lip, ink);
        line(a, R - 22, seam, R - 4, lip, ink);
        for (float at : new float[] {.30F, .72F}) {
            int cx = L + Math.round(at * (R - L)), rx = 18;
            for (int d = -2; d <= 1; d++) {
                int w = (int) Math.round(rx * Math.sqrt(1 - (d + .5) * (d + .5) / 6.25));
                a.g.fill(cx - w, seam + 2 - d, cx + w, seam + 3 - d, a.tint(0x88c0443c));
            }
        }
        for (int x = L + 36; x < R - 30; x += 30) {
            line(a, x, seam + 1, x, seam + 20, ink);
            line(a, x, seam + 12, x - 6, seam + 20, ink);
            line(a, x, seam + 12, x + 6, seam + 20, ink);
        }
    }
}
