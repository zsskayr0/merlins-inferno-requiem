package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.client.grimmorium.CircleSeal;
import dev.zsskayr.merlins_inferno.client.grimmorium.Known;
import dev.zsskayr.merlins_inferno.client.grimmorium.Unread;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/**
 * A chapter's index as pieces: each category under its heading, its entries as icons in a grid. The core materials stand
 * apart, one row per Circle with each road's material named beside its icon, so they never mix with the rest. What is
 * not known yet is drawn in pencil; what a closed Circle keeps is left out, a seal saying until when.
 */
public final class IndexPieces {
    private static final int CELL = 22, CORE_W = 84, DOT = 0xffd0443c, FADED = 0xffb4a794;

    private IndexPieces() {}

    public static List<Piece> of(Map<String, List<Entry>> groups, Predicate<Entry> chosen) {
        List<Piece> pieces = new ArrayList<>();
        groups.forEach((category, all) -> {
            List<Entry> listed = all.stream().filter(e -> Known.listed(e) && chosen.test(e)).toList();
            List<Entry> open = listed.stream().filter(e -> !Known.sealed(e)).toList();
            int sealedFrom = listed.stream().filter(Known::sealed).mapToInt(Entry::circle).min().orElse(0);
            if (open.isEmpty() && sealedFrom == 0) return;
            pieces.add(EntryPieces.heading(I18n.get("gui.merlins_inferno.grimmorium.category." + category)));
            if (category.equals("core_materials")) core(open, pieces);
            else grid(open, pieces);
            if (sealedFrom > 0) pieces.add(sealed(sealedFrom));
            pieces.add(Piece.gap(4));
        });
        return pieces;
    }

    private static void grid(List<Entry> entries, List<Piece> pieces) {
        int perRow = Piece.WIDTH / CELL;
        for (int start = 0; start < entries.size(); start += perRow) {
            List<Entry> row = entries.subList(start, Math.min(entries.size(), start + perRow));
            pieces.add(new Piece() {
                @Override public int height() { return CELL; }
                @Override public void draw(PaperArt a, int x, int y, Hover hover) {
                    for (int k = 0; k < row.size(); k++) cell(a, row.get(k), x + k * CELL, y, 16, hover);
                }
            });
        }
    }

    private static void core(List<Entry> entries, List<Piece> pieces) {
        for (int circle = 1; circle <= 3; circle++) {
            int c = circle;
            List<Entry> row = entries.stream().filter(e -> e.circle() == c).toList();
            if (row.isEmpty()) continue;
            pieces.add(new Piece() {
                @Override public int height() { return 29; }
                @Override public void draw(PaperArt a, int x, int y, Hover hover) {
                    CircleSeal.small(a, x + 9, y + 11, c, RED);
                    for (int k = 0; k < row.size() && k < 3; k++) {
                        Entry e = row.get(k);
                        boolean known = Known.found(e);
                        int at = x + 29 + k * CORE_W;
                        Pen.slot(a, at, y, 22, known ? MUTED : Pen.PENCIL);
                        cell(a, e, at + 1, y + 1, 20, hover);
                        if (!e.route().isEmpty()) Seals.emblem(a, e.route(), at + 31, y + 4, 9, known ? Seals.ink(e.route()) : FADED);
                        a.text(known ? I18n.get(e.titleKey()) : "?", at + 26, y + 10, 11, known ? INK : Pen.PENCIL, false, CORE_W - 30);
                    }
                }
            });
        }
    }

    /** "Sealed until the Second Circle", under its seal in pencil. */
    private static Piece sealed(int circle) {
        return new Piece() {
            @Override public int height() { return 18; }
            @Override public void draw(PaperArt a, int x, int y, Hover hover) {
                CircleSeal.small(a, x + 9, y + 6, circle, Pen.PENCIL);
                a.text(I18n.get("gui.merlins_inferno.grimmorium.sealed_until", I18n.get("gui.merlins_inferno.grimmorium.circle_of." + circle)),
                        x + 29, y + 1, 10, Pen.PENCIL, true, Piece.WIDTH - 30);
            }
        };
    }

    /** An entry's icon, in ink or in pencil, a red dot when unread, the highlighter's corners under the pointer. */
    private static void cell(PaperArt a, Entry e, int x, int y, int size, Hover hover) {
        boolean known = Known.found(e);
        var item = BuiltInRegistries.ITEM.getOptional(e.icon());
        if (item.isPresent()) {
            a.g.pose().pushPose();
            a.g.pose().translate(x + (size - 16) / 2F + 1, y + (size - 16) / 2F + 1, 0);
            if (size != 16) {
                a.g.pose().translate(8, 8, 0);
                a.g.pose().scale(size / 16F, size / 16F, 1);
                a.g.pose().translate(-8, -8, 0);
            }
            if (!known) {
                // Graphite: the item's shape alone, faint on the paper.
                a.g.flush();
                RenderSystem.setShaderColor(0, 0, 0, .37F * a.opacity);
            }
            a.g.renderItem(new ItemStack(item.get()), 0, 0);
            if (!known) {
                a.g.flush();
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
            a.g.pose().popPose();
        }
        if (Unread.unread(e)) a.g.fill(x + size - 1, y - 1, x + size + 2, y + 2, a.tint(DOT));
        if (a.over(x, y, size + 2, size + 2)) {
            PaperPiece.highlight(a.g, x - 1, y - 1, size + 4, size + 4, a.opacity);
            hover.link = e.id();
            hover.tip = known ? I18n.get(e.titleKey()) : "?";
        }
    }

    /** The filters: a Circle or a road left out hides its entries; those with neither always pass. */
    public static Predicate<Entry> filter(boolean[] circles, Map<String, Boolean> routes, boolean foundOnly) {
        return e -> (e.circle() == 0 || circles[e.circle() - 1]) && (e.route().isEmpty() || routes.getOrDefault(e.route(), true))
                && (!foundOnly || Known.found(e));
    }
}
