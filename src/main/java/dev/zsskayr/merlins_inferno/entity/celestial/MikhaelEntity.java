package dev.zsskayr.merlins_inferno.entity.celestial;

import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;

import dev.zsskayr.merlins_inferno.celestial.CelestialStage;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelMoves;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelRules;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelTuning;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveSet;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatBrain;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatHost;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatSync;
import dev.zsskayr.merlins_inferno.registry.ModEffects;

/**
 * Mikha'el, the Unanswered - sent once Gevri'el has fallen: the punishment escalated. His fall ends the named pursuit
 * for the world. Always drops the Halo of the Unanswered, the Broken Trumpet (the Celestial route's Pandora Box item)
 * and the celestial gate key item.
 * <p>
 * Five blocks of archangel who fights with his fists and his wings. The fight itself lives on the combat engine
 * ({@link CombatBrain}) with his moves in {@link MikhaelMoves} and his character in {@link MikhaelRules}; this class is
 * the body: its attributes, how it walks and flies, and what it is immune to. He never heals, and nothing about him
 * leans on armour: what makes him hard is how seldom he lets himself be struck for free.
 */
public class MikhaelEntity extends CelestialBossEntity implements CombatHost, GeoEntity {
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(MikhaelEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOVE_SERIAL = SynchedEntityData.defineId(MikhaelEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> MOVE_START = SynchedEntityData.defineId(MikhaelEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> MOVE_HELD = SynchedEntityData.defineId(MikhaelEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> COMBAT_STATE = SynchedEntityData.defineId(MikhaelEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> LOCK_YAW = SynchedEntityData.defineId(MikhaelEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Vector3f> AIM_0 = SynchedEntityData.defineId(MikhaelEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> AIM_1 = SynchedEntityData.defineId(MikhaelEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> AIM_2 = SynchedEntityData.defineId(MikhaelEntity.class, EntityDataSerializers.VECTOR3);
    private static final CombatSync SYNC = new CombatSync(MOVE, MOVE_SERIAL, MOVE_START, MOVE_HELD, COMBAT_STATE, LOCK_YAW, AIM_0, AIM_1, AIM_2);

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    // Set from registerGoals, which runs inside the superclass constructor: no initialiser here, or it would be undone.
    private CombatBrain brain;
    private final MoveControl walkControl;
    private final FlyingMoveControl flyControl;
    private final PathNavigation walkNavigation;
    private final FlyingPathNavigation flyNavigation;

    public MikhaelEntity(EntityType<? extends MikhaelEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE);
        this.xpReward = 160;
        this.walkControl = this.moveControl;
        this.flyControl = new FlyingMoveControl(this, 20, true);
        this.walkNavigation = this.navigation;
        this.flyNavigation = new FlyingPathNavigation(this, level);
        this.flyNavigation.setCanOpenDoors(false);
        this.flyNavigation.setCanFloat(true);
        this.flyNavigation.setCanPassDoors(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MikhaelTuning.MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, MikhaelMoves.FIST)
                .add(Attributes.MOVEMENT_SPEED, MikhaelTuning.MOVEMENT_SPEED)
                .add(Attributes.FLYING_SPEED, MikhaelTuning.FLYING_SPEED)
                .add(Attributes.ARMOR, MikhaelTuning.ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, MikhaelTuning.ARMOR_TOUGHNESS)
                .add(Attributes.KNOCKBACK_RESISTANCE, MikhaelTuning.KNOCKBACK_RESISTANCE)
                .add(Attributes.FOLLOW_RANGE, MikhaelTuning.FOLLOW_RANGE)
                .add(Attributes.STEP_HEIGHT, MikhaelTuning.STEP_HEIGHT);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        SYNC.define(builder);
    }

    @Override
    public CelestialStage stage() {
        return CelestialStage.MIKHAEL;
    }

    // --- the fight ---

    @Override
    protected void registerCombatGoals() {
        this.brain = new CombatBrain(this, new MikhaelRules());
        this.goalSelector.addGoal(1, this.brain);
    }

    @Override
    public CombatSync combatSync() {
        return SYNC;
    }

    @Override
    public MoveSet moveSet() {
        return MikhaelMoves.SET;
    }

    @Override
    @Nullable
    public CombatBrain brain() {
        return this.brain;
    }

    @Override
    public void setAirborne(boolean air) {
        this.navigation.stop();
        this.navigation = air ? this.flyNavigation : this.walkNavigation;
        this.moveControl = air ? this.flyControl : this.walkControl;
        this.setNoGravity(air);
        this.fallDistance = 0;
    }

    @Override
    public boolean isNoGravity() {
        return this.entityData != null && this.airborne();
    }

    @Override
    protected float getFlyingSpeed() {
        return this.airborne() ? this.getSpeed() * 0.09F : super.getFlyingSpeed();
    }

    @Override
    public void setHunted(@Nullable UUID player) {
        super.setHunted(player);
        if (player != null) this.arrive();
    }

    @Override
    public void bindToAltar(BlockPos altar, BlockPos ground) {
        super.bindToAltar(altar, ground);
        this.arrive();
    }

    /** The manifestation: he may be struck while it lasts, but nothing of his begins before it ends. */
    private void arrive() {
        if (this.brain != null) this.brain.force(MikhaelMoves.MANIFESTATION);
    }

    @Override
    protected void onLeashed() {
        if (this.brain != null) {
            this.brain.cancel();
            this.brain.setAir(false);
        }
    }

    // --- the body ---

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        if (effect.is(MobEffects.WITHER)) return false;
        if (effect.is(ModEffects.PARALYSIS)) {
            // He is never simply held: the engine turns it into a stalled blow or a cost in poise.
            if (this.brain != null && !this.level().isClientSide) this.brain.paralysed();
            return false;
        }
        return super.canBeAffected(effect);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected int decreaseAirSupply(int air) {
        return air;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    public void die(DamageSource source) {
        if (this.brain != null) {
            this.brain.cancel();
            this.brain.setAir(false);
        }
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.brain != null) this.brain.cancel();
        super.remove(reason);
    }

    @Override
    protected void tickDeath() {
        if (++this.deathTime >= MikhaelTuning.DEATH_TICKS && !this.level().isClientSide && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, EntityEvent.POOF);
            this.remove(RemovalReason.KILLED);
        }
    }

    // --- the model ---

    @Override
    public void tick() {
        super.tick();
        // A client turns a body by its own habits, late and by halves; a blow is drawn where the server faces.
        if (this.level().isClientSide && this.move() != null) {
            this.yBodyRot = Mth.approachDegrees(this.yBodyRot, this.getYRot(), 30);
            this.yHeadRot = this.yBodyRot;
        }
    }

    /** His wings reach far past the box he is struck in. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(5, 1.5, 5);
    }

    /**
     * GeckoLib draws the model, but no controller of its plays anything: the renderer samples the clips on the move's
     * own clock (see the client's MikhaelAnimator), so a clip is at tick 12 exactly when the server's move is.
     */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }
}
