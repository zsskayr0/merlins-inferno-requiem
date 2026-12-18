package dev.zsskayr.merlins_inferno.entity;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.entity.ai.FactionTargets;
import dev.zsskayr.merlins_inferno.entity.ai.StarvedChargeGoal;
import dev.zsskayr.merlins_inferno.entity.ai.StarvedSeekGoal;
import dev.zsskayr.merlins_inferno.entity.ai.StarvedStrikeGoal;
import dev.zsskayr.merlins_inferno.registry.ModSounds;

/**
 * The Starved - the first common mob of Circle 2 (tag {@code merlins_inferno:demon}); it only spawns naturally once
 * the nearby player has reached Circle 2 ({@link #checkStarvedSpawnRules}). It used to be the Circle 1 miniboss - that
 * role passed to the Grymn - and its stats were raised to fit its new tier.
 * The Imp's counterpart: big, four-legged, grounded, relentless, and hungry for flesh rather than gold.
 * <ul>
 *     <li><b>Never flees</b>, has a long follow range and, once it loses sight of its target, walks to the
 *     last place it saw it ({@link StarvedSeekGoal}).</li>
 *     <li><b>Growing hunger</b> (the central mechanic): while it has a target and hasn't landed a hit it
 *     gains a hunger stack every {@link #HUNGER_INTERVAL} ticks, up to {@link #MAX_HUNGER}. Each stack
 *     raises speed and damage. A successful hit "feeds" it: hunger resets and it heals
 *     {@link #FEED_HEAL_FRACTION} of its max health.</li>
 *     <li><b>Charge</b> at {@link #CHARGE_HUNGER} stacks or more: a telegraphed, dodgeable dash
 *     ({@link StarvedChargeGoal}).</li>
 * </ul>
 */
