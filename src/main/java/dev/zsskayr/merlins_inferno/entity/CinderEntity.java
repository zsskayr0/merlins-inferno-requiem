package dev.zsskayr.merlins_inferno.entity;

import static dev.zsskayr.merlins_inferno.entity.cinder.CinderTuning.*;

import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.entity.ai.FactionTargets;
import dev.zsskayr.merlins_inferno.entity.cinder.*;
import dev.zsskayr.merlins_inferno.portal.OblivionDimension;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A lava-dependent, multipart Circle 2 predator.
 *
 * <p>Authority: the server owns the state ({@link CinderStateMachine}), the cold ({@link CinderVitals}),
 * movement ({@link CinderMotor}) and every hit ({@link CinderCombat}). Clients receive the position,
 * the action and the game time it started, the land flag and a cold line. Each side drives its own
 * {@link CinderBody} from those: the body follows the path the head lays, so the server's hurtboxes
 * and the client's render agree without syncing any pose. Wake particles are derived locally.
 */
public class CinderEntity extends Monster implements GeoEntity {
    public static final double MAX_HEALTH = CinderTuning.MAX_HEALTH;
    public static final double ATTACK_DAMAGE = CinderTuning.ATTACK_DAMAGE;
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(CinderEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ACTION_START = SynchedEntityData.defineId(CinderEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> COLD_ANCHOR = SynchedEntityData.defineId(CinderEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> COLD_TIME = SynchedEntityData.defineId(CinderEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> COLD_RATE = SynchedEntityData.defineId(CinderEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LANDED = SynchedEntityData.defineId(CinderEntity.class, EntityDataSerializers.BOOLEAN);
    /** Has prey: on land it rears into the cobra stance; without, it lies low and drags itself to lava. */
    private static final EntityDataAccessor<Boolean> ALERT = SynchedEntityData.defineId(CinderEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final CinderVitals vitals = new CinderVitals();
    private final CinderStateMachine state = new CinderStateMachine();
    private final CinderMotor motor = new CinderMotor(this);
    private final CinderCombat combat = new CinderCombat(this);
    private final CinderBody body = new CinderBody();
    private final CinderPart[] parts;
    private Vec3 previousHead;
    private boolean fullySubmerged;
    private double immersedFraction;

    public CinderEntity(EntityType<? extends CinderEntity> type, Level level) {
        super(type, level);
        xpReward = XP_REWARD;
        setPathfindingMalus(PathType.LAVA, 0);
        setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
        setPathfindingMalus(PathType.DANGER_FIRE, 0);
        body.ground(this::groundSurface);
        parts = new CinderPart[CinderRig.partCount()];
        for (int i = 0; i < parts.length; i++) parts[i] = new CinderPart(this,
                i == 0 ? 1.25F : i > 24 ? .55F : 1.0F, i == 0 ? 1.25F : i > 24 ? 1.0F : 1.9F);
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        noCulling = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, CinderTuning.MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, CinderTuning.ATTACK_DAMAGE).add(Attributes.ARMOR, ARMOR)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED).add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1);
    }

    /** Only target selection uses goals; movement and attacks are the brain below, so no goal fights it for the body. */
    @Override protected void registerGoals() {
        targetSelector.addGoal(0, new HurtByTargetGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        // The Infernal route preys on humans and the Celestials.
        targetSelector.addGoal(2, FactionTargets.huntForDemons(this));
        // Hydes share its lava: the serpent hunts them, wild or tamed.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, HydeEntity.class, 5, false, false, (LivingEntity l) -> true));
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACTION, CinderAction.SWIM.ordinal());
        builder.define(ACTION_START, 0L);
        builder.define(COLD_ANCHOR, 0);
        builder.define(COLD_TIME, 0L);
        builder.define(COLD_RATE, 0);
        builder.define(LANDED, false);
        builder.define(ALERT, false);
    }
    @Override public boolean isMultipartEntity() { return true; }
    @Override public CinderPart[] getParts() { return parts; }
    @Override public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }

    // Read-only view shared by both sides.

    public CinderAction action() { return CinderAction.fromId(entityData.get(ACTION)); }
    public boolean onLand() { return entityData.get(LANDED); }
    public boolean fullySubmerged() { return fullySubmerged; }
    public double immersedFraction() { return immersedFraction; }
    public CinderMotor motor() { return motor; }
    /** Server: the authoritative cold. Client: the synced cold line, smooth between packets. */
    public double coldTicks(float partialTick) {
        if (!level().isClientSide) return vitals.coldTicks();
        return new CinderVitals.ColdLine(entityData.get(COLD_ANCHOR), entityData.get(COLD_TIME), entityData.get(COLD_RATE))
                .at(level().getGameTime(), partialTick);
    }
    public int coldTicks() { return (int)coldTicks(0); }
    public float damageMultiplier() { return CinderVitals.damageMultiplier(coldTicks(0)); }
    /** Server: its own action age, which never skips. Client: game time since the synced start. */
    public double actionTicks(float partialTick) {
        if (!level().isClientSide) return state.age();
        return Math.max(0, level().getGameTime() - entityData.get(ACTION_START) + partialTick);
    }
    private CinderBody.State bodyState(float partialTick) {
        return new CinderBody.State(action(), actionTicks(partialTick), level().getGameTime() + partialTick, onLand(), coldTicks(partialTick),
                entityData.get(ALERT));
    }
    /** The rig pose at this frame: interpolated position and heading, the same body the hurtboxes use. */
    public float[] animationPose(float partialTick) {
        // In the book the coil stays as laid: posed in the frame it was laid in, the renderer's turn turns all of it.
        float heading = Float.isNaN(bookYaw) ? Mth.rotLerp(partialTick, yRotO, getYRot()) : bookYaw;
        return body.pose(Mth.lerp(partialTick, xo, getX()), Mth.lerp(partialTick, yo, getY()), Mth.lerp(partialTick, zo, getZ()),
                heading, Mth.lerp(partialTick, xRotO, getXRot()), partialTick, bodyState(partialTick));
    }
    /** Top of the first solid block at or below y, for the body to lie on; NaN over a drop. */
    private double groundSurface(double x, double y, double z) {
        Level level = level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        int bottom = Mth.floor(y - CinderTuning.GROUND_PROBE);
        for (; pos.getY() >= bottom; pos.move(0, -1, 0)) {
            if (!level.isLoaded(pos)) return Double.NaN;
            var block = level.getBlockState(pos);
            if (!block.getFluidState().isEmpty() && block.getFluidState().is(net.minecraft.tags.FluidTags.LAVA))
                return pos.getY() + .5; // Lava under a stretch of body: it sinks into it, half submerged.
            var shape = block.getCollisionShape(level, pos);
            if (!shape.isEmpty()) {
                double top = pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
                if (top <= y) return top;
            }
        }
        return Double.NaN;
    }

    // The Grimmorium's bestiary: a copy that never ticks in a world.

    /** Outer radius of the coil the book lays the body in, in blocks. */
    public static final double COIL_RADIUS = 2.6;

    /**
     * Lays the body coiled at rest, as the book shows it: the head walks a spiral inward to where the Cinder stands,
     * ending on the heading yaw, so the spine lies along it. A copy in the book never ticks, so nothing else lays it.
     * Laid once; from then on it is posed in this heading's frame whatever its turn.
     */
    public void layCoiled(float yaw) {
        bookYaw = yaw;
        body.restart();
        double inner = .8, gap = (COIL_RADIUS - inner) / (2 * Math.PI * 1.4), want = CinderBody.length() * 1.15;
        java.util.List<double[]> path = new java.util.ArrayList<>();
        double length = 0, theta = 0;
        while (length < want) {
            double r = inner + gap * theta;
            path.add(new double[] {r * Math.cos(theta), r * Math.sin(theta)});
            double step = .1 / Math.hypot(r, gap);
            theta += step;
            length += .1;
        }
        // Walked from the outside in: the head comes to rest in the middle of its own coil.
        java.util.Collections.reverse(path);
        // Turn the spiral so its last step points along the heading, and end it where the Cinder stands.
        double[] end = path.get(path.size() - 1), before = path.get(path.size() - 2);
        double along = Math.atan2(end[1] - before[1], end[0] - before[0]);
        double r = Math.toRadians(yaw), fx = -Math.sin(r), fz = Math.cos(r);
        double turn = Math.atan2(fz, fx) - along, c = Math.cos(turn), s = Math.sin(turn);
        // Where the coil's middle lies from where the Cinder stands: the book turns it about that.
        coilX = -end[0] * c + end[1] * s;
        coilZ = -end[0] * s - end[1] * c;
        CinderBody.State still = bodyState(0);
        double[] last = null;
        for (double[] p : path) {
            double dx = p[0] - end[0], dz = p[1] - end[1];
            double x = getX() + dx * c - dz * s, z = getZ() + dx * s + dz * c;
            float heading = last == null ? yaw : (float) Math.toDegrees(Math.atan2(-(x - last[0]), z - last[1]));
            body.tick(x, getY(), z, heading, still);
            last = new double[] {x, z};
        }
        // Then rest, so the swimming eases down to its idle sway.
        for (int i = 0; i < 40; i++) body.tick(getX(), getY(), getZ(), yaw, still);
    }

    /** The book's clock for its copy: the body sways in place. */
    public void restInBook() {
        body.tick(getX(), getY(), getZ(), bookYaw, bodyState(0));
    }

    /** The heading the book laid the coil on; NaN for a Cinder in the world. */
    private float bookYaw = Float.NaN;
    private double coilX, coilZ;

    /** The middle of the coil the book laid, from where the Cinder stands, in blocks along the world's x and z. */
    public double coilX() { return coilX; }
    public double coilZ() { return coilZ; }

    public Vec3 headPosition() { return parts[0].position().add(0, parts[0].getBbHeight() / 2, 0); }
    public Vec3 previousHeadPosition() { return previousHead == null ? headPosition() : previousHead; }

    // Tick.

    @Override public void tick() {
        super.tick();
        if (parts == null) return;
        if (!(level() instanceof ServerLevel server)) {
            body.tick(getX(), getY(), getZ(), getYRot(), bodyState(0));
            updateParts();
            clientWake();
            clientTelegraph();
            return;
        }
        state.tick();
        if (isAlive()) serverTick(server);
        publish();
        body.tick(getX(), getY(), getZ(), getYRot(), bodyState(0));
        updateParts();
    }

    private void serverTick(ServerLevel server) {
        scanImmersion();
        vitals.tick(immersedFraction, fullySubmerged);
        if (vitals.shouldHeal()) heal(HEAL_AMOUNT);
        if (vitals.isTerminal()) {
            hurt(damageSources().genericKill(), Float.MAX_VALUE);
            return;
        }
        if (vitals.shouldFreezeDamage()) hurt(damageSources().freeze(), FREEZE_DAMAGE);
        if (!isAlive()) return;
        combat.tick();
        // Keep the land pose across a small step or a short fall; only real re-entry into lava releases it.
        // A strike in flight may skim a shore: it does not strand the serpent.
        boolean land = !isInLava() && (onGround() || onLand());
        if (land != onLand() && !combat.flying()) {
            motor.reset();
            entityData.set(LANDED, land);
        }
        if (!onLand()) state.leftLand();
        if (!isNoAi()) think(server);
        combat.bodyContact(server, action().attacking());
    }

    private void updateParts() {
        Vec3[] pose = CinderRig.parts(body.pose(getX(), getY(), getZ(), getYRot(), getXRot(), 0, bodyState(0)));
        previousHead = parts[0].position().add(0, parts[0].getBbHeight() / 2, 0);
        float angle = (180 - getYRot()) * Mth.DEG_TO_RAD;
        double cos = Math.cos(angle), sin = Math.sin(angle);
        for (int i = 0; i < parts.length; i++) {
            CinderPart part = parts[i];
            Vec3 p = pose[i];
            part.xo = part.getX(); part.yo = part.getY(); part.zo = part.getZ();
            part.setPos(getX() + p.x * cos + p.z * sin, getY() + p.y - part.getBbHeight() / 2, getZ() - p.x * sin + p.z * cos);
        }
        if (tickCount < 3 || previousHead.distanceToSqr(parts[0].position()) > 64) previousHead = headPosition();
    }

    /** Pushes the server state to the synced fields; each only sends when its value really changed. */
    private void publish() {
        long now = level().getGameTime();
        entityData.set(ACTION, state.current().ordinal());
        entityData.set(ACTION_START, now - state.age());
        entityData.set(ALERT, getTarget() != null);
        var line = new CinderVitals.ColdLine(entityData.get(COLD_ANCHOR), entityData.get(COLD_TIME), entityData.get(COLD_RATE));
        if (!line.predicts(now, vitals.coldTicks(), vitals.rate())) {
            entityData.set(COLD_ANCHOR, vitals.coldTicks());
            entityData.set(COLD_TIME, now);
            entityData.set(COLD_RATE, vitals.rate());
        }
    }

    // Brain: decides what the Cinder wants; the state machine says whether it may.

    private void think(ServerLevel server) {
        LivingEntity target = validTarget();
        CinderAction current = state.current();
        if (current.locked()) {
            runLocked(current);
            return;
        }
        if (onLand()) thinkOnLand(target);
        else if (isInLava()) thinkInLava(server, target);
        // Otherwise ballistic flight, a fall or a ledge: keep the current loop and let physics act.
    }

    private LivingEntity validTarget() {
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || !canAttack(target) || distanceToSqr(target) > TARGET_LEASH * TARGET_LEASH)) {
            setTarget(null);
            return null;
        }
        return target;
    }

