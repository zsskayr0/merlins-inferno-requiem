package dev.zsskayr.merlins_inferno.client.mikhael;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.util.Mth;

import dev.zsskayr.merlins_inferno.client.combat.clip.ClipSet;
import dev.zsskayr.merlins_inferno.client.combat.clip.Poses;
import dev.zsskayr.merlins_inferno.entity.celestial.MikhaelEntity;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelClips;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;

/**
 * One Mikha'el's pose, frame by frame. A move's clip is sampled at the move's own tick, so the fist is where the server
 * sweeps for it; between moves the body carries itself by how it is actually moving. Around that sit only the things a
 * clip cannot know: a short fade from whatever pose came before, the head turning to its target, a flinch, and waiting
 * for the ground under a fall.
 */
final class MikhaelAnimator {
    private static final Map<MikhaelEntity, MikhaelAnimator> STATES = new WeakHashMap<>();
    /** Ticks of fade into a new move, into the next clip of the same move, into another gait, and into dying. */
    private static final float INTO_MOVE = 3, INTO_PART = 2, INTO_GAIT = 5, INTO_DEATH = 4;
    /** A gait must be wanted this long before it replaces the one playing, so a noisy speed does not flicker. */
    private static final double SETTLE = 3;
    private static final int STROLLING = Integer.MIN_VALUE, DYING = Integer.MIN_VALUE + 1;
    private static final float LOOK_YAW = 60, LOOK_PITCH = 35;

    static MikhaelAnimator of(MikhaelEntity entity, MikhaelRig rig) {
        MikhaelAnimator state = STATES.get(entity);
        if (state == null || state.rig != rig) STATES.put(entity, state = new MikhaelAnimator(rig));
        return state;
    }

    private final MikhaelRig rig;
    /** The clip as sampled, the pose it is fading in from, the two blended, and that with the additions on top. */
    private final float[] sampled, from, shown, out, scratch;

    private ClipSet.Clip clip;
    private int key;
    private double age = Double.NaN, switchedAt;
    private float fade;
    /** Ticks the clip has been kept waiting for the ground. */
    private float waited;
    /** The clip's tick as last shown, for the things it says on the way. */
    private float said;

    // How the body is moving, sensed once a tick and smoothed.
    private int sensedTick = Integer.MIN_VALUE, lastHeld;
    private boolean holding;
    private double forward, right, up, turn;
    private MikhaelClips.Gait gait;
    private String wanted;
    private double wantedSince, stride;
    private float look;

    private MikhaelAnimator(MikhaelRig rig) {
        this.rig = rig;
        this.sampled = rig.skeleton.newPose();
        this.from = rig.skeleton.newPose();
        this.shown = rig.skeleton.newPose();
        this.out = rig.skeleton.newPose();
        this.scratch = rig.skeleton.newPose();
    }

    /** The pose to draw this frame. */
    float[] frame(MikhaelEntity entity, float partial) {
        double now = entity.tickCount + partial;
        float dt = Double.isNaN(this.age) ? 0 : (float) Mth.clamp(now - this.age, 0, 4);
        this.age = now;
        if (entity.tickCount != this.sensedTick) sense(entity);

        ClipSet.Clip next = null;
        float tick = 0, into = INTO_MOVE;
        int nextKey = STROLLING;
        if (entity.isDeadOrDying()) {
            next = this.rig.clips.get("death");
            tick = entity.deathTime + partial;
            nextKey = DYING;
            into = INTO_DEATH;
        } else {
            MoveDef move = entity.move();
            if (move != null) {
                // A held move does not advance: its clock stands a tick ahead of the last one that counted.
                float elapsed = entity.moveElapsed(this.holding ? 1 : partial);
                MoveDef.Clip part = move.clipAt(elapsed);
                if (part != null) {
                    next = this.rig.clips.get(part.resolved(entity.moveSide()));
                    tick = part.local(elapsed);
                    nextKey = entity.moveSerial();
                    if (nextKey == this.key) into = INTO_PART;
                }
            }
        }
        if (next == null) {
            next = carry(entity, dt, now);
            tick = (float) this.stride;
            nextKey = STROLLING;
            into = INTO_GAIT;
        } else {
            this.gait = null;
        }
        if (next == null) {
            java.util.Arrays.fill(this.out, 0);
            return this.out;
        }

        if (next != this.clip || nextKey != this.key) {
            boolean first = this.clip == null;
            System.arraycopy(this.shown, 0, this.from, 0, this.from.length);
            this.clip = next;
            this.key = nextKey;
            this.switchedAt = now;
            this.fade = first ? 0 : into;
            this.waited = 0;
            // What the clip says at its very first tick is said; a clip met half way through says only what follows.
            this.said = tick < 2 ? -1 : next.local(tick);
        }

        Integer ground = MikhaelClips.GROUND_TICK.get(this.clip.name);
        if (ground != null && !entity.onGround() && tick - this.waited > ground) this.waited = tick - ground;
        float local = this.clip.local(tick - this.waited);
        ClipSet.pose(this.clip, local, this.sampled);
        float weight = this.fade <= 0 ? 1 : Poses.ease((float) (now - this.switchedAt) / this.fade);
        Poses.blend(this.from, this.sampled, weight, this.shown);
        System.arraycopy(this.shown, 0, this.out, 0, this.out.length);

        additions(entity, partial, dt, nextKey == STROLLING);
        speak(entity, partial, local);
        return this.out;
    }

