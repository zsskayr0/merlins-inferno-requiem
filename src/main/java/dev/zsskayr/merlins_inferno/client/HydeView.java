package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * What the pace and the weight of a Hyde do to its rider's view: it opens as a charge breaks loose and comes back while that
 * runs, opens little by little as a sprint pushes harder and harder, and trembles for a moment when something heavy meets something hard. At any steady pace it is still. All of it is less
 * from the rider's own eyes, and as much as the game's FOV Effects allow.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class HydeView {
    /** How far the view opens as it charges, and at a sprint's hardest push. */
    static final float CHARGE = .14F, SPRINT = .05F;
    /** The part of that seen with the rider's own eyes. */
    private static final float FIRST = .6F;
    /** Gained in a tick, in blocks: what is not felt yet, and what is felt in full. */
    private static final double FAINT = .006, FULL = .03;
    /** Degrees of the strongest blow, and how much of one is gone in a second. */
    private static final float SHAKES = 2.4F, FADES = 1.9F;
    /** How hard the ground has to be met for the view to feel it: a hop is not. */
    private static final double FELT = .4;

    private static HydeEntity mount;
    private static HydeMovementState was;
    private static int hurt;
    private static long rushing;
    private static float opens, openO, open, shake;
    private static double last = Double.NaN, pace;

    private HydeView() {}

    private static HydeEntity ridden() {
        var player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof HydeEntity hyde ? hyde : null;
    }

    /** What a change of pace opens the view by; none if it only goes on. */
    static float opens(HydeMovementState was, HydeMovementState now) { return now != was && now == HydeMovementState.CHARGE ? CHARGE : 0; }
    /** What a sprint opens it by, gaining so many blocks a tick in a tick. At its top it gains none, and the view is back. */
    static float pushes(double gained) { return SPRINT * (float) Math.clamp((gained - FAINT) / (FULL - FAINT), 0, 1); }
    /** How much of a tremble a landing so hard is worth, 0 to 1. */
    static float felt(double hard) { return hard <= FELT ? 0 : (float) Math.min(1, .3 + (hard - FELT) * 1.2); }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        HydeEntity hyde = ridden();
        if (hyde != mount) {
            mount = hyde;
            was = hyde == null ? null : hyde.charging() ? HydeMovementState.CHARGE : hyde.movementState();
            pace = hyde == null ? 0 : went(hyde);
            hurt = hyde == null ? 0 : hyde.hurtTime;
            rushing = 0;
            shake = 0;
            last = Double.NaN;
        }
        openO = open;
        float goal = 0;
        if (hyde != null) {
            // a leap and a glide are a part of the charge they come out of
            HydeMovementState now = hyde.charging() ? HydeMovementState.CHARGE : hyde.movementState();
            float by = opens(was, now);
            if (by > 0) {
                opens = by;
                rushing = (long) BoostEffects.BOOST_TICKS + 1;
            }
            // cut short, there is nothing left to open for
            if (opens == CHARGE && now != HydeMovementState.CHARGE && by == 0) rushing = 0;
            if (now == HydeMovementState.IMPACT && was != now) shake(hyde, 1);
            if (hyde.hurtTime > hurt) shake(hyde, .6F);
            hurt = hyde.hurtTime;
            was = now;
            if (rushing > 0) rushing--;
            double before = pace;
            pace += (went(hyde) - pace) * .2;
            goal = Math.max(BoostEffects.envelope(rushing) * opens, now == HydeMovementState.SPRINT ? pushes(pace - before) : 0);
        }
        open += (goal - open) * (goal > open ? goal > SPRINT ? .6F : .15F : .25F);
    }

    private static double went(HydeEntity hyde) { return Math.min(4, hyde.position().subtract(hyde.xo, hyde.yo, hyde.zo).horizontalDistance()); }

    /** It comes down on hard ground, this hard. */
    static void landed(HydeEntity hyde, double hard) { shake(hyde, felt(hard)); }
    /** Its charge runs into somebody. */
    static void struck(HydeEntity hyde) { shake(hyde, .75F); }
    private static void shake(HydeEntity hyde, float much) {
        if (hyde == ridden()) shake = Math.max(shake, much);
    }

    private static float allowed() { return Minecraft.getInstance().options.fovEffectScale().get().floatValue(); }

    /** Called by HydeControls, which owns the camera's angles. */
    static void tremble(ViewportEvent.ComputeCameraAngles event, HydeEntity hyde) {
        double time = hyde.tickCount + event.getPartialTick();
        float dt = Double.isNaN(last) ? 0 : (float) Mth.clamp((time - last) / 20, 0, .1);
        last = time;
        shake = Math.max(0, shake - dt * FADES);
        float much = shake * SHAKES * (event.getCamera().isDetached() ? WingsBank.SHAKE_THIRD : WingsBank.SHAKE_FIRST) * allowed();
        if (much > .01F) WingsBank.tremble(event, time, much);
    }

    @SubscribeEvent static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov() || ridden() == null) return;
        float k = Mth.lerp((float) event.getPartialTick(), openO, open) * allowed() * (event.getCamera().isDetached() ? 1 : FIRST);
        if (k > .0005F) event.setFOV(event.getFOV() * (1 + k));
    }
}