    private void runLocked(CinderAction current) {
        int t = state.age();
        if (current == CinderAction.RISE && isInLava()) { settle(); return; }
        if (current.attacking()) {
            CinderCombat.Result result = state.finished() ? CinderCombat.Result.DONE : combat.run(current, t);
            if (state.current() != current) return; // A reaction cut in during the attack tick.
            if (result == CinderCombat.Result.CONTINUE) return;
            if (result == CinderCombat.Result.DONE) combat.finish(isInLava());
            else combat.fail();
            state.abort(rest());
            return;
        }
        if (state.current() != current || !state.finished()) return;
        switch (current) {
            case HURT -> {
                combat.dive(DIVE_AFTER_HURT);
                // A recoil on land ends in the land pose: re-raising after every hit would keep it down forever.
                if (onLand()) state.markRisen();
            }
            case RISE -> state.markRisen();
            default -> {}
        }
        settle();
    }

    private CinderAction rest() {
        return CinderStateMachine.locomotionFor(onLand(), state.risen(), coldTicks(0), getTarget() != null && !combat.retreating());
    }

    /** Moves into whatever resting state fits now; finished or aborted actions end here. */
    private void settle() {
        CinderAction rest = rest();
        if (state.finished() || state.current() == CinderAction.RISE && !onLand()) state.abort(rest);
        else state.request(rest);
    }

