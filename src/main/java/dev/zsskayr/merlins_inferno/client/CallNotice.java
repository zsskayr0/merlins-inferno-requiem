package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernCloth;
import dev.zsskayr.merlins_inferno.entity.creature.MountVitals;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.entity.wyvern.Measure;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import dev.zsskayr.merlins_inferno.network.WyvernComingPayload;
import dev.zsskayr.merlins_inferno.network.WyvernComingPayload.Said;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * A mount that was called is on its way: how far it still is, and for how long. On foot, a slip of paper over the hotbar,
 * with the animal from above turned to where it is. In the saddle, on wings or in the air, a card as the pack's, with its
 * banner and the animal flying along a line to the one who called; once there, it leaves
 * its place to its card among the others' (PartyHud). A call that is not answered says why in the same place.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class CallNotice {
    enum Place { PAPER, CARD }

    static final int INK = PaperArt.INK & 0xffffff, MUTED = PaperArt.MUTED & 0xffffff, GREEN = PaperArt.GREEN & 0xffffff, RED = PaperArt.RED & 0xffffff, WIND = 0x5c8aaa;
    /** The slip's middle line, and how far its foot is over what the game writes above the hotbar. */
    private static final int MIDDLE = 14, OVER = 6;
    /** Where the card is: under the mount's page as the pack's, under the wings' slip and its banner, or with nothing over it. */
    static final int ASIDE = 4, ALONE = 8, UNDER_WINGS = 78;
    /** On the card: where its words begin and end, the line it comes along. */
    static final int WORDS = 40, END = 168, FROM = 41, TO = 153;
    /** The orders in inks dark enough for the paper; the wheel keeps its bright ones. */
    private static final int STAY = 0x96600f, WANDER = 0x2c5a80;
    /** How far down the line is on a low card and on a tall one, which has its life over that. */
    private static final int LINE = 24, LOW = 36;
    /** The streaks behind it: how far over or under the line, how much of the longest, and out of step by how much. */
    private static final float[][] STREAKS = {{-5, .55F, 7}, {-3, .85F, 0}, {3, .85F, 7}, {5, .55F, 3.5F}};
    private static final float LONGEST = 26, STREAK = 9;
    static final float EVERY = 14, WINDS = .046F;

    static final class State {
        /** How long a refusal stays, the least any call is told, how long one that is there lingers, and how long without word it is believed. */
        static final float REFUSED = 3500, LEAST = 1800, LINGER = 900, SILENCE = 5000;
        /** Nearer than this when it is over, it has come; blocks. */
        private static final float NEAR = 48;
        private static final float IN = 300, AWAY = 220, ROOM = 200;

        Place place = Place.PAPER;
        /** How far it is out, how much the pack has made room for it, and how high the card is. */
        float out, room, y;
        /** How far the wind behind it has run. */
        float blown;
        /** Its life, and all it can have of it: 0 while that is not known. */
        float life, most;
        String name = "", coat = "bone";
        /** Why it does not come, or null. */
        Said refused;
        /** Blocks left as they are shown, and the share of the way that is behind it. */
        float left, share;
        boolean coming;
        /** It is not on its way: it lies where it fell, and its life is the seconds it can still be saved in. Nothing else is told meanwhile. */
        boolean down;
        /** The refusal is about none in particular: there is no name to it. */
        boolean refusesAny;
        private UUID id;
        private String its = "", theirs = "bone";
        private float heals, told, whole, stays, heard;

        /** Whether it is what is told from now on. */
        boolean hear(WyvernComingPayload p) {
            if (p.said() == Said.COMING || p.said() == Said.DOWN) {
                boolean falls = p.said() == Said.DOWN, anew = !coming || !p.id().equals(id);
                // of two that lie there, the one with less time
                if (anew && coming && down && (!falls || p.life() >= heals)) return false;
                if (anew || falls != down) {
                    left = whole = p.left();
                    share = 0;
                    stays = LEAST;
                    life = p.life();
                }
                down = falls;
                coming = true;
                id = p.id();
                its = p.name();
                theirs = p.coat();
                told = p.left();
                most = p.most();
                heals = p.life();
                heard = 0;
                if (refused == null || stays <= 0) words();
            } else if (p.said() == Said.OVER) {
                if (!coming || !p.id().equals(id)) return false;
                coming = false;
                if (told < NEAR) share = 1;
                if (refused == null) stays = Math.max(stays, LINGER);
            } else {
                refused = p.said();
                refusesAny = p.coat().isEmpty();
                name = p.name();
                coat = p.coat();
                stays = REFUSED;
            }
            return true;
        }
        private void words() {
            refused = null;
            name = its;
            coat = theirs;
        }
        boolean wanted() { return coming || stays > 0; }

        /**
         * {@code y}: where the card belongs, {@code others}: there are others' cards to make room there, {@code clear}: there is room for it there now;
         * {@code measured}: how far it is by the animal itself, or -1.
         */
        void update(Place at, int y, boolean others, boolean clear, float measured, float dt, float strength) {
            stays = Math.max(0, stays - dt);
            blown = (blown + dt * WINDS) % EVERY;
            if (coming && (heard += dt) > SILENCE) coming = false;
            if (refused != null && stays == 0 && coming) words();
            if (measured >= 0) told = measured;
            life = MountMotion.approach(life, heals, dt, 180);
            if (coming) left = strength == 0 || told < 0 || left < 0 ? told : MountMotion.approach(left, told, dt, measured >= 0 ? 150 : 900);
            if (coming) {
                whole = Math.max(whole, left);
                share = down ? most <= 0 ? 0 : life / most : whole < 1 ? 1 : 1 - left / whole;
            }
            if (place != at && out == 0) place = at;
            boolean show = wanted() && place == at && (clear || out > 0), card = place == Place.CARD;
            // the others move down before it comes, and up again once it is gone
            boolean among = card && others && (show || out > 0);
            room = strength == 0 ? among ? 1 : 0 : MountMotion.unit(room + (among ? dt : -dt) / ROOM / strength);
            if (show && card && others && room < 1 && out == 0) show = false;
            this.y = out == 0 || strength == 0 ? y : MountMotion.approach(this.y, y, dt, 260 * strength);
            out = strength == 0 ? show ? 1 : 0 : MountMotion.unit(out + (show ? dt / IN : -dt / AWAY) / strength);
        }
    }

    private static State state = new State();
    private static long then;
    private static int entity = -1, ticks = -1;
    private static double x, z;
    private static boolean aloft;

    private CallNotice() {}

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/mount_hud/" + name + ".png");
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        WyvernComingPayload.reader = CallNotice::hear;
        event.registerAbove(VanillaGuiLayers.OVERLAY_MESSAGE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "call_notice"), CallNotice::render);
        MountNotice.layers(event);
    }
    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        state = new State();
        entity = -1;
        aloft = false;
    }
    private static void hear(WyvernComingPayload told) {
        if (!state.hear(told) || told.said().refusal()) return;
        entity = told.entity();
        if (told.said() == Said.OVER) return;
        x = told.x();
        z = told.z();
    }

    /** For the others' cards: how much of a card's room they are to leave over their own. */
    static float room() {
        float share = Math.max(state.room, state.place == Place.CARD ? state.out : 0);
        return share * share * (3 - 2 * share);
    }

    /** The one the card is about, on its way or only just there: it has no other until then. */
    static UUID holds() { return state.coming || state.stays > 0 && state.refused == null ? state.id : null; }
    /** The one that has come and still has the card, for its own among the party's to take the place of that; null for none. */
    static UUID arrived() { return state.place == Place.CARD && state.out == 1 && !state.coming && state.stays > 0 && state.refused == null ? state.id : null; }
    static float blown() { return state.blown; }
    static void giveWay() { state.stays = state.out = state.room = 0; }
    /** Where the first card belongs, under whatever is over it. */
    static float top(LocalPlayer player, boolean page) {
        boolean wings = WingsHud.out() > 0 || MountHudConfig.ENABLED.get() && player.isFallFlying() && WingsItem.usesModWings(player);
        return page ? MountHud.PACK_Y : wings ? UNDER_WINGS : ALONE;
    }

    /** In the air with nothing near under them, until they touch something: a jump does not count. As WyvernBehaviour.airborne. */
    static boolean aloft(Player player) {
        if (player.isFallFlying() || player.getAbilities().flying) return aloft = true;
        if (player.onGround() || player.isInWater() || player.isInLava() || player.onClimbable()) return aloft = false;
        if (!aloft && player.tickCount != ticks) aloft = player.level().noCollision(player, player.getBoundingBox().expandTowards(0, -5, 0));
        ticks = player.tickCount;
        return aloft;
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        long now = Util.getMillis();
        float dt = mc.isPaused() ? 0 : Math.min(now - then, 250);
        then = now;
        if (player == null) return;
        Entity mob = entity >= 0 ? player.level().getEntity(entity) : null;
        boolean hud = MountHudConfig.ENABLED.get(), riding = hud && player.getVehicle() instanceof MountVitals, page = riding || MountHud.showing();
        if (!state.wanted() && state.out == 0 && state.room == 0) return;
        Place at = player.isPassenger() || aloft(player) ? Place.CARD : Place.PAPER;
        float partial = delta.getGameTimeDeltaPartialTick(false);
        if (mob != null) {
            x = Mth.lerp(partial, mob.xo, mob.getX());
            z = Mth.lerp(partial, mob.zo, mob.getZ());
        }
        state.update(at, (int) top(player, page), hud, !riding || MountHud.settled(),
                mob == null || !state.coming ? -1 : mob.distanceTo(player), dt, MountHudConfig.MOTION.get().floatValue());
        if (state.out <= 0 || mc.options.hideGui) return;
        float alpha = MountHudConfig.OPACITY.get().floatValue();
        if (state.place == Place.PAPER) paper(g, mc, player, partial, alpha);
        else card(g, mc, page, alpha);
    }

    static MountHudLayout layout(Minecraft mc, int inset) {
        return MountHudLayout.place(mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.getWindow().getGuiScale(), MountHudConfig.SCALE.get(),
                MountHudConfig.OFFSET_X.get(), MountHudConfig.OFFSET_Y.get(), inset);
    }

    // ---- on foot

    private static void paper(GuiGraphics g, Minecraft mc, Player player, float partial, float alpha) {
        var paper = PaperPiece.WINGS_SLIP;
        int opacity = Math.round(alpha * 255);
        Font font = mc.font;
        slip(g, mc, state.out, 0, alpha, () -> {
            if (opacity < 8) return;
            if (state.refused != null) {
                Component why = why(MountHud.ITALIC);
                float size = Math.min(13, (paper.width - 24) * 16F / Math.max(1, font.width(why)));
                MountHud.write(g, font, why, (paper.width - font.width(why) * size / 16) / 2, MIDDLE + 4, size, opacity, INK);
                return;
            }
            float start = figures(g, font, paper.width - 12, MIDDLE + 4, state.down ? state.life : -1, state.left, state.coat, opacity);
            name(g, font, MountHud.ROMAN, 33, MIDDLE + 4, 14, start - 5 - 33, opacity, state.down ? RED : INK);
            RenderSystem.enableBlend();
            ink(state.down ? RED : INK, alpha);
            g.pose().translate(19, MIDDLE + .5F, 0);
            // a mark that is not from above stays upright, and a point goes round it; one in another dimension has no way to point
            if (state.left < 0) {
                g.blit(MountHud.symbol(state.coat), -8, -8, 0, 0, 15, 15, 15, 15);
                return;
            }
            if (!kind().flies()) g.blit(MountHud.symbol(state.coat), -8, -8, 0, 0, 15, 15, 15, 15);
            g.pose().mulPose(Axis.ZP.rotationDegrees(turn(x - Mth.lerp(partial, player.xo, player.getX()), z - Mth.lerp(partial, player.zo, player.getZ()), player.getViewYRot(partial))));
            if (kind().flies()) g.blit(SpeedGauge.flying(WyvernCoat.byId(state.coat).species, false), -10, -10, 0, 0, 20, 20, 20, 20);
            else {
                g.pose().scale(.58F, .58F, 1);
                int size = WyvernCloth.POINTER;
                g.blit(WyvernCloth.pointer(), -size / 2, -size / 2, 0, 0, size, size, size, size);
            }
        });
    }
    /** The slip over the hotbar, and what is on it, in the paper's own pixels; {@code raised}: how much further up it is, in those too. */
    static void slip(GuiGraphics g, Minecraft mc, float out, float raised, float alpha, Runnable draws) {
        double gui = mc.getWindow().getGuiScale();
        int pixels = layout(mc, 94).pixels(), width = mc.getWindow().getWidth(), height = mc.getWindow().getHeight();
        var paper = PaperPiece.WINGS_SLIP;
        // clear of the hearts, and of what the game has to say in its own letters
        int foot = Math.max(Math.max(mc.gui.leftHeight, mc.gui.rightHeight) + 9, 68) + OVER;
        int top = height - (int) Math.round(foot * gui) - Math.round((paper.height + raised) * pixels), left = (width - paper.width * pixels) / 2;
        top += Math.round((height - top) * (1 - PaperMotion.out(out)));
        at(g, gui, pixels, left, top, () -> {
            if (paper.present()) MountHud.shadow(g, paper.texture, 2, 3, paper.width, paper.height, .3F * alpha);
            paper.draw(g, 0, 0, 0, alpha);
            draws.run();
        });
    }
    /** How much of the place over the hotbar a call's slip has. */
    static float onFoot() { return state.place == Place.PAPER ? PaperMotion.out(state.out) : 0; }
    /** Degrees clockwise the mark, which points to the right, is turned so that it points to where the animal is: up is straight ahead. */
    static float turn(double dx, double dz, float yaw) { return Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - yaw - 90); }

    // ---- as a card of the pack

    private static void card(GuiGraphics g, Minecraft mc, boolean page, float alpha) {
        double gui = mc.getWindow().getGuiScale();
        var layout = layout(mc, page ? MountHud.inset(mc) : 94);
        int pixels = layout.pixels(), place = layout.left() + (page ? MountHud.CARD_X : ASIDE) * pixels;
        int left = place - Math.round((1 - PaperMotion.out(state.out)) * (place + (MountHud.CARD_W + 4) * pixels));
        int top = MountHud.topClearOfChat(mc, layout, gui) + Math.round(state.y * pixels), opacity = Math.round(alpha * 255);
        Font font = mc.font;
        boolean refuses = state.refused != null;
        g.pose().pushPose();
        g.pose().translate(left / gui, top / gui, 0);
        g.pose().scale((float) (pixels / gui), (float) (pixels / gui), 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            sheet(g, page, state.refused == null ? torn(state.id) : 0, alpha);
            banner(g, state.coat, refuses && state.refused != Said.LONELY, alpha);
            if (opacity < 8) return;
            if (refuses) {
                Component why = why(MountHud.ITALIC);
                float size = Math.min(11, (END - WORDS) * 16F / Math.max(1, font.width(why)));
                boolean alone = state.refusesAny || state.refused.named();
                if (!alone) name(g, font, MountHud.ROMAN, WORDS, 14, 14, END - WORDS, opacity, MUTED);
                MountHud.write(g, font, why, WORDS, (alone ? 21 : 28) + (page ? alone ? 6 : 4 : 0), size, opacity, INK);
                return;
            }
            if (state.down) {
                float start = figures(g, font, END, 14, state.life, state.left, state.coat, opacity);
                name(g, font, MountHud.ROMAN, WORDS, 14, 14, start - 5 - WORDS, opacity, RED);
                pills(g, 39, (page ? 30 : LINE) - 4, 10, state.share, alpha);
                return;
            }
            words(g, font, state.name, state.coat, state.left, opacity);
            if (page) life(g, font, state.life, state.most, opacity, alpha);
            way(g, state.coat, state.share, state.blown, page, MountHud.DISMOUNT_ICON, pixels, alpha);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }
    /** On a card: whose it is, how far it still is and for how long. */
    static void words(GuiGraphics g, Font font, String name, String coat, float left, int opacity) {
        float start = figures(g, font, END, 14, -1, left, coat, opacity);
        name(g, font, called(name, coat), MountHud.ROMAN, WORDS, 14, 14, start - 5 - WORDS, opacity, INK);
    }
    /**
     * How far it is and for how long, up to {@code end}; of one that has fallen how many seconds it still has, 0 or more, and only those when
     * it is in another dimension. Returns where they begin.
     */
    private static float figures(GuiGraphics g, Font font, float end, int y, float seconds, float left, String coat, int opacity) {
        Component time = MountHud.styled(seconds >= 0 ? Mth.ceil(seconds) + " s" : time(left, CallKind.of(coat)), MountHud.ITALIC);
        float at = end - font.width(time) * 11F / 16;
        MountHud.write(g, font, time, at, y, 11, opacity, seconds >= 0 ? RED : MUTED);
        if (left < 0) return at;
        Component far = MountHud.styled(Measure.distance(left), MountHud.ROMAN);
        float dash = at - 7, start = dash - 3 - font.width(far) * 11F / 16;
        MountHud.write(g, font, far, start, y, 11, opacity, INK);
        g.pose().pushPose();
        g.pose().translate(dash, 0, 0);
        g.fill(0, y - 4, 4, y - 3, opacity << 24 | MUTED);
        g.pose().popPose();
        return start;
    }
    /** What is drawn at a place of the window, in the paper's own pixels. */
    static void at(GuiGraphics g, double gui, int pixels, int left, int top, Runnable draws) {
        g.pose().pushPose();
        g.pose().translate(left / gui, top / gui, 0);
        g.pose().scale((float) (pixels / gui), (float) (pixels / gui), 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            draws.run();
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }
    /** Which of the two scraps of paper is this one's. */
    static int torn(UUID id) { return id == null ? 0 : id.hashCode() & 1; }
    static int height(boolean tall) { return tall ? MountHud.CARD_TALL : MountHud.CARD_H; }
    /** The scrap of paper itself; a tall one has more of its middle. */
    static void sheet(GuiGraphics g, boolean tall, int torn, float alpha) {
        RenderSystem.setShaderColor(0, 0, 0, .27F * alpha);
        sheet(g, 1, 2, tall, torn);
        RenderSystem.setShaderColor(1, 1, 1, alpha);
        sheet(g, 0, 0, tall, torn);
    }
    private static void sheet(GuiGraphics g, int x, int y, boolean tall, int torn) {
        int w = MountHud.CARD_W, h = MountHud.CARD_H, half = h / 2, from = torn * h, more = height(tall) - h;
        g.blit(MountHud.SLIP, x, y, 0, from, w, half, w, 2 * h);
        for (int i = 0; i < more; i++) g.blit(MountHud.SLIP, x, y + half + i, 0, from + half - 1, w, 1, w, 2 * h);
        g.blit(MountHud.SLIP, x, y + half + more, 0, from + half, w, half, w, 2 * h);
    }
    /** On a tall card, under its name: its life in the page's own pills, and in numbers. */
    static void life(GuiGraphics g, Font font, float life, float most, int opacity, float alpha) {
        if (most <= 0) return;
        pills(g, 39, 19, 10, life / most, alpha);
        Component all = MountHud.styled("/" + Math.round(most), MountHud.ITALIC), now = MountHud.styled(Integer.toString(Mth.ceil(life)), MountHud.ROMAN);
        float from = END - font.width(all) * 9.5F / 16;
        MountHud.write(g, font, all, from, 27, 9.5F, opacity, MUTED);
        MountHud.write(g, font, now, from - 1 - font.width(now) * 12F / 16, 27, 12, opacity, life < most * .25F ? RED : INK);
    }
    /** So many of the page's pills, this share of them full. */
    static void pills(GuiGraphics g, int x, int y, int many, float share, float alpha) {
        int w = many * 8 + 6, full = Math.round(Mth.clamp(share, 0, 1) * many * 8);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1, 1, 1, alpha);
        g.blit(MountHud.SOCKET, x, y, 0, 0, w - 3, 8, 86, 8);
        g.blit(MountHud.SOCKET, x + w - 3, y, 83, 0, 3, 8, 86, 8);
        if (full > 0) g.blit(MountHud.HEALTH, x + 3, y + 2, 0, 0, full, 4, 80, 4);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    static String doing(Order order) { return switch (order) { case FOLLOW -> "Following"; case GUARD -> "Guarding"; case STAY -> "Staying"; case WANDER -> "Wandering"; }; }
    static int tone(Order order) { return switch (order) { case FOLLOW -> GREEN; case GUARD -> RED; case STAY -> STAY; case WANDER -> WANDER; }; }
    static void icon(GuiGraphics g, Order order, int x, int y, float alpha) {
        // the sheet runs follow, guard, stay, wander
        int icon = switch (order) { case FOLLOW -> 0; case GUARD -> 1; case STAY -> 2; case WANDER -> 3; };
        ink(tone(order), alpha);
        RenderSystem.enableBlend();
        g.blit(MountHud.ORDER_ICONS, x, y, 16, 16, 24 * icon + 4, 3, 16, 16, 96, 24);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    /** What it is at, and whom it keeps to when that is not the player or the one they ride. */
    static void order(GuiGraphics g, Font font, Order order, String leader, boolean tall, float alpha) {
        int line = tall ? LOW : LINE, opacity = Math.round(alpha * 255);
        icon(g, order, 38, line - 7, alpha);
        Component doing = MountHud.styled(doing(order), MountHud.ITALIC);
        MountHud.write(g, font, doing, 56, line + 4, 11, opacity, MUTED);
        if (leader.isEmpty() || order == Order.STAY || order == Order.WANDER) return;
        float x = 60 + font.width(doing) * 11F / 16;
        MountHud.write(g, font, MountHud.fit(font, MountHud.styled(leader, MountHud.ROMAN), MountHud.ROMAN, (int) ((END - x) * 16 / 11)), x, line + 4, 11, opacity, RED);
    }
    /** The one written over the other from left to right, so far of it by now. */
    static void over(Minecraft mc, int left, int pixels, float done, Runnable old, Runnable now) {
        int seam = left + Math.round((38 + 132 * done) * pixels), width = mc.getWindow().getWidth(), height = mc.getWindow().getHeight();
        if (done < 1) within(done > 0 ? seam : 0, width, height, old);
        if (done > 0) within(0, done < 1 ? seam : width, height, now);
    }
    /** What is drawn between two columns of the window. */
    private static void within(int from, int to, int height, Runnable draws) {
        RenderSystem.enableScissor(Math.max(0, from), 0, Math.max(0, to - Math.max(0, from)), height);
        try {
            draws.run();
        } finally {
            RenderSystem.disableScissor();
        }
    }
    /** Its small banner, half of its texture in the coat's colour and half in grey for one that does not come. */
    static void banner(GuiGraphics g, String coat, boolean grey, float alpha) {
        var cloth = WyvernCloth.small(coat);
        boolean halves = CallKind.of(coat).flies();
        int sheet = halves ? 54 : 27;
        RenderSystem.setShaderColor(0, 0, 0, .37F * alpha);
        g.blit(cloth, 7, 0, 0, 0, 27, 42, sheet, 42);
        float dim = grey && !halves ? .55F : 1;
        RenderSystem.setShaderColor(dim, dim, dim, alpha);
        g.blit(cloth, 6, -2, grey && halves ? 27 : 0, 0, 27, 42, sheet, 42);
        float light = grey ? .6F : 1;
        RenderSystem.setShaderColor(light, light, light, alpha);
        g.pose().pushPose();
        g.pose().translate(.5F, 0, 0);
        g.blit(MountHud.symbol(coat), 4, 1, 0, 0, 30, 30, 30, 30);
        g.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    /** The line to the one who called, or to its home, with the mark of that at its {@code end}, and the animal as far along it as it has come. */
    static void way(GuiGraphics g, String coat, float share, float blown, boolean tall, ResourceLocation end, int pixels, float alpha) {
        CallKind kind = CallKind.of(coat);
        int line = tall ? LOW : LINE;
        int opacity = Math.round(alpha * 255);
        float mark = Mth.lerp(Mth.clamp(share, 0, 1), FROM, TO - 9), wake = mark - 6;
        g.pose().pushPose();
        g.pose().translate(0, line, 0);
        g.pose().scale(1F / pixels, 1F / pixels, 1);
        SpeedGauge.bar(g, FROM, TO - 1, 0, pixels, SpeedGauge.RULE, opacity);
        SpeedGauge.bar(g, FROM, Math.max(FROM + 1, mark - 5), 0, pixels, INK, opacity);
        for (float[] streak : STREAKS) {
            float length = LONGEST * streak[1], from = Math.max(FROM, wake - length);
            for (float head = wake + EVERY - (blown + streak[2]) % EVERY; head > from; head -= EVERY)
                SpeedGauge.bar(g, Math.max(from, head - STREAK), Math.min(wake, head), kind.flies() ? (int) streak[0] : (int) streak[0] - 5, pixels, kind.flies() ? WIND : GroundPace.ASH,
                        Math.round(opacity * (.3F + .7F * Mth.clamp((head - STREAK / 2 - from) / length, 0, 1))));
        }
        RenderSystem.enableBlend();
        ink(INK, alpha);
        int size = 18 * pixels;
        if (kind.flies()) g.blit(SpeedGauge.flying(WyvernCoat.byId(coat).species, false), Math.round(mark * pixels) - size / 2, (pixels - size) / 2, 0, 0, size, size, size, size);
        else GroundPace.runs(g, kind, blown / EVERY, mark, pixels);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(0, -.5F, 0);
        g.blit(end, TO - 1, line - 8, 0, 0, 16, 16, 16, 16);
        g.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    static void ink(int rgb, float alpha) { RenderSystem.setShaderColor((rgb >> 16) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, alpha); }

    // ---- its words

    /** Its name, smaller when it is long, and cut when it is longer still. */
    private static void name(GuiGraphics g, Font font, ResourceLocation face, float x, int baseline, float size, float room, int opacity, int ink) {
        name(g, font, called(), face, x, baseline, size, room, opacity, ink);
    }
    static void name(GuiGraphics g, Font font, String called, ResourceLocation face, float x, int baseline, float size, float room, int opacity, int ink) {
        Component name = MountHud.styled(called, face);
        size = Mth.clamp(room * 16 / Math.max(1, font.width(name)), 9, size);
        MountHud.write(g, font, MountHud.fit(font, name, face, (int) Math.ceil(room * 16 / size)), x, baseline, size, opacity, ink);
    }
    private static String called() { return called(state.name, state.coat); }
    static String called(String name, String coat) {
        String own = ChatFormatting.stripFormatting(name).strip();
        return own.isEmpty() ? Component.translatable(CallKind.nameKey(coat)).getString() : own;
    }
    private static String time(float left, CallKind kind) { return Measure.time(Math.max(1, left / kind.pace)); }
    private static Component why(ResourceLocation face) {
        String key = "message.merlins_inferno.wyvern.call_" + state.refused.name().toLowerCase(Locale.ROOT);
        return (state.refused.named() ? Component.translatable(key, called()) : Component.translatable(key)).withStyle(s -> s.withFont(face));
    }
    private static CallKind kind() { return CallKind.of(state.coat); }
}
