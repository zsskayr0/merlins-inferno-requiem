package dev.zsskayr.merlins_inferno.client.grimmorium;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * A small slip cut from the banner, its two ends kept, saying the Grimmorium noted something. What arrives while one is
 * up is added to it rather than stacked under it.
 */
final class GrimmoriumToast implements Toast {
    private static final int W = 140, H = 44, SHOWN_MS = 5000;
    private final List<Entry> entries = new ArrayList<>();
    private long changed = -1;

    static void noted(List<Entry> found) {
        if (!GrimmoriumClientConfig.notices()) return;
        var mc = Minecraft.getInstance();
        var toasts = mc.getToasts();
        GrimmoriumToast up = toasts.getToast(GrimmoriumToast.class, NO_TOKEN);
        if (up == null) {
            up = new GrimmoriumToast();
            toasts.addToast(up);
        }
        up.entries.addAll(found);
        up.changed = -1;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_WORK_CARTOGRAPHER, 1.1F, 0.6F));
    }

    @Override public int width() { return W; }

    @Override public int height() { return H; }

    @Override public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
        if (changed < 0) changed = time;
        slip(g);
        var a = new PaperArt(g, Minecraft.getInstance().font, -1, -1, 1);
        g.renderItem(new ItemStack(ModItems.GRIMMORIUM.get()), 12, 14);
        a.text(I18n.get("gui.merlins_inferno.grimmorium.noted"), 34, 11, 10, MUTED, true, W - 40);
        Entry last = entries.getLast();
        String title = I18n.get(last.titleKey());
        if (entries.size() > 1) title = I18n.get("gui.merlins_inferno.grimmorium.noted.more", title, entries.size() - 1);
        a.text(title, 34, 22, 12, INK, false, W - 40);
        return time - changed < SHOWN_MS * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.SHOW : Visibility.HIDE;
    }

    /** The banner's four corners, each a quarter of the slip. */
    private static void slip(GuiGraphics g) {
        var banner = PaperPiece.BANNER;
        if (!banner.present()) {
            g.fill(0, 0, W, H, 0xff000000 | Paper.SHEET);
            return;
        }
        int[][] cols = {{0, 70}, {230, 300}}, rows = {{0, 22}, {56, 78}};
        int x = 0;
        for (int[] c : cols) {
            int y = 0;
            for (int[] r : rows) {
                g.blit(banner.texture, x, y, c[0], r[0], c[1] - c[0], r[1] - r[0], banner.width, banner.height);
                y += r[1] - r[0];
            }
            x += c[1] - c[0];
        }
    }
}
