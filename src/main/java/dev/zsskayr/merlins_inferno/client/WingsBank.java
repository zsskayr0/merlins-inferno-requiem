package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The lean of a gliding player on the mod's wings: it follows how fast they turn, but lags behind it, so the body swings
 * into a turn and settles back with a little inertia. The body, the camera roll and the camera's sideways drift all read it.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WingsBank {
    public static final float MAX_DEGREES = 40F;
    /** Flip these if a lean looks the wrong way round. */
    public static final float BODY_SIGN = 1F;
    public static final float CAMERA_SIGN = 1F;
    public static final float SWING_SIGN = 1F;
    /** The camera's sideways drift, apart from its roll. */
    public static final float DRIFT_SIGN = -1F;
    /** The same two for the vertical swing: nose down throws the camera up and the body down... flip if it is the other way. */
    public static final float PITCH_CAMERA_SIGN = -1F;
    public static final float PITCH_SWING_SIGN = 1F;
    private static final float DEGREES_PER_YAW_TICK = 8F;
    private static final float FOLLOW = 0.2F;
    /** The camera follows the lean much more slowly than the body does, so it never jerks with the mouse. */
    private static final float CAMERA_FOLLOW = 0.05F;
    private static final float CAMERA_ROLL_MAX = 11F;
    /** On a Gracious Halo the camera moves less (this share of the wings' sway) and follows sooner, with less inertia. */
    private static final float HALO_SHARE = 0.4F;
    private static final float HALO_CAMERA_FOLLOW = 0.1F;
    private static final float HALO_FOLLOW = 0.4F;
    /** Hovering on a halo (under about 2 blocks a second sideways) does not sway the camera. */
    private static final double HALO_MIN_SPEED_SQR = 0.1 * 0.1;

    private static final class State { float previous, current, camPrevious, camera, yaw, pitchPrevious, pitch, camPitchPrevious, camPitch, xRot; boolean seen; }
    private static final Map<Entity, State> STATES = new WeakHashMap<>();

    private WingsBank() {}

    public static float turnTarget(float turn) {
        return Mth.clamp(turn * DEGREES_PER_YAW_TICK, -MAX_DEGREES, MAX_DEGREES);
    }

    static float mountedLean(float previous, float turn, float speed) {
        float share = Mth.clamp(speed / 2.2F, 0, .65F);
        return Mth.lerp(FOLLOW, previous, turnTarget(turn) * share / MAX_DEGREES);
    }

    /** The lean in degrees, positive when turning right, smoothed between ticks. */
    public static float degrees(Entity entity, float partialTick) {
        State state = STATES.get(entity);
        return state == null ? 0F : Mth.lerp(partialTick, state.previous, state.current);
    }

    /** The slow, steady lean the camera uses, in degrees. */
    public static float cameraDegrees(Entity entity, float partialTick) {
        State state = STATES.get(entity);
        return state == null ? 0F : Mth.lerp(partialTick, state.camPrevious, state.camera);
    }

    /** The slow pitch swing of the camera, as a fraction of the maximum, -1 to 1: positive while the nose goes down. */
    public static float pitchFraction(Entity entity, float partialTick) {
        State state = STATES.get(entity);
        return state == null ? 0F : Mth.lerp(partialTick, state.pitchPrevious, state.pitch) / MAX_DEGREES;
    }

    /** The quick pitch swing of the body, as a fraction of the maximum. */
    public static float bodyPitchFraction(Entity entity, float partialTick) {
        State state = STATES.get(entity);
        return state == null ? 0F : Mth.lerp(partialTick, state.pitchPrevious, state.pitch) / MAX_DEGREES;
    }

    /**
     * Whether the player flies in a way that banks: gliding on the mod's wings, or flying on a Gracious Halo. The halo's
     * flight is only known for the local player (abilities are not sent for others), which is all the camera needs.
     */
    public static boolean banking(Player player) {
        return player.isFallFlying() ? WingsItem.usesModWings(player)
                : player.getAbilities().flying && player.getDeltaMovement().horizontalDistanceSqr() > HALO_MIN_SPEED_SQR
                        && !dev.zsskayr.merlins_inferno.item.GraciousHaloItem.find(player).isEmpty();
    }

    /** Flying on a Gracious Halo rather than gliding on wings. */
    public static boolean onHalo(Player player) { return !player.isFallFlying() && banking(player); }

    /** How much of the wings' camera sway this flight gets. */
    public static float cameraShare(Player player) { return onHalo(player) ? HALO_SHARE : 1F; }

    /** The lean as a fraction of the maximum, -1 to 1. */
    public static float fraction(Entity entity, float partialTick) { return degrees(entity, partialTick) / MAX_DEGREES; }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null) { STATES.clear(); return; }
        for (Player player : level.players()) {
            boolean gliding = banking(player);
            State state = STATES.get(player);
            if (state == null) {
                if (!gliding) continue;
                state = new State();
                STATES.put(player, state);
            }
            state.previous = state.current;
            state.camPrevious = state.camera;
            state.pitchPrevious = state.pitch;
            state.camPitchPrevious = state.camPitch;
            // yRotO is rewritten at the start of every tick, so the turn is measured against our own last reading
            float turn = gliding && state.seen ? Mth.wrapDegrees(player.getYRot() - state.yaw) : 0F;
            float nod = gliding && state.seen ? player.getXRot() - state.xRot : 0F;
            state.xRot = player.getXRot();
            state.yaw = player.getYRot();
            state.seen = gliding;
            float target = turnTarget(turn);
            // the camera reads this lean too; on a halo it follows sooner (less inertia) and the camera smooths it instead
            float follow = gliding && onHalo(player) ? HALO_FOLLOW : FOLLOW;
            state.current = Mth.lerp(gliding ? follow : 0.2F, state.current, target);
            float camFollow = !gliding ? 0.1F : onHalo(player) ? HALO_CAMERA_FOLLOW : CAMERA_FOLLOW;
            state.camera = Mth.lerp(camFollow, state.camera, target);
            float pitchTarget = Mth.clamp(nod * DEGREES_PER_YAW_TICK, -MAX_DEGREES, MAX_DEGREES);
            state.pitch = Mth.lerp(gliding ? follow : 0.2F, state.pitch, pitchTarget);
            state.camPitch = Mth.lerp(camFollow, state.camPitch, pitchTarget);
            if (!gliding && Math.abs(state.pitch) < 0.05F && Math.abs(state.camPitch) < 0.05F && Math.abs(state.current) < 0.05F && Math.abs(state.camera) < 0.05F) STATES.remove(player);
        }
    }

    /** The shake is a secondary touch: small, and only in two situations (see {@link #shakeTarget}). */
    public static final float SHAKE_THIRD = 0.7F, SHAKE_FIRST = 0.4F;
    private static final double DIVE_FROM_DEGREES = 30, DIVE_FULL_DEGREES = 62, DIVE_MIN_SPEED = 38;
    private static double shakeLevel, shakeTime = Double.NaN;

    /** 0 to 1: a boost under way gives a good share, a fast steep dive gives up to all of it; otherwise nothing. */
    private static double shakeTarget(Player player) {
        double speed = player.getDeltaMovement().length() * 20;
        boolean boosting = player.level().getGameTime() < player.getData(dev.zsskayr.merlins_inferno.registry.ModAttachments.WINGS_BOOST_UNTIL);
        return Math.max(boosting ? 0.8 : 0, dev.zsskayr.merlins_inferno.item.WingsCruise.held.test(player) ? 0 : diveShake(speed, player.getXRot()));
    }
    /** 0 to 1 for how fast, in blocks a second, and how steeply down, in degrees. */
    public static double diveShake(double speed, double down) {
        return speed < DIVE_MIN_SPEED ? 0 : Mth.clamp((down - DIVE_FROM_DEGREES) / (DIVE_FULL_DEGREES - DIVE_FROM_DEGREES), 0, 1);
    }

    /**
     * A faint tremor of the camera on the wings, only during a boost or a fast steep dive, eased in and out so it swells
     * and fades instead of switching on: smooth layered noise, smaller in first person. It follows the FOV Effects slider
     * (0 turns it off). The halo has none.
     */
    private static void shake(ViewportEvent.ComputeCameraAngles event, Player player) {
        double time = player.tickCount + event.getPartialTick();
        double elapsed = Double.isNaN(shakeTime) ? 0 : Mth.clamp(time - shakeTime, 0, 4);
        shakeTime = time;
        double target = player.isFallFlying() ? shakeTarget(player) : 0;
        // swells in over ~7 ticks, fades over ~20
        shakeLevel = Mth.lerp(1 - Math.exp(-elapsed / (target > shakeLevel ? 7 : 20)), shakeLevel, target);
        float scale = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        if (shakeLevel < 0.01 || scale <= 0F) return;
        float amount = (float) shakeLevel * scale * (event.getCamera().isDetached() ? SHAKE_THIRD : SHAKE_FIRST);
        tremble(event, time, amount);
    }
    /** Smooth layered noise on all three angles, this strong in degrees. */
    public static void tremble(ViewportEvent.ComputeCameraAngles event, double time, float amount) {
        float roll = (float) (Math.sin(time * 1.3) * 0.6 + Math.sin(time * 2.1 + 1.3) * 0.4);
        float pitch = (float) (Math.sin(time * 1.7 + 0.7) * 0.6 + Math.sin(time * 2.7 + 2.1) * 0.4);
        float yaw = (float) (Math.sin(time * 1.1 + 2.9) * 0.6 + Math.sin(time * 3.0) * 0.4);
        event.setRoll(event.getRoll() + roll * amount);
        event.setPitch(event.getPitch() + pitch * amount * 0.6F);
        event.setYaw(event.getYaw() + yaw * amount * 0.4F);
    }

    @SubscribeEvent static void camera(ViewportEvent.ComputeCameraAngles event) {
        Entity entity = event.getCamera().getEntity();
        if (!(entity instanceof Player player)) return;
        shake(event, player);
        if (!banking(player)) return;
        if (onHalo(player) && !event.getCamera().isDetached()) return; // the halo sways the camera in third person only
        // slow and capped, and a little in first person, so long flights stay comfortable
        float share = event.getCamera().isDetached() ? 1F : 0.5F;
        // on a halo the roll reads the camera's own, slower lean, for a softer sway
        float lean = onHalo(player) ? cameraDegrees(player, (float) event.getPartialTick()) : degrees(player, (float) event.getPartialTick());
        float roll = Mth.clamp(lean * 0.3F * cameraShare(player), -CAMERA_ROLL_MAX, CAMERA_ROLL_MAX);
        if (roll != 0F) event.setRoll(event.getRoll() + CAMERA_SIGN * roll * share);
    }
}