    /** Once a tick: how fast the body moves in its own frame, how fast it turns, and whether its move is being held. */
    private void sense(MikhaelEntity entity) {
        boolean first = this.sensedTick == Integer.MIN_VALUE;
        this.sensedTick = entity.tickCount;
        int held = entity.moveHeld();
        this.holding = !first && entity.move() != null && held > this.lastHeld;
        this.lastHeld = held;

        double dx = (entity.getX() - entity.xo) * 20, dy = (entity.getY() - entity.yo) * 20, dz = (entity.getZ() - entity.zo) * 20;
        float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
        double f = -Mth.sin(yaw) * dx + Mth.cos(yaw) * dz, r = -Mth.cos(yaw) * dx - Mth.sin(yaw) * dz;
        double t = Mth.wrapDegrees(entity.yBodyRot - entity.yBodyRotO);
        double keep = first ? 0 : .5;
        this.forward = this.forward * keep + f * (1 - keep);
        this.right = this.right * keep + r * (1 - keep);
        this.up = this.up * keep + dy * (1 - keep);
        this.turn = this.turn * keep + t * (1 - keep);
    }

    /** The clip he carries himself with between moves, its stride advanced by how fast he is really going. */
    private ClipSet.Clip carry(MikhaelEntity entity, float dt, double now) {
        MikhaelClips.Gait want = MikhaelClips.locomotion(entity.airborne(), entity.isAggressive(), this.forward, this.right, this.up, this.turn);
        if (this.gait == null) {
            this.gait = want;
            this.wanted = null;
            this.stride = 0;
        } else if (!want.clip().equals(this.gait.clip())) {
            if (!want.clip().equals(this.wanted)) {
                this.wanted = want.clip();
                this.wantedSince = now;
            }
            if (now - this.wantedSince >= SETTLE) {
                ClipSet.Clip old = this.rig.clips.get(this.gait.clip()), fresh = this.rig.clips.get(want.clip());
                // Two strides stay in step with each other; anything else starts from its beginning.
                boolean inStep = this.gait.reference() > 0 && want.reference() > 0 && old != null && fresh != null && old.ticks > 0;
                this.stride = inStep ? old.local((float) this.stride) / old.ticks * fresh.ticks : 0;
                this.gait = want;
                this.wanted = null;
            }
        } else {
            this.wanted = null;
        }
        this.stride += dt * this.gait.tempo(Math.hypot(this.forward, this.right));
        return this.rig.clips.get(this.gait.clip());
    }

    /** What is laid over the clip: the head following what he looks at, and the flinch of an unarmoured body. */
    private void additions(MikhaelEntity entity, float partial, float dt, boolean strolling) {
        boolean alive = !entity.isDeadOrDying();
        float target = strolling && alive ? 1 : 0;
        this.look += Mth.clamp(target - this.look, -dt / 6, dt / 6);
        if (this.look > .001f) {
            float yaw = Mth.wrapDegrees(Mth.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot) - Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot));
            float pitch = Mth.lerp(partial, entity.xRotO, entity.getXRot());
            yaw = Mth.clamp(yaw, -LOOK_YAW, LOOK_YAW) * this.look;
            pitch = Mth.clamp(pitch, -LOOK_PITCH, LOOK_PITCH) * this.look;
            Poses.look(this.out, this.rig.neck, yaw * .4f, pitch * .4f);
            Poses.look(this.out, this.rig.head, yaw * .6f, pitch * .6f);
        }
        if (alive && entity.hurtTime > 0) {
            MoveDef move = entity.move();
            if (move == null || !move.armoured((int) entity.moveElapsed(0))) {
                ClipSet.Clip flinch = this.rig.clips.get(entity.airborne() ? "flinch_air" : "flinch_ground");
                if (flinch != null) Poses.add(flinch, entity.hurtDuration - entity.hurtTime + partial, 1, this.out, this.scratch);
            }
        }
    }

    /** Whatever the clip says between the tick last shown and this one. */
    private void speak(MikhaelEntity entity, float partial, float local) {
        float before = this.said;
        this.said = local;
        if (local == before || this.clip.events.isEmpty()) return;
        boolean wrapped = local < before;
        if (wrapped && !this.clip.loop) return;
        boolean posed = false;
        for (ClipSet.Event event : this.clip.events) {
            boolean due = wrapped ? event.tick() > before || event.tick() <= local : event.tick() > before && event.tick() <= local;
            if (!due || !MikhaelEvents.shown(event.name())) continue;
            if (!posed) {
                this.rig.skeleton.pose(this.out);
                posed = true;
            }
            MikhaelEvents.play(entity, this.rig, event.name(), partial, this.gait);
        }
    }
}
