package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.entity.creature.ties.TiesPage.Told;
import dev.zsskayr.merlins_inferno.network.MountNewsPayload;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** A letter with what went on among a player's mounts while they were away: it comes in from the left as they join, and leaves once there was time to read it. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class MountLetter {
    static final int W = 164, HEAD = 45, FOOT = 27, TEXT = 134, LINE = 10, GAP = 3, LEFT = 8;
    private static final float IN = 420, OUT = 260;

    static final class State {
        static final float FIRST = 4000, EACH = 2200, LONGEST = 24000;
        List<String> lines = List.of();
        float out;
        private float stays;

        void hear(List<String> told) {
            lines = told;
            stays = told.isEmpty() ? 0 : Math.min(LONGEST, FIRST + EACH * told.size());
        }
        /** Gives back whether it has only now begun to come. */
        boolean update(float dt, float strength) {
            boolean show = stays > 0, comes = show && out == 0;
            stays = Math.max(0, stays - dt);
            out = strength == 0 ? show ? 1 : 0 : MountMotion.unit(out + (show ? dt / IN : -dt / OUT) / strength);
            return comes;
        }
        boolean idle() { return stays <= 0 && out <= 0; }
    }
    private static State state = new State();
    private static long then;

    private MountLetter() {}

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        MountNewsPayload.letter = lines -> state.hear(lines.stream().map(Told::sentence).map(Component::getString).toList());
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "mount_letter"), (g, delta) -> render(g));
    }
    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) { state = new State(); }

    /** The first line there is room for, all after it being shown too: the newest are the last. {@code rows}: how many each is written on. */
    static int first(int[] rows, int tall) {
        int at = rows.length;
        while (at > 0 && (tall -= LINE * rows[at - 1] + GAP) >= 0) at--;
        return Math.min(at, Math.max(0, rows.length - 1));
    }

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        // it waits for whoever has something else open
        float dt = mc.isPaused() || mc.screen != null || mc.options.hideGui ? 0 : Math.min(now - then, 250);
        then = now;
        if (mc.player == null || state.idle() || mc.options.hideGui) return;
        if (dt > 0 && state.update(dt, PaperMotion.weight())) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.05F, .8F));
        if (state.out <= 0) return;
        float opacity = MountHudConfig.OPACITY.get().floatValue();
        var a = new ProfileArt(g, mc.font, -1e4, -1e4, 1);
        int[] rows = state.lines.stream().mapToInt(line -> a.count(line, TEXT)).toArray();
        int first = first(rows, Math.max(60, g.guiHeight() - 90) - HEAD - FOOT), h = HEAD + FOOT;
        for (int i = first; i < rows.length; i++) h += LINE * rows[i] + GAP;
        int y = Math.max(6, (g.guiHeight() - h) / 5);
        g.pose().pushPose();
        g.pose().translate(-(W + LEFT + 6) * (1 - PaperMotion.out(state.out)), 0, 0);
        Paper.sheet(g, LEFT + 2, y + 3, W, h, true);
        Paper.sheet(g, LEFT, y, W, h, false);
        g.pose().translate(LEFT, y, 0);
        a.centered(Component.translatable("gui.merlins_inferno.mount_news.away").getString(), W / 2, 27, 14, INK, false, 112);
        int at = HEAD;
        for (int i = first; i < rows.length; i++) at += LINE * a.lines(state.lines.get(i), 15, at, TEXT, INK) + GAP;
        g.pose().popPose();
    }
}
