package dev.zsskayr.merlins_inferno.entity.circe;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/** A pig of Circe's house. It stays about the place, never fights, and looks at people for too long. */
public class GrovePig extends Pig implements GroveBeast {
    private static final int HOME_RANGE = 10;

    private int still;
    @Nullable private Entity watched;

    public GrovePig(EntityType<? extends GrovePig> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.25));
        this.goalSelector.addGoal(2, new Hold(this));
        this.goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 1));
        this.goalSelector.addGoal(4, new Greet(this, 1));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .9));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10, .2F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (this.still > 0 && --this.still == 0) this.watched = null;
    }

    @Override public void holdStill(int ticks, @Nullable Entity at) { this.still = ticks; this.watched = at; }
    @Override public int stillFor() { return this.still; }
    @Override @Nullable public Entity watched() { return this.watched; }
    @Override public boolean busy() { return this.still > 0 || getLastHurtByMob() != null; }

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
        restrictTo(blockPosition(), HOME_RANGE);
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
        if (tag.contains("GroveHome")) restrictTo(BlockPos.of(tag.getLong("GroveHome")), HOME_RANGE);
    }

    /** Lightning only hurts it: it turns into nothing else. */
    @Override
    public void thunderHit(ServerLevel level, LightningBolt lightning) {
        hurt(damageSources().lightningBolt(), lightning.getDamage());
    }

    // nobody's livestock
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) { return InteractionResult.PASS; }
    @Override public boolean isSaddleable() { return false; }
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public boolean canMate(Animal other) { return false; }
    @Override public boolean canBeLeashed() { return false; }
}
