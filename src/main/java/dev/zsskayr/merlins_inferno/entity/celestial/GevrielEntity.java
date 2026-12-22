package dev.zsskayr.merlins_inferno.entity.celestial;

import java.util.UUID;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.celestial.CelestialStage;
import dev.zsskayr.merlins_inferno.entity.celestial.gevriel.GevrielAction;
import dev.zsskayr.merlins_inferno.entity.celestial.gevriel.GevrielCombat;

/**
 * Gevri'el, the Messenger - the first angel the heavens send after the world's sinners (Celestial route, Circle II), through
 * the Sin Counter's pursuit ({@code celestial.CelestialPursuit}). Always drops the Halo of the Messenger.
 * <p>
 * The fight is {@link GevrielCombat}'s: it replaces the provisional melee goal and decides every action, contact and point of
 * damage on the server. What the client needs to rebuild the light is synced here: the action, its serial and start tick,
 * the frozen aim ({@link #aimA()}, {@link #aimB()}) and the length the beam or blade actually reaches ({@link #aimLength()}).
 * The animation clock only observes; it never moves the hitbox.
 */
public class GevrielEntity extends CelestialBossEntity {
    public static final double MAX_HEALTH = 560.0;
    public static final double ATTACK_DAMAGE = 16.0;
    public static final double MOVEMENT_SPEED = 0.29;
    private static final EntityDataAccessor<Integer> CUE =
            SynchedEntityData.defineId(GevrielEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> CUE_START =
            SynchedEntityData.defineId(GevrielEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(GevrielEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION_SERIAL =
            SynchedEntityData.defineId(GevrielEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ACTION_START =
            SynchedEntityData.defineId(GevrielEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> AIM_A =
            SynchedEntityData.defineId(GevrielEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> AIM_B =
            SynchedEntityData.defineId(GevrielEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> AIM_LENGTH =
            SynchedEntityData.defineId(GevrielEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> PHASE =
            SynchedEntityData.defineId(GevrielEntity.class, EntityDataSerializers.BYTE);
    private static final GevrielMotion.Cue[] CUES = GevrielMotion.Cue.values();
    private final GevrielMotion motion = new GevrielMotion();
    /** Set while the goals are registered, before this class's own fields would be initialised. */
    private GevrielCombat combat;
    private long introUntil = Long.MIN_VALUE;
    /** Client only: where the left palm was last drawn, for linking the light to the hand. */
    @Nullable
    public Vec3 renderedPalm;
    public int renderedPalmTick = -1;

    public GevrielEntity(EntityType<? extends GevrielEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
        this.xpReward = 80;
        this.moveControl = new net.minecraft.world.entity.ai.control.FlyingMoveControl(this, 12, true);
    }

    /** He flies: paths go through the air, and he only touches the ground to strike there. */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        var navigation = new net.minecraft.world.entity.ai.navigation.FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        navigation.setCanPassDoors(true);
        return navigation;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    protected float getFlyingSpeed() {
        // Acceleration in the air; with the air's drag it tops out near FLYING_SPEED blocks per tick.
        return this.getSpeed() * 0.09F;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state,
                                   BlockPos pos) {
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CUE, GevrielMotion.Cue.NONE.ordinal());
        builder.define(CUE_START, -1L);
        builder.define(ACTION, -1);
        builder.define(ACTION_SERIAL, 0);
        builder.define(ACTION_START, -1L);
        builder.define(AIM_A, new Vector3f());
        builder.define(AIM_B, new Vector3f());
        builder.define(AIM_LENGTH, -1f);
        builder.define(PHASE, (byte) 1);
    }

    @Override
    protected void registerCombatGoals() {
        combat = new GevrielCombat(this);
        this.goalSelector.addGoal(1, combat);
    }

    /** Visual cue only. Late trackers join at the current time, including during the descent. */
    public void playMotion(GevrielMotion.Cue cue) {
        if (level().isClientSide) return;
        entityData.set(CUE, cue.ordinal());
        entityData.set(CUE_START, level().getGameTime());
    }

    public GevrielMotion motion() { return motion; }
    public GevrielMotion.Cue cue() { return CUES[entityData.get(CUE)]; }
    public long cueStart() { return entityData.get(CUE_START); }

    // --- the synced action ---

    @Nullable
    public GevrielAction action() { return GevrielAction.byId(entityData.get(ACTION)); }
    public int actionSerial() { return entityData.get(ACTION_SERIAL); }
    public long actionStart() { return entityData.get(ACTION_START); }
    public Vector3f aimA() { return entityData.get(AIM_A); }
    public Vector3f aimB() { return entityData.get(AIM_B); }
    /** The beam's reach, the blade's stop distance or the descent disc's radius; negative before the aim is locked. */
    public float aimLength() { return entityData.get(AIM_LENGTH); }
    public int phase() { return entityData.get(PHASE); }
    public long introUntil() { return introUntil; }

    public void syncAction(GevrielAction action, long start) {
        entityData.set(ACTION, action.ordinal());
        entityData.set(ACTION_SERIAL, actionSerial() + 1);
        entityData.set(ACTION_START, start);
        entityData.set(AIM_LENGTH, -1f);
    }

    public void syncAim(Vec3 a, Vec3 b, float length) {
        entityData.set(AIM_A, a.toVector3f());
        entityData.set(AIM_B, b.toVector3f());
        entityData.set(AIM_LENGTH, length);
    }

    public void syncAimLength(float length) {
        entityData.set(AIM_LENGTH, length);
    }

    public void clearAction() {
        entityData.set(ACTION, -1);
        entityData.set(AIM_LENGTH, -1f);
    }

    public void syncPhase(int phase) {
        entityData.set(PHASE, (byte) phase);
    }

    // --- arrival, interruption and the end of the encounter ---

    @Override
    public void setHunted(@Nullable UUID player) {
        super.setHunted(player);
        if (player != null) arrive();
    }

    @Override
    public void bindToAltar(BlockPos altar, BlockPos ground) {
        super.bindToAltar(altar, ground);
        arrive();
    }

    private void arrive() {
        playMotion(GevrielMotion.Cue.MANIFESTATION);
        introUntil = level().getGameTime() + GevrielMotion.INTRO_TICKS;
    }

    /** Immune to fire (the type is fire-immune too) and to the Wither, its effect and its skulls. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || source.is(net.minecraft.world.damagesource.DamageTypes.WITHER)
                || source.is(net.minecraft.world.damagesource.DamageTypes.WITHER_SKULL)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && combat != null && !level().isClientSide) combat.onHurt(source.getEntity());
        return hurt;
    }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        return !effect.is(net.minecraft.world.effect.MobEffects.WITHER) && super.canBeAffected(effect);
    }

    @Override
    public void die(DamageSource source) {
        if (combat != null && !level().isClientSide) combat.cancel();
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (combat != null && !level().isClientSide) combat.cancel();
        super.remove(reason);
    }

    @Override
    protected void onLeashed() {
        if (combat != null) combat.cancel();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            motion.tick(tickCount, Math.hypot(getX() - xo, getZ() - zo), Mth.wrapDegrees(yBodyRot - yBodyRotO),
                    onGround() && !isInLiquid(), isAggressive(), swinging, hurtTime == 9,
                    level().getGameTime(), cue(), cueStart());
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(5, 2, 5);
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= GevrielMotion.DEATH_TICKS && !level().isClientSide && !isRemoved()) {
            level().broadcastEntityEvent(this, EntityEvent.POOF);
            remove(RemovalReason.KILLED);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.FLYING_SPEED, 0.45)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    public CelestialStage stage() {
        return CelestialStage.GEVRIEL;
    }
}
