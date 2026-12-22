package dev.zsskayr.merlins_inferno.entity.celestial.gevriel;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.Config;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielEntity;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielMotion.Cue;
import dev.zsskayr.merlins_inferno.registry.ModSounds;

/**
 * Gevri'el's combat controller, in place of the provisional melee goal. It owns movement and looking while it runs, and
 * walks every action through its own timeline: preparation, lock, execution and a recovery that is never cancelled.
 * The server decides every contact and every point of damage; the client rebuilds the light from the synced action
 * ({@link GevrielEntity#action()}, its start, aim and length), so an observer arriving mid-action sees the right phase.
 * <p>
 * States: manifestation (no offence until the arrival ends), observation and positioning (approach, keep distance, change the
 * angle, back off), one action at a time, the phase shift at half health, and death or ascension, which cut everything at once
 * ({@link #cancel}). Being struck never interrupts an action: it may only shorten the next observation pause.
 */
public final class GevrielCombat extends Goal {
    private static final TagKey<EntityType<?>> ANGELIC_ROUTE = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "route_angelical"));
    private static final Vector3f WHITE = new Vector3f(.92f, .96f, 1f), SAPPHIRE = new Vector3f(.18f, .38f, .95f);

    private final GevrielEntity boss;
    private final GevrielTactics tactics = new GevrielTactics();
    private final RandomGenerator random;

    @Nullable
    private GevrielAction action;
    private long start;
    @Nullable
    private LivingEntity victim;
    private int side;
    private final Set<Object> struck = new HashSet<>();
    private float lockedYaw = Float.NaN;
    private Vec3 aimOrigin, aimDirection, lockPoint;
    private double beamLength, castYawOffset;
    @Nullable
    private BladePath blade;
    private double bladeFront, bladeStop;
    private boolean arrived;
    private long lastSeen, nextReposition, repositionUntil;

    public GevrielCombat(GevrielEntity boss) {
        this.boss = boss;
        this.random = () -> boss.getRandom().nextLong();
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    public GevrielTactics tactics() {
        return tactics;
    }

    @Nullable
    public GevrielAction current() {
        return action;
    }

    // --- goal plumbing ---

    @Override
    public boolean canUse() {
        return boss.isAlive() && (action != null || target() != null || now() < boss.introUntil());
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        cancel();
        boss.setAggressive(false);
        boss.getNavigation().stop();
    }

    private long now() {
        return boss.level().getGameTime();
    }

    @Nullable
    private LivingEntity target() {
        LivingEntity target = boss.getTarget();
        return target != null && target.level() == boss.level() && canStrike(target) ? target : null;
    }

    @Override
    public void tick() {
        long now = now();
        LivingEntity target = target();
        boss.setAggressive(target != null || action != null);
        if (action != null) {
            tickAction(now);
            return;
        }
        if (now < boss.introUntil()) {
            // The arrival is reserved: the body may be struck, but no offence begins before it ends.
            boss.getNavigation().stop();
            if (target != null) face(target.getEyePosition(), 4);
            return;
        }
        if (target == null) {
            boss.getNavigation().stop();
            return;
        }
        if (tactics.shouldEnterPhaseTwo(boss.getHealth() / boss.getMaxHealth())) {
            begin(GevrielAction.PHASE_SHIFT, 0, target, now);
            return;
        }
        GevrielTactics.Choice choice = tactics.canDecide(now) ? tactics.choose(situation(target), now, random) : null;
        if (choice != null) begin(choice.action(), choice.side(), target, now);
        else position(target, now);
    }

    /** Struck while observing, by something close: the pause may end sooner. The recovery never does. */
    public void onHurt(@Nullable Entity attacker) {
        if (action == null && attacker != null && attacker.distanceTo(boss) < 5) tactics.hurry(now(), 4);
    }

    // --- choosing ---

    private GevrielTactics.Situation situation(LivingEntity target) {
        double distance = horizontal(boss.position(), target.position());
        double gap = distance - boss.getBbWidth() / 2 - target.getBbWidth() / 2;
        boolean sight = boss.getSensing().hasLineOfSight(target);
        boolean descent = GevrielAction.DESCENT.inRange(distance) && clearFlight(target.position());
        boolean nearEnough = gap <= GevrielTuning.STEP_DISTANCE || !tactics.pendingChain().isEmpty();
        return new GevrielTactics.Situation(distance, gap, target.getY() - boss.getY(), sight,
                nearEnough && canStep(-1), nearEnough && canStep(1), descent);
    }

    private Vec3 left() {
        double yaw = Math.toRadians(boss.getYRot());
        return new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
    }

    private Vec3 stepVector(int side) {
        return side < 0 ? left() : left().scale(-1);
    }

    /** A sidestep of {@link GevrielTuning#STEP_DISTANCE} is free of blocks all the way. */
    private boolean canStep(int side) {
        Vec3 dir = stepVector(side);
        AABB box = boss.getBoundingBox();
        Level level = boss.level();
        for (double k = 1; k <= GevrielTuning.STEP_DISTANCE; k++) {
            AABB moved = box.move(dir.scale(k));
            if (!level.hasChunksAt((int) moved.minX, (int) moved.minZ, (int) moved.maxX, (int) moved.maxZ)
                    || !level.noCollision(boss, moved)) return false;
        }
        // He flies: the step needs room, not a floor.
        return withinLeash(box.move(dir.scale(GevrielTuning.STEP_DISTANCE)).getCenter());
    }

    private boolean clearFlight(Vec3 spot) {
        Vec3 from = boss.position().add(0, 1.5, 0);
        if (clip(from, spot.add(0, 1, 0)) != null) return false;
        return boss.level().noCollision(boss, boss.getDimensions(boss.getPose()).makeBoundingBox(spot.add(0, .05, 0)));
    }

    private boolean withinLeash(Vec3 point) {
        BlockPos altar = boss.altarPos();
        if (altar == null) return true;
        double radius = Config.divineAltar.leashRadius() - 2;
        return point.distanceToSqr(Vec3.atBottomCenterOf(altar)) <= radius * radius;
    }

    // --- observation and positioning ---

    /**
     * Between actions he keeps to the air at a distance: {@link GevrielTuning#HOVER} above the target's feet, inside the
     * phase's band. When someone presses in he sinks to {@link GevrielTuning#HOVER_CLOSE} and holds his ground: that is
     * when the palm, the sidestep and the descent come into play.
     */
    private void position(LivingEntity target, long now) {
        var navigation = boss.getNavigation();
        double distance = horizontal(boss.position(), target.position());
        boolean sight = boss.getSensing().hasLineOfSight(target);
        if (sight) lastSeen = now;
        boss.getLookControl().setLookAt(target, 10, 10);
        boolean first = tactics.phase() == 1;
        double near = first ? GevrielTuning.PHASE_ONE_NEAR : GevrielTuning.PHASE_TWO_NEAR;
        double far = first ? GevrielTuning.PHASE_ONE_FAR : GevrielTuning.PHASE_TWO_FAR;
        double hover = distance < GevrielTuning.PRESSED ? GevrielTuning.HOVER_CLOSE : GevrielTuning.HOVER;
        boolean lost = !sight && now - lastSeen > 40 && !tactics.ready(GevrielAction.BLADE, now);
        if (lost) {
            repositionUntil = 0;
            flyTo(around(target, 8, 0), target, hover, GevrielTuning.APPROACH_SPEED);
            return;
        }
        if (distance > far) {
            repositionUntil = 0;
            flyTo(around(target, (near + far) / 2, 0), target, hover, GevrielTuning.APPROACH_SPEED);
            return;
        }
        if (distance < GevrielTuning.PRESSED) {
            // Pressed: he stays and answers with the palm, the step or the descent, low enough to reach.
            repositionUntil = 0;
            double wanted = target.getY() + hover;
            if (Math.abs(boss.getY() - wanted) > 1) flyTo(boss.position(), target, hover, GevrielTuning.APPROACH_SPEED);
            else navigation.stop();
            face(target.getEyePosition(), 10);
            return;
        }
        if (now < repositionUntil && !navigation.isDone()) return;
        if (now >= nextReposition) {
            nextReposition = now + (first ? 80 + boss.getRandom().nextInt(50) : 45 + boss.getRandom().nextInt(35));
            double angle = (boss.getRandom().nextBoolean() ? 1 : -1) * (35 + boss.getRandom().nextInt(21));
            if (flyTo(around(target, Math.clamp(distance, near, far), angle), target, hover, GevrielTuning.STRAFE_SPEED)) {
                repositionUntil = now + 60;
                return;
            }
        }
        double wanted = target.getY() + hover;
        if (Math.abs(boss.getY() - wanted) > 1) {
            flyTo(boss.position(), target, hover, GevrielTuning.STRAFE_SPEED);
        } else {
            navigation.stop();
        }
        face(target.getEyePosition(), 6);
    }

    /** A point {@code radius} from the target, on its line to Gevri'el turned by {@code degrees}. */
    private Vec3 around(LivingEntity target, double radius, double degrees) {
        Vec3 from = boss.position().subtract(target.position()).multiply(1, 0, 1);
        if (from.lengthSqr() < 1e-4) from = left();
        double a = Math.toRadians(degrees);
        Vec3 turned = new Vec3(from.x * Math.cos(a) - from.z * Math.sin(a), 0, from.x * Math.sin(a) + from.z * Math.cos(a));
        return target.position().add(turned.normalize().scale(radius));
    }

    /** Flies to {@code point}'s column at {@code height} above the target's feet, a little higher if that spot is blocked. */
    private boolean flyTo(Vec3 point, LivingEntity target, double height, double speed) {
        if (!withinLeash(point)) return false;
        var navigation = boss.getNavigation();
        for (double extra = 0; extra <= 3; extra += 1.5) {
            double y = target.getY() + height + extra;
            AABB body = boss.getDimensions(boss.getPose()).makeBoundingBox(point.x, y, point.z);
            if (!boss.level().noCollision(boss, body)) continue;
            if (navigation.moveTo(point.x, y, point.z, speed)) return true;
        }
        return navigation.moveTo(target, speed);
    }

    // --- the action timeline ---

    private void begin(GevrielAction next, int side, LivingEntity target, long now) {
        action = next;
        start = now;
        victim = target;
        this.side = side;
        struck.clear();
        lockedYaw = Float.NaN;
        blade = null;
        arrived = false;
        tactics.started(next, now);
        boss.getNavigation().stop();
        boss.syncAction(next, now);
        switch (next) {
            case BEAM -> {
                boss.playMotion(Cue.CAST_PREPARE);
                sound(ModSounds.GEVRIEL_BEAM_CHARGE.get(), boss.position(), 1.6f, 1);
            }
            case BLADE -> {
                boss.playMotion(Cue.CAST_PREPARE);
                sound(ModSounds.GEVRIEL_BLADE_CHARGE.get(), boss.position(), 1.2f, 1);
            }
            case PALM -> boss.playMotion(Cue.MELEE_ATTACK);
            case DESCENT -> boss.playMotion(Cue.AERIAL_ATTACK);
            case STEP -> boss.playMotion(side < 0 ? Cue.EVADE_LEFT : Cue.EVADE_RIGHT);
            case PHASE_SHIFT -> {
                boss.playMotion(Cue.WING_FLAP);
                tactics.enterPhaseTwo();
                boss.syncPhase(2);
                sound(ModSounds.GEVRIEL_PHASE.get(), boss.position(), 2.5f, 1);
                if (boss.level() instanceof ServerLevel level) {
                    for (int i = 0; i < 48; i++) {
                        double a = i * Math.PI * 2 / 48;
                        level.sendParticles(ParticleTypes.END_ROD, boss.getX() + Math.cos(a) * 2.2, boss.getY() + 3.6,
                                boss.getZ() + Math.sin(a) * 2.2, 1, 0, 0, 0, .02);
                    }
                }
            }
        }
    }

    private void tickAction(long now) {
        long e = now - start;
        boss.getNavigation().stop();
        if (victim != null && !stillThere(victim)) {
            boolean beforeLock = e < action.lock;
            // A pursuit ends with its prey: nothing it launched outlives it.
            if (beforeLock || (boss.hunted() != null && victim.getUUID().equals(boss.hunted()))) {
                cancel();
                return;
            }
        }
        if (!Float.isNaN(lockedYaw)) holdYaw(lockedYaw);
        switch (action) {
            case BEAM -> tickBeam(e);
            case BLADE -> tickBlade(e);
            case PALM -> tickPalm(e);
            case DESCENT -> tickDescent(e);
            case STEP -> tickStep(e);
            case PHASE_SHIFT -> {
            }
        }
        if (action != null && e >= action.decide) finish(now);
    }

    private boolean stillThere(LivingEntity entity) {
        return entity.isAlive() && !entity.isRemoved() && entity.level() == boss.level() && canStrike(entity);
    }

    private void finish(long now) {
        boolean chained = !tactics.pendingChain().isEmpty();
        action = null;
        victim = null;
        blade = null;
        boss.playMotion(Cue.NONE);
        boss.clearAction();
        int pause = chained ? 0 : tactics.phase() == 1 ? 4 + boss.getRandom().nextInt(7) : boss.getRandom().nextInt(5);
        tactics.observe(now, pause);
    }

    /** Ends the running action at once: death, ascension, leash, a lost target. Nothing it made outlives it. */
    public void cancel() {
        if (action == null) return;
        action = null;
        victim = null;
        blade = null;
        struck.clear();
        tactics.cancelled(now());
        if (!boss.isDeadOrDying()) boss.playMotion(Cue.NONE);
        boss.clearAction();
    }

    // --- Verbo da Luz ---

    private void tickBeam(long e) {
        if (e < GevrielTuning.BEAM_LOCK) {
            if (victim != null) face(chest(victim), GevrielTuning.BEAM_TRACK_SPEED);
            return;
        }
        if (e == GevrielTuning.BEAM_LOCK) {
            lockedYaw = boss.getYRot();
            aimOrigin = GevrielTuning.palmOrigin(boss.position(), lockedYaw);
            Vec3 aim = victim != null ? chest(victim) : aimOrigin.add(Vec3.directionFromRotation(0, lockedYaw));
            aimDirection = aim.subtract(aimOrigin).normalize();
            beamLength = reach(aimOrigin, aimDirection, GevrielTuning.BEAM_RANGE);
            boss.syncAim(aimOrigin, aimOrigin.add(aimDirection.scale(beamLength)), (float) beamLength);
            sound(ModSounds.GEVRIEL_BEAM_LOCK.get(), aimOrigin, 1.4f, 1);
            return;
        }
        if (e == GevrielTuning.BEAM_RELEASE) {
            boss.playMotion(aimDirection.y > .42 ? Cue.CAST_UP : aimDirection.y < -.42 ? Cue.CAST_DOWN : Cue.CAST_RELEASE);
        }
        if (e < GevrielTuning.BEAM_ACTIVE_START || e > GevrielTuning.BEAM_ACTIVE_END) return;
        // Cover that appears mid-channel shortens the beam; cover that vanishes never lengthens it past the first mark.
        double length = Math.min(beamLength, reach(aimOrigin, aimDirection, beamLength));
        if (Math.abs(length - boss.aimLength()) > .05) boss.syncAimLength((float) length);
        if (e == GevrielTuning.BEAM_ACTIVE_START) {
            sound(ModSounds.GEVRIEL_BEAM_FIRE.get(), aimOrigin, 2.5f, 1);
            sound(ModSounds.GEVRIEL_BEAM_IMPACT.get(), aimOrigin.add(aimDirection.scale(length)), 1.6f, 1);
        }
        for (int pulse : GevrielTuning.BEAM_PULSES) {
            if (e == pulse) beamPulse(length);
        }
    }

    private void beamPulse(double length) {
        Vec3 end = aimOrigin.add(aimDirection.scale(length));
        double r = GevrielTuning.BEAM_RADIUS;
        AABB area = new AABB(aimOrigin, end).inflate(r + .5);
        Set<Object> thisPulse = new HashSet<>();
        for (Entity entity : boss.level().getEntities(boss, area, this::canStrikeAny)) {
            Entity root = root(entity);
            if (thisPulse.contains(root.getUUID())) continue;
            if (Double.isNaN(BeamGeometry.contact(entity.getBoundingBox(), aimOrigin, aimDirection, length, r))) continue;
            thisPulse.add(root.getUUID());
            entity.hurt(source(), damageAgainst(root, GevrielAction.BEAM.damage));
        }
    }

    // --- Corte do Édito ---

    private void tickBlade(long e) {
        if (e < GevrielTuning.BLADE_LOCK) {
            if (victim != null) face(victim.position(), GevrielTuning.BLADE_TRACK_SPEED);
            return;
        }
        if (e == GevrielTuning.BLADE_LOCK) {
            lockedYaw = boss.getYRot();
            // The blade leaves the ground under him, not the air he hovers in.
            Vec3 ground = groundBelow(boss.position(), 12);
            Vec3 feet = ground != null ? ground : boss.position();
            lockPoint = victim != null ? victim.position() : feet.add(Vec3.directionFromRotation(0, lockedYaw).scale(12));
            Vec3 flat = lockPoint.subtract(feet).multiply(1, 0, 1);
            if (flat.lengthSqr() < 1) {
                cancel();
                return;
            }
            aimDirection = flat.normalize();
            aimOrigin = feet.add(aimDirection.scale(GevrielTuning.BLADE_LEAD));
            castYawOffset = Mth.wrapDegrees(yawOf(aimDirection) - lockedYaw);
            boss.syncAim(aimOrigin, lockPoint, (float) GevrielTuning.BLADE_RANGE);
            // The warning is heard where it will land, so a target behind a wall hears it in its own space.
            sound(ModSounds.GEVRIEL_BLADE_WARN.get(), lockPoint, 1.3f, 1);
            return;
        }
        if (e == GevrielTuning.BLADE_RELEASE_CUE) {
            boss.playMotion(castYawOffset < -20 ? Cue.CAST_LEFT : castYawOffset > 20 ? Cue.CAST_RIGHT : Cue.CAST_RELEASE);
            sound(ModSounds.GEVRIEL_BLADE_WARN.get(), lockPoint, 1.6f, 1.25f);
            return;
        }
        if (e == GevrielTuning.BLADE_LAUNCH) {
            double lockDist = horizontal(aimOrigin, lockPoint);
            blade = BladePath.trace(BladePath.terrain(boss.level()), aimOrigin.x, aimOrigin.y, aimOrigin.z,
                    aimDirection.x, aimDirection.z, lockDist, lockPoint.y, GevrielTuning.BLADE_RANGE);
            bladeFront = 0;
            bladeStop = Math.min(GevrielTuning.BLADE_RANGE, blade.length());
            if (bladeStop < GevrielTuning.BLADE_RANGE) boss.syncAimLength((float) bladeStop);
            sound(ModSounds.GEVRIEL_BLADE_RELEASE.get(), aimOrigin, 1.8f, 1);
            return;
        }
        if (blade == null || e < GevrielTuning.BLADE_LAUNCH || bladeFront >= bladeStop) return;
        double to = Math.min(bladeFront + GevrielTuning.BLADE_SPEED, bladeStop);
        int slots = GevrielTuning.BLADE_MAX_HITS - struck.size();
        BladeSweep.Result result = BladeSweep.sweep(blade, bladeFront, to, bladeCandidates(bladeFront, to), struck, slots);
        for (BladeSweep.Contact contact : result.contacts()) {
            struck.add(contact.root());
            Entity hit = boss.level().getEntity(contact.id());
            // A shield or brief invulnerability may absorb the blow; the contact still takes its slot.
            if (hit != null) {
                hit.hurt(source(), damageAgainst(root(hit), GevrielAction.BLADE.damage));
                sound(ModSounds.GEVRIEL_BLADE_HIT.get(), hit.position(), 1, 1);
            }
        }
        if (result.exhausted()) {
            bladeStop = result.stop();
            boss.syncAimLength((float) bladeStop);
        }
        bladeFront = Math.min(to, bladeStop);
    }

    private List<BladeSweep.Candidate> bladeCandidates(double from, double to) {
        double grow = GevrielTuning.BLADE_HALF_WIDTH + .5;
        double low = Math.min(blade.baseAt(from), blade.baseAt(to)) - 1;
        double high = Math.max(blade.baseAt(from), blade.baseAt(to)) + GevrielTuning.BLADE_HEIGHT + 1;
        AABB area = new AABB(blade.x(from), low, blade.z(from), blade.x(to), high, blade.z(to)).inflate(grow, 0, grow);
        List<BladeSweep.Candidate> candidates = new ArrayList<>();
        for (Entity entity : boss.level().getEntities(boss, area, this::canStrikeAny)) {
            candidates.add(new BladeSweep.Candidate(entity.getId(), root(entity).getUUID(), entity.getBoundingBox()));
        }
        return candidates;
    }

    // --- Selo do Mensageiro ---

    private void tickPalm(long e) {
        if (e < GevrielTuning.PALM_LOCK) {
            if (victim != null) face(victim.position(), GevrielTuning.PALM_TRACK_SPEED);
            return;
        }
        if (e == GevrielTuning.PALM_LOCK) lockedYaw = boss.getYRot();
        if (e == GevrielTuning.PALM_HIT_FROM) sound(ModSounds.GEVRIEL_PALM.get(), boss.getEyePosition(), 1.3f, 1);
        if (e < GevrielTuning.PALM_HIT_FROM || e > GevrielTuning.PALM_HIT_TO) return;
        Vec3 facing = Vec3.directionFromRotation(0, lockedYaw);
        double reach = GevrielTuning.PALM_REACH + boss.getBbWidth() / 2 + 2;
        double halfCone = Math.cos(Math.toRadians(GevrielTuning.PALM_CONE_DEGREES / 2));
        for (Entity entity : boss.level().getEntities(boss, boss.getBoundingBox().inflate(reach, 1, reach), this::canStrikeAny)) {
            Entity root = root(entity);
            if (struck.contains(root.getUUID())) continue;
            Vec3 to = entity.position().subtract(boss.position()).multiply(1, 0, 1);
            double gap = to.length() - boss.getBbWidth() / 2 - entity.getBbWidth() / 2;
            if (gap > GevrielTuning.PALM_REACH || to.lengthSqr() < 1e-6 || to.normalize().dot(facing) < halfCone) continue;
            if (clip(boss.getEyePosition(), entity.getBoundingBox().getCenter()) != null) continue;
            struck.add(root.getUUID());
            if (entity.hurt(source(), damageAgainst(root, GevrielAction.PALM.damage)) && entity instanceof LivingEntity living) {
                living.knockback(GevrielTuning.PALM_KNOCKBACK, -facing.x, -facing.z);
            }
        }
    }

    // --- Descida do Juízo ---

    private void tickDescent(long e) {
        if (e < GevrielTuning.DESCENT_MARK) {
            boss.setDeltaMovement(0, GevrielTuning.DESCENT_LIFT_PER_TICK, 0);
            if (victim != null) face(victim.position(), 8);
            return;
        }
        if (e == GevrielTuning.DESCENT_MARK) {
            lockPoint = victim != null ? groundBelow(victim.position(), 5) : null;
            if (lockPoint == null || !clearFlight(lockPoint)) {
                abortDescent();
                return;
            }
            lockedYaw = yawOf(lockPoint.subtract(boss.position()));
            boss.syncAim(lockPoint, lockPoint, (float) GevrielTuning.DESCENT_RADIUS);
            sound(ModSounds.GEVRIEL_DESCENT_MARK.get(), lockPoint, 1.3f, 1);
        }
        if (lockPoint == null) {
            boss.setDeltaMovement(boss.getDeltaMovement().multiply(.5, 1, .5));
            return;
        }
        if (e < GevrielTuning.DESCENT_IMPACT_FROM) {
            double remaining = GevrielTuning.DESCENT_IMPACT_FROM - e;
            Vec3 travel = lockPoint.subtract(boss.position()).scale(1 / remaining);
            if (travel.length() > 1.5) travel = travel.normalize().scale(1.5);
            if (boss.horizontalCollision && horizontal(boss.position(), lockPoint) > GevrielTuning.DESCENT_ARRIVAL) {
                abortDescent();
                return;
            }
            boss.setDeltaMovement(travel);
            return;
        }
        if (e == GevrielTuning.DESCENT_IMPACT_FROM) {
            boss.setDeltaMovement(Vec3.ZERO);
            arrived = horizontal(boss.position(), lockPoint) <= GevrielTuning.DESCENT_ARRIVAL
                    && Math.abs(boss.getY() - lockPoint.y) <= 1.5;
            if (!arrived) {
                abortDescent();
                return;
            }
            sound(ModSounds.GEVRIEL_DESCENT_IMPACT.get(), lockPoint, 2, 1);
            if (boss.level() instanceof ServerLevel level) {
                level.sendParticles(new DustParticleOptions(SAPPHIRE, 1.6f), lockPoint.x, lockPoint.y + .1, lockPoint.z, 30,
                        GevrielTuning.DESCENT_RADIUS * .6, .05, GevrielTuning.DESCENT_RADIUS * .6, 0);
                level.sendParticles(new DustParticleOptions(WHITE, 1.2f), lockPoint.x, lockPoint.y + .3, lockPoint.z, 16,
                        .6, .2, .6, 0);
            }
        }
        if (!arrived || e > GevrielTuning.DESCENT_IMPACT_TO) return;
        double r = GevrielTuning.DESCENT_RADIUS;
        AABB area = new AABB(lockPoint.x - r, lockPoint.y - .5, lockPoint.z - r, lockPoint.x + r, lockPoint.y + 2.5, lockPoint.z + r);
        Vec3 centre = lockPoint.add(0, .6, 0);
        for (Entity entity : boss.level().getEntities(boss, area, this::canStrikeAny)) {
            Entity root = root(entity);
            if (struck.contains(root.getUUID())) continue;
            AABB box = entity.getBoundingBox();
            double nx = Math.clamp(lockPoint.x, box.minX, box.maxX) - lockPoint.x;
            double nz = Math.clamp(lockPoint.z, box.minZ, box.maxZ) - lockPoint.z;
            if (nx * nx + nz * nz > r * r) continue;
            // Never through a wall: the blade is the only thing that crosses cover.
            if (clip(centre, box.getCenter()) != null) continue;
            struck.add(root.getUUID());
            entity.hurt(source(), damageAgainst(root, GevrielAction.DESCENT.damage));
        }
    }

    private void abortDescent() {
        lockPoint = null;
        arrived = false;
        boss.syncAimLength(0);
    }

    @Nullable
    private Vec3 groundBelow(Vec3 feet, int depth) {
        Level level = boss.level();
        BlockPos.MutableBlockPos cursor = BlockPos.containing(feet).mutable();
        for (int i = 0; i < depth; i++) {
            if (!level.isLoaded(cursor)) return null;
            var shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
            if (!shape.isEmpty()) {
                double top = cursor.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                if (top <= feet.y + .01) return new Vec3(feet.x, top, feet.z);
            }
            cursor.move(0, -1, 0);
        }
        return null;
    }

    // --- Passo oblíquo ---

    private void tickStep(long e) {
        if (victim != null) boss.getLookControl().setLookAt(victim, 10, 10);
        if (e < GevrielTuning.STEP_MOVE_FROM || e > GevrielTuning.STEP_MOVE_TO) return;
        double ticks = GevrielTuning.STEP_MOVE_TO - GevrielTuning.STEP_MOVE_FROM + 1;
        Vec3 velocity = stepVector(side).scale(GevrielTuning.STEP_DISTANCE / ticks);
        boss.setDeltaMovement(velocity.x, boss.getDeltaMovement().y, velocity.z);
    }

    // --- helpers ---

    /** Who these blows may touch: never itself, the dead, spectators, creative players, the Celestials or their route. */
    private boolean canStrikeAny(Entity entity) {
        Entity root = root(entity);
        return root != boss && root instanceof LivingEntity living && canStrike(living);
    }

    private boolean canStrike(LivingEntity living) {
        if (!living.isAlive() || living == boss || living instanceof ArmorStand || living.isSpectator()) return false;
        if (living instanceof Player player && (player.isCreative() || player.isSpectator())) return false;
        if (living.getType().is(ANGELIC_ROUTE) || boss.isAlliedTo(living)) return false;
        return true;
    }

    private static Entity root(Entity entity) {
        return entity instanceof PartEntity<?> part ? part.getParent() : entity;
    }

    /** Players take the blow as written; other creatures far more, bosses somewhat more. */
    static float damageAgainst(Entity victim, float damage) {
        if (victim instanceof Player) return damage;
        boolean boss = victim.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                || victim.getType().is(dev.zsskayr.merlins_inferno.registry.ModTags.EntityTypes.BOSS_COMPASS_TARGETS);
        return damage * (boss ? GevrielTuning.BOSS_DAMAGE_MULTIPLIER : GevrielTuning.MOB_DAMAGE_MULTIPLIER);
    }

    private DamageSource source() {
        return boss.damageSources().mobAttack(boss);
    }

    private static Vec3 chest(LivingEntity entity) {
        return entity.position().add(0, entity.getBbHeight() * .6, 0);
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static float yawOf(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    private void face(Vec3 point, float speed) {
        Vec3 to = point.subtract(boss.position());
        if (to.x * to.x + to.z * to.z < 1e-4) return;
        holdYaw(Mth.approachDegrees(boss.getYRot(), yawOf(to), speed));
    }

    private void holdYaw(float yaw) {
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
    }

    /** First solid block along the ray, ignoring fluids; never past an unloaded chunk. */
    private double reach(Vec3 origin, Vec3 direction, double max) {
        Level level = boss.level();
        for (double d = 0; d <= max; d += 4) {
            Vec3 p = origin.add(direction.scale(d));
            if (!level.hasChunkAt(BlockPos.containing(p))) {
                max = Math.max(0, d - 4);
                break;
            }
        }
        Vec3 hit = clip(origin, origin.add(direction.scale(max)));
        return hit == null ? max : hit.distanceTo(origin);
    }

    @Nullable
    private Vec3 clip(Vec3 from, Vec3 to) {
        var result = boss.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
        return result.getType() == HitResult.Type.MISS ? null : result.getLocation();
    }

    private void sound(SoundEvent event, Vec3 at, float volume, float pitch) {
        boss.level().playSound(null, at.x, at.y, at.z, event, SoundSource.HOSTILE, volume, pitch);
    }
}