    private void thinkOnLand(LivingEntity target) {
        settle();
        if (state.current() == CinderAction.RISE) return;
        boolean engage = target != null && combat.cooldown() <= LAND_ENGAGE_COOLDOWN
                && headPosition().distanceToSqr(target.position()) < LAND_ENGAGE_RANGE * LAND_ENGAGE_RANGE;
        if (engage) {
            // Cobra stance: hold the ground and track the prey, strike once it is in front.
            motor.face(target.position(), LAND_TRACK_TURN);
            motor.look(target.getEyePosition(), STRIKE_PITCH_MAX);
            // Prey beyond what the neck can reach round to: creep forward and swing the body after the head.
            if (Math.abs(motor.headingError(target.position())) > HEAD_TWIST) motor.creep(CRAWL_SPEED * COBRA_CREEP);
            motor.limitTwist(body.courseYaw(getYRot()), HEAD_TWIST);
            if (combat.landStrikeInRange(target) && Math.abs(motor.headingError(target.position())) <= LAND_STRIKE_CONE
                    && state.request(CinderAction.LAND_ATTACK)) combat.begin(target);
            return;
        }
        motor.crawlToLava(coldTicks(0));
        motor.limitTwist(body.courseYaw(getYRot()), HEAD_TWIST);
    }