public class StarvedEntity extends Monster implements GeoEntity {
    public static final int MAX_HUNGER = 10;
    /** Hunger stacks needed before it starts using its charge. */
    public static final int CHARGE_HUNGER = 4;
    /** Ticks without landing a hit (while hunting) per hunger stack. */
    public static final int HUNGER_INTERVAL = 80;
    public static final float FEED_HEAL_FRACTION = 0.08F;
    /** Share of hits that are bites; a bite hits 30% harder and heals 50% more. */
    private static final float BITE_CHANCE = 0.4F;
    private static final double BITE_DAMAGE_BONUS = 0.3;
    private static final float BITE_FEED_MULTIPLIER = 1.5F;
    private static final ResourceLocation BITE_DAMAGE_ID = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "starved_bite_damage");
    private static final double SPEED_PER_HUNGER = 0.05;
    private static final double DAMAGE_PER_HUNGER = 0.08;
    /** How far a natural spawn attempt looks for the player whose Circle actually gates it. */

    private static final ResourceLocation HUNGER_SPEED_ID = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "starved_hunger_speed");
    private static final ResourceLocation HUNGER_DAMAGE_ID = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "starved_hunger_damage");

    /** Animation/pose state, synced to clients. */
    public static final int STATE_IDLE = 0;
    public static final int STATE_WINDUP = 1;
    public static final int STATE_CHARGING = 2;
    private static final EntityDataAccessor<Integer> DATA_HUNGER = SynchedEntityData.defineId(StarvedEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(StarvedEntity.class, EntityDataSerializers.INT);
    /** Risen on its hind legs. Only how it carries itself: speed, reach and hitbox are the same either way. */
    private static final EntityDataAccessor<Boolean> DATA_BIPED = SynchedEntityData.defineId(StarvedEntity.class, EntityDataSerializers.BOOLEAN);

    /** Strikes, triggered from the server; each lands on the frame its claws or jaws arrive. */
    private static final String[] STRIKES = {"attack", "attack_left", "bite", "attack_biped", "charge_hit"};
    /**
     * Ticks from the trigger to the impact frame: the controller's 3-tick blend into the clip plus the clip's own
     * impact time (attack, attack_left and bite 0.30 s, attack_biped 0.34 s; see scripts/starved/starved_motion.py).
     */
    private static final int STRIKE_IMPACT = 9, STRIKE_IMPACT_BIPED = 10;
    /** How long a strike keeps the body busy (no rising up meanwhile). */
    private static final int STRIKE_BUSY = 20;
    /** Leeway, in blocks, the target gets to slip out of reach between the windup and the impact. */
    private static final double STRIKE_REACH_LEEWAY = 0.75;
    /** Ticks the death animation needs before the body is removed. */
    private static final int DEATH_TICKS = 46;
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private final StarvedMotion motion = new StarvedMotion(this);

    private int hungerTicks;
    private int soundCooldown;
    @Nullable
    private net.minecraft.world.entity.LivingEntity strikeTarget;
    private boolean strikeBite;
    private int strikeTicks;
    private int strikeBusy;
    private int postureTicks = 200;

    public StarvedEntity(EntityType<? extends StarvedEntity> type, Level level) {
        super(type, level);
        this.xpReward = 50;
        this.setPathfindingMalus(PathType.LAVA, -1.0F);
        this.setPathfindingMalus(PathType.DANGER_FIRE, 8.0F);
        this.setPathfindingMalus(PathType.DAMAGE_FIRE, 8.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.ATTACK_KNOCKBACK, 0.8);
    }

    /**
     * A regular ground spawn anywhere in the Nether (see its biome modifier), but only once the nearest player has
     * reached Circle 2 - before that the Starved simply doesn't exist for them.
     */
    public static boolean checkStarvedSpawnRules(EntityType<StarvedEntity> type, ServerLevelAccessor level, MobSpawnType spawnType, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (spawnType == MobSpawnType.SPAWNER || spawnType == MobSpawnType.SPAWN_EGG || spawnType == MobSpawnType.COMMAND) {
            return true;
        }
        if (!level.getBlockState(pos.below()).isValidSpawn(level, pos.below(), type)
                || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return ProgressionHelper.hasReached(serverLevel, ProgressionHelper.SECOND_CIRCLE);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return !this.hasCustomName() && distanceToClosestPlayer > 128.0;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return 2;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HUNGER, 0);
        builder.define(DATA_STATE, STATE_IDLE);
        builder.define(DATA_BIPED, false);
    }

    @Override
    protected void registerGoals() {
        // Lower number = higher priority. There is deliberately no flee goal.
        this.goalSelector.addGoal(1, new StarvedChargeGoal(this));
        this.goalSelector.addGoal(2, new StarvedStrikeGoal(this));
        this.goalSelector.addGoal(3, new StarvedSeekGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // mustSee = false: it keeps tracking through walls inside its follow range.
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, null));
        // The Nether's own game is prey to it too: hoglins and piglins (brutes included).
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.Mob.class, 10, false, false,
                prey -> prey instanceof net.minecraft.world.entity.monster.hoglin.Hoglin
                        || prey instanceof net.minecraft.world.entity.monster.piglin.AbstractPiglin));
        // The Infernal route preys on humans.
        this.targetSelector.addGoal(4, FactionTargets.huntForDemons(this));
    }

    // ------------------------------------------------------------------------------------------
    // Hunger
    // ------------------------------------------------------------------------------------------

    public int getHunger() {
        return this.entityData.get(DATA_HUNGER);
    }

    public void setHunger(int hunger) {
        int clamped = Mth.clamp(hunger, 0, MAX_HUNGER);
        if (clamped == this.getHunger()) {
            return;
        }
        this.entityData.set(DATA_HUNGER, clamped);
        this.applyHungerModifiers(clamped);
    }

    private void applyHungerModifiers(int hunger) {
        this.setModifier(Attributes.MOVEMENT_SPEED, HUNGER_SPEED_ID, hunger * SPEED_PER_HUNGER);
        this.setModifier(Attributes.ATTACK_DAMAGE, HUNGER_DAMAGE_ID, hunger * DAMAGE_PER_HUNGER);
    }

    private void setModifier(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = this.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        if (amount > 0.0) {
            instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            return;
        }
        this.tickStrike();
        this.tickPosture();
        this.soundCooldown = Math.max(0, this.soundCooldown - 1);
        if (this.getTarget() != null && this.getTarget().isAlive()) {
            if (++this.hungerTicks >= HUNGER_INTERVAL) {
                this.hungerTicks = 0;
                if (this.getHunger() < MAX_HUNGER) {
                    this.setHunger(this.getHunger() + 1);
                    this.playSound(ModSounds.STARVED_HUNGER.get(), 0.7F, 0.85F + this.getHunger() * 0.03F);
                }
            }
        } else {
            // Nothing to hunt: the hunger slowly subsides so it never idles at full frenzy.
            if (++this.hungerTicks >= HUNGER_INTERVAL * 2) {
                this.hungerTicks = 0;
                this.setHunger(this.getHunger() - 1);
            }
        }
    }

    /** It feeds on what it hits: hunger resets and it recovers a slice of its health. */
    private void feed(float healMultiplier) {
        this.hungerTicks = 0;
        this.setHunger(0);
        this.heal(this.getMaxHealth() * FEED_HEAL_FRACTION * healMultiplier);
        this.playSound(SoundEvents.GENERIC_EAT, 1.0F, 0.5F);
    }

    /**
     * The melee strike: the claw swipe (attack, either hand) or the heavier bite, which feeds it more. The animation
     * starts now and the blow is dealt on its impact frame, if the target is still within reach.
     */
    public void beginStrike(net.minecraft.world.entity.LivingEntity target) {
        this.strikeTarget = target;
        this.strikeBite = this.random.nextFloat() < BITE_CHANCE;
        boolean upright = this.isBiped();
        String clip = upright ? "attack_biped" : this.strikeBite ? "bite" : this.random.nextBoolean() ? "attack" : "attack_left";
        // From upright it falls onto its prey and stays on all fours.
        this.setBiped(false);
        this.postureTicks = Math.max(this.postureTicks, 120);
        this.strikeTicks = upright ? STRIKE_IMPACT_BIPED : STRIKE_IMPACT;
        this.strikeBusy = STRIKE_BUSY;
        this.triggerAnim("move", clip);
        this.playSound(ModSounds.STARVED_ATTACK.get(), 0.8F, (this.strikeBite ? 0.7F : 0.9F) + this.random.nextFloat() * 0.2F);
    }

    public boolean isStriking() {
        return this.strikeTicks > 0;
    }

    private void tickStrike() {
        this.strikeBusy = Math.max(0, this.strikeBusy - 1);
        if (this.strikeTicks <= 0 || --this.strikeTicks > 0) {
            return;
        }
        net.minecraft.world.entity.LivingEntity target = this.strikeTarget;
        this.strikeTarget = null;
        if (target != null && target.isAlive() && !this.isDeadOrDying()
                && this.getAttackBoundingBox().inflate(STRIKE_REACH_LEEWAY).intersects(target.getHitbox())) {
            this.hurtWith(target, this.strikeBite);
        }
    }

    /** A charge that lands: dealt on contact, with its own slam animation. */
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean bite = !this.level().isClientSide && this.random.nextFloat() < BITE_CHANCE;
        if (!this.level().isClientSide) {
            this.triggerAnim("move", this.getState() == STATE_CHARGING ? "charge_hit" : bite ? "bite" : "attack");
            this.playSound(ModSounds.STARVED_ATTACK.get(), 0.8F, (bite ? 0.7F : 0.9F) + this.random.nextFloat() * 0.2F);
        }
        return this.hurtWith(target, bite);
    }

    private boolean hurtWith(Entity target, boolean bite) {
        AttributeInstance damage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeModifier biteBonus = new AttributeModifier(BITE_DAMAGE_ID, BITE_DAMAGE_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (bite && damage != null) {
            damage.addTransientModifier(biteBonus);
        }
        boolean hit;
        try {
            hit = super.doHurtTarget(target);
        } finally {
            if (bite && damage != null) {
                damage.removeModifier(BITE_DAMAGE_ID);
            }
        }
        if (hit && !this.level().isClientSide) {
            this.feed(bite ? BITE_FEED_MULTIPLIER : 1.0F);
        }
        return hit;
    }

    // ------------------------------------------------------------------------------------------
    // Charge state (driven by StarvedChargeGoal)
    // ------------------------------------------------------------------------------------------

    public int getState() {
        return this.entityData.get(DATA_STATE);
    }

    public void setState(int state) {
        this.entityData.set(DATA_STATE, state);
    }

    public boolean isBiped() {
        return this.entityData.get(DATA_BIPED);
    }

    private void setBiped(boolean biped) {
        this.entityData.set(DATA_BIPED, biped);
    }

    /**
     * Now and then it rises onto its hind legs and walks upright for a while, then drops back to all fours. Only
     * when it is calm or stalking: anything faster, a charge or a strike puts it back down at once.
     */
    private void tickPosture() {
        boolean free = this.getState() == STATE_IDLE && this.strikeBusy == 0 && this.onGround() && !this.isInWater()
                && this.getDeltaMovement().horizontalDistanceSqr() < 0.12 * 0.12;
        if (!free) {
            if (this.isBiped()) {
                this.setBiped(false);
                this.postureTicks = 120 + this.random.nextInt(160);
            }
            return;
        }
        if (--this.postureTicks <= 0) {
            boolean rise = !this.isBiped();
            this.setBiped(rise);
            this.postureTicks = rise ? 80 + this.random.nextInt(180) : 180 + this.random.nextInt(320);
        }
    }

    /** Announces itself with a roar the moment it picks up a target - the "it has noticed you" cue. */
    @Override
    public void setTarget(@Nullable net.minecraft.world.entity.LivingEntity target) {
        boolean noticed = target != null && this.getTarget() == null && !this.level().isClientSide;
        super.setTarget(target);
        if (noticed) {
            this.roar(ModSounds.STARVED_NOTICE.get(), 1.0F);
            // Sometimes it rears up to look at what it has found.
            if (this.random.nextFloat() < 0.35F && this.getState() == STATE_IDLE) {
                this.setBiped(true);
                this.postureTicks = 40 + this.random.nextInt(60);
            }
        }
    }

    /** Charge telegraph: still the vanilla Ravager roar until a dedicated windup sound exists. */
    public void roar() {
        this.roar(SoundEvents.RAVAGER_ROAR, 0.6F);
    }

    private void roar(SoundEvent sound, float pitch) {
        if (this.soundCooldown <= 0) {
            this.soundCooldown = 40;
            this.playSound(sound, 1.2F, pitch);
        }
    }

    @Nullable
    public Vec3 lastKnownTargetPos;

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("Hunger", this.getHunger());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.setHunger(compound.getInt("Hunger"));
    }

    // ------------------------------------------------------------------------------------------
    // Animation: one controller owns the pose; attacks are triggered one-shots.
    // ------------------------------------------------------------------------------------------

    public StarvedMotion motion() {
        return this.motion;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            this.motion.tick(this.moveController != null && this.moveController.isPlayingTriggeredAnimation());
        }
    }

    @Override
    protected void tickDeath() {
        if (++this.deathTime >= DEATH_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Nullable
    private AnimationController<StarvedEntity> moveController;

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        var move = new AnimationController<StarvedEntity>(this, "move", 3, state -> {
            if (this.animationSerial != this.motion.serial()) {
                if (this.motion.animation() == this.shownAnimation) {
                    state.getController().forceAnimationReset();
                }
                this.animationSerial = this.motion.serial();
                this.shownAnimation = this.motion.animation();
                state.getController().transitionLength(this.motion.blend());
            }
            return state.setAndContinue(this.shownAnimation);
        }) {
            private double previousTick;
            private double phase;

            @Override
            protected double adjustTick(double tick) {
                // Integrate the rate, so a change of speed never jumps the stride phase or reverses a planted foot.
                if (this.shouldResetTick || tick < this.previousTick) {
                    super.adjustTick(tick);
                    this.phase = 0;
                } else {
                    boolean authored = this.isPlayingTriggeredAnimation() || this.getAnimationState() != State.RUNNING;
                    this.phase += (tick - this.previousTick) * (authored ? 1 : StarvedEntity.this.motion.rate());
                }
                this.previousTick = tick;
                return this.phase;
            }
        };
        for (String strike : STRIKES) {
            move.triggerableAnim(strike, RawAnimation.begin().thenPlay("animation.starved." + strike));
        }
        // Idle variants and posture changes ease in and out; a change of gait stays crisp.
        move.setOverrideEasingTypeFunction(starved -> move.getAnimationState() == AnimationController.State.TRANSITIONING
                && starved.motion.blend() >= 4 ? software.bernie.geckolib.animation.EasingType.EASE_IN_OUT_SINE : null);
        this.moveController = move;
        controllers.add(move);
    }

    private int animationSerial = -1;
    private RawAnimation shownAnimation = RawAnimation.begin().thenLoop("animation.starved.idle");

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    // ------------------------------------------------------------------------------------------
    // Sounds - vanilla placeholders.
    // ------------------------------------------------------------------------------------------

    /** Ambient breathing is for when it's calm: in a fight the notice/hunger/step/attack sounds carry it. */
    @Override
    public void playAmbientSound() {
        if (this.getTarget() == null && this.tickCount - this.getLastHurtByMobTimestamp() > 100) {
            super.playAmbientSound();
        }
    }

    /** A long ambient clip must not talk over the hurt cry: cut it for nearby players. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            net.minecraft.network.protocol.game.ClientboundStopSoundPacket stop = new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                    ModSounds.STARVED_AMBIENT.getId(), this.getSoundSource());
            for (net.minecraft.server.level.ServerPlayer player : serverLevel.players()) {
                if (player.distanceToSqr(this) < 64.0 * 64.0) {
                    player.connection.send(stop);
                }
            }
        }
        return hurt;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.STARVED_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.STARVED_STEP.get(), 0.5F, 0.9F + this.random.nextFloat() * 0.2F);
    }
}
