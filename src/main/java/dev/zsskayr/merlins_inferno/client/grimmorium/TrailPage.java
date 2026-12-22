package dev.zsskayr.merlins_inferno.client.grimmorium;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Trail;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Hover;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Pen;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/**
 * One Circle of the Trail, drawn down a spine in the middle of the sheet: each milestone a slot on the spine, its name
 * and hint on alternate sides. Done is in ink with a tick, the next one to do in red, the rest ahead in pencil, their
 * icons only a shape. A Circle not yet open is its seal and nothing more.
 */
final class TrailPage {
    private static final String[] NUMERALS = {"i", "ii", "iii", "iv", "v", "vi", "vii", "viii", "ix", "x", "xi", "xii"};
    private static final int TOP = 58, BOTTOM = 284, TEXT_W = 112;

    private TrailPage() {}

    private static String t(String key, Object... args) { return I18n.get("gui.merlins_inferno.grimmorium." + key, args); }

    static void draw(PaperArt a, int pageW, Trail.Circle circle, Hover hover) {
        int cx = pageW / 2;
        a.centered(t("chapter.teachings"), cx, 14, 17, INK, false, 200);
        a.centered(t("trail.title", t("trail.circle." + circle.circle())), cx, 31, 11, MUTED, true, 200);
        a.rule(13, 44, pageW - 26, 0xff8f7a64);
        if (circle.circle() > Known.circle()) {
            CircleSeal.draw(a, cx, 140, circle.circle(), 0xffb4a794);
            a.centered(t("sealed_until", t("circle_of." + circle.circle())), cx, 172, 10, MUTED, true, 220);
            return;
        }
        List<Trail.Milestone> ms = circle.milestones();
        List<Boolean> done = new ArrayList<>();
        for (Trail.Milestone m : ms) done.add(Known.met(m.done()));
        int next = Trail.reached(done);
        boolean more = circle.circle() < 3;
        int n = ms.size() + (more ? 1 : 0);
        int step = Math.min(34, (BOTTOM - TOP) / Math.max(1, n));
        for (int i = 0; i < ms.size(); i++) {
            Trail.Milestone m = ms.get(i);
            int y = TOP + i * step;
            boolean isDone = done.get(i), isNext = i == next;
            // The spine down to the next slot: ink as far as the reader has come, pencil dashes beyond.
            int to = y + step;
            if (i + 1 < ms.size() || more) {
                for (int sy = y + 19; sy < to - 1; sy++) {
                    if (!isDone && (sy / 2) % 2 == 0) continue;
                    a.g.fill(cx, sy, cx + 1, sy + 1, a.tint(isDone ? INK : Pen.PENCIL));
                }
            }
            int ink = isDone ? INK : isNext ? pulse() : Pen.PENCIL;
            Pen.slot(a, cx - 9, y, 18, isNext ? RED : isDone ? MUTED : Pen.PENCIL);
            BuiltInRegistries.ITEM.getOptional(m.icon()).ifPresent(item -> icon(a, new ItemStack(item), cx - 8, y + 1, isDone || isNext));
            if (isDone) tick(a, cx + 7, y - 4);
            boolean right = i % 2 == 0;
            String title = I18n.get(m.titleKey());
            List<String> hint = Pen.wrap(a, I18n.get(m.hintKey()), 9, true, k -> TEXT_W);
            Entry opens = m.opens() == null ? null : EntryRegistry.get(m.opens());
            boolean openable = opens != null && EntryRegistry.shown(opens) && Known.listed(opens) && !Known.sealed(opens);
            int tx = right ? cx + 15 : cx - 15;
            boolean over = a.over(right ? cx - 10 : tx - TEXT_W, y - 2, TEXT_W + 26, step - 2);
            if (over && openable) {
                hover.link = opens.id();
                ink = 0xff6e1512;
            }
            if (right) a.text(title, tx, y + 1, 12, ink, false, TEXT_W);
            else a.right(title, tx, y + 1, 12, ink, false, TEXT_W);
            for (int k = 0; k < hint.size() && k < 2; k++) {
                int color = isDone || isNext ? MUTED : Pen.PENCIL;
                if (right) a.text(hint.get(k), tx, y + 14 + k * 9, 9, color, true, TEXT_W);
                else a.right(hint.get(k), tx, y + 14 + k * 9, 9, color, true, TEXT_W);
            }
            String numeral = NUMERALS[Math.min(i, NUMERALS.length - 1)];
            if (right) a.right(numeral, cx - 15, y + 5, 10, isNext ? RED : isDone ? INK : Pen.PENCIL, true, 30);
            else a.text(numeral, cx + 15, y + 5, 10, isNext ? RED : isDone ? INK : Pen.PENCIL, true, 30);
        }
        if (more) {
            int y = TOP + ms.size() * step + 8;
            boolean open = Known.circle() > circle.circle();
            CircleSeal.small(a, cx, y, circle.circle() + 1, open ? RED : 0xffb4a794);
            a.text(t("trail.circle." + (circle.circle() + 1)), cx + 14, y - 5, 10, open ? INK : MUTED, true, 120);
        }
    }

    /** The next milestone's red, breathing a little. */
    private static int pulse() {
        float t = (float) (0.5 + 0.5 * Math.sin(Util.getMillis() / 420.0));
        return net.minecraft.util.FastColor.ARGB32.lerp(t * 0.45F, RED, 0xff6e1512);
    }

    /** An item drawn plainly, or only its shape in pencil when it lies ahead. */
    private static void icon(PaperArt a, ItemStack stack, int x, int y, boolean inked) {
        if (inked) {
            a.g.renderItem(stack, x, y);
            return;
        }
        a.g.flush();
        RenderSystem.setShaderColor(0, 0, 0, .3F * a.opacity);
        a.g.renderItem(stack, x, y);
        a.g.flush();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** A quill's tick over the slot's corner. */
    private static void tick(PaperArt a, int x, int y) {
        int c = a.tint(INK);
        for (int k = 0; k < 3; k++) a.g.fill(x + k, y + 3 + k, x + k + 1, y + 4 + k, c);
        for (int k = 0; k < 6; k++) a.g.fill(x + 3 + k, y + 5 - k, x + 4 + k, y + 6 - k, c);
    }
}
