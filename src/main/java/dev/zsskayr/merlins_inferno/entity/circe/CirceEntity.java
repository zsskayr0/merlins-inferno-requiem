package dev.zsskayr.merlins_inferno.entity.circe;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Circe, the Beastmaker - the Mundane path's boss of the First Circle, a human sorceress who lives in the Hallowed Grove.
 * <ul>
 *     <li><b>She does not start it.</b> A visitor may walk about her house; she fights whoever hurts her or one of her
 *     {@linkplain GroveBeast beasts}, and nobody else. Left alone long enough she goes home and is whole again.</li>
 *     <li><b>The rod:</b> a swipe, and often a backhand after it.</li>
 *     <li><b>The hex</b> ({@link HexEntity}): a long wind-up, a slow bolt. Hit her hard enough during the wind-up and she loses it.</li>
 *     <li><b>The wolves:</b> her first answer, and again whenever few are left.</li>
 *     <li><b>Second phase:</b> at {@link #UNRAVELS_AT} of her health the spell slips out of her hands. It comes in threes,
 *     more often and badly aimed, and each one costs her some of her own health. It never kills her.</li>
 * </ul>
 */
public class CirceEntity extends PathfinderMob implements GeoEntity {
    public static final double MAX_HEALTH = 300, ATTACK_DAMAGE = 12, MOVEMENT_SPEED = .25;
    public static final float UNRAVELS_AT = .35F, WILD_COST = 4, BREAKS_AT = 18, BURST_DAMAGE = 6;
    /** Speed modifiers at which her feet keep up with the ground: 1.3 m/s and 2.7 m/s. */
    private static final double WALK = .69, RUN = 1;
    /** Ticks GeckoLib takes to blend into a clip before the clip itself starts. */
    private static final int BLEND = 4;
    private static final int HOME_RANGE = 12, LEASH = 44, FORGETS_AFTER = 100, MAX_WOLVES = 4;
    private static final int DEATH_TICKS = BLEND + 80;
    private static final double REACH = 2.7;

    /** What she is doing. Length and the moment it takes effect are the clip's own, in ticks. */
    public enum Act {
        NONE(null, 0, 0),
        SWIPE("swipe", 25, 10), BACKHAND("backhand", 25, 10),
        HEX("cast_hex", 52, 30), WOLVES("call_wolves", 60, 41),
        UNRAVEL("unravel", 68, 39), WILD_HEX("cast_wild", 40, 16),
        STAGGER("stagger", 22, 0), PET("pet_beast", 96, 0);

        @Nullable public final String clip;
        public final int length, strikes;

        Act(@Nullable String clip, int length, int strikes) {
            this.clip = clip;
            this.length = length == 0 ? 0 : length + BLEND;
            this.strikes = strikes == 0 ? -1 : strikes + BLEND;
        }

        boolean casts() { return this == HEX || this == WILD_HEX; }
    }

    private static final int HOWL = 24 + BLEND, WILD_BACKLASH = 21 + BLEND;
    private static final EntityDataAccessor<Byte> ACT = SynchedEntityData.defineId(CirceEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> WILD = SynchedEntityData.defineId(CirceEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation IDLE = loop("idle"), IDLE_WILD = loop("idle_wild"), WALKS = loop("walk"), RUNS = loop("run");
    private static final RawAnimation DIES = RawAnimation.begin().thenPlayAndHold("animation.circe.death");
    private static RawAnimation loop(String clip) { return RawAnimation.begin().thenLoop("animation.circe." + clip); }

    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.merlins_inferno.circe"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    /** The players who have hurt her or a beast of hers in this fight: those she may turn to. */
    private final Set<UUID> foes = new HashSet<>();
    private boolean fighting, opened;
    private int actTick, alone, swipeIn, hexIn, wolvesIn, deathTicks;
    private float heldYaw, hurtWhileCasting;
    /** The house she came with. One called up by an egg has none, and does not come back. */
    @Nullable private CirceHouse house;

    public CirceEntity(EntityType<? extends CirceEntity> type, Level level) {
        super(type, level);
        this.xpReward = 60;
        setPersistenceRequired();
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        this.bar.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.KNOCKBACK_RESISTANCE, .5)
                .add(Attributes.STEP_HEIGHT, 1)
                .add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACT, (byte) 0);
        builder.define(WILD, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Fight());
        this.goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(3, new Pet());
        this.goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, WALK));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, WALK));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    public Act act() { return Act.values()[this.entityData.get(ACT)]; }
    /** Ticks into what she is doing. */
    public int actTick() { return this.actTick; }
    /** The second phase. */
    public boolean wild() { return this.entityData.get(WILD); }
    public boolean fighting() { return this.fighting; }

    private void begin(Act act) {
        Act was = act();
        if (act == Act.NONE && was.clip != null && this.actTick < was.length) stopTriggeredAnim("body", was.clip); // cut short
        this.entityData.set(ACT, (byte) act.ordinal());
        this.actTick = 0;
        this.hurtWhileCasting = 0;
        if (act == Act.NONE) return;
        getNavigation().stop();
        triggerAnim("body", act.clip);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACT.equals(key) && level().isClientSide) this.actTick = 0;
    }

    // ---- who she fights -------------------------------------------------------------------------------------------

    /** Somebody hurt her or hers. */
    public void provoke(@Nullable LivingEntity by) {
        if (by == null || by == this || by instanceof GroveBeast || !isAlive() || !fair(by)) return;
        if (by instanceof Player) this.foes.add(by.getUUID());
        if (!fair(getTarget())) setTarget(by);
        if (this.fighting) return;
        this.fighting = true;
        this.alone = 0;
        this.bar.setVisible(true);
        if (act() == Act.PET) begin(Act.NONE);
    }

    private boolean fair(@Nullable LivingEntity foe) {
        return foe != null && foe.isAlive() && foe.level() == level() && canAttack(foe) && !(foe instanceof Player player && (player.isCreative() || player.isSpectator())) && !strayed(foe);
    }

    private boolean strayed(LivingEntity foe) {
        return foe.distanceToSqr(this) > LEASH * LEASH || hasRestriction() && foe.distanceToSqr(Vec3.atCenterOf(getRestrictCenter())) > LEASH * LEASH;
    }

    @Nullable
    private LivingEntity nextFoe() {
        LivingEntity next = null;
        for (Player player : level().players()) {
            if (this.foes.contains(player.getUUID()) && fair(player) && (next == null || distanceToSqr(player) < distanceToSqr(next))) next = player;
        }
        return next;
    }

    /** Nobody is left to fight: she is as she was before it. */
    private void calmDown() {
        this.fighting = this.opened = false;
        this.foes.clear();
        this.swipeIn = this.hexIn = this.wolvesIn = 0;
        this.entityData.set(WILD, false);
        setTarget(null);
        setAggressive(false);
        setHealth(getMaxHealth());
        this.bar.setVisible(false);
        if (act() != Act.NONE) begin(Act.NONE);
        for (GroveWolf wolf : pack(48)) wolf.calmDown();
    }

    private List<GroveWolf> pack(double range) {
        return level().getEntitiesOfClass(GroveWolf.class, getBoundingBox().inflate(range), LivingEntity::isAlive);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof GroveBeast || source.getDirectEntity() instanceof HexEntity) return false;
        // in Peaceful she cannot answer, so she cannot be wounded either
        if (level().getDifficulty() == Difficulty.PEACEFUL && GroveBeast.culprit(source) instanceof Player player && !player.isCreative()) return false;
        float before = getHealth();
        boolean hurt = super.hurt(source, amount);
        if (!hurt || level().isClientSide || !isAlive()) return hurt;
        provoke(GroveBeast.culprit(source));
        if (act().casts() && this.actTick < act().strikes && source.getEntity() != null) {
            this.hurtWhileCasting += before - getHealth();
            if (this.hurtWhileCasting >= BREAKS_AT) {
                this.hexIn = wild() ? 40 : 80;
                begin(Act.STAGGER);
                playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1, .8F);
            }
        }
        return hurt;
    }

    // ---- what she does ---------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.swipeIn > 0) this.swipeIn--;
        if (this.hexIn > 0) this.hexIn--;
        if (this.wolvesIn > 0) this.wolvesIn--;
        if (this.fighting) {
            if (!fair(getTarget())) setTarget(nextFoe());
            if (getTarget() != null) this.alone = 0;
            else if (++this.alone > FORGETS_AFTER) calmDown();
        } else if (getHealth() < getMaxHealth() && this.tickCount % 20 == 0) {
            heal(5);
        }
        setAggressive(this.fighting && getTarget() != null);
        this.bar.setProgress(getHealth() / getMaxHealth());

        Act act = act();
        if (act == Act.NONE) return;
        this.actTick++;
        if (act == Act.PET) turn(this.heldYaw, 12);
        else if (getTarget() != null && (this.actTick <= act.strikes || act == Act.WOLVES)) turn(yawTo(getTarget()), act == Act.HEX ? 9 : 16);
        happen(act);
        if (this.actTick >= act.length && act() == act) end(act);
    }

    private void happen(Act act) {
        LivingEntity foe = getTarget();
        if (act == Act.WOLVES && this.actTick == HOWL) playSound(SoundEvents.WOLF_HOWL, 2, 1);
        if (act.casts() && this.actTick == BLEND) playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1, act == Act.HEX ? 1.2F : 1.6F);
        if (act == Act.UNRAVEL && this.actTick == BLEND) playSound(SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 1.5F, .8F);
        if (act == Act.WILD_HEX && this.actTick == WILD_BACKLASH) backlash();
        if (this.actTick != act.strikes) return;
        switch (act) {
            case SWIPE, BACKHAND -> {
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.2F);
                strike();
            }
            case HEX -> {
                loose(foe, 0);
                this.hexIn = 110;
            }
            case WILD_HEX -> {
                for (int i = -1; i <= 1; i++) loose(foe, i * 24 + (this.random.nextFloat() - .5F) * 22);
                this.hexIn = 45;
            }
            case WOLVES -> sendWolves(foe);
            case UNRAVEL -> burst();
            default -> {}
        }
    }

    private void end(Act act) {
        LivingEntity foe = getTarget();
        boolean again = act == Act.SWIPE && foe != null && distanceTo(foe) < REACH + .6 && this.random.nextFloat() < .6F;
        begin(again ? Act.BACKHAND : Act.NONE);
        if (!again && (act == Act.SWIPE || act == Act.BACKHAND)) this.swipeIn = 22;
    }

    /** Everyone within the rod's reach and in front of her. */
    private void strike() {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        for (LivingEntity one : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(REACH), one -> one == getTarget() || one instanceof Player player && this.foes.contains(player.getUUID()))) {
            Vec3 to = one.position().subtract(position()).multiply(1, 0, 1);
            if (!fair(one) || to.length() - one.getBbWidth() / 2 > REACH || to.lengthSqr() > .4 && to.normalize().dot(ahead) < .3) continue;
            doHurtTarget(one);
        }
    }

    /** One bolt from the tip of the rod, {@code aside} degrees off her foe. */
    private void loose(@Nullable LivingEntity foe, float aside) {
        Vec3 from = fromHer(.15, 1.4, .8);
        Vec3 along = foe == null ? Vec3.directionFromRotation(0, getYRot()) : foe.getBoundingBox().getCenter().subtract(from);
        HexEntity.loose(this, from, along.yRot(-aside * Mth.DEG_TO_RAD));
        playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 1, 1.2F);
    }

    /** The spell bites the hand it slipped from. It leaves her a last breath: only somebody else can take it. */
    private void backlash() {
        float cost = Math.min(WILD_COST, getHealth() - 1);
        if (cost <= 0) return;
        int spared = this.invulnerableTime;
        this.invulnerableTime = 0;
        hurt(damageSources().magic(), cost);
        this.invulnerableTime = spared; // it takes nothing from the next blow
    }

    private void burst() {
        playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 2, .6F);
        for (int i = 0; i < 10; i++) HexEntity.loose(this, position().add(0, 1.1, 0), Vec3.directionFromRotation(0, getYRot() + i * 36));
        for (LivingEntity near : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4), one -> one == getTarget() || one instanceof Player player && this.foes.contains(player.getUUID()))) {
            if (!fair(near)) continue;
            near.hurt(damageSources().indirectMagic(this, this), BURST_DAMAGE);
            near.knockback(1.1, getX() - near.getX(), getZ() - near.getZ());
        }
    }

    /** The wolves of the house turn on her foe; the forest sends the rest. */
    private void sendWolves(@Nullable LivingEntity foe) {
        this.wolvesIn = wild() ? 700 : 500;
        if (foe == null || !(level() instanceof ServerLevel world)) return;
        List<GroveWolf> pack = pack(32);
        pack.forEach(wolf -> wolf.sic(foe));
        for (int i = pack.size(), tries = 0; i < MAX_WOLVES && tries < 24; tries++) {
            double angle = this.random.nextDouble() * Math.PI * 2, far = 9 + this.random.nextDouble() * 5;
            BlockPos at = footing(world, BlockPos.containing(foe.getX() + Math.cos(angle) * far, getY(), foe.getZ() + Math.sin(angle) * far));
            GroveWolf wolf = at == null ? null : ModEntityTypes.GROVE_WOLF.get().create(world);
            if (wolf == null) continue;
            wolf.markCalled();
            wolf.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, (float) Math.toDegrees(angle) + 90, 0);
            if (!world.noCollision(wolf)) continue;
            wolf.finalizeSpawn(world, world.getCurrentDifficultyAt(at), MobSpawnType.MOB_SUMMONED, null);
            world.addFreshEntity(wolf);
            wolf.sic(foe);
            i++;
        }
    }

    /** Open ground near her own height, or none. */
    @Nullable
    private BlockPos footing(ServerLevel world, BlockPos about) {
        if (!world.hasChunkAt(about)) return null;
        BlockPos top = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, about);
        return Math.abs(top.getY() - getY()) <= 6 && world.getBlockState(top.below()).isFaceSturdy(world, top.below(), Direction.UP) && world.getFluidState(top).isEmpty() ? top : null;
    }

    private float yawTo(Entity at) { return (float) (Mth.atan2(at.getZ() - getZ(), at.getX() - getX()) * Mth.RAD_TO_DEG) - 90; }

    private void turn(float yaw, float most) {
        setYRot(Mth.approachDegrees(getYRot(), yaw, most));
        this.yHeadRot = this.yBodyRot = getYRot();
    }

    /** A point of her own frame: to her right, up from her feet, ahead. */
    private Vec3 fromHer(double right, double up, double ahead) {
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        return new Vec3(getX() - cos * right - sin * ahead, getY() + up, getZ() - sin * right + cos * ahead);
    }

    /** While she does something her whole body faces where she faces. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (act() == Act.NONE) super.clientTick();
                else yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 20);
            }
        };
    }

    private final class Fight extends Goal {
        private int path;

        Fight() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { return fighting && getTarget() != null; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { this.path = 0; }
        @Override public void stop() { getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity foe = getTarget();
            if (foe == null) return;
            getLookControl().setLookAt(foe, 30, 30);
            if (act() != Act.NONE) {
                getNavigation().stop();
                return;
            }
            Act next = choose(foe);
            if (next != null) {
                begin(next);
                return;
            }
            double far = distanceTo(foe);
            // she waits for the spell at arm's length of a room rather than walk into a sword
            if (hexIn < 25 && !wild() && far > 5 && far < 12 && hasLineOfSight(foe)) getNavigation().stop();
            else if (far < REACH - .7) getNavigation().stop();
            else if (--this.path <= 0) {
                this.path = 8;
                getNavigation().moveTo(foe, wild() ? RUN * 1.1 : RUN);
            }
        }

        @Nullable
        private Act choose(LivingEntity foe) {
            if (!wild() && getHealth() <= getMaxHealth() * UNRAVELS_AT) {
                entityData.set(WILD, true);
                return Act.UNRAVEL;
            }
            double far = distanceTo(foe);
            boolean sees = hasLineOfSight(foe);
            if (!opened) {
                opened = true;
                hexIn = 50;
                return Act.WOLVES;
            }
            if (far < REACH && swipeIn == 0 && sees) return Act.SWIPE;
            if (hexIn == 0 && sees && far < 22) {
                if (wild()) return Act.WILD_HEX;
                if (far > 3.5) return Act.HEX;
            }
            return wolvesIn == 0 && far > 4 && pack(32).size() < 2 ? Act.WOLVES : null;
        }
    }

    /** Goes to one of her beasts and strokes it. The clip has the animal at her left. */
    private final class Pet extends Goal {
        private static final double NEAR = 1.25;
        @Nullable private Mob beast;
        private int patience;

        Pet() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override
        public boolean canUse() {
            if (fighting || random.nextInt(reducedTickDelay(260)) != 0) return false;
            this.beast = null;
            for (Mob mob : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(9, 3, 9), mob -> mob instanceof GroveBeast beast && !beast.busy() && mob.isAlive())) {
                if (this.beast == null || distanceToSqr(mob) < distanceToSqr(this.beast)) this.beast = mob;
            }
            return this.beast != null;
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { this.patience = 160; }

        @Override
        public boolean canContinueToUse() {
            return !fighting && this.beast != null && this.beast.isAlive() && (act() == Act.PET || --this.patience > 0);
        }

        @Override
        public void stop() {
            if (this.beast != null) ((GroveBeast) this.beast).holdStill(0, null);
            if (act() == Act.PET) begin(Act.NONE);
            this.beast = null;
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (act() == Act.PET) return;
            getLookControl().setLookAt(this.beast, 20, 30);
            if (distanceTo(this.beast) > NEAR) {
                ((GroveBeast) this.beast).holdStill(20, CirceEntity.this);
                if (this.patience % 10 == 0) getNavigation().moveTo(this.beast, WALK);
                return;
            }
            ((GroveBeast) this.beast).holdStill(Act.PET.length, CirceEntity.this);
            heldYaw = yawTo(this.beast) + 62;
            begin(Act.PET);
            this.patience = 0;
        }
    }

    // ---- seen by the players ---------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide || !isAlive()) return;
        Act act = act();
        if (act != Act.NONE) this.actTick++;
        if (act.casts() && this.actTick > BLEND && this.actTick < act.strikes) {
            // light gathers at the rod, held up at her right
            double grown = (double) this.actTick / act.strikes, turn = this.tickCount * .9;
            Vec3 tip = fromHer(.3 + Math.cos(turn) * .3 * (1 - grown), 2.15, .15 + Math.sin(turn) * .3 * (1 - grown));
            level().addParticle(HexEntity.VIOLET, tip.x, tip.y, tip.z, 0, 0, 0);
            if (grown > .5) level().addParticle(HexEntity.PALE, tip.x, tip.y, tip.z, 0, 0, 0);
        } else if (act == Act.UNRAVEL && this.actTick < act.strikes + 12) {
            for (int i = 0; i < 3; i++) level().addParticle(HexEntity.VIOLET, getRandomX(.9), getRandomY(), getRandomZ(.9), 0, .05, 0);
        } else if (wild() && this.tickCount % 3 == 0) {
            Vec3 hand = fromHer(.3, 1.1 + this.random.nextDouble() * .5, .3);
            level().addParticle(HexEntity.VIOLET, hand.x, hand.y, hand.z, 0, 0, 0);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<CirceEntity> body = new AnimationController<>(this, "body", BLEND, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DIES);
            if (state.getLimbSwingAmount() > .08F) return state.setAndContinue(isAggressive() ? RUNS : WALKS);
            return state.setAndContinue(wild() ? IDLE_WILD : IDLE);
        });
        for (Act act : Act.values()) if (act.clip != null) body.triggerableAnim(act.clip, RawAnimation.begin().thenPlay("animation.circe." + act.clip));
        controllers.add(body);
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return this.animations; }

    // ---- the end ---------------------------------------------------------------------------------------------------

    /** With her gone the wolves have nobody to fight for. */
    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (level().isClientSide || !isDeadOrDying()) return;
        if (this.house != null && level() instanceof ServerLevel world) CirceReturns.get(world).fell(this.house, world);
        this.fighting = false;
        this.bar.setProgress(0);
        if (act().clip != null) stopTriggeredAnim("body", act().clip);
        this.entityData.set(ACT, (byte) 0);
        for (GroveWolf wolf : pack(48)) wolf.calmDown();
    }

    /** Stays for the whole death clip instead of vanilla's 20 ticks. */
    @Override
    protected void tickDeath() {
        if (++this.deathTicks < DEATH_TICKS || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    // ---- her house, her bar, her voice -----------------------------------------------------------------------------

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        if (!hasRestriction()) restrictTo(blockPosition(), HOME_RANGE);
        return super.finalizeSpawn(level, difficulty, spawnType, data);
    }

    public void livesIn(CirceHouse house) { this.house = house; }
    @Nullable public CirceHouse house() { return this.house; }
    /** She stays in the world her house is in. */
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.house != null) tag.put("House", this.house.save());
        if (hasRestriction()) tag.putLong("Home", getRestrictCenter().asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("House")) this.house = CirceHouse.load(tag.getCompound("House"));
        if (tag.contains("Home")) restrictTo(BlockPos.of(tag.getLong("Home")), HOME_RANGE);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public void startSeenByPlayer(ServerPlayer player) { super.startSeenByPlayer(player); this.bar.addPlayer(player); }
    @Override public void stopSeenByPlayer(ServerPlayer player) { super.stopSeenByPlayer(player); this.bar.removePlayer(player); }
    @Override public void remove(RemovalReason reason) { this.bar.removeAllPlayers(); super.remove(reason); }

    // A person's voice, and nothing of the vanilla witch's, until she has her own.
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PLAYER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.PLAYER_DEATH; }
    @Override public float getVoicePitch() { return 1.15F + this.random.nextFloat() * .1F; }
}
