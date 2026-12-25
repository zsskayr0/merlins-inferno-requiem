package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.entity.creature.MountVitals;
import dev.zsskayr.merlins_inferno.network.HomewardPayload;
import dev.zsskayr.merlins_inferno.network.HomewardPayload.Entry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Those that were sent home, each on a card as that of one that was called, with its home at the end of the line. They are under all other cards, and on foot by themselves. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class HomewardHud {
    static final int CARDS = 4, STEP = MountHud.CARD_H + MountHud.CARD_GAP;

    static final class Slip {
        /** Nearer than this when it is over, it has come home; blocks. And how long it is still told then. */
        private static final float NEAR = 48, LINGER = 900;
        Entry is;
        float out, y, left, share, blown;
        private float whole, lingers = LINGER;
        boolean stays;
        Slip(Entry is) {
            this.is = is;
            left = whole = is.left();
        }
        private void goes(float to, float dt, float strength) {
            left = strength == 0 ? to : MountMotion.approach(left, to, dt, 700);
            share = whole < 1 ? 1 : 1 - left / whole;
            blown = (blown + dt * CallNotice.WINDS) % CallNotice.EVERY;
        }
    }
    static final class Stack {
        private static final float IN = 300, AWAY = 220, GLIDES = 260;
        final List<Slip> slips = new ArrayList<>();
        int more;

        /** {@code top}: where the first of them belongs; {@code clear}: there is room for new ones now; {@code most}: as many as fit. */
        void update(List<Entry> all, float top, boolean clear, int most, float dt, float strength) {
            for (Slip slip : slips) {
                Entry now = all.stream().filter(is -> is.id().equals(slip.is.id())).findFirst().orElse(null);
                if (now != null) {
                    // what is counted once it is out of sight may be a little behind what was seen
                    slip.is = now.left() > slip.is.left() && now.left() < slip.is.left() + Slip.NEAR ? new Entry(now.id(), now.name(), now.coat(), slip.is.left()) : now;
                    slip.whole = Math.max(slip.whole, slip.is.left());
                    slip.lingers = Slip.LINGER;
                    slip.stays = true;
                    slip.goes(slip.is.left(), dt, strength);
                } else {
                    boolean there = slip.is.left() < Slip.NEAR;
                    slip.lingers -= dt;
                    slip.stays = there && slip.lingers > 0;
                    slip.goes(there ? 0 : slip.is.left(), there ? dt * 3 : dt, strength);
                }
            }
            for (Entry is : all) {
                if (slips.stream().anyMatch(slip -> slip.is.id().equals(is.id()))) continue;
                if (!clear || slips.stream().filter(slip -> slip.stays).count() >= most || slips.stream().anyMatch(slip -> slip.stays && slip.out < .3F)) break; // one after the other
                Slip slip = new Slip(is);
                slip.stays = true;
                slips.add(slip);
            }
            int at = 0;
            for (Slip slip : slips) {
                boolean shows = slip.stays && at < most;
                if (shows) {
                    float y = top + at++ * STEP;
                    slip.y = strength == 0 || slip.out == 0 ? y : MountMotion.approach(slip.y, y, dt, GLIDES * strength);
                }
                slip.stays = shows;
                slip.out = strength == 0 ? shows ? 1 : 0 : MountMotion.unit(slip.out + (shows ? dt / IN : -dt / AWAY) / strength);
            }
            slips.removeIf(slip -> !slip.stays && slip.out <= 0);
            more = (int) all.stream().filter(is -> slips.stream().noneMatch(slip -> slip.stays && slip.is.id().equals(is.id()))).count();
        }
    }

    private static Stack stack = new Stack();
    private static long then;

    private HomewardHud() {}

    /** Called by the party's, once that one is there: nothing says whose turn at the event comes first. */
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "party"), ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "homeward"), HomewardHud::render);
    }
    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        stack = new Stack();
        HomewardPayload.received = List.of();
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        float dt = mc.isPaused() ? 0 : Math.min(now - then, 250);
        then = now;
        if (mc.player == null) return;
        var all = MountHudConfig.ENABLED.get() ? HomewardPayload.received : List.<Entry>of();
        if (all.isEmpty() && stack.slips.isEmpty()) return;
        boolean riding = mc.player.getVehicle() instanceof MountVitals, page = riding || MountHud.showing();
        double gui = mc.getWindow().getGuiScale();
        var layout = CallNotice.layout(mc, page ? MountHud.inset(mc) : 94);
        int pixels = layout.pixels(), place = layout.left() + (page ? MountHud.CARD_X : CallNotice.ASIDE) * pixels, top = MountHud.topClearOfChat(mc, layout, gui);
        float first = PartyHud.under(CallNotice.top(mc.player, page), page);
        int most = Math.clamp((int) (((mc.getWindow().getHeight() - top) / pixels - first) / STEP), 0, CARDS);
        stack.update(all, first, !riding || MountHud.settled(), most, dt, MountHudConfig.MOTION.get().floatValue());
        if (mc.options.hideGui) return;
        float alpha = MountHudConfig.OPACITY.get().floatValue(), last = -1, in = 0;
        for (Slip slip : stack.slips) {
            float out = PaperMotion.out(slip.out);
            int left = place - Math.round((1 - out) * (place + (MountHud.CARD_W + 4) * pixels));
            CallNotice.at(g, gui, pixels, left, top + Math.round(slip.y * pixels), () -> card(g, mc, slip, pixels, alpha));
            if (slip.stays) {
                last = slip.y;
                in = out;
            }
        }
        if (stack.more > 0 && last >= 0) {
            float shown = in;
            CallNotice.at(g, gui, pixels, place, top + Math.round((last + STEP) * pixels), () ->
                    MountHud.label(g, mc.font, MountHud.styled("+" + stack.more, MountHud.ITALIC), 48, 10, 12, Math.round(alpha * shown * 180)));
        }
    }
    private static void card(GuiGraphics g, Minecraft mc, Slip slip, int pixels, float alpha) {
        Entry is = slip.is;
        int opacity = Math.round(alpha * 255);
        CallNotice.sheet(g, false, CallNotice.torn(is.id()), alpha);
        CallNotice.banner(g, is.coat(), false, alpha);
        if (opacity < 8) return;
        CallNotice.words(g, mc.font, is.name(), is.coat(), slip.left, opacity);
        CallNotice.way(g, is.coat(), slip.share, slip.blown, false, MountHud.HOME_ICON, pixels, alpha);
    }
}
