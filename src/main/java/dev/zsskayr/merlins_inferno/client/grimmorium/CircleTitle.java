package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * The Circle's title, when it opens: a torn banner of the Grimmorium's paper drops in near the top of the screen, the
 * Circle's name shows through as its cover burns away, and the Circle's seal is stamped on its left. Then it fades. It
 * waits for the world to be on screen, so a title sent while a world is still loading is not lost behind the loading screen.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class CircleTitle {
    private static final int W = PaperPiece.BANNER.width, H = PaperPiece.BANNER.height;
    /** The seal's centre on the banner, and where the name is written beside it. */
    private static final int SEAL_X = 48, SEAL_Y = 39, TEXT_X = 84;
    private static final float WAIT_MS = 1200, DROP_MS = 380, APPEAR_AT = 250, APPEAR_MS = 1000, STAMP_AT = 1000,
            STAMP_FRAME_MS = 55, HOLD_MS = 4200, FADE_MS = 900;

    private static int circle;
    /** When the world was first seen with the title waiting, and when the title began; -1 for neither. */
    private static long seenAt = -1, shownAt = -1;

    private CircleTitle() {}

    /** Puts the Circle's title up as soon as the world is on screen. */
    public static void show(int opened) {
        circle = opened;
        seenAt = -1;
        shownAt = -1;
        pending = true;
    }

    private static boolean pending;

    @SubscribeEvent static void layer(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.TITLE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "circle_title"), CircleTitle::render);
    }

    /** Words in the small italics, broken into lines no wider than {@code width}. */
    private static java.util.List<String> wrap(PaperArt a, String text, int width) {
        var lines = new java.util.ArrayList<String>();
        String line = "";
        for (String word : text.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && a.width(longer, 10, true) > width) {
                lines.add(line);
                line = word;
            } else line = longer;
        }
        if (!line.isEmpty()) lines.add(line);
        return lines;
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        if (pending) {
            if (mc.player == null || mc.level == null || mc.screen != null) return;
            if (seenAt < 0) seenAt = now;
            if (now - seenAt < WAIT_MS) return;
            pending = false;
            shownAt = now;
        }
        if (shownAt < 0) return;
        float weight = PaperMotion.weight(), still = Math.max(.0001F, weight);
        float age = now - shownAt, total = HOLD_MS + FADE_MS * still;
        if (age > total) {
            shownAt = -1;
            return;
        }
        float opacity = weight == 0 ? (age > HOLD_MS ? 0 : 1) : PaperMotion.unit((total - age) / (FADE_MS * still));
        if (opacity <= .01F) return;
        float drop = weight == 0 ? 1 : PaperMotion.out(PaperMotion.unit(age / (DROP_MS * still)));
        int sw = g.guiWidth(), x = (sw - W) / 2, y = Math.max(16, g.guiHeight() / 8);
        g.pose().pushPose();
        g.pose().translate(x, y - (1 - drop) * (y + H + 10), 0);
        PaperPiece.BANNER_BACK.draw(g, -2, -3, 0, opacity);
        PaperPiece.BANNER.draw(g, 0, 0, 0, opacity);
        var a = new PaperArt(g, mc.font, -1, -1, opacity);
        int cx = TEXT_X + (W - 16 - TEXT_X) / 2, room = W - 16 - TEXT_X;
        // The name and its line under it sit together in the banner's middle, a little lower when the line runs to two.
        var lines = wrap(a, Component.translatable("screen.merlins_inferno.circle.subtitle." + circle).getString(), room);
        int top = lines.size() > 1 ? 20 : 26;
        a.centered(Component.translatable("screen.merlins_inferno.circle.title." + circle).getString(), cx, top, 20, PaperArt.RED, false, room);
        for (int i = 0; i < lines.size(); i++) a.centered(lines.get(i), cx, top + 19 + i * 10, 10, PaperArt.MUTED, true, room);
        // The writing shows through as a cover of the same paper burns off it.
        int cover = weight == 0 ? PaperPiece.APPEAR.frames : (int) ((age - APPEAR_AT * still) / (APPEAR_MS * still) * PaperPiece.APPEAR.frames);
        if (cover < PaperPiece.APPEAR.frames)
            PaperPiece.APPEAR.draw(g, TEXT_X - 6, 10, W - 10 - TEXT_X, H - 20, Math.max(0, cover), opacity);
        // Then the seal is stamped beside it, the stamp coming down and lifting away.
        int frame = weight == 0 ? PaperPiece.STAMP.frames : (int) ((age - STAMP_AT * still) / (STAMP_FRAME_MS * still));
        if (frame >= PaperPiece.STAMP_STRIKE || !PaperPiece.STAMP.present() && frame >= 0) CircleSeal.draw(a, SEAL_X, SEAL_Y, circle, PaperArt.RED);
        if (frame >= 0 && frame < PaperPiece.STAMP.frames) PaperPiece.STAMP.draw(g, SEAL_X - 62, SEAL_Y - 30, frame, opacity);
        g.pose().popPose();
    }
}
