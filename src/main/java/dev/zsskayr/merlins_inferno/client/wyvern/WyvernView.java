package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.BoostEffects;
import dev.zsskayr.merlins_inferno.client.HydeChaseCamera;
import dev.zsskayr.merlins_inferno.client.WingsBank;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

/**
 * What riding a wyvern looks and feels like: its rider held to its back through every turn, the eyes that go with them, the
 * view that leans, opens and shakes with the speed, and the flash of the barrier.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WyvernView {
    /** The seat on the model, between two spines right behind the shoulders and carried by the chest, and a rider's eyes over it in blocks. */
    private static final double EYES = 1.17;
    private static Vec3 seat(WyvernAnimator animator, WyvernEntity mob) { return animator.onChest(0, mob.kind().body.seatY(), mob.kind().body.seatZ()); }
    private static final float HOLD = .6F;
    /** How high the hips of a player are over their feet. */
    private static final float HIPS = (1.501F - .75F) * .9375F;
    /** A rider's eyes over their hips: upright, and how much lower and further ahead they are lying down. */
    private static final double HEAD = 1.05, LOWER = .25, AHEAD = .45;
    /** The chase view behind it, in blocks: standing, for each block a second, and for each of pull. */
    private static final double FAR = 12.8, FAR_SPEED = .069, FAR_SURGE = .1;
    private static double roll, held, tremor, shake, flash, lastTime = Double.NaN;
    private static boolean wasSonic;
    private static int hurt;

    private WyvernView() {}

    private static WyvernEntity mount() {
        Player player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof WyvernEntity mob ? mob : null;
    }

    // ---- the rider

    private static Player turned;
    private static float headYaw, headYawO;
    private static final class Glance { float degrees; long at = Util.getMillis(); }
    private static final Map<Player, Glance> GLANCES = new WeakHashMap<>();

    @SubscribeEvent static void ride(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (!(player.getVehicle() instanceof WyvernEntity mob)) return;
        float partial = event.getPartialTick();
        face(player, mob);
        if (player == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        WyvernAnimator animator = WyvernAnimator.of(mob, partial);
        WyvernGear.Seat saddle = animator.seat(player);
        Vec3 at = new Vec3(Mth.lerp(partial, player.xOld, player.getX()), Mth.lerp(partial, player.yOld, player.getY()), Mth.lerp(partial, player.zOld, player.getZ()));
        double[] t = saddle == null ? animator.chestTurn() : animator.saddleTurn(saddle);
        Vec3 shift = animator.feet(partial).add(saddle == null ? seat(animator, mob) : animator.hips(saddle, t)).subtract(at);
        // joml's columns are these rows' turned over; the figure is drawn already facing the body's way, which is taken back out
        Quaternionf turn = new Matrix3f((float) t[0], (float) t[3], (float) t[6], (float) t[1], (float) t[4], (float) t[7], (float) t[2], (float) t[5], (float) t[8])
                .getNormalizedRotation(new Quaternionf());
        turn.rotateY((float) -Vec.fromGameYaw(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot)));
        var pose = event.getPoseStack();
        pose.translate(shift.x, shift.y, shift.z);
        pose.mulPose(turn);
        pose.translate(0, saddle == null ? -HOLD : -HIPS, 0);
    }
    /** The rider faces the way the animal does; a glance turns the head only. */
    private static void face(Player player, WyvernEntity mob) {
        turned = player;
        headYaw = player.yHeadRot;
        headYawO = player.yHeadRotO;
        Glance glance = GLANCES.computeIfAbsent(player, key -> new Glance());
        long now = Util.getMillis();
        float look = Mth.wrapDegrees(headYaw - mob.yBodyRot), target = Math.abs(look) > 60 ? 0 : look;
        glance.degrees += (target - glance.degrees) * (1 - (float) Math.exp(-(now - glance.at) / 110F));
        glance.at = now;
        player.yBodyRot = mob.yBodyRot;
        player.yBodyRotO = mob.yBodyRotO;
        player.yHeadRot = mob.yBodyRot + glance.degrees;
        player.yHeadRotO = mob.yBodyRotO + glance.degrees;
    }
    @SubscribeEvent static void faced(RenderPlayerEvent.Post event) {
        if (event.getEntity() != turned) return;
        turned.yHeadRot = headYaw;
        turned.yHeadRotO = headYawO;
        turned = null;
    }

    // ---- the eyes

    /** From the camera: where a rider's eyes are, on a body that may be on its side or its back. */
    public static Vec3 eyes(WyvernEntity mob, float partial) {
        WyvernAnimator animator = WyvernAnimator.of(mob, partial);
        Player player = Minecraft.getInstance().player;
        WyvernGear.Seat saddle = animator.seat(player);
        if (saddle != null) {
            double[] t = animator.saddleTurn(saddle);
            double lies = Math.sin(Math.toRadians(saddle.lean())), high = HEAD - LOWER * lies, on = AHEAD * lies;
            return animator.feet(partial).add(animator.hips(saddle, t)).add(t[1] * high - t[2] * on, t[4] * high - t[5] * on, t[7] * high - t[8] * on);
        }
        double[] up = animator.chestTurn();
        return animator.feet(partial).add(seat(animator, mob)).add(up[1] * EYES, up[4] * EYES, up[7] * EYES);
    }
    /** How far over the animal the view from behind is held: less in the closest of the chase views, so that it stands where F5 shows it. */
    private static double over(WyvernEntity mob) { return (mob.flying() ? 1.9 : 1.1) * Mth.lerp(HydeChaseCamera.closest(mob), 1, CLOSE) * mob.getScale() * bulk(mob); }
    /** How much more room one takes up in the view that is built larger than its scale says. */
    private static double bulk(WyvernEntity mob) { return mob.kind().flight.steady() ? 1.25 : 1; }
    /** The distance of the closest view over the one of F5. */
    private static final double CLOSE = 4.5 / 7;

    // ---- the view comes round with the animal, not ahead of it

    /** Seconds it trails the body's heading and the rider's nod by, and the fastest it swings round after a figure, a second. */
    private static final double TRAIL = .1, TRAIL_NOD = .45, SWING_ROUND = 5;
    private static double chaseYaw, chasePitch, chase;

    /** What the mouse gives is where it is asked to go. The view waits for the animal to turn there and turns with it. */
    private static double[] follow(double yaw, double pitch, FlightState s, double dt) {
        boolean on = s != null && WyvernPilot.steering();
        if (chase < .01) {
            chaseYaw = yaw;
            chasePitch = pitch;
        }
        chase += ((on ? 1 : 0) - chase) * (1 - Math.exp(-dt / .12));
        if (on && !s.has(FlightState.FIGURE)) { // a figure is watched from where it began
            double[] f = s.forward();
            double goal = WyvernPilot.heading(), body = Math.hypot(f[0], f[2]) > .15 ? Vec.yawOf(f) : chaseYaw;
            double left = Vec.wrap(goal - chaseYaw), its = Vec.wrap(goal - body);
            // the body may swing past where it was going; the view stops there
            chaseYaw += Vec.clamp((left * its < 0 && Math.abs(its) < 1 ? left : Vec.wrap(body - chaseYaw)) * (1 - Math.exp(-dt / TRAIL)), -SWING_ROUND * dt, SWING_ROUND * dt);
            chasePitch += (pitch - chasePitch) * (1 - Math.exp(-dt / TRAIL_NOD));
        }
        return new double[]{yaw + Vec.wrap(chaseYaw - yaw) * chase, pitch + (chasePitch - pitch) * chase};
    }

    // ---- whoever is only taken along looks where they like, and goes round with it as on any seat

    private static double borne = Double.NaN;
    @SubscribeEvent(priority = EventPriority.LOW) static void along(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) {
        WyvernEntity mob = mount();
        Player player = Minecraft.getInstance().player;
        if (mob == null || !mob.behind(player) || Minecraft.getInstance().isPaused()) {
            borne = Double.NaN;
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        FlightState s = mob.moment(partial);
        double[] f = s == null ? null : s.forward();
        if (f != null && (s.has(FlightState.FIGURE) || Math.hypot(f[0], f[2]) < .15)) {
            borne = Double.NaN;
            return;
        }
        double yaw = f == null ? Vec.fromGameYaw(Mth.rotLerp(partial, mob.yRotO, mob.getYRot())) : Vec.yawOf(f);
        if (!Double.isNaN(borne)) {
            float by = (float) -Math.toDegrees(Vec.wrap(yaw - borne));
            player.setYRot(player.getYRot() + by);
            player.yRotO += by;
        }
        borne = yaw;
    }

    // ---- the wings' own play of the view: it swings out of a turn, over a dive, trembles and opens to a rush

    /** Blocks the view swings by on the wings, times how much further back this one is seen from, and the degrees it tips over with that: little, or every turn makes its rider sick. */
    private static final double SWING = .6, TIP = 2;
    /** The share of its lean the view takes, from behind and from its back. */
    private static final double ALONG = .1, ALONG_RIDER = .35;
    /** How much of a turn of the mouse on foot leads it in the air. */
    private static final double HAND = .65;
    @SubscribeEvent static void hand(CalculatePlayerTurnEvent event) {
        WyvernEntity mob = mount();
        if (mob != null && mob.flying() && WyvernPilot.steering()) event.setMouseSensitivity(eased(event.getMouseSensitivity(), HAND));
    }
    /** The setting of the mouse that turns that share of what this one does; the game takes the cube of it. */
    static double eased(double setting, double share) { return ((setting * .6 + .2) * Math.cbrt(share) - .2) / .6; }
    /** The swing of the view as the animal turns and as it noses up or down, -1 to 1, and the rush of being driven on. */
    private static float swayO, sway, nodO, nod, rushO, rush, seenYaw, seenPitch;
    private static boolean seen, drove, threw;
    private static long rushing;
    private static WyvernEntity rusher;
    /** Whether the one the player rides is being thrown on, or has just set off. */
    static boolean rushes(WyvernEntity mob) { return rusher == mob; }
    private static float rushBy;
    @SubscribeEvent static void swing(ClientTickEvent.Post event) {
        Player player = Minecraft.getInstance().player;
        WyvernEntity mob = mount();
        boolean on = mob != null && mob.flying() && WyvernPilot.steering() && chase > .9;
        float yaw = Vec.toGameYaw(chaseYaw), pitch = (float) -Math.toDegrees(chasePitch);
        float turn = on && seen ? Mth.wrapDegrees(yaw - seenYaw) : 0, tip = on && seen ? pitch - seenPitch : 0;
        seen = on;
        if (on) {
            seenYaw = yaw;
            seenPitch = pitch;
        }
        swayO = sway;
        nodO = nod;
        sway += (WingsBank.turnTarget(turn) / WingsBank.MAX_DEGREES - sway) * .2F;
        nod += (WingsBank.turnTarget(tip) / WingsBank.MAX_DEGREES - nod) * .2F;

        FlightState s = mob == null ? null : mob.moment();
        boolean drives = s != null && WyvernPilot.driving(), thrown = s != null && s.has(FlightState.BOLT) && Vec.len(s.v) > mob.species().sprint() + 4;
        if (thrown && !threw || drives && !drove && Vec.len(s.v) < mob.species().sprint() * .8 && rushing <= 0) {
            rushing = (long) BoostEffects.BOOST_TICKS + 1;
            rushBy = BoostEffects.WINGS_FOV * (thrown ? 1.6F : 1);
            player.playSound(ModSounds.WINGS_BOOST.get(), thrown ? 1.4F : .9F, thrown ? .6F : .75F);
        }
        drove = drives;
        threw = thrown;
        if (rushing > 0) rushing--;
        rusher = rushing > 0 ? mob : null;
        rushO = rush;
        float open = mob == null ? 0 : BoostEffects.envelope(rushing) * rushBy;
        rush += (open - rush) * (open > rush ? .6F : .25F);
    }
    /** From the camera: how far aside and how far up the view behind it is held. */
    public static double drift(WyvernEntity mob, float partial) { return SWING * reach(mob) * WingsBank.DRIFT_SIGN * Mth.lerp(partial, swayO, sway); }
    public static double lift(WyvernEntity mob, float partial) {
        return over(mob) + SWING * reach(mob) * WingsBank.PITCH_CAMERA_SIGN * Mth.lerp(partial, nodO, nod);
    }

    /** Called by HydeControls, which owns the camera's angles. */
    public static void angles(ViewportEvent.ComputeCameraAngles event, WyvernEntity mob) {
        float partial = (float) event.getPartialTick();
        WyvernAnimator animator = WyvernAnimator.of(mob, partial);
        double time = (mob.tickCount + (double) partial) / 20, dt = Double.isNaN(lastTime) ? 0 : Mth.clamp(time - lastTime, 0, .1);
        lastTime = time;
        FlightState s = animator.state();
        boolean behind = event.getCamera().isDetached(), figure = s != null && s.has(FlightState.FIGURE);
        boolean sonic = s != null && s.has(FlightState.SUPERSONIC);
        if (sonic && !wasSonic) {
            shake = 1;
            flash = 1;
        }
        wasSonic = sonic;
        if (mob.hurtTime > hurt) shake = Math.max(shake, .7);
        hurt = mob.hurtTime;
        shake = Math.max(0, shake - dt * 1.4);
        flash = Math.max(0, flash - dt * 2.2);
        double bank = 0;
        if (s != null) {
            double[] r = s.right(), u = s.up();
            bank = Math.atan2(-r[1], u[1]);
        }
        double goal = behind ? Math.abs(bank) < 1.6 && !figure ? bank * ALONG : 0 : figure ? 0 : bank * ALONG_RIDER;
        roll += (goal - roll) * Math.min(1, dt * (behind ? 3 : 7));
        // In a figure the rider goes round with the animal; whoever looks on from behind stays the right way up.
        held += ((figure && !behind ? 1 : 0) - held) * Math.min(1, dt * 8);
        double[] trailing = follow(Vec.fromGameYaw(event.getYaw()), -Math.toRadians(event.getPitch()), s, dt);
        double yaw = trailing[0], pitch = trailing[1],
                lean = roll + Math.toRadians(TIP) * WingsBank.CAMERA_SIGN * Mth.lerp(partial, swayO, sway) * (behind ? 1 : .5) * (1 - held);
        if (held > .002 && s != null) {
            double[] view = Vec.view(Vec.slerp(Vec.ofView(yaw, pitch, lean), s.q, Vec.smooth(held)));
            yaw = view[0];
            pitch = view[1];
            lean = view[2];
        }
        event.setYaw(Vec.toGameYaw(yaw));
        event.setPitch((float) -Math.toDegrees(pitch));
        event.setRoll(event.getRoll() + (float) Math.toDegrees(lean));
        // the wings' tremor in a rush or a steep dive, stronger as the barrier nears; a blow or the barrier itself on top
        double rough = s == null ? 0 : Math.max(Math.max(s.has(FlightState.BOLT) ? 1 : WyvernPilot.driving() ? .5 : 0, s.buffet * 1.4),
                WingsBank.diveShake(mob.species().drawn(Vec.len(s.v)), -Math.toDegrees(Math.asin(Vec.clamp(s.forward()[1], -1, 1)))));
        tremor += (rough - tremor) * (1 - Math.exp(-dt / (rough > tremor ? .35 : 1)));
        double much = (tremor + shake * 2.5) * (behind ? WingsBank.SHAKE_THIRD : WingsBank.SHAKE_FIRST) * Minecraft.getInstance().options.fovEffectScale().get();
        if (much > .01) WingsBank.tremble(event, time * 20, (float) much);
    }

    /** The chase views' distance over the Hyde's: further for a longer body, and further again as it goes. */
    public static float reach(WyvernEntity mob) { return (float) (far(mob) / 7); }
    private static double far(WyvernEntity mob) {
        FlightState s = mob.moment();
        double far = FAR * Math.pow(mob.getScale(), .8) * bulk(mob);
        return s == null ? far * .8 : far + mob.species().drawn(Vec.len(s.v)) * FAR_SPEED + Vec.clamp(s.surge, -14, s.has(FlightState.BOLT) ? 45 : 12) * FAR_SURGE; // thrown, it leaves the view behind
    }
    private static double farNow = FAR;
    private static long farAt;
    /** F5 as well: four blocks behind a body this size is inside it. */
    @SubscribeEvent(priority = EventPriority.HIGH) static void distance(CalculateDetachedCameraDistanceEvent event) {
        WyvernEntity mob = mount();
        if (mob == null || event.getCamera().getEntity() != Minecraft.getInstance().player || HydeChaseCamera.chasing(mob) && !event.isCameraFlipped()) return;
        long now = Util.getMillis();
        farNow += (far(mob) - farNow) * (1 - Math.exp(-Math.min(now - farAt, 200) / 280.0));
        farAt = now;
        event.setDistance((float) farNow);
    }
    @SubscribeEvent static void fov(ViewportEvent.ComputeFov event) {
        WyvernEntity mob = mount();
        if (mob == null || !event.usedConfiguredFov() || !mob.flying()) return;
        FlightState s = mob.moment((float) event.getPartialTick());
        if (s == null) return;
        double open = .26 * Vec.smooth(mob.species().drawn(Vec.len(s.v)) / 68) + (s.has(FlightState.SUPERSONIC) ? .06 : 0) + Mth.lerp(event.getPartialTick(), rushO, rush);
        event.setFOV(event.getFOV() * (1 + open * Minecraft.getInstance().options.fovEffectScale().get()));
    }

    // ---- where the flame will go

    private static float markX, markY;
    private static boolean marked;
    private static int tint;
    @SubscribeEvent static void aim(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        WyvernEntity mob = mount();
        marked = false;
        if (mob == null || !mob.breathing() || mob.mouth() == null) return;
        Vec3 along = mob.aim(event.getPartialTick().getGameTimeDeltaPartialTick(false)), from = mob.mouth();
        Vec3 at = from.add(along.scale(mob.flameReach(from, along))).subtract(event.getCamera().getPosition());
        Vector4f p = new Vector4f((float) at.x, (float) at.y, (float) at.z, 1).mul(event.getModelViewMatrix()).mul(event.getProjectionMatrix());
        if (p.w <= .05F) return;
        marked = true;
        tint = mob.kind().breath.fire() ? 0xFFFFA63C : mob.kind().breath.ice() ? 0xFFB4E2FF : mob.kind().breath.spring() ? 0xFFC8DC78 : mob.storm() > 0 ? 0xFF9FD8FF : 0xFFE8F2F6;
        markX = p.x / p.w;
        markY = p.y / p.w;
    }
    private static void mark(GuiGraphics g) {
        if (!marked || mount() == null || Minecraft.getInstance().options.hideGui) return;
        int x = Math.round((markX + 1) / 2 * g.guiWidth()), y = Math.round((1 - markY) / 2 * g.guiHeight());
        for (int[] b : new int[][]{{-7, 0, 4, 1}, {4, 0, 4, 1}, {0, -7, 1, 4}, {0, 4, 1, 4}, {0, 0, 1, 1}}) {
            g.fill(x + b[0], y + b[1] + 1, x + b[0] + b[2], y + b[1] + b[3] + 1, 0x90000000);
            g.fill(x + b[0], y + b[1], x + b[0] + b[2], y + b[1] + b[3], tint);
        }
    }

    // ---- the barrier's flash

    @SubscribeEvent static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_burst"), WyvernView::burst);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_aim"), (g, delta) -> mark(g));
    }
    private static void burst(GuiGraphics g, DeltaTracker delta) {
        if (mount() == null) flash = 0;
        if (flash > .01) veil(g, 1, 1, 1, flash * .22, flash * .34);
    }
    /** A colour over the screen, thin in the middle and thicker at the edges. */
    private static void veil(GuiGraphics g, float red, float green, float blue, double middle, double edge) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var matrix = g.pose().last().pose();
        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        float w = g.guiWidth() / 2F, h = g.guiHeight() / 2F;
        double[] rings = {0, .3, .5, .7, .9, 1.45};
        int sides = 40;
        for (int k = 0; k + 1 < rings.length; k++) for (int i = 0; i <= sides; i++) {
            double a = Vec.TAU * i / sides;
            for (int j = k; j < k + 2; j++) {
                float alpha = (float) Vec.lerp(middle, edge, Vec.smooth((rings[j] - .15) / .85));
                buffer.addVertex(matrix, w + (float) (Math.cos(a) * w * rings[j]), h + (float) (Math.sin(a) * h * rings[j]), 0).setColor(red, green, blue, alpha);
            }
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }
}
