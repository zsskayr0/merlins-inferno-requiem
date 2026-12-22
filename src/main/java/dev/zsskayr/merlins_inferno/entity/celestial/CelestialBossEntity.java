package dev.zsskayr.merlins_inferno.entity.celestial;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import dev.zsskayr.merlins_inferno.celestial.AngelOrigin;
import dev.zsskayr.merlins_inferno.celestial.CelestialPursuitHandler;
import dev.zsskayr.merlins_inferno.celestial.CelestialStage;

/**
 * What Gevri'el and Mikha'el share: a named angel the heavens send after a sinner ({@link #hunted()}). One spawned any other
 * way (spawn egg, command) hunts nobody in particular and has no bearing on the world's pursuit.
 * <p>
 * A hunting Celestial belongs to its manifestation only: it is never written to disk ({@link #shouldBeSaved}), so a chunk
 * unload, a restart or a crash simply ends the manifestation and can never duplicate it. Every second it checks its prey;
 * when the prey is gone, too far, in another dimension, or the manifestation has run too long, it ascends
 * ({@link CelestialPursuitHandler#checkHunter}). When it falls, the handler records the world's victory.
 * <p>
 * Rewards (loot and experience) only come with a valid defeat ({@link CelestialPursuitHandler#isValidDefeat}): a death no
 * player had a hand in earns nothing. They are placed at a safe spot ({@link #rewardOrigin}); see
 * {@code celestial.CelestialRewardHandler} for the rest of the delivery chain.
 * <p>
 * The fight is provisional (a melee brute with a boss bar); the final models, animations and movesets come later. Hooks for
 * them: {@link #onMeleeHit}, {@link #hunterTick}, and the per-boss attribute builders. The renderer is a placeholder too
 * ({@code client.CelestialPlaceholderRenderer}).
 * <p>
 * An angel called at a divine altar ({@link AngelOrigin#ALTAR}) is the same angel with another purpose: it belongs to its
 * altar ({@code blockentity.DivineAltarBlockEntity}), which keeps the encounter; it is never saved either, stays leashed to
 * the altar, drops from its own tables ({@code entities/<angel>_altar}, {@code chests/boss/<angel>_altar}) and its fall never
 * touches the world's pursuit.
 */
public abstract class CelestialBossEntity extends Monster implements dev.zsskayr.merlins_inferno.event.BossRewardChestHandler.RewardAnchored {
    private static final int CHECK_INTERVAL = 20;

    private final ServerBossEvent bossEvent;
    /** The sinner this angel was sent after; {@code null} when it was not sent by the pursuit. */
    @Nullable
    private UUID hunted;
    /** Players who hurt it during this life: any of them makes its fall the world's victory (see the handler). */
    private final Set<UUID> contributors = new HashSet<>();
    private boolean ascending;
    /** Decided once, just before the death's loot is dropped: whether this death earns rewards. */
    private boolean rewardsEarned;
    /** The last block it stood on solid, dry ground: where its rewards go if it falls somewhere unsafe. */
    @Nullable
    private net.minecraft.core.BlockPos lastSafeGround;
    private AngelOrigin origin = AngelOrigin.PERSECUTION;
    /** An altar angel's altar, and the ground before it where it descended (its rewards go there). */
    @Nullable
    private net.minecraft.core.BlockPos altarPos;
    @Nullable
    private net.minecraft.core.BlockPos altarGround;

    protected CelestialBossEntity(EntityType<? extends CelestialBossEntity> type, Level level, BossEvent.BossBarColor barColor) {
        super(type, level);
        this.bossEvent = new ServerBossEvent(type.getDescription(), barColor, BossEvent.BossBarOverlay.NOTCHED_10);
        this.setPersistenceRequired();
    }

    /** Which step of the pursuit this Celestial is. */
    public abstract CelestialStage stage();

