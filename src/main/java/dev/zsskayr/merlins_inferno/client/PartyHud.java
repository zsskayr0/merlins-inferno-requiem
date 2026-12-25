package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.entity.creature.MountVitals;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.Measure;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.network.PartyPayload;
import dev.zsskayr.merlins_inferno.network.PartyPayload.Entry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * The party: the player's mounts among themselves, whatever their kind, each on a card of its own under the page of the one
 * that is ridden to command them. One that was called has the first place while it is on its way, on the card that tells of
 * that (CallNotice). While an order is being chosen, all who are near enough to hear it are there. A player in the air by
 * themselves is not of the party: they only see how far those of their wyverns are that follow or guard, each on a card as
 * that of one on its way.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class PartyHud {
    /** Cards at most; more of them are only counted. */
    static final int CARDS = 4;
    /** From one card to the next: in the saddle, and in the air, where they are lower. */
    static final int STEP = MountHud.CARD_TALL + MountHud.CARD_GAP, LOW_STEP = MountHud.CARD_H + MountHud.CARD_GAP;
    /** One as near as this is by the player's side; and the shortest way that is drawn to there; blocks. */
    private static final float BESIDE = 24, WAY = 96;

    static final class Slip {
        Entry is;
        /** How far it is out, how high it is, and what is written on it, which runs to what was last told. */
        float out, y, far, life;
        /** How far its order has taken the place of the way it came. */
        float turns = 1;
        /** The furthest it has been since it was last by the player's side, and how far the wind behind it has run. */
        private float whole = WAY;
        float blown;
        private boolean stays;
        Slip(Entry is) {
            this.is = is;
            far = is.distance();
            life = is.life();
        }
        /** The share of its way to the player that is behind it. */
        float share() { return far <= BESIDE ? 1 : 1 - (far - BESIDE) / (whole - BESIDE); }
    }
    static final class Stack {
        private static final float IN = 300, AWAY = 220, GLIDES = 260, TURNS = 450;
        /** Those that stay in their order, then those on their way out. */
        final List<Slip> slips = new ArrayList<>();
        int more;
        /** They are the lower ones, of a player in the air. */
        boolean low;

        /** {@code top}: where the first of them belongs; {@code taken}: how much of its place another card has; {@code clear}: there is room for new ones now;
         *  {@code most}: as many as there is room for; {@code came}: the one whose card is there already, from its way here. */
        void update(List<Entry> all, float top, float taken, boolean clear, boolean low, int most, UUID came, float dt, float strength) {
            if (low != this.low) { // the ones go before the others come
                if (slips.isEmpty()) this.low = low;
                else all = List.of();
            }
            int step = low ? LOW_STEP : STEP;
            most = Math.max(1, most - (taken > 0 ? 1 : 0));
            more = Math.max(0, all.size() - most);
            var next = new ArrayList<Slip>();
            boolean before = clear;
            for (int i = 0; i < Math.min(most, all.size()); i++) {
                Entry is = all.get(i);
                Slip slip = slips.stream().filter(s -> s.is.id().equals(is.id())).findFirst().orElse(null);
                float y = top + (i + taken) * step;
                if (slip == null) {
                    boolean there = is.id().equals(came);
                    if (!before && !there) continue; // one after the other
                    slip = new Slip(is);
                    slip.y = there ? top : y;
                    if (there) {
                        slip.out = 1;
                        slip.turns = 0;
                        slip.blown = CallNotice.blown();
                    }
                }
                slip.is = is;
                slip.stays = true;
                slip.y = strength == 0 || slip.out == 0 ? y : MountMotion.approach(slip.y, y, dt, GLIDES * strength);
                slip.far = strength == 0 ? is.distance() : MountMotion.approach(slip.far, is.distance(), dt, 700);
                slip.whole = slip.far <= BESIDE ? WAY : Math.max(slip.whole, slip.far);
                slip.blown = (slip.blown + dt * CallNotice.WINDS) % CallNotice.EVERY;
                slip.life = MountMotion.approach(slip.life, is.life(), dt, 180);
                slip.turns = strength == 0 ? 1 : MountMotion.unit(slip.turns + dt / TURNS / strength);
                slip.out = strength == 0 ? 1 : MountMotion.unit(slip.out + dt / IN / strength);
                before &= slip.out > .3F;
                next.add(slip);
            }
            for (Slip slip : slips) if (!next.contains(slip)) {
                slip.stays = false;
                slip.out = strength == 0 ? 0 : MountMotion.unit(slip.out - dt / AWAY / strength);
                if (slip.out > 0) next.add(slip);
            }
            slips.clear();
            slips.addAll(next);
        }
    }

    private static Stack stack = new Stack();
    private static long then;

    private PartyHud() {}

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "party"), PartyHud::render);
        HomewardHud.layers(event);
    }
    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        stack = new Stack();
        PartyPayload.received = List.of();
    }

    /** Who has a card: those who follow or guard, those of a pack whatever they were told, and while an order is being chosen all who would hear it. */
    static List<Entry> shown(List<Entry> all, boolean choosing, UUID elsewhere) {
        return all.stream().filter(is -> !is.id().equals(elsewhere) && (is.member() || is.order() == Order.FOLLOW || is.order() == Order.GUARD || choosing && is.hears())).toList();
    }

    /** Who has one in the air: only the wyverns, and of them those that follow or guard. */
    static List<Entry> along(List<Entry> all, UUID elsewhere) {
        return all.stream().filter(is -> !is.id().equals(elsewhere) && CallKind.of(is.coat()).flies() && (is.order() == Order.FOLLOW || is.order() == Order.GUARD)).toList();
    }

    /** Where the next card belongs under these and under that of one that was called. */
    static float under(float first, boolean page) {
        long mine = stack.slips.stream().filter(slip -> slip.stays).count();
        return first + (CallNotice.room() + mine) * (page ? STEP : LOW_STEP) + (mine > 0 && stack.more > 0 ? 24 : 0);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        float dt = mc.isPaused() ? 0 : Math.min(now - then, 250);
        then = now;
        if (mc.player == null) return;
        boolean riding = mc.player.getVehicle() instanceof MountVitals, low = !riding && !mc.player.isPassenger() && !MountHud.showing() && CallNotice.aloft(mc.player);
        var all = List.<Entry>of();
        UUID came = null;
        if (MountHudConfig.ENABLED.get() && (riding || low)) {
            // one that has come goes on as one of them, on the card it came on
            came = CallNotice.arrived();
            UUID one = came;
            if (one != null && (low ? along(PartyPayload.received, null) : shown(PartyPayload.received, false, null)).stream().anyMatch(is -> is.id().equals(one))) CallNotice.giveWay();
            all = low ? along(PartyPayload.received, CallNotice.holds()) : shown(PartyPayload.received, HydeOrderWheel.packOpen(mc), CallNotice.holds());
        }
        if (all.isEmpty() && stack.slips.isEmpty()) return;
        boolean lower = stack.slips.isEmpty() ? low : stack.low; // those on their way out stay as they were
        int step = lower ? LOW_STEP : STEP;
        float first = CallNotice.top(mc.player, !lower);
        double gui = mc.getWindow().getGuiScale();
        var layout = CallNotice.layout(mc, lower ? 94 : MountHud.inset(mc));
        int pixels = layout.pixels(), place = layout.left() + (lower ? CallNotice.ASIDE : MountHud.CARD_X) * pixels, top = MountHud.topClearOfChat(mc, layout, gui);
        int most = Math.clamp(((mc.getWindow().getHeight() - top) / pixels - (int) first) / step, 1, CARDS);
        stack.update(all, first, CallNotice.room(), low || MountHud.settled(), low, most, came, dt, MountHudConfig.MOTION.get().floatValue());
        if (mc.options.hideGui) return;
        float alpha = MountHudConfig.OPACITY.get().floatValue(), last = 0, in = 0;
        for (int i = stack.slips.size() - 1; i >= 0; i--) {
            Slip slip = stack.slips.get(i);
            float out = PaperMotion.out(slip.out);
            int left = place - Math.round((1 - out) * (place + (MountHud.CARD_W + 4) * pixels));
            CallNotice.at(g, gui, pixels, left, top + Math.round(slip.y * pixels), () -> {
                if (lower) coming(g, mc, slip, pixels, alpha);
                else card(g, mc, slip, left, pixels, alpha);
            });
            if (slip.stays && slip.y >= last) {
                last = slip.y;
                in = out;
            }
        }
        if (stack.more > 0 && in > 0) {
            float shown = in;
            CallNotice.at(g, gui, pixels, place, top + Math.round((last + step) * pixels), () ->
                    MountHud.label(g, mc.font, MountHud.styled("+" + stack.more, MountHud.ITALIC), 48, 10, 12, Math.round(alpha * shown * 180)));
        }
    }

    /** The card of one on its way, for as long as it goes along. */
    private static void coming(GuiGraphics g, Minecraft mc, Slip slip, int pixels, float alpha) {
        Entry is = slip.is;
        int opacity = Math.round(alpha * 255);
        CallNotice.sheet(g, false, CallNotice.torn(is.id()), alpha);
        CallNotice.banner(g, is.coat(), false, alpha);
        if (opacity < 8) return;
        CallNotice.words(g, mc.font, is.name(), is.coat(), slip.far, opacity);
        CallNotice.way(g, is.coat(), slip.share(), slip.blown, false, MountHud.DISMOUNT_ICON, pixels, alpha);
    }
    /** As the card of one on its way, with what it is at in the place of that; faded while it is too far off to hear. */
    private static void card(GuiGraphics g, Minecraft mc, Slip slip, int left, int pixels, float alpha) {
        Entry is = slip.is;
        float seen = alpha * (is.hears() ? 1 : .6F);
        CallNotice.sheet(g, true, CallNotice.torn(is.id()), seen);
        CallNotice.banner(g, is.coat(), false, seen);
        int opacity = Math.round(alpha * 255), faded = Math.round(seen * 255);
        if (opacity < 8) return;
        var far = MountHud.styled(Measure.distance(slip.far), MountHud.ITALIC);
        float end = CallNotice.END - mc.font.width(far) * 11F / 16;
        MountHud.write(g, mc.font, far, end, 14, 11, opacity, is.hears() ? CallNotice.MUTED : CallNotice.RED);
        CallNotice.name(g, mc.font, CallNotice.called(is.name(), is.coat()), MountHud.ROMAN, CallNotice.WORDS, 14, 14, end - 5 - CallNotice.WORDS, faded, CallNotice.INK);
        CallNotice.life(g, mc.font, slip.life, is.most(), faded, seen);
        CallNotice.over(mc, left, pixels, slip.turns, () -> CallNotice.way(g, is.coat(), slip.share(), slip.blown, true, MountHud.DISMOUNT_ICON, pixels, seen), () -> CallNotice.order(g, mc.font, is.order(), is.leader(), true, seen));
    }
}