    private void thinkInLava(ServerLevel server, LivingEntity target) {
        settle();
        CinderAction strike = combat.lavaStrike(target);
        boolean lineUp = false;
        if (strike != null) {
            if (Math.abs(motor.headingError(target.position())) <= LAVA_STRIKE_CONE) {
                if (state.request(strike)) { combat.begin(target); return; }
            } else lineUp = true;
        }
        motor.swim(server, target, combat.retreating(), lineUp);
        // In lava too the head cannot spin round on the spot: the body must swim the turn.
        motor.limitTwist(body.courseYaw(getYRot()), HEAD_TWIST);
    }

    // Physics.

    @Override public void travel(Vec3 input) {
        if (combat.flying() && !level().isClientSide) {
            // A strike in flight follows its path exactly; gravity and drag resume when it ends.
            move(MoverType.SELF, getDeltaMovement());
            return;
        }
        // Positions come from the server. Integrating velocity here as well fought the interpolation
        // and made the body jitter and snap back, worst during the leap.
        if (level().isClientSide) return;
        // Inertia is intentional: the wind-up fixes a dodgeable trajectory.
        Vec3 v = getDeltaMovement();
        move(MoverType.SELF, v);
        if (isInLava()) setDeltaMovement(v.x * LAVA_DRAG_H, v.y * LAVA_DRAG_V, v.z * LAVA_DRAG_H);
        else if (onGround()) {
            // Keep a small downward probe: a zero-Y move clears onGround and flickers the land state.
            setDeltaMovement(v.x * GROUND_FRICTION, isNoGravity() ? v.y * .98 : -GRAVITY, v.z * GROUND_FRICTION);
        } else setDeltaMovement(v.x * AIR_DRAG, isNoGravity() ? v.y * .98 : v.y - GRAVITY, v.z * AIR_DRAG);
    }
    /** A fifteen-block serpent is not shoved around by whoever brushes its root box. */
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    // Sensing.

