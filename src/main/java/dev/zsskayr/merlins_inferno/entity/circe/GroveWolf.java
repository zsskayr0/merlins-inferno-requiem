package dev.zsskayr.merlins_inferno.entity.circe;

import javax.annotation.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.WolfVariants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * A wolf of Circe's house. It guards the place, never fights first, and cannot be tamed, bred or led away. Those she
 * {@linkplain #called() calls} in a fight come out of the forest, and are gone when it is over.
 */
public class GroveWolf extends Wolf implements GroveBeast {
    private static final int HOME_RANGE = 14, CHASE_RANGE = 48;

    private boolean called;
    private int still, sitting;
    @Nullable private Entity watched;

    public GroveWolf(EntityType<? extends GroveWolf> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Wolf.createAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new Hold(this));
        this.goalSelector.addGoal(2, new LeapAtTargetGoal(this, .4F));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        this.goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, .9));
        this.goalSelector.addGoal(5, new Greet(this, .8));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, .8, .0005F));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 14, .2F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /** Sets it on {@code prey}. */
    public void sic(LivingEntity prey) {
        if (prey == this || prey instanceof GroveBeast || prey instanceof CirceEntity || !canAttack(prey)) return;
        rise();
        if (hasRestriction()) restrictTo(getRestrictCenter(), CHASE_RANGE); // a guard may leave its post to chase
        setTarget(prey);
    }

    /** The fight is over for it. */
    public void calmDown() {
        setTarget(null);
        stopBeingAngry();
        if (hasRestriction()) restrictTo(getRestrictCenter(), HOME_RANGE);
        if (this.called && level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY(.5), getZ(), 12, .3, .3, .3, .02);
            discard();
        }
    }

    /** One that answered her call rather than one of the house. */
    public boolean called() { return this.called; }
    void markCalled() { this.called = true; this.xpReward = 0; }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.still > 0 && --this.still == 0) this.watched = null;
        LivingEntity prey = getTarget();
        if (prey != null && (!prey.isAlive() || !canAttack(prey) || distanceToSqr(prey) > CHASE_RANGE * CHASE_RANGE)) calmDown();
        if (this.called && getTarget() == null && this.tickCount > 100) calmDown();
        if (isRemoved()) return;
        // guards sit down for a while now and then, and get up by themselves
        if (this.sitting > 0) {
            getNavigation().stop();
            if (--this.sitting == 0 || busy()) rise();
        } else if (!busy() && getNavigation().isDone() && onGround() && this.random.nextInt(400) == 0) {
            this.sitting = 300 + this.random.nextInt(500);
            setInSittingPose(true);
        }
    }

    private void rise() {
        this.sitting = 0;
        setInSittingPose(false);
    }

    @Override public void holdStill(int ticks, @Nullable Entity at) { rise(); this.still = ticks; this.watched = at; }
    @Override public int stillFor() { return this.still; }
    @Override @Nullable public Entity watched() { return this.watched; }
    @Override public boolean busy() { return getTarget() != null || this.still > 0; }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof CirceEntity || source.getEntity() instanceof GroveBeast) return false;
        boolean hurt = super.hurt(source, amount);
        if (hurt) GroveBeast.cry(this, source);
        return hurt;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData group = super.finalizeSpawn(level, difficulty, spawnType, data);
        setAge(0);
        level.registryAccess().registryOrThrow(Registries.WOLF_VARIANT).getHolder(WolfVariants.ASHEN).ifPresent(this::setVariant);
        if (!this.called) restrictTo(blockPosition(), HOME_RANGE);
        return group;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (hasRestriction()) tag.putLong("GroveHome", getRestrictCenter().asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("GroveHome")) restrictTo(net.minecraft.core.BlockPos.of(tag.getLong("GroveHome")), HOME_RANGE);
    }

    /** One she called is of the fight: it is not kept with the world. */
    @Override public boolean shouldBeSaved() { return !this.called && super.shouldBeSaved(); }

    // nobody's pet
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) { return InteractionResult.PASS; }
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public boolean canMate(Animal other) { return false; }
    @Override public boolean canBeLeashed() { return false; }
}
