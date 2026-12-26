package dev.zsskayr.merlins_inferno.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import dev.zsskayr.merlins_inferno.compat.OptionalNumismatic;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModEnchantments;
import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * The Hallowed Grove's guardian spirit - "stats de um zombie" (same base numbers as
 * {@link net.minecraft.world.entity.monster.Zombie}, see {@link #createAttributes()}), but not a
 * {@code Zombie} subclass: that would drag in zombie-specific baggage this mob shouldn't have
 * (burning in daylight, converting to a drowned in water, calling reinforcements, breaking doors,
 * attacking villagers/players). Instead this is a fresh {@link PathfinderMob} that just copies the
 * numbers.
 * <p>
 * Neutral toward the player by default - never attacks first, and (per the design doc, 4.1) never
 * retaliates either, even if hit; that's a deliberate combat-balance decision left for later, not
 * an oversight. It does proactively hunt anything tagged {@link EntityTypeTags#UNDEAD} on sight -
 * except the {@link DullahanEntity}, which is far too strong for it: it flees from that one.
 * <p>
 * 3 skin variants (see {@link #getVariant()}), randomized on spawn. Animated with GeckoLib (see the animation notes below).
 * Implements {@link Trader} directly (rather than extending {@code AbstractVillager}, which
 * drags in the profession/reputation/leveling system this doesn't need) for a single fixed trade -
 * emeralds for Mundane Essence, see the trade list - closing the loop the design doc
 * describes: without this trade, raw
 * Rowanwood collected from the tree has no way to become the finished Sylvan Ingot. Only spawns
 * in the Hallowed Grove (see {@code ModBiomeProvider}'s mob spawn list - it's simply never added
 * to any other biome); a dedicated grove/sanctuary landmark structure to guarantee a spawn is
 * recommended but out of scope for now (design doc 4.3).
 */
public class DruidEntity extends PathfinderMob implements Trader, GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(DruidEntity.class, EntityDataSerializers.INT);
    /** Mirrors {@link #tradingPlayer} (server-only) so the client can play the welcoming pose. */
    private static final EntityDataAccessor<Boolean> DATA_TRADING = SynchedEntityData.defineId(DruidEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private Player tradingPlayer;
    public DruidEntity(EntityType<? extends DruidEntity> type, Level level) {
        super(type, level);
    }

    /** Same base numbers as {@code Zombie.createAttributes()} - see the class javadoc for why this isn't just extending Zombie. */
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.FOLLOW_RANGE, 35.0)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 2.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, 0);
        builder.define(DATA_TRADING, false);
    }

    // --- Animation (GeckoLib, clips in animations/druid.animation.json; see src/Models/druid/animate_druid.py).
    // One "move" controller owns the whole pose, decided fresh every frame; the blessing gesture is a one-shot on its own
    // controller that only ever starts while the druid stands idle, and begins and ends on the idle pose, so it never pops. ---

    private static final RawAnimation IDLE_ANIMATION = RawAnimation.begin().thenLoop("animation.druid.idle");
    private static final RawAnimation WALK_ANIMATION = RawAnimation.begin().thenLoop("animation.druid.walk");
    private static final RawAnimation STALK_ANIMATION = RawAnimation.begin().thenLoop("animation.druid.stalk");
    private static final RawAnimation TRADE_ANIMATION = RawAnimation.begin().thenLoop("animation.druid.trade");
    /** Made by hand (docs trade_ui/give): from the trading pose he holds his hand out and comes back to it. */
    private static final RawAnimation GIVE_ANIMATION = RawAnimation.begin().thenPlay("animation.druid.give");
    private static final RawAnimation ATTACK_ANIMATION = RawAnimation.begin().thenPlay("animation.druid.attack");
    private static final RawAnimation DEATH_ANIMATION = RawAnimation.begin().thenPlayAndHold("animation.druid.death");
    private static final RawAnimation BLESS_ANIMATION = RawAnimation.begin().thenPlay("animation.druid.bless");

    private static final float MOVING_LIMB_SWING = 0.02F;
    /** The attack clip lasts one second; the melee goal may swing sooner, which would restart it mid-strike. */
    private static final int ATTACK_CLIP_TICKS = 20;
    /** The death clip is 2.4 s; the body lingers a little past it so the last pose is held before it vanishes. */
    private static final int DEATH_ANIMATION_TICKS = 50;
    /** The blessing clip is 3.6 s (72 ticks). */
    private static final int BLESS_CLIP_TICKS = 72;

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private int lastAttackClipTick = -ATTACK_CLIP_TICKS;
    private int nextBlessTick = 600;
    private int deathTicks;

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 8, state -> {
            if (this.isDeadOrDying()) {
                return state.setAndContinue(DEATH_ANIMATION);
            }
            if (this.isTradingSynced()) {
                return state.setAndContinue(TRADE_ANIMATION);
            }
            if (state.getLimbSwingAmount() > MOVING_LIMB_SWING) {
                return state.setAndContinue(this.isAggressive() ? STALK_ANIMATION : WALK_ANIMATION);
            }
            return state.setAndContinue(IDLE_ANIMATION);
        }).triggerableAnim("attack", ATTACK_ANIMATION));
        controllers.add(new AnimationController<>(this, "gesture", 10, state -> PlayState.STOP)
                .triggerableAnim("bless", BLESS_ANIMATION));
        controllers.add(new AnimationController<>(this, "give", 2, state -> PlayState.STOP)
                .triggerableAnim("give", GIVE_ANIMATION));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animationCache;
    }

    public boolean isTradingSynced() {
        return this.entityData.get(DATA_TRADING);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!this.level().isClientSide && this.tickCount - this.lastAttackClipTick >= ATTACK_CLIP_TICKS) {
            this.lastAttackClipTick = this.tickCount;
            this.triggerAnim("move", "attack");
        }
        boolean hit = super.doHurtTarget(target);
        // Many modded mobs have no HurtByTargetGoal and would take the beating without turning around:
        // an idle victim fights back. One already busy (say, with a player) keeps its target.
        if (hit && target instanceof net.minecraft.world.entity.Mob mob && mob.isAlive()
                && (mob.getTarget() == null || !mob.getTarget().isAlive()) && mob.canAttack(this)) {
            mob.setTarget(this);
        }
        return hit;
    }

    /** Lingers for the whole death clip instead of vanilla's 20 ticks. */
    @Override
    protected void tickDeath() {
        ++this.deathTicks;
        if (this.deathTicks >= DEATH_ANIMATION_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    /** Every so often, while standing about doing nothing, a druid blesses the earth: arms to the sky, then hands to the ground. */
    private void maybeBless() {
        if (this.tickCount < this.nextBlessTick || !(this.level() instanceof ServerLevel level)) {
            return;
        }
        this.nextBlessTick = this.tickCount + 600 + this.random.nextInt(900);
        boolean idle = !this.isTrading() && this.getTarget() == null && this.getNavigation().isDone() && this.onGround()
                && !this.isInWaterOrBubble() && this.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4;
        if (!idle) {
            return;
        }
        this.triggerAnim("gesture", "bless");
        this.blessUntil = this.tickCount + BLESS_CLIP_TICKS;
        // The bow to the earth lands at about 2.5 s into the clip.
        this.blessParticlesAt = this.tickCount + 50;
    }

    /** While the clip plays the druid stays put, and when the hands reach the ground a few green motes rise from it. */
    private void tickBless() {
        if (this.tickCount < this.blessUntil) {
            this.getNavigation().stop();
        }
        if (this.tickCount == this.blessParticlesAt && this.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 0.2, this.getZ() - 0.1, 8, 0.45, 0.1, 0.45, 0.0);
        }
    }

    private int blessUntil = Integer.MIN_VALUE;
    private int blessParticlesAt = Integer.MIN_VALUE;

    /** Like vanilla animals: a wandering Druid in the grove never despawns just because the player walked off. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new StandStillWhileTradingGoal());
        // Flees the Dullahan (which shares the Grove and now counts as undead - see below): a Druid
        // has 20 health against its 15 damage, so hunting it would be suicide. Priority 2, after the
        // trade stand-still, so a customer isn't left with a Druid running off mid-trade.
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, DullahanEntity.class, 20.0F, 1.0, 1.3));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        // No player-targeting goal on purpose - this mob is passive toward players and never
        // retaliates, even if attacked (no HurtByTargetGoal either). It only ever proactively
        // goes after undead mobs - every one except the Dullahan, which it runs from instead.
        this.targetSelector.addGoal(1,
                new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                        livingEntity -> livingEntity.getType().is(EntityTypeTags.UNDEAD) && !(livingEntity instanceof DullahanEntity)));
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData spawnGroupData) {
        this.entityData.set(DATA_VARIANT, this.random.nextInt(3));
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        // Not inherited for free: PathfinderMob/Mob never calls this on its own (only Monster's
        // own finalizeSpawn does, which we don't have since this isn't a Monster) - Zombie and
        // Skeleton both work this way under the hood, we just have to trigger it ourselves.
        this.populateDefaultEquipmentSlots(this.random, difficulty);
        this.populateDefaultEquipmentEnchantments(level, this.random, difficulty);
        return result;
    }

    /** Independent 15% roll per armor slot, matching vanilla's own "sometimes" cadence for monster gear. */
    private static final float ARMOR_PIECE_CHANCE = 0.15F;
    /** Weapon roll is rarer - it's a bigger combat swing than one armor piece. */
    private static final float WEAPON_CHANCE = 0.05F;

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        // Deliberately NOT calling super here: Mob's own default rolls the vanilla leather/chain/
        // iron/diamond/netherite ladder, which isn't what's wanted - every piece here is either
        // plain leather or Rowanwood ("Druid" armor - see the lang file, sylvan_helmet etc. are
        // displayed as "Sylvan Helmet"), independently per slot, so a Druid can end up in a mismatched
        // leather-and-Rowanwood mix, which reads fine for a forest spirit's gear.
        if (random.nextFloat() < ARMOR_PIECE_CHANCE) {
            equip(EquipmentSlot.HEAD, random, Items.LEATHER_HELMET, ModItems.SYLVAN_HELMET.get());
        }
        if (random.nextFloat() < ARMOR_PIECE_CHANCE) {
            equip(EquipmentSlot.CHEST, random, Items.LEATHER_CHESTPLATE, ModItems.SYLVAN_CHESTPLATE.get());
        }
        if (random.nextFloat() < ARMOR_PIECE_CHANCE) {
            equip(EquipmentSlot.LEGS, random, Items.LEATHER_LEGGINGS, ModItems.SYLVAN_LEGGINGS.get());
        }
        if (random.nextFloat() < ARMOR_PIECE_CHANCE) {
            equip(EquipmentSlot.FEET, random, Items.LEATHER_BOOTS, ModItems.SYLVAN_BOOTS.get());
        }

        // Weapon: iron or Rowanwood, sword or axe - 4 equally likely outcomes.
        if (random.nextFloat() < WEAPON_CHANCE) {
            boolean sword = random.nextBoolean();
            boolean rowanwood = random.nextBoolean();
            Item weapon = sword
                    ? (rowanwood ? ModItems.SYLVAN_SWORD.get() : Items.IRON_SWORD)
                    : (rowanwood ? ModItems.SYLVAN_AXE.get() : Items.IRON_AXE);
            equip(EquipmentSlot.MAINHAND, weapon, rowanwood);
        }
    }

    /** Native spawn equipment supplies stats; the druid's own model supplies its visible clothing. */
    public boolean usesNativeClothing(EquipmentSlot slot) {
        ItemStack stack = getItemBySlot(slot);
        if (stack.isEmpty()) return true;
        return switch (slot) {
            case HEAD -> stack.is(Items.LEATHER_HELMET) || stack.is(ModItems.SYLVAN_HELMET.get());
            case CHEST -> stack.is(Items.LEATHER_CHESTPLATE) || stack.is(ModItems.SYLVAN_CHESTPLATE.get());
            case LEGS -> stack.is(Items.LEATHER_LEGGINGS) || stack.is(ModItems.SYLVAN_LEGGINGS.get());
            case FEET -> stack.is(Items.LEATHER_BOOTS) || stack.is(ModItems.SYLVAN_BOOTS.get());
            default -> false;
        };
    }

    /**
     * Picks leather/iron or Rowanwood for one slot and equips it. Every {@code Mob} defaults to an
     * 8.5% per-slot drop chance ({@code Arrays.fill(armorDropChances/handDropChances, 0.085F)} in
     * the base class constructor) - fine for leather/iron, but Rowanwood is meant to be
     * craft-only, so any Rowanwood piece rolled here gets its drop chance zeroed out right after
     * (otherwise killing enough Druids would passively farm gear that's supposed to require
     * Rowanwood bars and a crafting table).
     */
    private void equip(EquipmentSlot slot, RandomSource random, Item plainTier, Item rowanwood) {
        boolean isRowanwood = random.nextBoolean();
        equip(slot, isRowanwood ? rowanwood : plainTier, isRowanwood);
    }

    private void equip(EquipmentSlot slot, Item item, boolean isRowanwood) {
        this.setItemSlot(slot, new ItemStack(item));
        if (isRowanwood) {
            this.setDropChance(slot, 0.0F);
        }
    }

    /** Which of the 3 skins (0-2) this individual uses - no textures assigned to them yet, see class javadoc. */
    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    private static final String TAG_VARIANT = "Variant";
    private static final String TAG_TRADE_COUNT = "TradeCount";
    private static final String TAG_USES = "OfferUses";

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt(TAG_VARIANT, this.getVariant());
        compound.putLong(TAG_LAST_RESTOCK_DAY, this.lastRestockDay);
        compound.putInt(TAG_TRADE_COUNT, this.tradeCount);
        if (this.entries != null) {
            compound.putIntArray(TAG_USES, this.entries.stream().mapToInt(e -> e.offer().getUses()).toArray());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        // finalizeSpawn (where DATA_VARIANT is normally rolled) only ever runs on initial spawn,
        // never on load-from-disk - without this, every Druid would silently reset to variant 0
        // the moment its chunk unloads and reloads.
        if (compound.contains(TAG_VARIANT)) {
            this.entityData.set(DATA_VARIANT, compound.getInt(TAG_VARIANT));
        }
        if (compound.contains(TAG_LAST_RESTOCK_DAY)) {
            this.lastRestockDay = compound.getLong(TAG_LAST_RESTOCK_DAY);
        }
        this.tradeCount = compound.getInt(TAG_TRADE_COUNT);
        // The offers themselves are rebuilt from code (see buildEntries); only their use counts are saved.
        this.savedUses = compound.contains(TAG_USES) ? compound.getIntArray(TAG_USES) : null;
    }

    // --- Daily restock: the trade's uses come back once per in-game day (design decision - a
    // Druid is a renewable source of Mundane Essence, not a one-shot). Vanilla's Villager does
    // this through its profession/work-station system, which this mob deliberately doesn't have. ---

    private static final long TICKS_PER_DAY = 24000L;
    private static final String TAG_LAST_RESTOCK_DAY = "LastRestockDay";
    private long lastRestockDay = Long.MIN_VALUE;

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        this.maybeBless();
        this.tickBless();
        if (this.tickCount % 100 == 0 && this.entries != null) {
            long day = this.level().getDayTime() / TICKS_PER_DAY;
            if (this.lastRestockDay == Long.MIN_VALUE) {
                this.lastRestockDay = day;
            } else if (day > this.lastRestockDay) {
                this.lastRestockDay = day;
                // Never mid-trade: the open screen already holds a reference to these offers.
                if (!this.isTrading()) {
                    for (TradeEntry entry : this.entries) {
                        entry.offer().resetUses();
                    }
                }
            }
        }
    }

    /**
     * Plays the part of vanilla's TradeWithPlayerGoal/LookAtTradingPlayerGoal, which are tied to
     * AbstractVillager: stands still and faces the customer, and ends the trade when the player
     * walks off (MerchantMenu itself never checks distance, so without this a player could keep
     * trading from across the map while the Druid wandered away).
     */
    private class StandStillWhileTradingGoal extends Goal {
        private static final double MAX_TRADE_DISTANCE_SQR = 64.0;

        StandStillWhileTradingGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return DruidEntity.this.isAlive() && DruidEntity.this.tradingPlayer != null;
        }

        @Override
        public void start() {
            DruidEntity.this.getNavigation().stop();
        }

        @Override
        public void tick() {
            Player customer = DruidEntity.this.tradingPlayer;
            if (customer == null) {
                return;
            }
            if (!customer.isAlive() || DruidEntity.this.distanceToSqr(customer) > MAX_TRADE_DISTANCE_SQR) {
                customer.closeContainer();
                DruidEntity.this.setTradingPlayer(null);
                return;
            }
            DruidEntity.this.getLookControl().setLookAt(customer);
        }

        @Override
        public void stop() {
            // The menu clears the trading player itself when the screen closes.
        }
    }

    // --- Merchant: trades are gated by the Druid's level (it rises with the trades it makes) and, for the tool
    // and enchantment trades, by the customer having found a Sylvan Scrap. All entries live in one list whose
    // MerchantOffer instances keep their use counts; each customer is shown a filtered view of it. No
    // profession/reputation system - see class javadoc. ---

    /** Total trades the Druid must have made to reach level 2, 3 and 4 (level 4 sells Mundane Essence). */
    private static final int[] LEVEL_TRADES = {0, 8, 24, 48};
    private static final int TRADE_XP = 5;
    private static final float PRICE_MULTIPLIER = 0.05F;

    private record TradeEntry(int minLevel, boolean rowanwood, MerchantOffer offer) {
    }

    @Nullable
    private List<TradeEntry> entries;
    @Nullable
    private int[] savedUses;
    private int tradeCount;

    public int getDruidLevel() {
        int level = 1;
        for (int i = 1; i < LEVEL_TRADES.length; i++) {
            if (this.tradeCount >= LEVEL_TRADES[i]) {
                level = i + 1;
            }
        }
        return level;
    }

    private static void add(List<TradeEntry> list, int minLevel, boolean rowanwood, ItemCost cost, ItemStack result, int maxUses) {
        list.add(new TradeEntry(minLevel, rowanwood, OptionalNumismatic.convert(cost, result, maxUses, TRADE_XP, PRICE_MULTIPLIER)));
    }

    private void addBook(List<TradeEntry> list, ResourceKey<Enchantment> key, int enchantLevel, int price) {
        this.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key).ifPresent(holder -> {
            ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
            ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            stored.set(holder, enchantLevel);
            book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
            add(list, 1, true, new ItemCost(Items.EMERALD, price), book, 2);
        });
    }

    /** One enchantment on a piece of gear sold by the Druid. */
    private record Ench(ResourceKey<Enchantment> key, int level) {
    }

    private static Ench e(ResourceKey<Enchantment> key, int level) {
        return new Ench(key, level);
    }

    /** Enchanted iron/diamond gear: sold from {@code minLevel} on, no Rowanwood needed. */
    private void addGear(List<TradeEntry> list, int minLevel, int price, Item item, Ench... enchants) {
        ItemStack stack = new ItemStack(item);
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        var registry = this.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (Ench ench : enchants) {
            registry.get(ench.key()).ifPresent(holder -> stored.set(holder, ench.level()));
        }
        stack.set(DataComponents.ENCHANTMENTS, stored.toImmutable());
        add(list, minLevel, false, new ItemCost(Items.EMERALD, price), stack, 3);
    }

    private List<TradeEntry> buildEntries() {
        List<TradeEntry> list = new ArrayList<>();
        // Level 1: simple flowers and saplings, and a little buying of forest goods.
        add(list, 1, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.DANDELION, 6), 8);
        add(list, 1, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.POPPY, 6), 8);
        add(list, 1, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.OAK_SAPLING, 4), 8);
        add(list, 1, false, new ItemCost(Items.SWEET_BERRIES, 10), new ItemStack(Items.EMERALD, 1), 8);
        add(list, 1, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.OXEYE_DAISY, 6), 8);
        add(list, 1, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.BIRCH_SAPLING, 4), 8);
        add(list, 1, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.SPRUCE_SAPLING, 4), 8);
        add(list, 1, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.FERN, 6), 8);
        add(list, 1, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.SWEET_BERRIES, 8), 8);
        add(list, 1, false, new ItemCost(Items.WHEAT_SEEDS, 16), new ItemStack(Items.EMERALD, 1), 8);
        // Level 2: rarer flowers, bone meal, moss - and enchanted iron gear.
        add(list, 2, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.CORNFLOWER, 4), 6);
        add(list, 2, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.LILY_OF_THE_VALLEY, 4), 6);
        add(list, 2, false, new ItemCost(Items.EMERALD, 2), new ItemStack(Items.BONE_MEAL, 8), 6);
        add(list, 2, false, new ItemCost(Items.EMERALD, 3), new ItemStack(Items.MOSS_BLOCK, 4), 6);
        add(list, 2, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.ALLIUM, 4), 6);
        add(list, 2, false, new ItemCost(Items.EMERALD, 1), new ItemStack(Items.AZURE_BLUET, 4), 6);
        add(list, 2, false, new ItemCost(Items.EMERALD, 2), new ItemStack(Items.DARK_OAK_SAPLING, 3), 6);
        add(list, 2, false, new ItemCost(Items.EMERALD, 2), new ItemStack(Items.AZALEA, 2), 6);
        add(list, 2, false, new ItemCost(Items.EMERALD, 2), new ItemStack(Items.GLOW_BERRIES, 6), 6);
        addGear(list, 2, 9, Items.IRON_SWORD, e(Enchantments.SHARPNESS, 3), e(Enchantments.UNBREAKING, 2));
        addGear(list, 2, 9, Items.IRON_PICKAXE, e(Enchantments.EFFICIENCY, 3), e(Enchantments.UNBREAKING, 2));
        addGear(list, 2, 9, Items.IRON_AXE, e(Enchantments.EFFICIENCY, 3), e(Enchantments.UNBREAKING, 2));
        addGear(list, 2, 7, Items.IRON_SHOVEL, e(Enchantments.EFFICIENCY, 3), e(Enchantments.UNBREAKING, 2));
        addGear(list, 2, 8, Items.IRON_HELMET, e(Enchantments.PROTECTION, 3), e(Enchantments.UNBREAKING, 2));
        addGear(list, 2, 12, Items.IRON_CHESTPLATE, e(Enchantments.PROTECTION, 3), e(Enchantments.UNBREAKING, 2));
        addGear(list, 2, 10, Items.IRON_LEGGINGS, e(Enchantments.PROTECTION, 3), e(Enchantments.UNBREAKING, 2));
        addGear(list, 2, 8, Items.IRON_BOOTS, e(Enchantments.PROTECTION, 3), e(Enchantments.FEATHER_FALLING, 3));
        addGear(list, 2, 9, Items.BOW, e(Enchantments.POWER, 3), e(Enchantments.UNBREAKING, 2));
        // Level 3: uncommon growths - and enchanted diamond gear.
        add(list, 3, false, new ItemCost(Items.EMERALD, 3), new ItemStack(Items.CHERRY_SAPLING, 2), 5);
        add(list, 3, false, new ItemCost(Items.EMERALD, 4), new ItemStack(Items.SPORE_BLOSSOM, 1), 5);
        add(list, 3, false, new ItemCost(Items.EMERALD, 5), new ItemStack(Items.HONEYCOMB, 3), 5);
        add(list, 3, false, new ItemCost(Items.EMERALD, 3), new ItemStack(Items.FLOWERING_AZALEA, 2), 5);
        add(list, 3, false, new ItemCost(Items.EMERALD, 4), new ItemStack(Items.MANGROVE_PROPAGULE, 3), 5);
        add(list, 3, false, new ItemCost(Items.EMERALD, 6), new ItemStack(Items.TORCHFLOWER_SEEDS, 2), 5);
        add(list, 3, false, new ItemCost(Items.EMERALD, 6), new ItemStack(Items.LILAC, 3), 5);
        addGear(list, 3, 26, Items.DIAMOND_SWORD, e(Enchantments.SHARPNESS, 4), e(Enchantments.UNBREAKING, 3), e(Enchantments.LOOTING, 2));
        addGear(list, 3, 28, Items.DIAMOND_PICKAXE, e(Enchantments.EFFICIENCY, 4), e(Enchantments.UNBREAKING, 3), e(Enchantments.FORTUNE, 2));
        addGear(list, 3, 24, Items.DIAMOND_AXE, e(Enchantments.EFFICIENCY, 4), e(Enchantments.UNBREAKING, 3));
        addGear(list, 3, 18, Items.DIAMOND_SHOVEL, e(Enchantments.EFFICIENCY, 4), e(Enchantments.UNBREAKING, 3));
        addGear(list, 3, 22, Items.DIAMOND_HELMET, e(Enchantments.PROTECTION, 3), e(Enchantments.UNBREAKING, 3), e(Enchantments.RESPIRATION, 2));
        addGear(list, 3, 32, Items.DIAMOND_CHESTPLATE, e(Enchantments.PROTECTION, 3), e(Enchantments.UNBREAKING, 3));
        addGear(list, 3, 28, Items.DIAMOND_LEGGINGS, e(Enchantments.PROTECTION, 3), e(Enchantments.UNBREAKING, 3));
        addGear(list, 3, 22, Items.DIAMOND_BOOTS, e(Enchantments.PROTECTION, 3), e(Enchantments.UNBREAKING, 3), e(Enchantments.FEATHER_FALLING, 3));
        addGear(list, 3, 24, Items.BOW, e(Enchantments.POWER, 4), e(Enchantments.UNBREAKING, 3), e(Enchantments.FLAME, 1));
        // Level 4: Mundane Essence, the road to the Sylvan Ingot.
        add(list, 4, false, new ItemCost(Items.EMERALD, 20), new ItemStack(ModItems.MUNDANE_ESSENCE.get()), 4);
        // After the customer's first Sylvan Scrap: the Druid's tools (craft-only otherwise)...
        add(list, 1, true, new ItemCost(Items.EMERALD, 20), new ItemStack(ModItems.SYLVAN_SHOVEL.get()), 2);
        add(list, 1, true, new ItemCost(Items.EMERALD, 20), new ItemStack(ModItems.SYLVAN_HOE.get()), 2);
        add(list, 1, true, new ItemCost(Items.EMERALD, 32), new ItemStack(ModItems.SYLVAN_SWORD.get()), 2);
        add(list, 1, true, new ItemCost(Items.EMERALD, 32), new ItemStack(ModItems.SYLVAN_AXE.get()), 2);
        add(list, 1, true, new ItemCost(Items.EMERALD, 36), new ItemStack(ModItems.SYLVAN_PICKAXE.get()), 2);
        // ...and enchanted books at bargain prices: the Druid is the best enchantment merchant around.
        addBook(list, ModEnchantments.DRUIDS_TOUCH, 1, 4);
        addBook(list, Enchantments.SILK_TOUCH, 1, 5);
        addBook(list, Enchantments.UNBREAKING, 3, 6);
        addBook(list, Enchantments.FORTUNE, 3, 8);
        addBook(list, Enchantments.LOOTING, 3, 8);
        addBook(list, Enchantments.EFFICIENCY, 5, 9);
        addBook(list, Enchantments.PROTECTION, 4, 9);
        addBook(list, Enchantments.SHARPNESS, 5, 10);
        addBook(list, Enchantments.MENDING, 1, 12);
        addBook(list, Enchantments.FEATHER_FALLING, 4, 5);
        addBook(list, Enchantments.RESPIRATION, 3, 6);
        addBook(list, Enchantments.POWER, 5, 9);
        addBook(list, Enchantments.FIRE_ASPECT, 2, 7);
        addBook(list, Enchantments.SWEEPING_EDGE, 3, 7);
        addBook(list, Enchantments.THORNS, 3, 6);
        addBook(list, Enchantments.LOYALTY, 3, 6);
        addBook(list, Enchantments.LUCK_OF_THE_SEA, 3, 7);
        addBook(list, Enchantments.SMITE, 5, 8);
        addBook(list, Enchantments.SWIFT_SNEAK, 3, 10);
        if (this.savedUses != null) {
            for (int i = 0; i < list.size() && i < this.savedUses.length; i++) {
                for (int u = 0; u < this.savedUses[i]; u++) {
                    list.get(i).offer().increaseUses();
                }
            }
            this.savedUses = null;
        }
        return list;
    }

    private List<TradeEntry> entries() {
        if (this.entries == null) {
            this.entries = this.buildEntries();
        }
        return this.entries;
    }

    /** True once the player has ever held a Sylvan Scrap (also catches scrap that came from a chest or a trade). */
    private static boolean hasSylvanUnlocked(Player player) {
        if (player.getData(ModAttachments.SYLVAN_UNLOCKED)) {
            return true;
        }
        if (player.getInventory().contains(new ItemStack(ModItems.SYLVAN_SCRAP.get()))) {
            player.setData(ModAttachments.SYLVAN_UNLOCKED, true);
            return true;
        }
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.isAlive() && !this.isTrading() && hand == InteractionHand.MAIN_HAND) {
            if (!this.level().isClientSide) {
                if (this.getOffers().isEmpty()) {
                    return InteractionResult.CONSUME;
                }
                Trader.open(this, player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void setTradingPlayer(@Nullable Player tradingPlayer) {
        this.tradingPlayer = tradingPlayer;
        this.entityData.set(DATA_TRADING, tradingPlayer != null);
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return this.tradingPlayer;
    }

    public boolean isTrading() {
        return this.tradingPlayer != null;
    }

    @Override
    public MerchantOffers getOffers() {
        if (this.level().isClientSide) {
            throw new IllegalStateException("Cannot load Druid offers on the client");
        }
        int level = this.getDruidLevel();
        boolean rowanwood = this.tradingPlayer != null && hasSylvanUnlocked(this.tradingPlayer);
        MerchantOffers view = new MerchantOffers();
        for (TradeEntry entry : this.entries()) {
            if (entry.minLevel() <= level && (!entry.rowanwood() || rowanwood)) {
                view.add(entry.offer());
            }
        }
        return view;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        // Never called for a non-leveling merchant like this one - vanilla only invokes it when
        // restocking a Villager's profession-based trade list.
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        this.tradeCount++;
        if (!this.level().isClientSide && this.tickCount - this.lastGiveTick >= GIVE_TICKS) {
            this.lastGiveTick = this.tickCount;
            this.triggerAnim("give", "give");
        }
        this.ambientSoundTime = -this.getAmbientSoundInterval();
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
        if (!this.level().isClientSide && this.ambientSoundTime > -this.getAmbientSoundInterval() + 20) {
            this.ambientSoundTime = -this.getAmbientSoundInterval();
            this.playSound(stack.isEmpty() ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_YES);
        }
    }

    private int lastGiveTick = -GIVE_TICKS;

    /** The trades made: they are what raises his level. */
    @Override
    public int getVillagerXp() {
        return this.tradeCount;
    }

    @Override
    public int tradeLevel() {
        return this.getDruidLevel();
    }

    @Override
    public int topLevel() {
        return LEVEL_TRADES.length;
    }

    @Override
    public Component progress(int level, int count) {
        return level < LEVEL_TRADES.length ? Component.translatable("gui.merlins_inferno.trade.trades_of", count, LEVEL_TRADES[level])
                : Component.translatable("gui.merlins_inferno.trade.trades", count);
    }

    @Override
    public void overrideXp(int xp) {
        // He counts his own trades (see notifyTrade).
    }

    @Override
    public boolean showProgressBar() {
        return true;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return this.level().isClientSide;
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        this.setTradingPlayer(null);
    }
}
