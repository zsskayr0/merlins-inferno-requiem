package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.Ink;
import dev.zsskayr.merlins_inferno.item.wyvern.CharmItem;
import dev.zsskayr.merlins_inferno.item.wyvern.EmberFlaskItem;
import dev.zsskayr.merlins_inferno.item.wyvern.FrostLantern;
import dev.zsskayr.merlins_inferno.item.wyvern.GaleFanItem;
import dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem;
import dev.zsskayr.merlins_inferno.item.wyvern.VerdantVineItem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * What the things made of a wyvern hold, on a bow of the mount page's pills beside the crosshair: each hand's on its own
 * side, the mantle's to the left. It is there only while that is used, fills or is about to harm, and as it is taken up;
 * the mantle's not while it fills, for that is most of the day.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class CharmHud {
    static final int PILLS = 10;
    /** The bow's outer edge, how much further out a second one on the same side stands, and the angle to each side of level. */
    private static final float R = 24, NEXT = 8, HALF = 50, STEP = 2 * HALF / PILLS, GAP = 1.2F;
    private static final int BACK = 0xe118171c, EMPTY = 0xeb38363e;
    private static final int EMBER = 0xfff48a2c, WIND = 0xff96c4e0, SAP = 0xff8cb84c, COLD = 0xff86ceee, VIGOR = 0xffacc854;
    private static final int AMBER = 0xffffb046, WHITE = 0xfffff0be, FROZEN = 0xfff2fbff;

    /** One bow's way in and out. */
    static final class Reading {
        static final float STAYS = 1500, IN = 120, OUT = 300;
        /** Of what is worn all day: it fills unseen, and is told of only as it is spent and once it is full. */
        private final boolean quiet;
        private Object of;
        private float was, left;
        /** How much of it is seen, what it tells from 0 to 1, and how near its heat (or chill) is to harming, 1 where it does. */
        float alpha, fill, danger;
        int color;

        Reading(boolean quiet) { this.quiet = quiet; }

        /** How much of a pill is lit, the lowest first. */
        static float lit(float fill, int pill) { return Mth.clamp(fill * PILLS - pill, 0, 1); }

        void update(Object item, float fill, float danger, boolean busy, float dt, float strength) {
            if (item == null) left = 0;
            else {
                boolean fresh = item != of;
                // what stands still is not worth a look
                boolean moved = quiet ? fill < was - 1e-4F || fill >= 1 && was < 1 : Math.abs(fill - was) > 1e-4F;
                if (fresh || busy || moved || danger >= .65F) left = STAYS;
                else left = Math.max(0, left - dt);
                float near = fresh || strength == 0 ? 1 : 1 - (float) Math.exp(-dt / 90);
                this.fill += (fill - this.fill) * near;
                this.danger += (danger - this.danger) * near;
                was = fill;
            }
            of = item;
            float step = strength == 0 ? 1 : dt / strength;
            alpha = MountMotion.unit(alpha + (left > 0 ? step / IN : -step / OUT));
        }
    }

    private static Reading right = new Reading(false), leftHand = new Reading(false), worn = new Reading(true);
    private static ItemStack mantle = ItemStack.EMPTY;
    private static long then, looked = Long.MIN_VALUE;

    private CharmHud() {}

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "charms"), (g, delta) -> render(g));
    }
    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        right = new Reading(false);
        leftHand = new Reading(false);
        worn = new Reading(true);
        mantle = ItemStack.EMPTY;
        looked = Long.MIN_VALUE;
    }

    private static void render(GuiGraphics g) {
        LocalPlayer player = Minecraft.getInstance().player;
        long now = Util.getMillis();
        float dt = Math.min(now - then, 250), strength = MountHudConfig.MOTION.get().floatValue();
        then = now;
        if (player == null || player.isSpectator() || !MountHudConfig.ENABLED.get()) return;
        // once a tick: the look into Curios is reflective
        if (looked != player.level().getGameTime()) {
            looked = player.level().getGameTime();
            mantle = MossMantleItem.worn(player);
        }
        InteractionHand toRight = player.getMainArm() == HumanoidArm.RIGHT ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        InteractionHand toLeft = toRight == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        held(right, player, toRight, dt, strength);
        held(leftHand, player, toLeft, dt, strength);
        tell(worn, mantle, false, dt, strength);
        // where the game draws its crosshair
        float x = (g.guiWidth() - 15) / 2 + 7.5F, y = (g.guiHeight() - 15) / 2 + 7.5F, opacity = MountHudConfig.OPACITY.get().floatValue();
        draw(g, right, x, y, R, true, opacity, now, strength);
        draw(g, leftHand, x, y, R, false, opacity, now, strength);
        draw(g, worn, x, y, R + NEXT * PandoraOpening.ease(leftHand.alpha), false, opacity, now, strength);
    }

    private static void held(Reading reading, LocalPlayer player, InteractionHand hand, float dt, float strength) {
        ItemStack stack = player.getItemInHand(hand);
        // the mantle is told of where it is worn
        tell(reading, stack.getItem() instanceof MossMantleItem ? ItemStack.EMPTY : stack, player.isUsingItem() && player.getUsedItemHand() == hand, dt, strength);
    }
    private static void tell(Reading reading, ItemStack stack, boolean busy, float dt, float strength) {
        if (!(stack.getItem() instanceof CharmItem item) || !CharmItem.tempered(stack)) {
            reading.update(null, 0, 0, false, dt, strength);
            return;
        }
        var state = CharmItem.state(stack);
        float danger = item instanceof EmberFlaskItem ? state.heat() / EmberFlaskItem.WHITE : item instanceof FrostLantern ? state.heat() / FrostLantern.BITES : 0;
        reading.color = color(item, reading.danger);
        reading.update(item, state.fill() / 100, danger, busy, dt, strength);
    }

    /** Its own colour, and paler the nearer it is to harming whoever holds it. */
    static int color(Item item, float danger) {
        if (item instanceof EmberFlaskItem) return danger < .65F ? mix(EMBER, AMBER, danger / .65F) : mix(AMBER, WHITE, (danger - .65F) / .35F);
        if (item instanceof FrostLantern) return mix(COLD, FROZEN, (danger - .4F) / .6F);
        return item instanceof GaleFanItem ? WIND : item instanceof VerdantVineItem ? VIGOR : SAP;
    }
    private static int mix(int a, int b, float share) { return FastColor.ARGB32.lerp(Mth.clamp(share, 0, 1), a, b); }

    private static void draw(GuiGraphics g, Reading reading, float x, float y, float r, boolean toRight, float opacity, long now, float strength) {
        if (reading.alpha * opacity < .02F) return;
        // it comes from nearer the crosshair, and trembles once it harms
        r -= 3 * (1 - PandoraOpening.ease(reading.alpha));
        if (reading.danger >= 1) {
            x += .45F * strength * Mth.sin(now * .061F);
            y += .45F * strength * Mth.sin(now * .083F);
        }
        g.flush();
        Ink ink = new Ink(g, reading.alpha * opacity);
        bow(ink, x, y, r, 6, toRight, -HALF - 3, HALF + 3, BACK);
        for (int i = 0; i < PILLS; i++) {
            float from = -HALF + i * STEP + GAP, wide = STEP - 2 * GAP, lit = Reading.lit(reading.fill, i);
            bow(ink, x, y, r - 1.4F, 3.2F, toRight, from + wide * lit, from + wide, EMPTY);
            bow(ink, x, y, r - 1.4F, 3.2F, toRight, from, from + wide * lit, reading.color);
        }
        g.flush();
    }
    /** Angles from level, up being more. */
    private static void bow(Ink ink, float x, float y, float r, float w, boolean toRight, float from, float to, int color) {
        ink.bow(x, y, r, w, toRight ? -to : 180 + from, toRight ? -from : 180 + to, color);
    }
}