    /** All corners, top and centre must be under the actual fluid surface. */
    private boolean covered(AABB box) {
        for (double x : new double[]{box.minX + .05, box.maxX - .05})
            for (double y : new double[]{box.minY + .05, box.maxY - .05})
                for (double z : new double[]{box.minZ + .05, box.maxZ - .05}) if (!lavaAt(x, y, z)) return false;
        return true;
    }
    private boolean lavaAt(double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y, z);
        if (!level().hasChunkAt(pos)) return false;
        var fluid = level().getFluidState(pos);
        return fluid.is(FluidTags.LAVA) && y < pos.getY() + fluid.getHeight(level(), pos);
    }
    private void scanImmersion() {
        int count = 0;
        boolean all = covered(getBoundingBox());
        for (CinderPart part : parts) {
            if (lavaAt(part.getX(), part.getY() + part.getBbHeight() / 2, part.getZ())) count++;
            if (all) all = covered(part.getBoundingBox());
        }
        immersedFraction = (double)count / parts.length;
        fullySubmerged = all;
    }

    /** Before a breach the lava over the head boils, so a watchful player sees where it will come out. */
    private void clientTelegraph() {
        CinderAction action = action();
        if ((action != CinderAction.LEAP && action != CinderAction.DASH) || actionTicks(0) >= action.commit || !isAlive()) return;
        BlockPos.MutableBlockPos p = BlockPos.containing(headPosition()).mutable();
        int bottom = p.getY();
        while (p.getY() < bottom + 4 && level().getFluidState(p).is(FluidTags.LAVA)) p.move(0, 1, 0);
        if (p.getY() == bottom || level().getFluidState(p).is(FluidTags.LAVA)) return;
        Vec3 head = headPosition();
        for (int n = 0; n < 2; n++) level().addParticle(ParticleTypes.LAVA, head.x + random.nextGaussian() * .5, p.getY() + .05,
                head.z + random.nextGaussian() * .5, 0, 0, 0);
        level().addParticle(ParticleTypes.LARGE_SMOKE, head.x + random.nextGaussian() * .4, p.getY() + .2, head.z + random.nextGaussian() * .4, 0, .03, 0);
    }

    /** The surface wake is cosmetic, so each client derives it from the parts it already positions. */
    private void clientWake() {
        if (tickCount % WAKE_INTERVAL != 0 || !isAlive()) return;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < parts.length; i += 4) {
            CinderPart part = parts[i];
            p.set(part.getBlockX(), part.getBlockY(), part.getBlockZ());
            int bottom = p.getY();
            if (!level().getFluidState(p).is(FluidTags.LAVA)) continue;
            while (p.getY() < bottom + 4 && level().getFluidState(p).is(FluidTags.LAVA)) p.move(0, 1, 0);
            if (level().getFluidState(p).is(FluidTags.LAVA)) {
                // Too deep for a wake: only now and then a bubble of lava pops over the head.
                if (i == 0 && random.nextInt(6) == 0) {
                    while (p.getY() < bottom + 12 && level().getFluidState(p).is(FluidTags.LAVA)) p.move(0, 1, 0);
                    if (!level().getFluidState(p).is(FluidTags.LAVA))
                        level().addParticle(ParticleTypes.LAVA, part.getX() + random.nextGaussian() * .6, p.getY() + .05,
                                part.getZ() + random.nextGaussian() * .6, 0, 0, 0);
                }
                continue;
            }
            double y = p.getY() + .03;
            for (int n = 0; n < (i == 0 ? 3 : 1); n++) level().addParticle(ParticleTypes.SMALL_FLAME,
                    part.getX() + random.nextGaussian() * .18, y + random.nextGaussian() * .015, part.getZ() + random.nextGaussian() * .18,
                    random.nextGaussian() * .008, random.nextGaussian() * .008, random.nextGaussian() * .008);
            if (i == 0) level().addParticle(ParticleTypes.SMOKE, part.getX() + random.nextGaussian() * .25, y + .07,
                    part.getZ() + random.nextGaussian() * .25, 0, .01, 0);
        }
    }

    // Damage and death.

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean accepted = super.hurt(source, amount);
        if (accepted && !level().isClientSide && isAlive() && source.getEntity() != null && state.request(CinderAction.HURT)) {
            combat.interrupt();
            Vec3 away = position().subtract(source.getEntity().position());
            if (away.horizontalDistanceSqr() > 1e-6) away = away.normalize();
            setDeltaMovement(away.x * HURT_RECOIL, isInLava() ? HURT_SINK : getDeltaMovement().y, away.z * HURT_RECOIL);
        }
        return accepted;
    }
    @Override public void die(DamageSource source) {
        if (!level().isClientSide) {
            state.die();
            combat.interrupt();
            publish();
        }
        super.die(source);
    }
    @Override protected void tickDeath() {
        deathTime++;
        // Settle where it fell: a Cinder killed mid-leap drops instead of hanging in the air.
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (deathTime >= CinderAction.DEATH.ticks && !level().isClientSide) remove(RemovalReason.KILLED);
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SKELETON_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SKELETON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SKELETON_DEATH; }
    @Override public int getAmbientSoundInterval() { return 180; }
    @Override public boolean isPickable() { return false; } // Use the actual head/body parts, not the root's empty box.
    @Override public boolean shouldRenderAtSqrDistance(double distance) {
        // Vanilla derives distance from the small head/root hitbox, which would
        // cull a fifteen-block body as though it were a one-block creature.
        double range = 160 * getViewScale();
        return distance < range * range;
    }
    /** No GeckoLib controllers: the procedural body owns every bone, see CinderModel. */
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    // Persistence.

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("CinderCold", vitals.coldTicks());
        tag.putInt("CinderSoaked", vitals.soakedTicks());
        tag.putInt("CinderAttackCooldown", combat.cooldown());
        tag.putInt("CinderDive", combat.diveTicks());
        tag.putString("CinderAction", state.current().name());
        tag.putInt("CinderActionAge", state.age());
        tag.putBoolean("CinderRisen", state.risen());
        tag.putBoolean("CinderLanded", onLand());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        vitals.restore(tag.getInt("CinderCold"), tag.getInt("CinderSoaked"));
        combat.restoreCooldown(tag.getInt("CinderAttackCooldown"));
        combat.restoreDive(tag.getInt("CinderDive"));
        state.restore(CinderAction.fromName(tag.getString("CinderAction"), CinderAction.SWIM),
                tag.getInt("CinderActionAge"), tag.getBoolean("CinderRisen"));
        entityData.set(LANDED, tag.getBoolean("CinderLanded"));
        publish();
    }

    public static boolean checkCinderSpawnRules(EntityType<CinderEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND || reason == MobSpawnType.SPAWNER) return true;
        if (!(level instanceof ServerLevel server) || server.getDifficulty() == Difficulty.PEACEFUL) return false;
        boolean oblivion = server.dimension() == OblivionDimension.LEVEL;
        if (!oblivion && server.dimension() != net.minecraft.world.level.Level.NETHER) return false;
        return (oblivion || ProgressionHelper.hasReached(server, ProgressionHelper.SECOND_CIRCLE))
                && level.getFluidState(pos).is(FluidTags.LAVA) && level.getFluidState(pos.below()).is(FluidTags.LAVA);
    }
}