    // --- AI (provisional) ---

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.registerCombatGoals();
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 24.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HuntPreyGoal(this));
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
        // The Angelical route purges the unholy: undead, demons, witches.
        this.targetSelector.addGoal(4, dev.zsskayr.merlins_inferno.entity.ai.FactionTargets.huntForAngels(this));
    }

    /** The fight itself. The provisional melee brute by default; an angel with its own moveset replaces it. */
    protected void registerCombatGoals() {
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
    }

    /** After the altar's leash pulled this angel back: per-boss cleanup of anything it had under way. */
    protected void onLeashed() {
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            this.onMeleeHit(target);
        }
        return hit;
    }

    /** A landed melee blow: per-boss extras (provisional). */
    protected void onMeleeHit(Entity target) {
    }

    /** Every server tick while alive, for per-boss abilities (provisional). */
    protected void hunterTick(ServerLevel level) {
    }

    // --- origin: the pursuit's, or an altar's ---

    public AngelOrigin origin() {
        return this.origin;
    }

    /** Makes this an altar angel, bound to the altar at {@code altar}; {@code ground} is where it descends and its rewards go. */
    public void bindToAltar(net.minecraft.core.BlockPos altar, net.minecraft.core.BlockPos ground) {
        this.origin = AngelOrigin.ALTAR;
        this.altarPos = altar.immutable();
        this.altarGround = ground.immutable();
        this.hunted = null;
    }

    @Nullable
    public net.minecraft.core.BlockPos altarPos() {
        return this.altarPos;
    }

    /** The loot table of this angel's origin: an altar angel drops from {@code entities/<angel>_altar}. */
    @Override
    protected net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> getDefaultLootTable() {
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> base = super.getDefaultLootTable();
        if (this.origin != AngelOrigin.ALTAR) {
            return base;
        }
        net.minecraft.resources.ResourceLocation id = base.location();
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_altar"));
    }

    @Override
    @Nullable
    public net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> rewardChestTable() {
        if (this.origin != AngelOrigin.ALTAR) {
            return null; // the usual chests/boss/<angel>
        }
        net.minecraft.resources.ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(this.getType());
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "chests/boss/" + id.getPath() + "_altar"));
    }

    /** An altar angel that strays beyond the leash is brought back before its altar. */
    private void keepToAltar() {
        if (this.altarGround == null) {
            return;
        }
        double radius = dev.zsskayr.merlins_inferno.Config.divineAltar.leashRadius();
        if (this.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(this.altarPos)) > radius * radius) {
            this.stopRiding();
            this.teleportTo(this.altarGround.getX() + 0.5, this.altarGround.getY(), this.altarGround.getZ() + 0.5);
            this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            this.fallDistance = 0.0F;
            this.onLeashed();
            if (this.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.0, this.getZ(), 30, 0.4, 1.0, 0.4, 0.05);
            }
        }
    }

    // --- the hunt ---

    @Nullable
    public UUID hunted() {
        return this.hunted;
    }

    public void setHunted(@Nullable UUID player) {
        this.hunted = player;
    }

    public boolean wasHurtBy(UUID player) {
        return this.contributors.contains(player);
    }

    public boolean wasHurtByAnyPlayer() {
        return !this.contributors.isEmpty();
    }

    /** The online player this Celestial hunts, or {@code null}. */
    @Nullable
    public ServerPlayer prey() {
        if (this.hunted == null || !(this.level() instanceof ServerLevel level)) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(this.hunted);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) {
            return;
        }
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        if (!this.isAlive()) {
            return;
        }
        this.hunterTick(level);
        if (this.tickCount % 10 == 0 && this.onGround() && !this.isInLiquid()) {
            this.lastSafeGround = this.blockPosition();
        }
        if (this.hunted != null && this.tickCount % CHECK_INTERVAL == 0) {
            CelestialPursuitHandler.checkHunter(this);
        }
        if (this.origin == AngelOrigin.ALTAR && this.altarPos != null && this.tickCount % CHECK_INTERVAL == 0) {
            this.keepToAltar();
        }
    }

    /** Leaves the world in a column of light, dropping nothing. The pursuit bookkeeping is the caller's. */
    public void ascend() {
        if (this.ascending || this.isRemoved()) {
            return;
        }
        this.ascending = true;
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.0, this.getZ(), 60, 0.4, 1.6, 0.4, 0.08);
            level.playSound(null, this.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.5F, 1.4F);
        }
        this.discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide && source.getEntity() instanceof Player player) {
            this.contributors.add(player.getUUID());
        }
        return hurt;
    }

    public void setLastSafeGround(@Nullable net.minecraft.core.BlockPos pos) {
        this.lastSafeGround = pos;
    }

    public boolean rewardsEarned() {
        return this.rewardsEarned;
    }

    /** Players who may claim its rewards if they must be held in custody: everyone who fought it, and its prey. */
    public Set<UUID> rewardClaimants() {
        Set<UUID> claimants = new HashSet<>(this.contributors);
        if (this.hunted != null) {
            claimants.add(this.hunted);
        }
        return claimants;
    }

    /**
     * Where its rewards belong: where the loot lands below the death spot if that is solid, dry ground within reach; else the
     * last safe ground it stood on, if that is still safe; else {@code null} (the rewards go into custody).
     */
    @Override
    @Nullable
    public net.minecraft.core.BlockPos rewardOrigin() {
        if (this.origin == AngelOrigin.ALTAR && this.altarGround != null) {
            return this.altarGround; // always beside its altar
        }
        net.minecraft.core.BlockPos here = this.blockPosition();
        java.util.OptionalInt landing = dev.zsskayr.merlins_inferno.celestial.CelestialRewards.landingY(
                y -> groundAt(here.atY(y)), here.getY(), this.level().getMinBuildHeight());
        if (landing.isPresent()) {
            return here.atY(landing.getAsInt());
        }
        if (this.lastSafeGround != null && this.level().isLoaded(this.lastSafeGround)) {
            net.minecraft.core.BlockPos ground = this.lastSafeGround;
            java.util.OptionalInt again = dev.zsskayr.merlins_inferno.celestial.CelestialRewards.landingY(
                    y -> groundAt(ground.atY(y)), ground.getY(), this.level().getMinBuildHeight());
            if (again.isPresent() && again.getAsInt() >= ground.getY() - 2) {
                return ground.atY(again.getAsInt());
            }
        }
        return null;
    }

    private dev.zsskayr.merlins_inferno.celestial.CelestialRewards.Ground groundAt(net.minecraft.core.BlockPos pos) {
        if (!this.level().isInWorldBounds(pos) || !this.level().isLoaded(pos)) {
            return dev.zsskayr.merlins_inferno.celestial.CelestialRewards.Ground.AIR;
        }
        net.minecraft.world.level.block.state.BlockState state = this.level().getBlockState(pos);
        if (!state.getFluidState().isEmpty()) {
            return dev.zsskayr.merlins_inferno.celestial.CelestialRewards.Ground.FLUID;
        }
        return state.getCollisionShape(this.level(), pos).isEmpty()
                ? dev.zsskayr.merlins_inferno.celestial.CelestialRewards.Ground.AIR
                : dev.zsskayr.merlins_inferno.celestial.CelestialRewards.Ground.SOLID;
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        if (this.rewardsEarned) {
            super.dropAllDeathLoot(level, source);
        }
    }

    @Override
    public boolean shouldDropExperience() {
        return this.rewardsEarned && super.shouldDropExperience();
    }

    @Override
    public void die(DamageSource source) {
        boolean wasDead = this.dead;
        if (!wasDead && !this.isRemoved() && this.level() instanceof ServerLevel) {
            this.rewardsEarned = CelestialPursuitHandler.isValidDefeat(this);
        }
        super.die(source);
        if (!wasDead && this.level() instanceof ServerLevel && this.hunted != null) {
            CelestialPursuitHandler.onHunterFell(this);
        }
        if (!wasDead && this.level() instanceof ServerLevel level && this.origin == AngelOrigin.ALTAR && this.altarPos != null) {
            dev.zsskayr.merlins_inferno.blockentity.DivineAltarBlockEntity.onAngelDied(level, this.altarPos, this, this.rewardsEarned);
        }
    }

    // --- persistence: a hunter lives only as long as its manifestation ---

    @Override
    public boolean shouldBeSaved() {
        return this.hunted == null && this.origin != AngelOrigin.ALTAR && super.shouldBeSaved();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.hunted != null) {
            tag.putUUID("Hunted", this.hunted);
        }
        if (this.lastSafeGround != null) {
            tag.putLong("SafeGround", this.lastSafeGround.asLong());
        }
        tag.putString("Origin", this.origin.id());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.hunted = tag.hasUUID("Hunted") ? tag.getUUID("Hunted") : null;
        this.lastSafeGround = tag.contains("SafeGround") ? net.minecraft.core.BlockPos.of(tag.getLong("SafeGround")) : null;
        // an altar angel is never saved (its altar keeps the encounter), so any angel read back is a pursuit one
        this.origin = AngelOrigin.PERSECUTION;
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }

    // --- boss bar ---

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }
}
