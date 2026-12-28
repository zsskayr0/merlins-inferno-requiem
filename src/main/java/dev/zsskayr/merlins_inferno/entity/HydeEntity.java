package dev.zsskayr.merlins_inferno.entity;

import dev.zsskayr.merlins_inferno.registry.ModTags;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModFluids;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.ItemTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.EventHooks;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.IndividualityWeights;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sign;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeTuning;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAttack;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeEffort;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLibrary;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLife;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCoat;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.SimpleMenuProvider;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Ground mount. The server owns physics; no client-supplied vehicle position is accepted. */
public class HydeEntity extends dev.zsskayr.merlins_inferno.entity.creature.CreatureMount implements GeoEntity,
        dev.zsskayr.merlins_inferno.vessel.VesselCreature, HasCustomInventoryScreen {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> WALL = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> BASE_SPRINT = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> MEMBRANE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DRIFT = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> PHENOTYPE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> RESERVE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> WINDED = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BITING = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> JUMP_STAGE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> FRIENDSHIP = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ACTIVE_ORDER = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<ItemStack> SADDLE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.ITEM_STACK);
    /** Personality and traits, for the profile and the client's own reading of its numbers. */
    private static final EntityDataAccessor<String> INDIVIDUALITY = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.STRING);
    /** Age in hundredths of a day, and the reserve's maximum in stamina points, for the client (see HydeGrowth). */
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FEMALE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> MAX_RESERVE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.INT);
    /** Whole points of hunger and the owner's hunting switch, for the profile. */
    private static final EntityDataAccessor<Byte> HUNGER = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> HUNTING = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BOOLEAN);
    /** Development: the clip an operator is looking at and a count, so the same one can be asked for twice (see HydeCommands). */
    private static final EntityDataAccessor<String> STAGED = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.STRING);
    /** It lies where it fell; and its owner lets it carry them off (see HydeEscape). */
    private static final EntityDataAccessor<Boolean> DOWN = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BOOLEAN);
    /** HydeFlame.Burn, and 4 more while it is paid in health. */
    private static final EntityDataAccessor<Byte> FLAME = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> ESCAPE = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.BOOLEAN);
    /** What it says with its head: a count, then which {@link Sign}; and what it means by it, a being or else a place. */
    private static final EntityDataAccessor<Integer> SIGN = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SIGN_WHO = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<org.joml.Vector3f> SIGN_AT = SynchedEntityData.defineId(HydeEntity.class, EntityDataSerializers.VECTOR3);
    private static final long AGE_UNIT = dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.DAY / 100;
    private final dev.zsskayr.merlins_inferno.entity.hyde.HydeGrowth growth = new dev.zsskayr.merlins_inferno.entity.hyde.HydeGrowth();
    /** The one modifier id traits use on each attribute: replacing it can never stack a second copy. */
    private static final ResourceLocation TRAIT_MODIFIER = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "individuality");
    private Individuality individuality;
    /** The build an old save was converted from, kept with the traits for reference. */
    private String migratedFrom = "";
    private static final HydeBehaviour.Order[] ORDERS = HydeBehaviour.Order.values();
    private static final CreatureBond.Friendship[] STAGES = CreatureBond.Friendship.values();
    private Jump arc = Jump.NONE;
    private static final String PHENOTYPE_TAG = "HydePhenotype";
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final CreatureBond bond = new CreatureBond();
    private final HydeInputBuffer inputs = new HydeInputBuffer();
    private final HydeEffort effort = new HydeEffort();
    private final HydeAttack attack = new HydeAttack();
    private final dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame flame = new dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame();
    /** The charge it is in is the low one. */
    private boolean low;
    /** It ran over water in the tick before. */
    private boolean skims;
    private final dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals vitals = new dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals();
    private final HydeBehaviour behaviour = new HydeBehaviour(this, bond, attack, effort, vitals);
    private final dev.zsskayr.merlins_inferno.entity.hyde.HydeManners manners = new dev.zsskayr.merlins_inferno.entity.hyde.HydeManners(this);
    private final dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeKin kin = new dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeKin();
    private boolean glideRequested;
    private boolean autoGlidePending;
    private int glideTicks;
    private Vec3 wallNormal = Vec3.ZERO;
    private Vec3 approachMotion = Vec3.ZERO;
    private int approachTick = -2;
    private double climbSpeed = HydeLocomotion.CLIMB_SPEED;
    private boolean onRoad;
    private static final int TALL_WALL = 3;
    private static final AttributeModifier SOUL_SPEED = new AttributeModifier(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_soul_speed"), .4,
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private boolean jumpWasDown;
    /** How far a block may jut out of a wall and still be stepped over: one block, with a little slack. */
    private static final double STEP_REACH = 1.15;
    /** Leaning away from the wall to get round a block that juts out of it. */
    private boolean leaning;
    /** A spent Hyde that is brought to a halt stays down this long before it answers the reins again. */
    private static final int CATCH_BREATH = 40;
    private int catchingBreath;
    private float wall;
    private float previousWall;
    private int landingTicks;
    private boolean wasAirborne;
    private boolean climbing;
    /** Where a companion that climbs by itself is going up to. */
    private Vec3 climbTo;
    private HydeMovementState restAnimation = HydeMovementState.IDLE;
    private boolean developmentMount;
    private float previousMembrane;
    private float previousDrift;
    private double traction = 1;
    private final HydeMotion motion = new HydeMotion();
    public HydeMotion motion() { return motion; }
    private String animationName = "";
    private int animationSerial = -1;
    private RawAnimation animation = RawAnimation.begin().thenLoop("animation.hyde.idle");

    public HydeEntity(EntityType<? extends HydeEntity> type, Level level) {
        super(type, level);
        // Direct creation (including devspawn) can bypass finalizeSpawn.
        // A saved Hyde replaces this with its own as it loads; a new one keeps it for life.
        if (!level.isClientSide) {
            individuality = IndividualityWeights.of(CreatureTraits.HYDE).roll(CreatureTraits.HYDE, getRandom());
            individuality = individuality.with(Temperament.born(individuality.personality(), getRandom()));
            applyIndividuality();
            setHealth(getMaxHealth());
            // Met at any point of its day: some have eaten lately, some are about to go looking.
            vitals.hunger(30 + getRandom().nextInt(61));
        }
        // Lava and Soul Lava are ordinary ground to a Hyde, on its own as much as under a rider.
        setPathfindingMalus(PathType.LAVA, 0);
        setPathfindingMalus(PathType.DANGER_FIRE, 0);
        setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
    }

    @Override protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override protected boolean hasValidPathType(PathType type) {
                return type == PathType.LAVA || type == PathType.DANGER_FIRE || type == PathType.DAMAGE_FIRE
                        || super.hasValidPathType(type);
            }
            @Override public boolean isStableDestination(BlockPos pos) {
                return this.level.getFluidState(pos).is(FluidTags.LAVA) || super.isStableDestination(pos);
            }
        };
    }

    private static final double MAX_HEALTH = 130, BITE_DAMAGE = 18, ARMOR = 12, TOUGHNESS = 6;

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, MAX_HEALTH).add(Attributes.MOVEMENT_SPEED, .26)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE).add(Attributes.ARMOR, ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, TOUGHNESS)
                .add(Attributes.KNOCKBACK_RESISTANCE, .6).add(Attributes.STEP_HEIGHT, 1)
                .add(Attributes.SAFE_FALL_DISTANCE, 1024); // vanilla has a burst of the block for more: it lands its own way (HydeStride)
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RESERVE, HydeEffort.CAPACITY / 10);
        builder.define(AGE, (int)(dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.ADULT_AGE / AGE_UNIT));
        builder.define(FEMALE, false);
        builder.define(MAX_RESERVE, HydeEffort.CAPACITY / 10);
        builder.define(HUNGER, (byte) 80);
        builder.define(HUNTING, false);
        builder.define(WINDED, false);
        builder.define(BASE_SPRINT, (int)Math.round(HydeTuning.BASE_SPRINT * 20));
        builder.define(INDIVIDUALITY, Personality.CALM.id() + ";");
        builder.define(BITING, false);
        builder.define(STAGED, "");
        builder.define(DOWN, false);
        builder.define(ESCAPE, false);
        builder.define(FLAME, (byte) 0);
        builder.define(SIGN, 0);
        builder.define(SIGN_WHO, 0);
        builder.define(SIGN_AT, new org.joml.Vector3f());
        builder.define(JUMP_STAGE, 0);
        builder.define(WALL, false);
        builder.define(STATE, 0); builder.define(SPEED, 0F); builder.define(MEMBRANE, 0F);
        builder.define(DRIFT, 0F);
        builder.define(PHENOTYPE, HydeCoat.of(HydePhenotype.BASALT).id());
        builder.define(FRIENDSHIP, (byte) CreatureBond.Friendship.UNEASY.ordinal());
        builder.define(ACTIVE_ORDER, (byte) HydeBehaviour.Order.STAY.ordinal());
        builder.define(SADDLE, ItemStack.EMPTY);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this) {
            @Override public boolean canUse() { return !isInLava() && super.canUse(); }
        });
        goalSelector.addGoal(1, new Goal() {
            { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK)); }
            @Override public boolean canUse() { return behaviour.engaged(); }
            @Override public void start() { getNavigation().stop(); }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }
    /** All its colours, with what it carries of its parents'. */
    @Override public HydeCoat coat() { return HydeCoat.byId(entityData.get(PHENOTYPE)); }
    public void setCoat(HydeCoat coat) {
        if (!level().isClientSide) entityData.set(PHENOTYPE, coat.id());
    }
    public HydePhenotype phenotype() { return coat().coat; }
    /** The plainest of that coat. */
    public void setPhenotype(HydePhenotype phenotype) { setCoat(HydeCoat.of(phenotype)); }

    public HydeMovementState movementState() { return HydeMovementState.fromId(entityData.get(STATE)); }
    public float groundSpeed() { return entityData.get(SPEED); }
    public int baseSprint() { return entityData.get(BASE_SPRINT); }
    // ---- individuality

    public Individuality individuality() {
        if (individuality == null) individuality = Individuality.decode(entityData.get(INDIVIDUALITY), CreatureTraits.HYDE);
        return individuality;
    }
    public Personality personality() { return individuality().personality(); }
    /** A number the personalities have, for this one: what it decides goes by its word, how much of it by its scales. */
    public double mixed(java.util.function.ToDoubleFunction<Personality> number) { return individuality().mix(number); }
    /** What happened to it with its owner stays with it for a while: so many points on a scale. */
    @Override public void felt(Temperament.Scale scale, double points) {
        if (!level().isClientSide && owned() && individuality().temperament() != null) become(individuality().temperament().felt(scale, points));
    }
    private void become(Temperament next) {
        individuality = individuality.with(next);
        entityData.set(INDIVIDUALITY, individuality.encode());
    }
    /** Once a minute: time draws it back to what it was born as, and the company it has, or has not, tells on it. */
    private void settles() {
        if ((tickCount + getId()) % 1200 != 0 || individuality().temperament() == null) return;
        Temperament next = individuality().temperament().settled(1);
        if (owned() && !down()) {
            if (vitals.hungry()) next = next.felt(Temperament.Scale.AGGRESSION, .2).felt(Temperament.Scale.PLAY, -.2);
            Player owner = ((ServerLevel) level()).getServer().getPlayerList().getPlayer(getOwnerUUID());
            if (owner != null) {
                if (owner.level() == level() && distanceToSqr(owner) < 48 * 48) next = next.felt(Temperament.Scale.COMPANIONSHIP, .05).felt(Temperament.Scale.PLAY, .03);
                else if (owner.level() != level() || distanceToSqr(owner) > 500 * 500) next = next.felt(Temperament.Scale.COMPANIONSHIP, -.1);
            }
        }
        become(next);
    }
    // ---- the shared mount contract (CreatureMount): what the profile, the wheel and the HUD ask of any species
    @Override public dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet traitSheet() { return tuning().sheet(); }
    @Override public net.minecraft.network.chat.Component coatName() {
        return net.minecraft.network.chat.Component.translatable(coat().translationKey());
    }
    @Override public String portrait() { return "portrait/hyde/" + phenotype().draw; }
    @Override public String ageStageKey() { return ageStage().translationKey(); }
    @Override public boolean female() {
        if (level().isClientSide) return entityData.get(FEMALE);
        return kin.sex(getUUID()) == dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex.FEMALE;
    }
    @Override public boolean isSaddleItem(ItemStack stack) { return stack.is(ModItems.MONSTER_SADDLE.get()); }
    @Override public int foodValue(ItemStack stack) { return dev.zsskayr.merlins_inferno.entity.hyde.HydeDiet.hunger(stack); }
    /** This Hyde's own numbers, on either side. */
    public HydeTuning tuning() { return effort.tuning(); }

    /** For commands and tests: health and breath keep their share of the new maximums. */
    public void setIndividuality(Individuality next) {
        if (level().isClientSide) return;
        float share = getHealth() / getMaxHealth();
        individuality = dev.zsskayr.merlins_inferno.entity.hyde.HydeTemper.tempered(next.validated(CreatureTraits.HYDE), getRandom());
        migratedFrom = "";
        applyIndividuality();
        setHealth(getMaxHealth() * share);
    }

    /** Native attributes take what they can carry; the rest goes into the Hyde's own systems through its tuning. */
    private void applyIndividuality() {
        var sheet = individuality.stats();
        modify(Attributes.MAX_HEALTH, sheet.multiplier(CreatureStat.MAX_HEALTH) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modify(Attributes.ATTACK_DAMAGE, sheet.multiplier(CreatureStat.ATTACK_DAMAGE) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modify(Attributes.KNOCKBACK_RESISTANCE, sheet.multiplier(CreatureStat.KNOCKBACK_RESISTANCE) - 1,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modify(Attributes.ARMOR_TOUGHNESS, sheet.flat(CreatureStat.ARMOR_TOUGHNESS), AttributeModifier.Operation.ADD_VALUE);
        effort.initialize(new HydeTuning(sheet));
        entityData.set(INDIVIDUALITY, individuality.encode());
        syncBuild();
    }

    /** Transient on purpose: never saved, so a load can only ever put back the one copy. */
    private void modify(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
                        double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(TRAIT_MODIFIER);
        if (amount != 0) instance.addTransientModifier(new AttributeModifier(TRAIT_MODIFIER, amount, operation));
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (INDIVIDUALITY.equals(key) && level().isClientSide) {
            individuality = Individuality.decode(entityData.get(INDIVIDUALITY), CreatureTraits.HYDE);
            if (individuality != null) effort.initialize(new HydeTuning(individuality.stats()));
        }
        if (STAGED.equals(key) && level().isClientSide) motion.stage(staged());
    }

    /** Resilient heals better from what already heals it: meals and potions. No regeneration of its own. */
    @Override public void heal(float amount) { super.heal(amount * (float)tuning().healing()); }

    private void syncBuild() {
        entityData.set(BASE_SPRINT, (int)Math.round(tuning().sprintSpeed() * 20));
    }
    /** Blocks a tick it sprints at on the ground it is on, at the pace of a grown one. */
    public double sprintsAt() {
        return tuning().sprintSpeed() * (level().getBlockState(getOnPos()).is(ModTags.Blocks.HYDE_ROAD) ? HydeLocomotion.ROAD_SPRINT : 1);
    }
    /** 0 while no jump is held, otherwise 1 to 101 as it fills. */
    public int jumpStage() { return entityData.get(JUMP_STAGE); }
    public boolean onRoad() { return onRoad; }
    public float jumpCharge() { return jumpStage() == 0 ? -1 : (jumpStage() - 1) / 100F; }
    @Override public float mountJumpProgress() {
        return jumpStage() == 0 ? -1 : Math.max(.04F, jumpCharge()); // a sliver shows the moment the key goes down
    }
    public float getPatagiumOpen(float partialTick) { return Mth.lerp(partialTick, previousMembrane, entityData.get(MEMBRANE)); }
    public float getDriftAmount(float partialTick) { return Mth.lerp(partialTick, previousDrift, entityData.get(DRIFT)); }
    @Override public CreatureBond.Friendship friendship() {
        return level().isClientSide ? STAGES[entityData.get(FRIENDSHIP)] : bond.friendship();
    }
    public int glideTicks() { return glideTicks; }
    public double traction() { return traction; }
    public boolean isDevelopmentMount() { return developmentMount; }
    /** Sex, lineage and wild home (see HydeEcology). */
    public dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeKin kin() { return kin; }
    // ---- age (HydeAge, HydeGrowth). The server counts ticks; the client reads the synced hundredths of a day.
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeGrowth growth() { return growth; }
    public long ageTicks() { return level().isClientSide ? entityData.get(AGE) * AGE_UNIT : growth.age(); }
    public double ageDays() { return dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.days(ageTicks()); }
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.Stage ageStage() { return dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.Stage.of(ageTicks()); }
    public double growthProgress() { return dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.growthProgress(ageTicks()); }
    /** Nose to tail: the model is 5.5 blocks long on a grown one of the reference size. */
    @Override public double bodyLength() { return 5.5 * getScale(); }
    /** Carries a rider, a saddle and armor: from Teen on. */
    public boolean rideable() { return dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.rideable(ageTicks()); }
    public boolean armorable() { return dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.armorable(ageTicks()); }
    /** Not grown yet: tameable, keeps to its mother, does not hunt or breed. */
    @Override public boolean grown() { return !young(); }
    @Override public boolean wouldPair(dev.zsskayr.merlins_inferno.entity.creature.CreatureMount other) {
        return other instanceof HydeEntity hyde && dev.zsskayr.merlins_inferno.entity.hyde.HydeBreeding.pair(dev.zsskayr.merlins_inferno.entity.hyde.HydeBreeding.parent(this), dev.zsskayr.merlins_inferno.entity.hyde.HydeBreeding.parent(hyde));
    }
    @Override public dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn conceives(dev.zsskayr.merlins_inferno.entity.creature.CreatureMount father) {
        return dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn.of(this, father, HydeCoat.young(coat(), ((HydeEntity) father).coat(), getRandom()).id(), CreatureTraits.HYDE);
    }
    public boolean young() { return dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.young(ageTicks()); }
    /** A new age, applied at once: size, attributes and stamina. */
    public void setAge(long ticks) {
        growth.set(ticks);
        refreshYouth();
    }
    /** The age a wild Hyde of this role has when it appears (HydeAge#wild). */
    public void setWildAge(dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Role role) {
        setAge(dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.wild(role, getRandom()));
    }
    /** Older callers: young is a teen, grown the reference adult. */
    public void setYoungWild(boolean young) { setAge(young ? 11 * dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.DAY : dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.ADULT_AGE); }
    public HydeBehaviour behaviour() { return behaviour; }
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeEscape escape() { return behaviour.escape(); }
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeManners manners() { return manners; }
    @Override public dev.zsskayr.merlins_inferno.entity.hyde.HydeTogether together() { return behaviour.together(); }
    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        behaviour.together().tell(player);
    }
    /** A footfall where it is led. */
    public void steps() {
        BlockPos under = getOnPos();
        playStepSound(under, level().getBlockState(under));
    }

    private Vec3 landing;
    private float landingYaw;
    /** Client: it is at something with another, and goes where that has it. What the packets say is kept for after. */
    private boolean onStage;
    @Override public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        landing = new Vec3(x, y, z);
        landingYaw = yRot;
        if (!onStage) super.lerpTo(x, y, z, yRot, xRot, steps);
    }
    private void onStage() {
        Vec3 to = isDeadOrDying() || down() ? null : dev.zsskayr.merlins_inferno.client.scene.Duets.feet(this);
        if (to == null) {
            if (onStage) {
                motion.led(null, false, false);
                if (landing != null) super.lerpTo(landing.x, landing.y, landing.z, landingYaw, 0, 3);
            }
            onStage = false;
            return;
        }
        onStage = true;
        setPos(to);
        setYRot(dev.zsskayr.merlins_inferno.client.scene.Duets.yaw(this));
        yRotO = getYRot() - Mth.wrapDegrees(getYRot() - yRotO);
        yBodyRotO = yHeadRotO = yRotO;
        yBodyRot = yHeadRot = getYRot();
        var part = dev.zsskayr.merlins_inferno.client.scene.Duets.part(this, 1);
        if (part != null) motion.led(dev.zsskayr.merlins_inferno.entity.creature.scene.HydeBreed.HYDE.plays(part.move(), ageDays()), part.shut(), part.face().equals("howl"));
    }
    /** Server: says something with its head, about somebody, or about a place when {@code who} is null. */
    public void sign(Sign sign, Entity who, Vec3 at) {
        entityData.set(SIGN_WHO, who == null ? 0 : who.getId());
        entityData.set(SIGN_AT, at.toVector3f());
        entityData.set(SIGN, ((entityData.get(SIGN) >> 4) + 1 & 0xffffff) << 4 | sign.ordinal());
    }
    public int signSerial() { return entityData.get(SIGN) >> 4; }
    public Sign sign() { return Sign.of(entityData.get(SIGN) & 15); }
    /** What it means by it, or null when it means nothing in particular. */
    public Vec3 signed() {
        int who = entityData.get(SIGN_WHO);
        Entity one = who == 0 ? null : level().getEntity(who);
        if (one != null) return one.getEyePosition();
        var at = entityData.get(SIGN_AT);
        return who != 0 || at.lengthSquared() == 0 ? null : new Vec3(at.x, at.y, at.z);
    }
    public boolean challengedBy(Player player) { return behaviour.challengedBy(player); }
    public void wildAlarm(LivingEntity culprit) { if (!owned()) behaviour.wildlife().alarm(culprit); }
    public String ecologyStatus() { return behaviour.status() + " | " + behaviour.wildlife().describe(); }
    /** Residents stay put while unloaded; their den keeps their place. */
    @Override public boolean requiresCustomPersistence() { return super.requiresCustomPersistence() || kin.resident(); }
    /** Wanderers come and go like other wild animals, but only well out of a player's sight. */
    @Override public boolean removeWhenFarAway(double distance) {
        return !owned() && !kin.resident() && !hasCustomName() && !behaviour.submitted() && distance > 64 * 64;
    }

    @Override public boolean owned() { return isTame() && getOwnerUUID() != null; }
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) { return null; }
    /** The synced bar on the client; the live reserve on the server, which a tick may not have published yet. */
    // ---- hunger and healing (HydeVitals, HydeForaging)
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals vitals() { return vitals; }
    /** The owner's switch for hunting while wandering. Off stops any hunt under way. */
    public void allowHunting(boolean allow) {
        vitals.allowHunting(allow);
        if (!allow) behaviour.foraging().cancel();
        if (!level().isClientSide) entityData.set(HUNTING, allow);
    }

    /** Hunger as the profile shows it: whole points, synced. */
    public int hungerShown() {
        return level().isClientSide ? entityData.get(HUNGER) : (int) Math.round(vitals.hunger());
    }

    public boolean huntingAllowed() {
        return level().isClientSide ? entityData.get(HUNTING) : vitals.allowHunting();
    }

    /** From the profile: only the owner, with this Hyde's profile open, flips it. */
    public void requestHunting(Player player, boolean allow) {
        if (level().isClientSide || !owned() || !isOwnedBy(player)) return;
        if (!(player.containerMenu instanceof dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu menu) || menu.creature != this) return;
        allowHunting(allow);
    }
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeForaging foraging() { return behaviour.foraging(); }
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeDrinking drinking() { return behaviour.drinking(); }

    /**
     * Server: its owner offers it one piece of this stack. It eats (and the caller takes the piece) or turns it down,
     * full and unhurt. Fed from the hand, from the profile's cursor and from meat its owner drops at its feet.
     */
    public boolean offerFood(ItemStack stack) { return offerFood(stack, null); }
    /** {@code friend}: another player who feeds it as it lies fallen, or null for its owner. The bond is its owner's alone. */
    boolean offerFood(ItemStack stack, Player friend) {
        int food = dev.zsskayr.merlins_inferno.entity.hyde.HydeDiet.hunger(stack);
        if (food <= 0 || !(level() instanceof ServerLevel server)) return false;
        float share = dev.zsskayr.merlins_inferno.entity.MealMend.share(stack);
        if (down()) {
            if (friend != null) {
                behaviour.eats(food, share);
                company.saved(friend);
            } else {
                behaviour.care(food, share);
                lives(CreatureBond.Experience.CARE, RESCUE);
            }
            felt(Temperament.Scale.COMPANIONSHIP, 6);
            felt(Temperament.Scale.COURAGE, 3);
            rise();
        } else if (!behaviour.care(food, share)) {
            show(HydeLife.Event.REFUSED);
            return false;
        }
        show(HydeLife.Event.FED);
        behaviour.drinking().ate();
        playSound(SoundEvents.GENERIC_EAT, 1, .8F);
        server.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight(), getZ(), 4, .5, .2, .5, 0);
        return true;
    }

    private final MealMend mealMend = new MealMend();

    /** Starts the healing of a Prime Cut. */
    public void mend(float share) { mealMend.start(this, share); }

    /** Would it take a piece now: hungry at all, or hurt. */
    public boolean wantsFood() { return !vitals.full() || getHealth() < getMaxHealth(); }

    /** The profile, Pou style: the owner lets go of the meat on the cursor over the Hyde. */
    public void feedFromCursor(Player player) {
        if (level().isClientSide || !owned() || !isOwnedBy(player)) return;
        if (!(player.containerMenu instanceof dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu menu) || menu.creature != this) return;
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty() || !offerFood(carried)) return;
        if (!player.hasInfiniteMaterials()) carried.shrink(1);
        menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        menu.broadcastChanges();
    }

    /** Meat its owner dropped at its feet: eaten once it lands, if it wants any; left lying otherwise. */
    private void eatDroppedTreats() {
        if (!owned() || isVehicle() || isPassenger() || tickCount % 10 != 0) return;
        for (var item : level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, getBoundingBox().inflate(2.5),
                i -> i.isAlive() && !i.hasPickUpDelay() && i.getOwner() instanceof Player p && isOwnedBy(p)
                        && dev.zsskayr.merlins_inferno.entity.hyde.HydeDiet.hunger(i.getItem()) > 0)) {
            if (!wantsFood()) return;
            if (!offerFood(item.getItem())) return;
            ItemStack rest = item.getItem().copy();
            rest.shrink(1);
            if (rest.isEmpty()) item.discard();
            else item.setItem(rest);
            company.ate();
            getLookControl().setLookAt(item);
            return;
        }
    }

    /** Hunger burns with what it is doing; health comes back slowly once it has been out of any fight for a while. */
    private void liveVitals() {
        boolean charging = attack.charging() || behaviour.chargingAfterOwner();
        boolean fighting = attack.biting() || behaviour.fighting() || hurtTime > 0;
        var activity = charging && attack.charging() && low ? dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.SPRINT : charging ? dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.CHARGE : fighting ? dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.COMBAT
                : vitalsActivity(movementState());
        int heal = vitals.tick(activity, ground(), getHealth(), getMaxHealth(), getScale());
        if (heal > 0) heal(heal);
        entityData.set(HUNGER, (byte) Math.round(vitals.hunger()));
        entityData.set(HUNTING, vitals.allowHunting());
        if (!fighting) eatDroppedTreats();
    }

    private static dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity vitalsActivity(HydeMovementState state) {
        if (state.climbing()) return dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.CLIMB;
        return switch (state) {
            case SPRINT, DRIFT_LEFT, DRIFT_RIGHT, CHARGE -> dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.SPRINT;
            case GLIDE, JUMP, LANDING -> dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.GLIDE;
            case SIT, LIE -> dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.REST;
            case WALK, TROT, RUN, SWIM -> dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.WALK;
            default -> dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.IDLE;
        };
    }

    /**
     * Where it is healing: the best fluid it is in or standing on. A Hyde stands on lava as on ground, so its feet are
     * inside the top of the block without being under, which a vanilla immersion check would miss.
     */
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Ground ground() {
        var best = dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Ground.NORMAL;
        BlockPos feet = blockPosition();
        for (BlockPos pos : new BlockPos[]{feet, feet.below(), getOnPos()}) {
            FluidState fluid = level().getFluidState(pos);
            if (fluid.isEmpty()) continue;
            if (fluid.getFluidType() == ModFluids.SOUL_LAVA_TYPE.get()) return dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Ground.SOUL_LAVA;
            if (fluid.is(FluidTags.LAVA)) best = dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Ground.LAVA;
        }
        return best;
    }

    public int stamina() { return level().isClientSide ? entityData.get(RESERVE) : effort.reserve() / 10; }
    @Override public int mountStamina() { return stamina(); }
    @Override public int mountMaxStamina() { return level().isClientSide ? entityData.get(MAX_RESERVE) : effort.capacity() / 10; }
    @Override public boolean mountExhausted() { return entityData.get(WINDED); }
    /** How far it is alight. A charge of its own, with nobody on it, is always the full one. */
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn flame() {
        var burn = dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.values()[entityData.get(FLAME) & 3];
        return burn == dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.OFF && movementState() == HydeMovementState.CHARGE ? dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.FULL : burn;
    }
    /** It is in a charge, on the ground or in a leap or a glide out of one. */
    public boolean charging() { return movementState() == HydeMovementState.CHARGE || (entityData.get(FLAME) & 8) != 0; }
    /** Its breath is gone, and the fire feeds on its blood. */
    public boolean bleeding() { return (entityData.get(FLAME) & 4) != 0; }
    private void showFlame() {
        var burn = attack.charging() ? low ? dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.LOW : dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.FULL
                : flame.kept() || behaviour.kindled() && !behaviour.chargingAfterOwner() ? dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.LOW : dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.OFF;
        boolean charges = attack.charging() || behaviour.chargingAfterOwner();
        entityData.set(FLAME, (byte)(burn.ordinal() | (charges && effort.bleeding() ? 4 : 0) | (attack.charging() ? 8 : 0)));
    }
    @Override public float mountChargeProgress() {
        return charging() ? mountStamina() / (float)Math.max(1, mountMaxStamina()) : -1;
    }
    public String debugStatus() {
        return behaviour.status() + " " + individuality().encode() + " SP=" + stamina()
                + String.format(java.util.Locale.ROOT, " hunger=%.1f calm=%d %s", vitals.hunger(), vitals.calmTicks(), ground().id()) + " fatigue=" + effort.fatigue()
                + " cd=" + attack.cooldown() + " input=" + inputs.fresh(level().getGameTime());
    }
    /** Body and numbers brought in line with the age, and the client told. Cheap when nothing changed. */
    public void refreshYouth() {
        if (level().isClientSide) return;
        growth.female(female());
        growth.apply(this, effort);
        entityData.set(FEMALE, female());
        entityData.set(AGE, (int)Math.min(Integer.MAX_VALUE, growth.age() / AGE_UNIT));
        entityData.set(MAX_RESERVE, effort.capacity() / 10);
    }
    /** Entered a new stage while loaded. A wild one that stops being young leaves home or stays as an adult. */
    private void grewInto(dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.Stage stage) {
        if (!young() && !owned() && stage == dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.Stage.YOUNG_ADULT) behaviour.wildlife().grownUp();
        if (owned() && getOwner() instanceof Player owner && owner.distanceToSqr(this) < 48 * 48)
            HydeBehaviour.tell(owner, "stage", getDisplayName(), net.minecraft.network.chat.Component.translatable(stage.translationKey()));
        if (owned()) shed(dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.moult(stage));
    }
    /** Tufts of its coat, in its colours, left where it stands. Only a tamed one's are ever found: see {@code HydeAge#moult}. */
    private void shed(int tufts) {
        if (tufts <= 0) return;
        spawnAtLocation(new ItemStack(ModItems.HYDE_FUR.get(), tufts), getBbHeight() * .6F);
        playSound(net.minecraft.sounds.SoundEvents.ARMADILLO_BRUSH, .8F, getVoicePitch());
    }
    @Override protected ItemStack plucked() { return young() ? ItemStack.EMPTY : new ItemStack(ModItems.HYDE_FUR.get()); }
    @Override protected void feelsPluck(boolean minds) { manners.plucked(minds); }
    /** Its fur, and the pelt left at its death, keep its colours. */
    @Override public net.minecraft.world.entity.item.ItemEntity spawnAtLocation(ItemStack stack, float up) {
        var colours = dev.zsskayr.merlins_inferno.registry.ModDataComponents.FUR_COLOURS.get();
        boolean pelt = stack.is(ModItems.HYDE_PELT.get());
        if ((pelt || stack.is(ModItems.HYDE_FUR.get())) && !stack.has(colours)) {
            var own = dev.zsskayr.merlins_inferno.entity.hyde.FurColours.of(coat());
            stack.set(colours, pelt ? dev.zsskayr.merlins_inferno.entity.hyde.FurColours.pelt(own) : own);
        }
        return super.spawnAtLocation(stack, up);
    }
    /**
     * Hyde Kibble: one more day of growth, nothing else. No healing, no breath, no cure and no friendship: maxima move
     * and what it has keeps its share. Refused when it would be wasted (fully grown) or would grow it into a wall.
     */
    private void feedKibble(Player player, ItemStack stack) {
        long age = growth.age();
        if (age >= dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.GROWTH_CAP) {
            HydeBehaviour.tell(player, "grown");
            return;
        }
        long next = Math.min(dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.GROWTH_CAP, age + dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.DAY);
        double size = growth.size(next);
        if (size > getScale() + 1e-3 && !dev.zsskayr.merlins_inferno.entity.hyde.HydeGrowth.room(this, size)) {
            HydeBehaviour.tell(player, "no_room");
            return;
        }
        setAge(next);
        stack.consume(1, player);
        show(HydeLife.Event.FED);
        behaviour.drinking().ate();
        playSound(SoundEvents.GENERIC_EAT, .9F, getVoicePitch() * .8F);
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                getX(), getY() + getBbHeight() * .8, getZ(), 5, getBbWidth() * .35, getBbHeight() * .2, getBbWidth() * .35, 0);
    }
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) { return dev.zsskayr.merlins_inferno.registry.ModSounds.HYDE_HURT.get(); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return dev.zsskayr.merlins_inferno.registry.ModSounds.HYDE_DEATH.get(); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.voice(ageTicks()); }
    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficulty,
                                                  MobSpawnType type, SpawnGroupData data) {
        // Youth is managed by HydeBehaviour, independently of vanilla group spawning.
        var result = super.finalizeSpawn(world, difficulty, type, data == null ? new AgeableMobGroupData(false) : data);
        dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeEcology.firstLife(this, world, type);
        return result;
    }

    /** Explicit testing bypass, only invoked by the operator command; this is not domestication. */
    public void configureDevelopmentMount(Player owner) {
        if (level().isClientSide || owned()) return;
        developmentMount = true;
        if (!bind(owner)) developmentMount = false;
    }
    public boolean bind(Player owner) {
        if (level().isClientSide || owned() || !isAlive() || isVehicle() || !owner.isAlive()
                || owner.isSpectator() || owner.level() != level() || !behaviour.canBond(owner)
                || EventHooks.onAnimalTame(this, owner)) return false;
        behaviour.prepareBond();
        tame(owner);
        // A new companion does not hunt until its owner says it may.
        vitals.allowHunting(false);
        behaviour.foraging().cancel();
        dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeEcology.tamed(this);
        return true;
    }
    @Override public void setOwnerUUID(UUID owner) {
        super.setOwnerUUID(owner);
        if (owner == null) {
            bond.clear();
            developmentMount = false;
        } else {
            if (!bond.belongsTo(owner)) bond.begin(owner);
            setPersistenceRequired();
        }
    }
    /** Born to a tamed mother: it belongs to her owner from its first tick, with a bond of its own to build. */
    public void bornTo(UUID owner) {
        if (level().isClientSide || owned() || owner == null) return;
        setTame(true, false);
        setOwnerUUID(owner);
        vitals.allowHunting(false);
    }
    /** Only a grown Hyde leaves anything behind. */
    @Override protected boolean shouldDropLoot() { return super.shouldDropLoot() && !young(); }
    private boolean fromOwner(Entity entity) {
        return entity != null && isTame() && entity.getUUID().equals(getOwnerUUID());
    }
    @Override public boolean isOwnedBy(LivingEntity entity) { return fromOwner(entity); }
    @Override public boolean skipAttackInteraction(Entity attacker) {
        if (!fromOwner(attacker)) return super.skipAttackInteraction(attacker);
        // Its owner cannot hit it: an empty hand is a hand on its neck. A gesture, worth nothing to the bond.
        if (!level().isClientSide && attacker instanceof Player player && player.getMainHandItem().isEmpty()
                && !isVehicle() && isAlive() && !helpless() && !attack.active() && tickCount >= pettedUntil) {
            pettedUntil = tickCount + 30;
            show(HydeLife.Event.PETTED);
            if (tickCount >= soothedUntil) {
                soothedUntil = tickCount + 200;
                felt(Temperament.Scale.COMPANIONSHIP, .3);
                felt(Temperament.Scale.AGGRESSION, -.2);
                attended();
            }
        }
        return true;
    }
    private int pettedUntil, soothedUntil;

    // ---- what it looks like (HydeLife, HydeMotion). None of this reaches movement, orders or the bond.

    private static final byte EVENTS = 100;
    private static final int DEATH_TICKS = 54;

    /** Tells whoever can see it that this just happened. */
    public void show(HydeLife.Event event) {
        if (!level().isClientSide) level().broadcastEntityEvent(this, (byte)(EVENTS + event.ordinal()));
    }
    @Override public void handleEntityEvent(byte id) {
        int event = id - EVENTS;
        if (event >= 0 && event < HydeLife.Event.values().length) motion.on(HydeLife.Event.values()[event]);
        else super.handleEntityEvent(id);
    }

    /** Development: holds one clip over everything else on every client; empty gives the body back. */
    public void stage(String clip) {
        if (!level().isClientSide) entityData.set(STAGED, clip.isEmpty() ? "" : clip + "#" + tickCount);
    }
    public String staged() {
        String s = entityData.get(STAGED);
        return s.isEmpty() ? s : s.substring(0, s.indexOf('#'));
    }

    private Vec3 blow;
    private boolean struck;
    private float lastHealth;
    @Override public void handleDamageEvent(DamageSource source) {
        super.handleDamageEvent(source);
        struck = true;
        blow = source.getSourcePosition();
    }

    /** It takes its time going down, and stays there a moment. */
    @Override protected void tickDeath() {
        if (++deathTime >= DEATH_TICKS && !level().isClientSide && !isRemoved()) {
            level().broadcastEntityEvent(this, EntityEvent.POOF);
            remove(RemovalReason.KILLED);
        }
    }

    /** Client: who it is and how it is doing, from what is already synced. */
    private void live(LivingEntity owner) {
        if (tickCount % 20 == 1) {
            var tags = new java.util.HashSet<String>();
            tags.add(personality().id());
            for (Trait trait : individuality().traits()) tags.add(trait.id());
            tags.add(ageStage().id());
            if (ageDays() < 4.5) tags.add("tiny");
            tags.add(owned() ? "tame" : "wild");
            if (owned()) tags.add(friendship().name().toLowerCase(java.util.Locale.ROOT));
            motion.persona(new HydeLife.Persona(getId(), java.util.Set.copyOf(tags)));
        }
        motion.scene(new HydeLife.Scene(mountStamina() / (double)Math.max(1, mountMaxStamina()), getHealth() / getMaxHealth(),
                owner == null ? Double.MAX_VALUE : distanceTo(owner), isVehicle(), hasSaddle() || isWearingBodyArmor(),
                !level().dimensionType().hasFixedTime() && level().isNight()));
        motion.winding(jumpCharge());
        if (struck) {
            struck = false;
            float from = blow == null ? 0 : bearing(blow);
            motion.struck(Math.abs(from) < 35 || Math.abs(from) > 145 ? 0 : from < 0 ? -1 : 1, lastHealth - getHealth() > getMaxHealth() * .12F);
        }
        lastHealth = getHealth();
    }

    /** Degrees from the way it faces to a point, positive to its right. */
    private float bearing(Vec3 point) {
        return Mth.wrapDegrees((float)(Mth.atan2(point.z - getZ(), point.x - getX()) * Mth.RAD_TO_DEG) - 90 - yBodyRot);
    }

    private LivingEntity watched;
    private int watching;
    /** Client: keeps its eyes on somebody for a while, its owner more often than others, then on nobody. */
    private void gaze(LivingEntity owner) {
        if (--watching <= 0) {
            watching = 40 + random.nextInt(100);
            watched = null;
            if (!isVehicle() && random.nextInt(3) != 0) {
                if (owner != null && distanceToSqr(owner) < 144 && random.nextInt(3) != 0) watched = owner;
                else watched = level().getNearestEntity(LivingEntity.class, net.minecraft.world.entity.ai.targeting.TargetingConditions
                        .forNonCombat().range(10), this, getX(), getEyeY(), getZ(), getBoundingBox().inflate(10, 4, 10));
            }
        }
        float yaw = 0, pitch = 0;
        boolean sees = watched != null && watched.isAlive() && !watched.isSpectator() && !isVehicle() && distanceToSqr(watched) < 196;
        if (sees) {
            Vec3 eyes = watched.getEyePosition();
            yaw = bearing(eyes);
            pitch = (float)(Mth.atan2(getEyeY() - eyes.y, Math.max(.5, eyes.subtract(position()).horizontalDistance())) * Mth.RAD_TO_DEG);
            sees = Math.abs(yaw) < 100;
        }
        motion.express(sees, yaw, pitch);
    }
    public boolean mayRide(Player player) {
        return player.isAlive() && !player.isSpectator() && isOwnedBy(player);
    }
    /** Development and tests: lifts the bond straight to a stage, never down. */
    public void befriend(CreatureBond.Friendship stage) {
        if (level().isClientSide || !owned()) return;
        while (bond.friendship().ordinal() < stage.ordinal() && bond.advance()) { }
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
    }
    // ---- the Beast Editor's hand

    @Override public CreatureBond bond() { return bond; }
    @Override public void setStaminaShare(double share) { effort.fill((int) Math.round(effort.capacity() * share)); }
    @Override public void setKeeper(UUID owner) {
        if (level().isClientSide || java.util.Objects.equals(owner, getOwnerUUID())) return;
        var trust = bond.friendship();
        boolean had = owned();
        ejectPassengers();
        behaviour.prepareBond();
        behaviour.leavePack();
        setTame(owner != null, false);
        setOwnerUUID(owner); // the bond goes with it
        if (had && owner != null) bond.set(trust);
        forgetHome();
        if (owner == null) note.forget();
        if (!had) {
            vitals.allowHunting(false);
            dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeEcology.tamed(this);
        }
        setTarget(null);
        behaviour.command(HydeBehaviour.Order.STAY);
    }
    @Override public void setOrder(HydeBehaviour.Order order) {
        if (level().isClientSide || down() || !order.available(bond.friendship())) return;
        behaviour.leavePack();
        behaviour.command(order);
        note.used();
    }

    // ---- called from afar

    @Override public String callCoat() { return dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.HYDE.coat(phenotype().id()); }
    @Override public void command(HydeBehaviour.Order order, Player by) {
        boolean takes = !down() && order.available(bond.friendship());
        if (takes) setOrder(order);
        dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.tellOrder(by, takes ? order : null, this);
    }
    @Override public void summon() { behaviour.summon(); }
    @Override public boolean coming() { return behaviour.coming(); }
    @Override public boolean roamsWithOwner() { return behaviour.roamsWithOwner(); }
    @Override protected void homeward() { behaviour.homeward(); }
    @Override public boolean homing() { return behaviour.homing(); }
    @Override public void joined() { behaviour.joined(); }
    @Override public void stand(double x, double y, double z) {
        int left = behaviour.called();
        prepareForRecall();
        behaviour.called(left);
        moveTo(x, y, z, getYRot(), 0);
    }
    public boolean advanceCreativeBond(Player player) {
        return !level().isClientSide && player.level() == level() && isAlive() && !isVehicle()
                && player.isCreative() && mayRide(player) && bond.advance();
    }
    public Player rider() { return getFirstPassenger() instanceof Player player ? player : null; }

    public boolean followsOwner() {
        return owned() && behaviour.followsOwner() && !isVehicle() && !isPassenger() && !isLeashed() && !isNoAi();
    }

    public void prepareForRecall() {
        behaviour.recalled();
        inputs.clear();
        letGo();
        arc = Jump.NONE;
        glideRequested = wasAirborne = false;
        glideTicks = landingTicks = 0;
        setDeltaMovement(Vec3.ZERO);
        resetFallDistance();
        entityData.set(STATE, HydeMovementState.IDLE.ordinal());
        entityData.set(SPEED, 0F);
    }

    // Soul Vessel. Everything saved travels with it; only the moment is dropped.
    @Override public void beforeVesselStore() {
        getNavigation().stop();
        setTarget(null);
        attack.cancel();
        prepareForRecall();
    }
    @Override public void afterVesselRelease(long storedTicks) {
        behaviour.resettle();
    }
    @Override public net.minecraft.network.chat.Component vesselVariant() {
        return net.minecraft.network.chat.Component.translatable(coat().translationKey());
    }
    /** Lava is ground to a Hyde. */
    @Override public double vesselSurface(Level level, BlockPos floor) {
        FluidState fluid = level.getFluidState(floor);
        if (fluid.isSource() && canStandOnFluid(fluid)) return floor.getY() + .5;
        return dev.zsskayr.merlins_inferno.vessel.VesselCreature.super.vesselSurface(level, floor);
    }
    @Override public void vesselProfile(java.util.List<net.minecraft.network.chat.Component> lines) {
        lines.add(net.minecraft.network.chat.Component.translatable("item.merlins_inferno.soul_vessel.order",
                net.minecraft.network.chat.Component.translatable("gui.merlins_inferno.orders." + lower(behaviour.order()))));
        lines.add(net.minecraft.network.chat.Component.translatable("item.merlins_inferno.soul_vessel.personality",
                net.minecraft.network.chat.Component.translatable(individuality().shown().translationKey())));
        var traits = net.minecraft.network.chat.Component.empty();
        for (Trait trait : individuality().traits()) {
            if (!traits.getSiblings().isEmpty()) traits.append(", ");
            traits.append(net.minecraft.network.chat.Component.translatable(trait.translationKey()));
        }
        lines.add(net.minecraft.network.chat.Component.translatable("item.merlins_inferno.soul_vessel.traits", traits));
        if (isWearingBodyArmor()) lines.add(net.minecraft.network.chat.Component.translatable(
                "item.merlins_inferno.soul_vessel.armor", getBodyArmorItem().getHoverName()));
    }
    private static String lower(Enum<?> value) { return value.name().toLowerCase(java.util.Locale.ROOT); }

    // Deliberately no vanilla controlling passenger: LocalPlayer therefore sends no MoveVehicle packets,
    // and the server ignores injected vanilla movement packets. Our validated intent channel is the only control path.
    @Override public LivingEntity getControllingPassenger() { return null; }
    @Override public boolean isControlledByLocalInstance() { return !level().isClientSide; }

    /** The longest stretch it covers in one go along the ground. */
    private static final double STRIDE_PIECE = .5;
    /**
     * A step climbs one block at most, and at a sprint it crosses several blocks a tick: taken whole, the second step of
     * a hillside stops it like a wall. So the ground is covered in short pieces, each stepping up on its own.
     */
    @Override public void move(net.minecraft.world.entity.MoverType type, Vec3 movement) {
        double flat = movement.horizontalDistance();
        if (type != net.minecraft.world.entity.MoverType.SELF || flat <= STRIDE_PIECE || movement.y > 0 || !onGround()) {
            super.move(type, movement);
            return;
        }
        int pieces = (int)Math.ceil(flat / STRIDE_PIECE);
        Vec3 piece = new Vec3(movement.x / pieces, movement.y, movement.z / pieces);
        boolean blocked = false;
        for (int i = 0; i < pieces; i++) {
            super.move(type, piece);
            // A piece stopped by a real wall leaves the others to slide along it, as one long move would.
            blocked |= horizontalCollision;
        }
        horizontalCollision = blocked;
    }
    @Override protected boolean canAddPassenger(Entity passenger) {
        return !isVehicle() && !helpless() && rideable() && passenger instanceof Player p && mayRide(p);
    }
    @Override public boolean canUseSlot(EquipmentSlot slot) { return slot == EquipmentSlot.BODY || super.canUseSlot(slot); }
    @Override public boolean isBodyArmorItem(ItemStack stack) {
        return stack.getItem() instanceof dev.zsskayr.merlins_inferno.item.CreatureArmorItem armor && armor.fits(this);
    }

    public boolean hasSaddle() { return !entityData.get(SADDLE).isEmpty(); }
    public ItemStack getSaddleItem() { return entityData.get(SADDLE).copy(); }
    public void setSaddleItem(ItemStack stack) {
        entityData.set(SADDLE, stack.is(ModItems.MONSTER_SADDLE.get()) ? stack.copyWithCount(1) : ItemStack.EMPTY);
    }

    /** Worn armor comes back like a horse's tack: whatever killed it, and with mob loot off too. */
    @Override protected void dropEquipment() {
        super.dropEquipment();
        if (hasSaddle()) {
            ItemStack saddle = getSaddleItem();
            setSaddleItem(ItemStack.EMPTY);
            spawnAtLocation(saddle);
        }
        ItemStack worn = getBodyArmorItem();
        if (worn.isEmpty() || net.minecraft.world.item.enchantment.EnchantmentHelper.has(worn,
                net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) return;
        // Vanilla's own drop may already have emptied the slot, so there is never a second copy.
        setItemSlot(EquipmentSlot.BODY, ItemStack.EMPTY);
        spawnAtLocation(worn);
    }

    /** Seconds of growth left before it takes a saddle (0 from Teen on), short-sized for a menu slot. */
    public int youthSeconds() { return secondsUntil(dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.Stage.TEEN); }
    /** Seconds of growth left before it takes armor (0 from Young Adult on). */
    public int armorYouthSeconds() { return secondsUntil(dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.Stage.YOUNG_ADULT); }
    private int secondsUntil(dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.Stage stage) {
        long left = stage.fromTicks() - ageTicks();
        return left <= 0 ? 0 : (int)Math.min(Short.MAX_VALUE, (left + 19) / 20);
    }

    public boolean canReceiveOrder(Player player) {
        return owned() && mayRide(player) && isAlive() && !down() && !isVehicle() && idle(player.getMainHandItem())
                && player.canInteractWithEntity(this, 8) && inSight(player);
    }

    public HydeBehaviour.Order activeOrder() {
        return level().isClientSide ? ORDERS[entityData.get(ACTIVE_ORDER)] : behaviour.order();
    }

    /** Vanilla asks for this when the rider presses the inventory key, as it does with horses. */
    @Override public void openCustomInventoryScreen(Player player) {
        if (player instanceof ServerPlayer owner && player.getVehicle() == this && mayRide(player) && isAlive()) openProfile(owner);
    }

    public void openProfile(ServerPlayer owner) {
        if (owner.containerMenu != owner.inventoryMenu) return;
        owner.openMenu(new SimpleMenuProvider((id, inv, p) -> new CreatureProfileMenu(id, inv, this),
                getDisplayName()), buf -> {
            buf.writeVarInt(getId());
            buf.writeUUID(getUUID());
        });
    }

    public void receiveOrder(Player player, int choice) {
        if (level().isClientSide || choice < 0 || choice >= ORDERS.length) return;
        // From the saddle the order is for the rest of the party.
        if (player instanceof ServerPlayer owner && player.getVehicle() == this) {
            if (owned() && mayRide(player) && !down()) dev.zsskayr.merlins_inferno.entity.creature.Party.order(owner, this, ORDERS[choice]);
        } else if (canReceiveOrder(player) && !company.declines(player, ORDERS[choice])) {
            // Only a different order, one it will actually take, pulls a member out of the pack.
            if (ORDERS[choice] != behaviour.order() && ORDERS[choice].available(friendship())) behaviour.leavePack();
            behaviour.command(ORDERS[choice]);
            note.used();
            dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.tellOrder(player, ORDERS[choice].available(friendship()) ? ORDERS[choice] : null, this);
        }
    }

    // ---- among the others

    private static final net.minecraft.resources.ResourceLocation SPIRIT_MODIFIER = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "company");
    @Override public void spirited(double spirit) {
        super.spirited(spirit);
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(SPIRIT_MODIFIER);
        if (spirit != 1) speed.addTransientModifier(new AttributeModifier(SPIRIT_MODIFIER, spirit - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    @Override public LivingEntity foe() { return behaviour.foe(); }
    @Override public boolean mayQuarrel() { return dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.fights(ageTicks()) && onGround() && !behaviour.occupied() && !behaviour.hurried(); }
    @Override public void growlsAt(dev.zsskayr.merlins_inferno.entity.creature.CreatureMount other) {
        getLookControl().setLookAt(other, 40, 40);
        manners.growls();
    }
    @Override public void setsOn(dev.zsskayr.merlins_inferno.entity.creature.CreatureMount other) { behaviour.setsOn(other); }
    @Override public void letsBe() { behaviour.letsBe(); }
    @Override public void backs(LivingEntity against) { behaviour.avenge(against); }

    @Override public boolean inPack() { return behaviour.inPack(); }
    @Override public void partyOrder(HydeBehaviour.Order order, dev.zsskayr.merlins_inferno.entity.creature.CreatureMount leader) {
        if (down()) return;
        if (leader instanceof HydeEntity head) behaviour.packCommand(order, head);
        else setOrder(order);
    }
    @Override public HydeEntity packLeader() { return behaviour.packLeader(); }
    @Override public void takeLead() { behaviour.takeLead(); }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean empty = stack.isEmpty() && hand == InteractionHand.MAIN_HAND;
        if (isVehicle() || !isAlive() || player.isSpectator() || !player.isAlive()) return InteractionResult.PASS;
        if (!owned()) {
            if (!empty) return InteractionResult.PASS;
            if (!level().isClientSide) behaviour.interactWild(player);
        } else if (down()) {
            // Food and nothing else gets it up, from whoever is there to give it.
            if (level().isClientSide) return InteractionResult.SUCCESS;
            if (offerFood(stack, isOwnedBy(player) ? null : player)) stack.consume(1, player);
            else HydeBehaviour.tell(player, "fallen");
        } else if (!mayRide(player)) return InteractionResult.PASS;
        else if (plucks(player, hand)) return InteractionResult.sidedSuccess(level().isClientSide);
        else if (stack.is(ModItems.HYDE_KIBBLE.get())) {
            if (!level().isClientSide) feedKibble(player, stack);
        } else if (stack.is(ModItems.MONSTER_SADDLE.get())) {
            if (!level().isClientSide && !hasSaddle()) {
                if (!rideable()) HydeBehaviour.tell(player, "mature");
                else {
                    setSaddleItem(stack);
                    stack.consume(1, player);
                    playSound(SoundEvents.HORSE_SADDLE, .75F, .9F);
                }
            }
        } else if (isBodyArmorItem(stack) && !isWearingBodyArmor()) {
            if (!level().isClientSide) {
                if (!armorable()) HydeBehaviour.tell(player, "armor_young");
                else setBodyArmorItem(stack.split(1));
            }
        } else if (dev.zsskayr.merlins_inferno.entity.hyde.HydeDiet.hunger(stack) > 0) {
            // Food fills it up and heals it. Full and unhurt, it turns the meat down; the click never mounts.
            if (!level().isClientSide && offerFood(stack)) stack.consume(1, player);
        } else if (stack.is(net.neoforged.neoforge.common.Tags.Items.TOOLS_SHEAR) && isWearingBodyArmor()) {
            if (!level().isClientSide) {
                var removed = getBodyArmorItem();
                setBodyArmorItem(ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(removed);
            }
        } else if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        } else if (!rideable()) {
            if (!level().isClientSide) HydeBehaviour.tell(player, "mature");
        } else if (!level().isClientSide) {
            getNavigation().stop();
            inputs.clear();
            attack.cancel();
            if (!player.startRiding(this)) return InteractionResult.FAIL;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // Normal landings use minecraft:fall_damage_immune, including vanilla passenger propagation.
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return helpless() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                || fromOwner(source.getEntity()) || fromOwner(source.getDirectEntity())
                || source.is(net.minecraft.world.damagesource.DamageTypes.FALL) || super.isInvulnerableTo(source);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean accepted = super.hurt(source, amount);
        if (accepted && !level().isClientSide && !down()) {
            behaviour.wounded();
            if (isAlive() && source.getEntity() instanceof LivingEntity by && by != this) behaviour.struck(by);
        }
        return accepted;
    }

    // ---- fallen: one that is somebody's does not die at once, it lies where it fell until they come and feed it, or do not. As the wyverns.

    /** Server: ticks it still has; and those until it is back on its feet, in which nothing touches it. */
    private int lies, rises;
    @Override public boolean down() { return level().isClientSide ? entityData.get(DOWN) : lies > 0; }
    /** It lies there, or is still getting up: it has neither reins nor a will of its own. */
    private boolean helpless() { return down() || rises > 0; }

    @Override public void die(DamageSource source) {
        if (!level().isClientSide && !dead) {
            if (source.getEntity() instanceof LivingEntity by && by != this) behaviour.guarded(by);
            if (owned() && !down() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                felt(Temperament.Scale.COURAGE, -5);
                felt(Temperament.Scale.AGGRESSION, -2);
                fall();
                return;
            }
            // For those who see it, it stays down: it does not fall a second time.
            if (down()) dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.risen(this);
            lies = 0;
        }
        super.die(source);
    }
    private void fall() {
        lies = dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.LIES;
        rises = 0;
        entityData.set(DOWN, true);
        setHealth(1);
        clearFire();
        behaviour.fell();
        attack.cancel();
        inputs.clear();
        letGo();
        arc = Jump.NONE;
        glideRequested = autoGlidePending = wasAirborne = false;
        glideTicks = landingTicks = catchingBreath = 0;
        entityData.set(JUMP_STAGE, 0);
        setTarget(null);
        for (Mob hunter : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(48), one -> one.getTarget() == this)) hunter.setTarget(null);
        note.used();
        dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.fallen(this, lies);
    }
    /** Every tick it lies there. Nothing is taken off its time while its owner is not in the game to come. */
    private void lie() {
        getNavigation().stop();
        setTarget(null);
        // In the air it takes its rider down with it first.
        if (onGround() || isInWater() || isInLava()) ejectPassengers();
        else for (Entity passenger : getPassengers()) passenger.resetFallDistance();
        if (owned() && ((ServerLevel) level()).getServer().getPlayerList().getPlayer(getOwnerUUID()) == null) return;
        if (tickCount % 10 == 0) dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.light(this);
        if (tickCount % 20 == 0) dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.fallen(this, lies);
        // The last of it is its death's, which has to find it still down.
        if (lies > 1) lies--;
        else super.hurt(damageSources().genericKill(), Float.MAX_VALUE);
    }
    private void rise() {
        lies = 0;
        rises = HydeMotion.RISES;
        entityData.set(DOWN, false);
        setHealth(Math.max(getHealth(), getMaxHealth() * dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.SAVED));
        note.used();
        dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.risen(this);
    }
    @Override public boolean canBeSeenAsEnemy() { return !down() && super.canBeSeenAsEnemy(); }
    @Override public boolean isPushable() { return !helpless() && super.isPushable(); }

    // ---- Quick Escape: see HydeEscape

    @Override public boolean mayEscape() { return friendship().ordinal() >= CreatureBond.Friendship.LOYAL.ordinal(); }
    @Override public boolean escapes() { return entityData.get(ESCAPE) && mayEscape(); }
    @Override public void requestEscape(Player player, boolean allow) {
        if (level().isClientSide || !owned() || !isOwnedBy(player) || !mayEscape()) return;
        if (!(player.containerMenu instanceof CreatureProfileMenu menu) || menu.creature != this) return;
        entityData.set(ESCAPE, allow);
    }
    @Override public boolean mayTravel() { return friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal(); }
    /** Server: it finds the way by itself, and where its rider looks is their own business. */
    private boolean travels;
    /** Whether it burned low before it set out by itself: only then does it once it is done. */
    private boolean burnedBefore;
    @Override public void travels(Player from, boolean on) { 
        if (level().isClientSide || rider() != from) return;
        boolean now = on && mayTravel();
        if (now && !travels) burnedBefore = flame.kept();
        else if (!now && travels && !burnedBefore) flame.out();
        travels = now;
    }
    /** Takes its owner up from where they stand. */
    public boolean carryOff(Player owner) {
        getNavigation().stop();
        inputs.clear();
        attack.cancel();
        owner.resetFallDistance();
        if (owner instanceof ServerPlayer player) player.stopFallFlying();
        return owner.startRiding(this, true);
    }
    /** Every blow that lands on it, overexertion included, puts healing back by twenty seconds. */
    @Override protected void actuallyHurt(DamageSource source, float amount) {
        float before = getHealth();
        super.actuallyHurt(source, amount);
        if (!level().isClientSide && amount > 0) vitals.combat();
        if (!level().isClientSide && isAlive()) manners.shaken((before - getHealth()) / getMaxHealth());
    }
    /** So does every blow it lands. */
    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide) vitals.combat();
        return hit;
    }

    @Override protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (!level().isClientSide && passenger instanceof Player) manners.mounted();
    }
    @Override protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        catchingBreath = 0;
        travels = false;
        inputs.clear();
        arc = Jump.NONE;
        entityData.set(JUMP_STAGE, 0);
        attack.cancel();
        glideRequested = false;
        landingTicks = 0;
        letGo();
    }

    @Override public Vec3 getPassengerRidingPosition(Entity passenger) {
        // Standing on a wall, the back faces away from it and the saddle goes with it.
        if (onWall()) return position().add(new Vec3(0, .9 * getScale(), -.95 * getScale()).yRot(-getYRot() * Mth.DEG_TO_RAD));
        // Asset saddle_anchor z=+2 points backwards; Minecraft local forward is +Z.
        return position().add(new Vec3(0, 1.45 * getScale(), -.125 * getScale()).yRot(-getYRot() * Mth.DEG_TO_RAD));
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (int i = 0; i < 8; i++) {
            Vec3 offset = new Vec3(1.4, 0, 0).yRot((getYRot() + i * 45) * Mth.DEG_TO_RAD);
            for (int dy = 1; dy >= -1; dy--) {
                Vec3 target = position().add(offset.x, dy, offset.z);
                BlockPos floor = BlockPos.containing(target).below();
                if (level().getFluidState(BlockPos.containing(target)).isEmpty()
                        && !level().getBlockState(floor).is(Blocks.MAGMA_BLOCK)
                        && level().getBlockState(floor).isFaceSturdy(level(), floor, net.minecraft.core.Direction.UP)
                        && level().noCollision(passenger, passenger.getBoundingBox().move(target.subtract(passenger.position())))) return target;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }
    public void acceptInput(Player sender, HydeLocomotion.Intent intent, int flags) {
        if (level().isClientSide || rider() != sender || !mayRide(sender) || !isAlive() || helpless() || escape().carries()) return;
        inputs.offer(intent, flags, level().getGameTime());
    }
    /** How it lies on the ground it is drawn on: client only (see HydeFooting). */
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeFooting footing() { return footing; }
    private final dev.zsskayr.merlins_inferno.entity.hyde.HydeFooting footing = new dev.zsskayr.merlins_inferno.entity.hyde.HydeFooting();

    private void footing(HydeMovementState visual, float speed) {
        boolean folded = visual == HydeMovementState.SIT || visual == HydeMovementState.LIE
                || visual == HydeMovementState.EXHAUSTED_EXTREME || isDeadOrDying() || down();
        boolean aloft = visual == HydeMovementState.JUMP || visual == HydeMovementState.GLIDE || visual.swimming()
                || visual.climbing() || onWall() || isPassenger();
        double forward = Math.toRadians(yBodyRot), sin = Math.sin(forward), cos = Math.cos(forward);
        // alight and at a run, water is ground to its paws too
        boolean wades = flame() != dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.OFF && speed >= dev.zsskayr.merlins_inferno.entity.hyde.HydeSkim.SLOWEST && !isInWater();
        footing.tick(!aloft, !folded, getScale(), getY() - yo, speed,
                (aside, ahead, around, span) -> {
                    double x = getX() - cos * aside - sin * ahead, z = getZ() - sin * aside + cos * ahead, found = groundAt(x, z, around, span);
                    double water = wades ? waterTop(Mth.floor(x), Mth.floor(z), getY() + around + span, getY() + around - span) : Double.NaN;
                    return Double.isNaN(water) ? found : Math.max(found, water + dev.zsskayr.merlins_inferno.entity.hyde.HydeSkim.CLEAR - getY());
                });
    }

    /** See {@link dev.zsskayr.merlins_inferno.entity.hyde.HydeFooting.Ground}. */
    public double groundAt(double x, double z, double around, double span) {
        double y = getY(), low = y + around - span, high = y + around + span;
        var column = new net.minecraft.world.phys.AABB(x - .04, low - .1, z - .04, x + .04, high + .7, z + .04);
        var boxes = new java.util.ArrayList<net.minecraft.world.phys.AABB>();
        for (var shape : level().getBlockCollisions(this, column)) boxes.addAll(shape.toAabbs());
        double highest = low;
        for (var box : boxes) {
            double top = box.maxY;
            if (top > high || top <= highest) continue;
            // under another block it is the foot of a wall, not ground to stand on
            if (boxes.stream().noneMatch(over -> over.minY < top + .6 && over.maxY > top + .05)) highest = top;
        }
        return highest - y;
    }

    @Override public void tick() {
        int beforeRecovery = effort.reserve();
        previousMembrane = entityData.get(MEMBRANE); previousDrift = entityData.get(DRIFT);
        if (!level().isClientSide && isAlive()) {
            if (note.leftBehind()) {
                discard();
                return;
            }
            if (tickCount % 20 == 0) note.keep();
            if (isVehicle() && (rider() == null || !mayRide(rider()))) ejectPassengers();
            effort.pushable(rider() != null && friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal());
            boolean strike = attack.advance();
            if (down()) lie();
            else if (rises > 0) rises--;
            else if (!isNoAi() || isVehicle()) {
                behaviour.tick(strike);
                if (!behaviour.together().on()) manners.tick();
            }
        }
        super.tick();
        if (!level().isClientSide) {
            updateSoulSpeed();
            updateRoad();
            strain();
            showFlame();
            if (isAlive()) {
                var entered = growth.tick();
                if (entered != null) {
                    refreshYouth();
                    grewInto(entered);
                } else if ((tickCount + getId()) % dev.zsskayr.merlins_inferno.entity.hyde.HydeGrowth.REFRESH == 0 || entityData.get(FEMALE) != female()) refreshYouth();
                settles();
                if (!down()) {
                    liveVitals();
                    mealMend.tick(this);
                }
                if (owned()) dev.zsskayr.merlins_inferno.entity.hyde.HydeBreeding.tick(this);
                if (owned() && !down() && !young() && friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal()
                        && getRandom().nextInt(dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.SHED_EVERY) == 0) shed(1);
            }
        }
        if (level().isClientSide) {
            previousWall = wall;
            wall = Mth.approach(wall, onWall() ? 1 : 0, .25F);
            LivingEntity owner = getOwner();
            float speed = groundSpeed();
            HydeMovementState visual = movementState();
            if (!isVehicle() && !down() && (visual == HydeMovementState.WALK || visual == HydeMovementState.IDLE)) {
                // Vanilla travel reports velocity after friction. Use displacement for slow AI steps.
                speed = Math.min(.14F, (float)Math.hypot(getX() - xo, getZ() - zo));
                if (speed > .017F) visual = HydeMovementState.WALK;
            }
            boolean flare = visual == HydeMovementState.GLIDE && level().getBlockCollisions(this,
                    getBoundingBox().move(0, -.58, 0)).iterator().hasNext();
            onStage();
            motion.fallen(down());
            if (isDeadOrDying()) motion.die();
            live(owner);
            if (entityData.get(BITING)) motion.bite();
            motion.flare(flare);
            footing(visual, speed);
            motion.age(ageDays(), female());
            // Legs as long as the body: a cub at the same pace takes more, shorter strides.
            motion.tick(visual, speed / Math.max(.25F, getScale()), getYRot(), getY() - yo, hurtTime);
            gaze(owner);
            motion.updateDrying(HydeEntity::clipTicks);
        } else {
            updateRestAnimation(Math.min(beforeRecovery, effort.reserve()));
            if (catchingBreath > 0) entityData.set(STATE, HydeMovementState.EXHAUSTED_EXTREME.ordinal());
            var pose = helpless() ? HydeMovementState.IDLE : behaviour.restPose(movementState());
            if (helpless()) { /* It has no say in how it lies. */ }
            else if (behaviour.foraging().eating()) pose = HydeMovementState.EAT;
            else if (behaviour.drinking().drinking()) pose = HydeMovementState.DRINK;
            entityData.set(STATE, pose.ordinal());
            setInSittingPose(pose == HydeMovementState.SIT || pose == HydeMovementState.LIE);
            entityData.set(RESERVE, effort.reserve() / 10);
            entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
            entityData.set(ACTIVE_ORDER, (byte) behaviour.order().ordinal());
            entityData.set(WINDED, effort.tired());
            entityData.set(BITING, attack.biting());
            float target = movementState() == HydeMovementState.GLIDE ? 1 : 0;
            entityData.set(MEMBRANE, Mth.approach(entityData.get(MEMBRANE), target, target > 0 ? .5F : 1F / 6));
            float drift = movementState() == HydeMovementState.DRIFT_LEFT ? 1 : movementState() == HydeMovementState.DRIFT_RIGHT ? -1 : 0;
            entityData.set(DRIFT, Mth.approach(entityData.get(DRIFT), drift, .2F));
        }
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (isVehicle()) {
            getNavigation().stop();
            getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
            if (!isInWater()) setJumping(false); // Let FloatGoal keep a mounted Hyde at the surface.
        }
    }
    private void updateRestAnimation(int reserve) {
        // Visual recovery outlasts the mechanical cooldown. Movement temporarily takes priority.
        if (effort.reserve() >= effort.capacity() * 9 / 10) restAnimation = HydeMovementState.IDLE;
        else if (reserve == 0) restAnimation = HydeMovementState.EXHAUSTED;
        var state = movementState();
        // Only standing still: a Hyde pushed past empty keeps its gait, it does not freeze into the collapse.
        if (effort.reserve() == 0 && onGround() && switch (state) {
            case IDLE, EXHAUSTED, EXHAUSTED_EXTREME -> true;
            default -> false;
        }) {
            entityData.set(STATE, HydeMovementState.EXHAUSTED_EXTREME.ordinal());
            return;
        }
        if (state != HydeMovementState.IDLE && state != HydeMovementState.EXHAUSTED
                && state != HydeMovementState.EXHAUSTED_EXTREME) return;
        if (restAnimation == HydeMovementState.IDLE && reserve < HydeTuning.PANT_BELOW * effort.capacity() / HydeEffort.CAPACITY)
            restAnimation = HydeMovementState.EXHAUSTED;
        entityData.set(STATE, restAnimation.ordinal());
    }

    private HydeMovementState swimState(double speed, boolean steering) {
        if (speed >= .017) return HydeMovementState.SWIM;
        if (!steering && !onGround() && !isEyeInFluid(FluidTags.WATER) && !attack.active())
            effort.restAfloat(tickCount);
        return HydeMovementState.SWIM_IDLE;
    }

    @Override public boolean canStandOnFluid(FluidState fluid) {
        return fluid.is(FluidTags.LAVA);
    }

    /** Alight and at a run it goes over water as over ground; as soon as it stops or its fire is out, it sinks. */
    private void skim(double from, double pace, boolean stood) {
        AABB box = getBoundingBox().deflate(.001);
        double top = Double.NaN, high = from + dev.zsskayr.merlins_inferno.entity.hyde.HydeSkim.UP, low = Math.min(from, getY()) - 1;
        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++) for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++) {
            double here = waterTop(x, z, high, low);
            if (!(here <= top)) top = Double.isNaN(here) ? top : here;
        }
        double at = dev.zsskayr.merlins_inferno.entity.hyde.HydeSkim.bears(from, getY(), top, pace, stood, onGround());
        if (Double.isNaN(at) || !level().noCollision(this, getBoundingBox().move(0, at - getY(), 0))) return;
        setPos(getX(), at, getZ());
        setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
        setOnGround(true);
        resetFallDistance();
        skims = true;
    }
    /** The top of the water in that column, no higher and no lower than that, or not a number. */
    private double waterTop(int x, int z, double high, double low) {
        var pos = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(high); y >= Mth.floor(low); y--) {
            FluidState fluid = level().getFluidState(pos.set(x, y, z));
            if (!fluid.is(FluidTags.WATER)) continue;
            double top = y + fluid.getHeight(level(), pos);
            return top > high || top < low ? Double.NaN : top;
        }
        return Double.NaN;
    }

    /**
     * Only a lake is something to swim up out of. Streams and falls run past a Hyde: treating them as a dive made it
     * bob inside them, a tick up and a tick down, with the reins cut.
     */
    private boolean submergedInLava() {
        if (!isInLava()) return false;
        BlockPos pos = blockPosition();
        return lavaSource(pos.above())
                || !onGround() && lavaSource(pos)
                && !CollisionContext.of(this).isAbove(LiquidBlock.STABLE_SHAPE, pos, true);
    }

    private boolean lavaSource(BlockPos pos) {
        FluidState fluid = level().getFluidState(pos);
        return fluid.isSource() && canStandOnFluid(fluid);
    }

    private boolean glideAfterOwner(Vec3 start) {
        LivingEntity owner = behaviour.followTarget();
        // A wild one glides down to its den from high ground.
        Vec3 goal = owner != null ? owner.position() : owned() ? null : behaviour.wildlife().glideGoal();
        if (goal == null || effort.tired() || isInWater() || isInLava() || !dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.glides(ageTicks()))
            return false;
        Vec3 delta = goal.subtract(start);
        double distance = delta.horizontalDistance();
        boolean continuing = movementState() == HydeMovementState.GLIDE && !onGround();
        if (distance < (continuing ? 4 : 10) || delta.y > (continuing ? -1 : -3)
                || !(owner != null ? hasLineOfSight(owner) : clearFlight(goal)) || getDeltaMovement().y > .01) return false;
        // Glide only downhill with a clear approach. Ground navigation takes over at the landing.
        double speed = Math.min(tuning().sprintSpeed() + HydeLocomotion.GLIDE_BONUS, distance / 14);
        double descent = Mth.clamp(-delta.y * speed / distance, .12, .55);
        Vec3 motion = new Vec3(delta.x * speed / distance, -descent, delta.z * speed / distance);
        if (onGround() && !level().noCollision(this, getBoundingBox().move(motion))) return false;
        getNavigation().stop();
        setYRot((float)Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        yBodyRot = yHeadRot = getYRot();
        setDeltaMovement(motion);
        move(MoverType.SELF, motion);
        displacement(start);
        glideTicks++;
        entityData.set(STATE, (onGround() ? HydeMovementState.LANDING : HydeMovementState.GLIDE).ordinal());
        calculateEntityAnimation(false);
        return true;
    }

    private boolean clearFlight(Vec3 goal) {
        return level().clip(new net.minecraft.world.level.ClipContext(getEyePosition(), goal.add(0, 1, 0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this))
                .getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    @Override public void travel(Vec3 vanillaInput) {
        if (level().isClientSide) { calculateEntityAnimation(false); return; }
        Vec3 start = position();
        Player rider = rider();
        boolean skimmed = skims;
        skims = false;
        // Source blocks provide the same collision surface as for a strider. Rise if spawned below it.
        if (submergedInLava()) {
            letGo();
            inputs.clear();
            entityData.set(JUMP_STAGE, 0);
            arc = Jump.NONE;
            glideRequested = false;
            attack.cancel();
            Vec3 rise = getDeltaMovement().multiply(.5, 0, .5).add(0, .16, 0);
            setDeltaMovement(rise);
            move(MoverType.SELF, rise);
            entityData.set(STATE, HydeLocomotion.gait(displacement(start)).ordinal());
            return;
        }
        if (rider == null || !mayRide(rider) || !isAlive() || helpless()) {
            inputs.clear();
            flame.out();
            low = false;
            glideRequested = false;
            if (onGround()) glideTicks = 0;
            if (helpless()) {
                super.travel(Vec3.ZERO);
                displacement(start);
                effort.tick(onGround(), 0, false, false);
                return;
            }
            if (behaviour.together().leads()) {
                behaviour.together().walk();
                displacement(start);
                effort.tick(true, 0, false, false);
                entityData.set(STATE, HydeMovementState.IDLE.ordinal());
                return;
            }
            if (rushes(start) || climbAfterOwner()) return;
            if ((followsOwner() || !owned()) && glideAfterOwner(start)) return;
            boolean stood = onGround();
            super.travel(vanillaInput);
            float speed = displacement(start);
            boolean kindled = behaviour.kindled();
            if (kindled && getDeltaMovement().y <= 0) skim(start.y, speed, stood);
            boolean bursting = behaviour.chargingAfterOwner() && !isInWater();
            if (bursting) effort.burn();
            else if (kindled) effort.smoulder();
            if (!isInWater()) effort.tick(onGround(), speed, behaviour.sprintingAfterOwner(), bursting || kindled || attack.active());
            var state = onGround() ? HydeLocomotion.gait(speed) : HydeMovementState.JUMP;
            if (onGround() && speed < .025) {
                if (behaviour.submitted()) state = HydeMovementState.SUBMITTED;
                else if (effort.tired()) state = HydeMovementState.EXHAUSTED;
                else if (behaviour.warning()) state = HydeMovementState.THREAT;
            }
            if (isInWater() && !behaviour.submitted()) state = swimState(speed, vanillaInput.horizontalDistanceSqr() > .0001);
            if (bursting && speed > .3 || kindled && onGround() && speed > HydeLocomotion.RUN_SPEED) state = HydeMovementState.CHARGE;
            entityData.set(STATE, state.ordinal());
            return;
        }
        boolean grounded = onGround();
        long now = level().getGameTime();
        boolean flees = escape().carries();
        boolean goesOn = behaviour.catching().carries() && !inputs.fresh(now);
        var sample = flees ? escape().reins() : goesOn ? behaviour.catching().reins() : inputs.poll(now, getYRot(), grounded && !isInWater(), groundSpeed() < .017F);
        float held = flees || goesOn ? -1 : inputs.charge(now);
        entityData.set(JUMP_STAGE, held < 0 ? 0 : 1 + Math.round(held * 100));
        if (catchingBreath == 0 && grounded && effort.tired() && groundSpeed() < .025F
                && sample.intent().forward() == 0 && sample.intent().strafe() == 0) catchingBreath = CATCH_BREATH;
        if (catchingBreath > 0) {
            // Whatever is pressed is ignored: no step, leap or bite until it has its wind back.
            catchingBreath--;
            sample = new HydeInputBuffer.Sample(HydeLocomotion.Intent.idle(getYRot()), false, false, Jump.NONE);
            entityData.set(JUMP_STAGE, 0);
        }
        var input = sample.intent();
        boolean swims = isInWater() && !skimmed; // a fall that it runs through is not one to swim in
        if (grounded || swims) arc = Jump.NONE;
        if (swims) {
            letGo();
            glideRequested = false;
            attack.cancel();
            flame.out();
            setYRot(Mth.approachDegrees(getYRot(), input.yaw(), 10));
            boolean paddling = !input.brake() && (input.forward() != 0 || input.strafe() != 0);
            boolean fast = input.sprint() && !effort.winded();
            if (paddling || input.brake()) {
                double pace = fast ? HydeLocomotion.FAST_SWIM_SPEED : HydeLocomotion.SWIM_SPEED;
                Vec3 swim = paddling ? new Vec3(input.strafe(), 0, input.forward())
                        .yRot(-getYRot() * Mth.DEG_TO_RAD).scale(pace) : Vec3.ZERO;
                setDeltaMovement(swim.x, getDeltaMovement().y, swim.z);
            }
            // Let vanilla resolve buoyancy, collisions and drag without adding a second horizontal impulse.
            super.travel(Vec3.ZERO);
            if (input.jump()) setDeltaMovement(getDeltaMovement().add(0, .12, 0));
            float swimSpeed = displacement(start);
            if (paddling && swimSpeed >= .017F) effort.swim(fast, tickCount);
            entityData.set(STATE, swimState(swimSpeed, paddling || input.jump()).ordinal());
            return;
        }
        if (grounded && wasAirborne) {
            landingTicks = 4;
            behaviour.landed(glideTicks);
        }
        wasAirborne = !grounded;
        if (climb(input)) {
            wasAirborne = true;
            calculateEntityAnimation(false);
            return;
        }
        traction = surfaceTraction();
        Vec3 velocity = getDeltaMovement();
        // Manual input takes precedence, even before the automatic opening at the apex.
        if (!arc.full() || input.toggleGlide()) autoGlidePending = false;
        if (autoGlidePending && velocity.y <= 0) {
            glideRequested = true;
            autoGlidePending = false;
        }
        var before = new HydeLocomotion.Motion(velocity.x, velocity.y, velocity.z, getYRot(), movementState(), glideRequested, glideTicks);
        boolean preparingJump = jumpStage() > 0 || sample.launch() != Jump.NONE;
        // Held, the charge carries on through hops and ledges; it only takes the ground to set off.
        // Under a rider the charge waits for Friends: before that it will not run blind at a command.
        // Fleeing with its rider it takes no orders, and its fire stays as it was.
        var asked = flees ? flame.kept() ? dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.LOW : dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.OFF
                : inputs.paced(now) ? flame.led(catchingBreath == 0 && (inputs.chargeHeld(now) || sample.charge()), catchingBreath == 0 && inputs.embers(now), friendship() == CreatureBond.Friendship.BONDED)
                : flame.tick(catchingBreath == 0 && (inputs.chargeHeld(now) || sample.charge()), friendship() == CreatureBond.Friendship.BONDED);
        low = asked == dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.LOW;
        boolean wantsCharge = catchingBreath == 0 && !effort.winded() && asked != dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.OFF
                && friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal()
                && !input.brake() && !input.drift() && input.forward() > 0
                && (!low || !inputs.paced(now) || input.sprint()); // slower than that it goes on its legs, and only burns on
        if (!inputs.fresh(now)) attack.cancel();
        else if (!wantsCharge) {
            if (flame.kept()) attack.easeCharge();
            else attack.stopCharge();
        } else if (grounded && !preparingJump) attack.startCharge(effort, flame.kept());
        if (sample.bite() && grounded && !preparingJump) attack.startBite(effort);
        if (attack.charging()) {
            if (low) effort.smoulder();
            else effort.burn();
        } else if (flame.kept()) {
            // It gives blood to run, never to stand about.
            if (effort.reserve() == 0) flame.out();
            else effort.smoulder();
        }

        Jump leap = sample.launch().scaled(tuning().jumpPower());
        boolean jump = !attack.biting() && leap != Jump.NONE;
        if (jump && !effort.spend(effort.jumpCost(leap.charge()))) {
            // Without the breath for that height it gives the small one rather than nothing.
            leap = Jump.SHORT.scaled(tuning().jumpPower());
            jump = effort.spend(effort.jumpCost(0));
        }
        if (jump) {
            arc = growth.bound(leap);
            autoGlidePending = arc.full()
                    && friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal();
        }
        // Where the rider looks noses a glide down or up; looking about freely does not steer it.
        float pitch = travels || inputs.freeLook(now) || catchingBreath > 0 ? 0 : rider.getXRot();
        var controls = new HydeLocomotion.Intent(input.forward(), input.strafe(), input.yaw(),
                input.sprint() && !effort.winded(), input.drift(), input.brake(), jump, input.toggleGlide(),
                input.run() && !effort.winded(), pitch);
        double pace = getAttributeValue(Attributes.MOVEMENT_SPEED) / .26;
        var handling = tuning().handling();
        var after = HydeLocomotion.step(before, controls, grounded || jump, traction, pace, arc, tuning().sprintSpeed(), onRoad,
                handling);
        if (attack.charging()) {
            var boost = HydeLocomotion.charge(before, input.yaw(), tuning().sprintSpeed(), pace, onRoad, handling, low,
                    low && inputs.paced(now) ? Math.min(1, Math.hypot(input.forward(), input.strafe())) : 1);
            after = HydeLocomotion.alight(after, boost, grounded && !jump, arc != Jump.NONE);
        }
        glideRequested = after.glideRequested();
        glideTicks = after.glideTicks();
        setYRot(after.yaw());
        yBodyRot = yHeadRot = after.yaw();
        setXRot(0);
        setSpeed((float)Math.hypot(after.x(), after.z()));

        Vec3 wanted = new Vec3(after.x(), after.y(), after.z());
        // A collision can zero the normal component before the next tick detects the wall.
        approachMotion = wanted;
        approachTick = tickCount;
        // Only the mount's collision box constrains travel. A rider inside an overhang must still be able to back out.
        setDeltaMovement(wanted);
        move(MoverType.SELF, wanted);
        boolean crashed = horizontalCollision && !keepMomentum(start, wanted);
        float speed = displacement(start);
        var state = after.state();
        boolean impact = crashed && wanted.horizontalDistance() - speed > .12;
        if (crashed) {
            attack.cancel();
            if (grounded) state = impact && velocity.horizontalDistance() > .2 ? HydeMovementState.IMPACT
                    : HydeLocomotion.gait(speed);
        } else if (attack.charging()) {
            // caught fire by itself, it runs over nobody that minds their own business
            if (travels) behaviour.ram(speed);
            else behaviour.ram(rider, speed);
        } else if (grounded && landingTicks > 0 && !jump && !attack.active() && !input.drift()) {
            state = HydeMovementState.LANDING;
        }
        if (wanted.y <= 0 && (attack.charging() || flame.kept())) skim(start.y, speed, grounded);
        if (landingTicks > 0) landingTicks--;
        effort.tick(grounded && !jump, speed, controls.sprint(), attack.active() || flame.kept());
        if (effort.tired() && state == HydeMovementState.IDLE) state = HydeMovementState.EXHAUSTED;
        entityData.set(STATE, state.ordinal());
        if (jump) hasImpulse = true;
        calculateEntityAnimation(false);
    }

    /**
     * A charge it decided on itself, from the turn to face its foe to the last of the braking: the same legs, breath and blow as
     * under a rider (see HydeRush). It never runs off an edge.
     */
    private boolean rushes(Vec3 start) {
        var rush = behaviour.rush();
        if (!rush.driving()) return false;
        if (!isAlive() || isInWater() || isPassenger() || isLeashed()) {
            rush.clear();
            return false;
        }
        boolean grounded = onGround();
        getNavigation().stop();
        if (attack.charging()) effort.burn();
        Vec3 velocity = getDeltaMovement();
        var after = rush.step(new HydeLocomotion.Motion(velocity.x, velocity.y, velocity.z, getYRot(), movementState(), false, 0),
                grounded, surfaceTraction());
        setYRot(after.yaw());
        yBodyRot = yHeadRot = after.yaw();
        setXRot(0);
        Vec3 wanted = new Vec3(after.x(), after.y(), after.z());
        boolean brink = grounded && rush.brink(wanted);
        if (brink) {
            wanted = new Vec3(0, wanted.y, 0);
            attack.cancel();
        }
        setDeltaMovement(wanted);
        move(MoverType.SELF, wanted);
        boolean crashed = horizontalCollision && !keepMomentum(start, wanted);
        float speed = displacement(start);
        var state = brink ? HydeLocomotion.gait(speed) : after.state();
        if (crashed) {
            attack.cancel();
            state = wanted.horizontalDistance() - speed > .12 && velocity.horizontalDistance() > .2 ? HydeMovementState.IMPACT
                    : HydeLocomotion.gait(speed);
        } else if (attack.charging()) behaviour.ram(speed);
        rush.moved(speed, crashed || brink);
        effort.tick(grounded, speed, false, attack.active());
        entityData.set(STATE, state.ordinal());
        calculateEntityAnimation(false);
        return true;
    }

    /**
     * Sprinting into a wall taller than a step runs up it. A wall taller than {@value #TALL_WALL} blocks is taken
     * hold of: the Hyde stands on it, moves up, down and sideways or hangs still, until a jump, the ground,
     * the edge or an empty reserve takes it off.
     */
    private boolean climb(HydeLocomotion.Intent input) {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        boolean jumped = input.jump() && !jumpWasDown;
        jumpWasDown = input.jump();
        if (onWall()) return cling(input, wallNormal, jumped);
        if (input.forward() <= 0 || input.brake() || attack.active()) {
            if (climbing) letGo();
            return false;
        }
        if (!climbing) {
            Vec3 normal = Math.abs(ahead.x) >= Math.abs(ahead.z) ? new Vec3(Math.signum(ahead.x), 0, 0)
                    : new Vec3(0, 0, Math.signum(ahead.z));
            // Grazing a wall is not climbing it: the Hyde has to be heading into it.
            if (ahead.dot(normal) < HydeLocomotion.CLIMB_FACING || !canGrip(normal)) return false;
            wallNormal = normal;
            Vec3 incoming = approachTick == tickCount - 1 ? approachMotion : getDeltaMovement();
            climbSpeed = HydeLocomotion.climbEntry(incoming.dot(wallNormal));
        } else {
            climbSpeed = HydeLocomotion.climbCruise(climbSpeed);
        }
        ahead = wallNormal;
        if (!holds() || !effort.grip(true, tickCount)) {
            letGo();
            return false;
        }
        climbing = true;
        if (wallAhead(ahead, TALL_WALL + .05)) entityData.set(WALL, true);
        double speed = climbPace(input.sprint());
        crawl(new Vec3(0, speed, 0));
        crest(ahead);
        return true;
    }

    /**
     * A companion goes up after an owner who is above it: the same grip, pace and breath as under a rider, always straight
     * up, hurrying when there is far to go. It only starts with breath to spare.
     */
    private boolean climbAfterOwner() {
        // What stands on its way, or a wall below its owner. A wild one climbs back up to its den the same way.
        Vec3 goal = owned() ? behaviour.climbGoal() : behaviour.wildlife().climbGoal();
        // Its way may be a new one by then; the wall it is on it goes up to the end, as long as it is going anywhere.
        if (goal == null && climbing && owned() && behaviour.going()) goal = climbTo;
        climbTo = goal;
        double above = goal == null ? 0 : goal.y - getY();
        if (climbing || onWall()) {
            if (goal == null || above < -1 || !holds() || !effort.grip(true, tickCount)) {
                letGo();
                return false;
            }
        } else {
            if (above < (behaviour.climbsOnItsWay() ? 1.05 : 2) || effort.tired() || effort.reserve() < effort.capacity() / 4 || isInWater() || isInLava()
                    || !dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.climbs(ageTicks()))
                return false;
            Vec3 toward = goal.subtract(position());
            Vec3 normal = Math.abs(toward.x) >= Math.abs(toward.z) ? new Vec3(Math.signum(toward.x), 0, 0)
                    : new Vec3(0, 0, Math.signum(toward.z));
            if (!canGrip(normal) || !effort.grip(true, tickCount)) return false;
            wallNormal = normal;
            climbing = true;
        }
        getNavigation().stop();
        setYRot((float)Math.toDegrees(Math.atan2(-wallNormal.x, wallNormal.z)));
        yBodyRot = yHeadRot = getYRot();
        if (wallAhead(wallNormal, TALL_WALL + .05)) entityData.set(WALL, true);
        crawl(new Vec3(0, climbPace(above > 8), 0));
        crest(wallNormal);
        return true;
    }

    /** Holding sprint on a wall is faster and dearer; letting go of the key drops straight back. */
    private double climbPace(boolean sprint) {
        if (!sprint) return climbSpeed;
        effort.rush();
        return Math.max(climbSpeed, HydeLocomotion.FAST_CLIMB_SPEED);
    }

    private boolean canGrip(Vec3 normal) {
        return wallAhead(normal, .05) && wallAhead(normal, maxUpStep() + .05);
    }

    private boolean cling(HydeLocomotion.Intent input, Vec3 ahead, boolean jumped) {
        if (jumped) {
            letGo();
            setDeltaMovement(ahead.scale(-.45).add(0, .45, 0));
            return false;
        }
        boolean moving = !input.brake() && (input.forward() != 0 || input.strafe() != 0);
        if (moving && onGround() && input.forward() < 0 || !holds()
                || !effort.grip(moving, tickCount)) {
            letGo();
            return false;
        }
        if (!moving) {
            // Do not even push into the wall. Contact is checked independently above.
            climbSpeed = HydeLocomotion.CLIMB_SPEED;
            setDeltaMovement(Vec3.ZERO);
            entityData.set(SPEED, 0F);
            entityData.set(STATE, HydeMovementState.CLIMB_IDLE.ordinal());
            return true;
        }
        Vec3 left = new Vec3(ahead.z, 0, -ahead.x);
        climbSpeed = input.forward() > 0 ? HydeLocomotion.climbCruise(climbSpeed)
                : HydeLocomotion.CLIMB_SPEED;
        double speed = climbPace(input.sprint());
        double side = input.sprint() ? speed : HydeLocomotion.CLIMB_SPEED;
        crawl(new Vec3(0, input.forward() * speed, 0).add(left.scale(input.strafe() * side)));
        if (input.forward() > 0) crest(ahead);
        return true;
    }

    /**
     * Over the edge: one last push so the hind legs make it onto the top. Without it the collision with the lip
     * has already eaten the forward speed, and the Hyde hops in front of the wall forever.
     */
    private void crest(Vec3 ahead) {
        if (holds()) return;
        letGo();
        setDeltaMovement(ahead.scale(.25).add(0, .3, 0));
    }

    /** Still on the wall: touching it, or leaning out round a block with the wall within reach behind it. */
    private boolean holds() {
        if (wallAhead(wallNormal, .05)) return true;
        return leaning && !level().noCollision(this, getBoundingBox().expandTowards(wallNormal.scale(STEP_REACH + .1)));
    }

    /**
     * A step, turned on its side: a block in the way along the wall is climbed onto in one go, and left just as
     * sharply once past. No easing and no scripted path, so the reins are never taken away.
     */
    private boolean hug(Vec3 step) {
        AABB box = getBoundingBox();
        if (!level().noCollision(this, box.move(step))) {
            for (double out = .1; out <= STEP_REACH; out += .1) {
                Vec3 away = wallNormal.scale(-out);
                if (!level().noCollision(this, box.expandTowards(away))) break;
                if (!level().noCollision(this, box.move(away).move(step))) continue;
                leaning = true;
                move(MoverType.SELF, wallNormal.scale(-(out + .02)));
                move(MoverType.SELF, step);
                return true;
            }
        }
        move(MoverType.SELF, step);
        move(MoverType.SELF, wallNormal.scale(leaning ? STEP_REACH + .1 : .05));
        if (wallAhead(wallNormal, .05)) leaning = false;
        return false;
    }

    private void crawl(Vec3 movement) {
        arc = Jump.NONE;
        glideRequested = false;
        setDeltaMovement(movement);
        Vec3 start = position();
        // While it is still leaning out it has not advanced yet: animate what was asked for.
        Vec3 delta = hug(movement) ? movement : position().subtract(start);
        double lateral = delta.x * wallNormal.z - delta.z * wallNormal.x;
        entityData.set(SPEED, (float)Math.hypot(delta.y, lateral));
        if (delta.y < HydeLocomotion.CLIMB_SPEED - .001) climbSpeed = HydeLocomotion.CLIMB_SPEED;
        var state = delta.y > .01 ? HydeMovementState.CLIMB
                : delta.y < -.01 ? HydeMovementState.CLIMB_DOWN
                : lateral > .01 ? HydeMovementState.CLIMB_LEFT
                : lateral < -.01 ? HydeMovementState.CLIMB_RIGHT : HydeMovementState.CLIMB_IDLE;
        entityData.set(STATE, state.ordinal());
    }

    private void letGo() {
        climbing = false;
        leaning = false;
        wallNormal = Vec3.ZERO;
        climbSpeed = HydeLocomotion.CLIMB_SPEED;
        approachTick = -2;
        entityData.set(WALL, false);
    }

    public boolean onWall() { return entityData.get(WALL); }
    /** 0 standing on the floor, 1 standing on a wall; eased on the client. */
    public float wallAmount(float partialTick) { return Mth.lerp(partialTick, previousWall, wall); }

    private boolean wallAhead(Vec3 ahead, double height) {
        return !level().noCollision(this, getBoundingBox().move(ahead.x * .3, height, ahead.z * .3));
    }

    /**
     * A bump is not a stop. A ledge of up to a block is hopped onto, airborne and at an angle too, and a wall taken
     * at a slant is slid along with nearly all the pace. Only running square into something costs it.
     */
    private boolean keepMomentum(Vec3 start, Vec3 wanted) {
        Vec3 flat = new Vec3(wanted.x, 0, wanted.z);
        double pace = flat.length();
        if (pace < .05) return false;
        Vec3 done = position().subtract(start);
        Vec3 rest = flat.subtract(done.x, 0, done.z);
        AABB box = getBoundingBox();
        for (double up = .25; up <= 1.15; up += .15) {
            if (!level().noCollision(this, box.expandTowards(0, up, 0))) break;
            if (!level().noCollision(this, box.move(rest.x, up, rest.z))) continue;
            move(MoverType.SELF, new Vec3(0, up, 0));
            move(MoverType.SELF, rest);
            setDeltaMovement(flat);
            return true;
        }
        // The collision has already dropped the blocked axis: what is left runs along the wall. A nimble one slides off a
        // squarer blow and keeps more of the pace; a clumsy one less.
        Vec3 along = getDeltaMovement().multiply(1, 0, 1);
        double kept = along.length();
        var handling = tuning().handling();
        if (kept < pace * .35 / handling.retention()) return false;
        Vec3 slide = along.scale(pace * handling.keep(.99) / kept);
        setDeltaMovement(slide.x, getDeltaMovement().y, slide.z);
        return true;
    }

    private float displacement(Vec3 start) {
        float speed = (float)position().subtract(start).horizontalDistance();
        entityData.set(SPEED, speed);
        return speed;
    }

    public double surfaceTraction() {
        var state = level().getBlockState(getBlockPosBelowThatAffectsMyMovement());
        if (state.is(BlockTags.ICE)) return tuning().traction(.5);
        if (state.is(Blocks.MUD) || state.is(Blocks.MUDDY_MANGROVE_ROOTS)) return tuning().traction(.85);
        if (state.is(BlockTags.SAND)) return tuning().traction(.75);
        return state.getBlock().getFriction() < .7 ? 1.1 : 1;
    }
    /**
     * Going past an empty reserve is paid in health: more for harder work, and more the longer it goes on. Plain damage, once a
     * second, so it does not count as an attack on the bond.
     */
    private void strain() {
        effort.settle();
        if (tickCount % 20 != 0 || !isAlive()) return;
        float due = effort.collect();
        if (due > 0 && !helpless()) super.hurt(damageSources().starve(), due);
    }

    /** Lava currents do not drag a Hyde. */
    @Override public boolean isPushedByFluid(FluidType type) {
        return type != NeoForgeMod.LAVA_TYPE.value() && type != ModFluids.SOUL_LAVA_TYPE.get() && super.isPushedByFluid(type);
    }

    /** Soul Speed by nature: the attribute carries it to the wild gait and to the ridden one alike. */
    private void updateSoulSpeed() {
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (!onGround()) return; // a hop across soul sand keeps the pace
        if (level().getBlockState(getBlockPosBelowThatAffectsMyMovement()).is(BlockTags.SOUL_SPEED_BLOCKS)) {
            speed.addOrUpdateTransientModifier(SOUL_SPEED);
        } else speed.removeModifier(SOUL_SPEED.id());
    }

    /** Like Soul Speed, a hop keeps what the ground underneath gave. */
    private void updateRoad() {
        if (!onGround()) return;
        onRoad = level().getBlockState(getOnPos()).is(ModTags.Blocks.HYDE_ROAD);
        effort.road(onRoad);
    }

    @Override protected float getBlockSpeedFactor() {
        if (level().getBlockState(getBlockPosBelowThatAffectsMyMovement()).is(BlockTags.SOUL_SPEED_BLOCKS)) return 1;
        if (level().getBlockState(getBlockPosBelowThatAffectsMyMovement()).getBlock()
                instanceof dev.zsskayr.merlins_inferno.block.MireSoilBlock) return 1;
        return super.getBlockSpeedFactor();
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("HydeEffort", effort.save());
        CompoundTag self = individuality().save();
        if (!migratedFrom.isEmpty()) self.putString("MigratedFrom", migratedFrom);
        tag.put(Individuality.TAG, self);
        tag.putString("HydeRestAnimation", restAnimation.name());
        attack.save(tag);
        behaviour.save(tag);
        tag.put(dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.TAG, vitals.save());
        tag.put("HydeKin", kin.save());
        growth.save(tag);
        tag.putString(PHENOTYPE_TAG, entityData.get(PHENOTYPE));
        if (hasSaddle()) tag.put("HydeSaddle", getSaddleItem().save(registryAccess()));
        tag.put("CreatureBond", bond.save()); tag.putBoolean("HydeDevelopmentMount", developmentMount);
        // Preserve elapsed glide time for landing credit across chunk reloads.
        if (lies > 0) tag.putInt("HydeDown", lies);
        tag.putBoolean("HydeEscape", entityData.get(ESCAPE));
        tag.putInt("HydeGlideTicks", glideTicks); tag.putBoolean("HydeGlideRequested", glideRequested);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); bond.load(tag.getCompound("CreatureBond"));
        setSaddleItem(ItemStack.parseOptional(registryAccess(), tag.getCompound("HydeSaddle")));
        // Health is put back once the traits are on (below): the value vanilla just read was clamped to whatever this
        // instance rolled when it was created, not to what the save had.
        var health = getAttribute(Attributes.MAX_HEALTH);
        double savedBase = health.getBaseValue();
        // What the save's maximum was without traits: everything else saved with it (age, say) is already back on.
        health.removeModifier(TRAIT_MODIFIER);
        double untraited = Math.max(1, health.getValue());
        float storedHealth = tag.contains("Health", 99) ? tag.getFloat("Health") : getHealth();
        // A Hyde saved with the old base of 60 grows to the new one, keeping the share of health it had.
        if (savedBase < MAX_HEALTH) health.setBaseValue(MAX_HEALTH);
        // Saved attributes would otherwise keep an older Hyde at the old bite and hide.
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(BITE_DAMAGE);
        getAttribute(Attributes.ARMOR).setBaseValue(ARMOR);
        getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(TOUGHNESS);
        String coat = tag.getString(PHENOTYPE_TAG);
        if (coat.isBlank()) coat = tag.getString("HydeVariant");
        entityData.set(PHENOTYPE, HydePhenotype.canonicalId(coat));
        // Before TamableAnimal, only CreatureBond stored the owner. Keep its progress on migration.
        UUID owner = getOwnerUUID() != null ? getOwnerUUID() : bond.owner();
        setOwnerUUID(owner);
        setTame(owner != null, false);
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        developmentMount = tag.getBoolean("HydeDevelopmentMount");
        glideTicks = Math.max(0, tag.getInt("HydeGlideTicks"));
        glideRequested = tag.getBoolean("HydeGlideRequested");
        inputs.clear();
        var savedEffort = tag.getCompound("HydeEffort");
        var saved = tag.contains(Individuality.TAG, 10)
                ? Individuality.load(tag.getCompound(Individuality.TAG), CreatureTraits.HYDE) : null;
        double savedMax = untraited;
        if (saved != null) {
            individuality = saved;
            migratedFrom = tag.getCompound(Individuality.TAG).getString("MigratedFrom");
            savedMax *= saved.stats().multiplier(CreatureStat.MAX_HEALTH);
        } else migrateLegacy(tag, savedEffort);
        individuality = dev.zsskayr.merlins_inferno.entity.hyde.HydeTemper.tempered(individuality, getRandom());
        applyIndividuality();
        effort.load(savedEffort);
        if (storedHealth > 0) setHealth((float)Math.min(getMaxHealth(), storedHealth / Math.max(1, savedMax) * getMaxHealth()));
        restAnimation = switch (tag.getString("HydeRestAnimation")) {
            case "EXHAUSTED_EXTREME", "EXHAUSTED" -> HydeMovementState.EXHAUSTED;
            default -> HydeMovementState.IDLE;
        };
        entityData.set(RESERVE, effort.reserve() / 10);
        entityData.set(WINDED, effort.tired());
        attack.load(tag);
        behaviour.load(tag);
        vitals.load(tag.getCompound(dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.TAG));
        kin.load(tag.getCompound("HydeKin"));
        // The old binary youth set the scale base to .88; size is the age modifier's alone now.
        getAttribute(Attributes.SCALE).setBaseValue(1);
        growth.load(tag, kin.role());
        refreshYouth();
        lies = Mth.clamp(tag.getInt("HydeDown"), 0, dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.LIES);
        rises = 0;
        entityData.set(DOWN, lies > 0);
        entityData.set(ESCAPE, tag.getBoolean("HydeEscape"));
        if (owned()) setPersistenceRequired();
    }
    /**
     * A save from before traits, or a partial tag from a command. A real old save always carried its effort, so it
     * keeps its temperament and turns its build into the matching trait, without any new roll: Lightfooted became
     * Athletic, Powerful (the efficient charger) Relentless, and Balanced Tireless. A command tag without those keeps
     * what this instance rolled, apart from a temperament it names.
     */
    private void migrateLegacy(CompoundTag tag, CompoundTag savedEffort) {
        var rolled = individuality();
        if (!tag.contains("HydeEffort", 10)) {
            Personality named = Personality.fromId(tag.getString("HydeTemper"));
            if (named != null) individuality = new Individuality(named, rolled.traits());
            return;
        }
        String build = HydeEffort.legacyBuild(savedEffort);
        Trait trait = switch (build) {
            case "LIGHTFOOTED" -> CreatureTraits.ATHLETIC;
            case "POWERFUL" -> CreatureTraits.RELENTLESS;
            default -> CreatureTraits.TIRELESS; // Balanced, and what the old code read a missing build as
        };
        individuality = new Individuality(Personality.legacy(tag.getString("HydeTemper"), getUUID()), java.util.List.of(trait));
        migratedFrom = build.isBlank() ? "BALANCED" : build;
    }

    private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(
            Merlins_inferno.MODID, "animations/hyde.animation.json"), YOUNG_ANIMATIONS = ResourceLocation.fromNamespaceAndPath(
            Merlins_inferno.MODID, "animations/hyde_young.animation.json");

    private static int clipTicks(String name) {
        for (ResourceLocation file : new ResourceLocation[]{ANIMATIONS, YOUNG_ANIMATIONS}) {
            var library = software.bernie.geckolib.cache.GeckoLibCache.getBakedAnimations().get(file);
            var clip = library == null ? null : library.getAnimation("animation.hyde." + name);
            if (clip != null) return (int)Math.ceil(clip.length());
        }
        return 0;
    }

    private static String availableClip(String name) {
        // Keep older resource packs usable as the additional animations arrive.
        if (name.startsWith("swim") || name.startsWith("climb")) {
            if (clipTicks(name) == 0) return name.endsWith("_idle") ? "idle" : "walk";
        }
        if (name.equals("exhausted_extreme") && clipTicks(name) == 0) return "exhausted";
        // A resource pack with only the first forty clips still moves: the plain gait, or standing.
        if (HydeLibrary.has(name) && clipTicks(name) == 0) {
            int styled = name.indexOf('_');
            return styled > 0 && clipTicks(name.substring(0, styled)) > 0 ? name.substring(0, styled) : "idle";
        }
        return name;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        var body = new AnimationController<HydeEntity>(this, "locomotion", 2, state -> {
            String desired = availableClip(motion.clip());
            if (!animationName.equals(desired) || animationSerial != motion.serial()) {
                if (animationName.equals(desired)) state.getController().forceAnimationReset();
                animationName = desired;
                animationSerial = motion.serial();
                state.getController().transitionLength(motion.blend());
                // Use the loop/hold mode authored in the common animation resource.
                animation = RawAnimation.begin().thenPlay("animation.hyde." + desired);
            }
            return state.setAndContinue(animation);
        }) {
            private double previousTick;
            private double phase;

            @Override protected double adjustTick(double tick) {
                // GeckoLib 4 normally multiplies the entire elapsed time by the current
                // rate. Integrate deltas so slowing down never reverses a planted foot.
                if (shouldResetTick || tick < previousTick) {
                    super.adjustTick(tick);
                    phase = 0;
                } else {
                    phase += (tick - previousTick) * (getAnimationState() == State.RUNNING ? motion.rate() : 1);
                }
                previousTick = tick;
                motion.stridePhase(phase);
                return phase;
            }
        };
        // Settling down or turning to something starts and ends softly; a change of gait stays as crisp as it was.
        body.setOverrideEasingTypeFunction(hyde -> body.getAnimationState() == AnimationController.State.TRANSITIONING
                && hyde.motion.blend() >= 3 ? EasingType.EASE_IN_OUT_SINE : null);
        controllers.add(body);
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
