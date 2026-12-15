package dev.zsskayr.merlins_inferno.entity;

import dev.zsskayr.merlins_inferno.registry.ModTags;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModFluids;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.minecraft.core.particles.DustParticleOptions;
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
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAttack;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePack;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeEffort;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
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
public class HydeEntity extends TamableAnimal implements GeoEntity, dev.zsskayr.merlins_inferno.entity.creature.MountVitals,
        dev.zsskayr.merlins_inferno.vessel.VesselCreature {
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
    private static final HydeBehaviour.Order[] ORDERS = HydeBehaviour.Order.values();
    private static final CreatureBond.Friendship[] STAGES = CreatureBond.Friendship.values();
    private Jump arc = Jump.NONE;
    private static final String PHENOTYPE_TAG = "HydePhenotype";
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final CreatureBond bond = new CreatureBond();
    private final HydeInputBuffer inputs = new HydeInputBuffer();
    private final HydeEffort effort = new HydeEffort();
    private final HydeAttack attack = new HydeAttack();
    private final HydeBehaviour behaviour = new HydeBehaviour(this, bond, attack, effort);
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
    private static final DustParticleOptions CHARGE_DUST = new DustParticleOptions(new org.joml.Vector3f(1, .1F, .06F), 1.6F);
    /** A spent Hyde that is brought to a halt stays down this long before it answers the reins again. */
    private static final int CATCH_BREATH = 40;
    private int catchingBreath;
    private float wall;
    private float previousWall;
    private int landingTicks;
    private boolean wasAirborne;
    private boolean climbing;
    private HydeMovementState restAnimation = HydeMovementState.IDLE;
    private boolean developmentMount;
    private float previousMembrane;
    private float previousDrift;
    private double traction = 1;
    private final HydeMotion motion = new HydeMotion();
    public HydeMotion motion() { return motion; }
    private String animationName = "";
    private RawAnimation animation = RawAnimation.begin().thenLoop("animation.hyde.idle");

    public HydeEntity(EntityType<? extends HydeEntity> type, Level level) {
        super(type, level);
        // Direct creation (including devspawn) can bypass finalizeSpawn.
        if (!level.isClientSide) {
            var builds = HydeEffort.Build.values();
            effort.initialize(builds[getRandom().nextInt(builds.length)]);
            syncBuild();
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
                .add(Attributes.KNOCKBACK_RESISTANCE, .6).add(Attributes.STEP_HEIGHT, 1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RESERVE, HydeEffort.CAPACITY / 10);
        builder.define(WINDED, false);
        builder.define(BASE_SPRINT, (int)Math.round(HydeEffort.Build.BALANCED.sprintSpeed * 20));
        builder.define(BITING, false);
        builder.define(JUMP_STAGE, 0);
        builder.define(WALL, false);
        builder.define(STATE, 0); builder.define(SPEED, 0F); builder.define(MEMBRANE, 0F);
        builder.define(DRIFT, 0F);
        builder.define(PHENOTYPE, HydePhenotype.BASALT.id());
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
    public HydePhenotype phenotype() { return HydePhenotype.fromId(entityData.get(PHENOTYPE)); }

    public void setPhenotype(HydePhenotype phenotype) {
        if (!level().isClientSide) entityData.set(PHENOTYPE, phenotype.id());
    }

    public HydeMovementState movementState() { return HydeMovementState.fromId(entityData.get(STATE)); }
    public float groundSpeed() { return entityData.get(SPEED); }
    public int baseSprint() { return entityData.get(BASE_SPRINT); }
    private void syncBuild() {
        entityData.set(BASE_SPRINT, (int)Math.round(effort.build().sprintSpeed * 20));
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
    public boolean young() { return behaviour.young(); }
    /** Youth set when a wild group or cub is created; it grows up in the wild or under its owner. */
    public void setYoungWild(boolean young) { behaviour.setYoung(young); refreshYouth(); }
    public void wildAlarm(LivingEntity culprit) { if (!owned()) behaviour.wildlife().alarm(culprit); }
    public String ecologyStatus() { return behaviour.status() + " | " + behaviour.wildlife().describe(); }
    /** Residents stay put while unloaded; their den keeps their place. */
    @Override public boolean requiresCustomPersistence() { return super.requiresCustomPersistence() || kin.resident(); }
    /** Wanderers come and go like other wild animals, but only well out of a player's sight. */
    @Override public boolean removeWhenFarAway(double distance) {
        return !owned() && !kin.resident() && !hasCustomName() && !behaviour.submitted() && distance > 64 * 64;
    }

    public boolean owned() { return isTame() && getOwnerUUID() != null; }
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) { return null; }
    public int stamina() { return entityData.get(RESERVE); }
    @Override public int mountStamina() { return stamina(); }
    @Override public int mountMaxStamina() { return HydeEffort.CAPACITY / 10; }
    @Override public boolean mountExhausted() { return entityData.get(WINDED); }
    public String debugStatus() {
        return behaviour.status() + " " + effort.build() + " SP=" + stamina() + " fatigue=" + effort.fatigue()
                + " cd=" + attack.cooldown() + " input=" + inputs.fresh(level().getGameTime());
    }
    public void refreshYouth() {
        getAttribute(Attributes.SCALE).setBaseValue(behaviour.young() ? .88 : 1);
    }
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
    private boolean fromOwner(Entity entity) {
        return entity != null && isTame() && entity.getUUID().equals(getOwnerUUID());
    }
    @Override public boolean isOwnedBy(LivingEntity entity) { return fromOwner(entity); }
    @Override public boolean skipAttackInteraction(Entity attacker) {
        return fromOwner(attacker) || super.skipAttackInteraction(attacker);
    }
    public boolean mayRide(Player player) {
        return player.isAlive() && !player.isSpectator() && isOwnedBy(player);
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
        return net.minecraft.network.chat.Component.translatable("phenotype.merlins_inferno.hyde." + phenotype().id());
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
        lines.add(net.minecraft.network.chat.Component.translatable("item.merlins_inferno.soul_vessel.temper",
                net.minecraft.network.chat.Component.translatable("message.merlins_inferno.hyde." + lower(behaviour.temper()))));
        lines.add(net.minecraft.network.chat.Component.translatable("item.merlins_inferno.soul_vessel.build",
                net.minecraft.network.chat.Component.translatable("message.merlins_inferno.hyde." + lower(effort.build()))));
        if (isWearingBodyArmor()) lines.add(net.minecraft.network.chat.Component.translatable(
                "item.merlins_inferno.soul_vessel.armor", getBodyArmorItem().getHoverName()));
    }
    private static String lower(Enum<?> value) { return value.name().toLowerCase(java.util.Locale.ROOT); }

    // Deliberately no vanilla controlling passenger: LocalPlayer therefore sends no MoveVehicle packets,
    // and the server ignores injected vanilla movement packets. Our validated intent channel is the only control path.
    @Override public LivingEntity getControllingPassenger() { return null; }
    @Override public boolean isControlledByLocalInstance() { return !level().isClientSide; }
    @Override protected boolean canAddPassenger(Entity passenger) { return !isVehicle() && passenger instanceof Player p && mayRide(p); }
    @Override public boolean canUseSlot(EquipmentSlot slot) { return slot == EquipmentSlot.BODY || super.canUseSlot(slot); }
    @Override public boolean isBodyArmorItem(ItemStack stack) {
        return stack.getItem() instanceof dev.zsskayr.merlins_inferno.item.CreatureArmorItem armor && armor.fits(this);
    }

    public boolean hasSaddle() { return !entityData.get(SADDLE).isEmpty(); }
    public ItemStack getSaddleItem() { return entityData.get(SADDLE).copy(); }
    public void setSaddleItem(ItemStack stack) {
        entityData.set(SADDLE, stack.is(ModItems.HYDE_SADDLE.get()) ? stack.copyWithCount(1) : ItemStack.EMPTY);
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
    /** Health a piece of meat gives back. Raw is what it wants, pork above all. */
    private static float meal(ItemStack stack) {
        if (stack.is(Items.PORKCHOP)) return 22;
        if (stack.is(Items.BEEF)) return 15;
        if (stack.is(Items.MUTTON) || stack.is(Items.COOKED_PORKCHOP)) return 13;
        if (stack.is(Items.RABBIT) || stack.is(Items.COOKED_BEEF)) return 11;
        if (stack.is(Items.ROTTEN_FLESH)) return 4;
        return stack.is(ItemTags.MEAT) ? 9 : 0;
    }

    public int sharedExperiences() { return bond.sharedCount(); }
    public int requiredExperiences() { return bond.requiredCount(); }
    public int youthSeconds() { return behaviour.youthSeconds(); }
    public HydeEffort.Build physique() { return effort.build(); }
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeResolve.Temper temperament() { return behaviour.temper(); }

    public boolean canReceiveOrder(Player player) {
        return owned() && mayRide(player) && isAlive() && !isVehicle() && player.getMainHandItem().isEmpty()
                && player.canInteractWithEntity(this, 0) && player.hasLineOfSight(this);
    }

    public HydeBehaviour.Order activeOrder() {
        return level().isClientSide ? ORDERS[entityData.get(ACTIVE_ORDER)] : behaviour.order();
    }

    public void receiveOrder(Player player, int choice) {
        if (level().isClientSide || choice < 0 || choice >= ORDERS.length) return;
        // From the saddle the order is for the rest of the pack.
        if (player instanceof ServerPlayer owner && player.getVehicle() == this) {
            if (owned() && mayRide(player)) HydePack.order(owner, this, ORDERS[choice]);
        } else if (canReceiveOrder(player)) {
            // Only a different order, one it will actually take, pulls a member out of the pack.
            if (ORDERS[choice] != behaviour.order() && ORDERS[choice].available(friendship())) behaviour.leavePack();
            behaviour.command(ORDERS[choice]);
        }
    }

    public boolean inPack() { return behaviour.inPack(); }
    public void packOrder(HydeBehaviour.Order order, HydeEntity leader) { behaviour.packCommand(order, leader); }
    public HydeEntity packLeader() { return behaviour.packLeader(); }
    public void takeLead() { behaviour.takeLead(); }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean empty = stack.isEmpty() && hand == InteractionHand.MAIN_HAND;
        if (isVehicle() || !isAlive() || player.isSpectator() || !player.isAlive()) return InteractionResult.PASS;
        if (!owned()) {
            if (!empty) return InteractionResult.PASS;
            if (!level().isClientSide) behaviour.interactWild(player);
        } else if (!mayRide(player)) return InteractionResult.PASS;
        else if (stack.is(ModItems.HYDE_SADDLE.get())) {
            if (!level().isClientSide && !hasSaddle()) {
                if (behaviour.young()) HydeBehaviour.tell(player, "mature");
                else {
                    setSaddleItem(stack);
                    stack.consume(1, player);
                    playSound(SoundEvents.HORSE_SADDLE, .75F, .9F);
                }
            }
        } else if (isBodyArmorItem(stack) && !isWearingBodyArmor()) {
            if (!level().isClientSide) {
                if (behaviour.young()) HydeBehaviour.tell(player, "mature");
                else setBodyArmorItem(stack.split(1));
            }
        } else if (meal(stack) > 0 && getHealth() < getMaxHealth()) {
            // At full health the meat in hand does not get in the way of mounting.
            if (level() instanceof ServerLevel server && behaviour.care(meal(stack))) {
                stack.consume(1, player);
                playSound(SoundEvents.GENERIC_EAT, 1, .8F);
                server.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight(), getZ(), 4, .5, .2, .5, 0);
            }
        } else if (stack.is(Items.SHEARS) && isWearingBodyArmor()) {
            if (!level().isClientSide) {
                var removed = getBodyArmorItem();
                setBodyArmorItem(ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(removed);
            }
        } else if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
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
        return fromOwner(source.getEntity()) || fromOwner(source.getDirectEntity())
                || source.is(net.minecraft.world.damagesource.DamageTypes.FALL) || super.isInvulnerableTo(source);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean accepted = super.hurt(source, amount);
        if (accepted && !level().isClientSide) behaviour.wounded();
        return accepted;
    }

    @Override protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        catchingBreath = 0;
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
        if (level().isClientSide || rider() != sender || !mayRide(sender) || !isAlive()) return;
        inputs.offer(intent, flags, level().getGameTime());
    }
    private float visualSupport(double distance) {
        double radians = Math.toRadians(yBodyRot);
        double x = getX() - Math.sin(radians) * distance;
        double z = getZ() + Math.cos(radians) * distance;
        double y = getY();
        var probe = new net.minecraft.world.phys.AABB(x - .06, y - .66, z - .06, x + .06, y + .58, z + .06);
        double highest = Double.NEGATIVE_INFINITY;
        for (var shape : level().getBlockCollisions(this, probe)) {
            double top = shape.max(net.minecraft.core.Direction.Axis.Y);
            if (top <= y + .56) highest = Math.max(highest, top);
        }
        return highest >= y - .65 ? (float)(highest - y) : 0;
    }

    @Override public void tick() {
        int beforeRecovery = effort.reserve();
        previousMembrane = entityData.get(MEMBRANE); previousDrift = entityData.get(DRIFT);
        if (!level().isClientSide && isAlive()) {
            if (isVehicle() && (rider() == null || !mayRide(rider()))) ejectPassengers();
            effort.pushable(rider() != null && friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal());
            boolean strike = attack.advance();
            if (!isNoAi() || isVehicle()) behaviour.tick(strike);
        }
        super.tick();
        if (!level().isClientSide) {
            updateSoulSpeed();
            updateRoad();
            strain();
        }
        if (level().isClientSide) {
            previousWall = wall;
            wall = Mth.approach(wall, onWall() ? 1 : 0, .25F);
            LivingEntity owner = getOwner();
            boolean companion = isVehicle() || owner != null && distanceToSqr(owner) < 36;
            float speed = groundSpeed();
            HydeMovementState visual = movementState();
            if (!isVehicle() && (visual == HydeMovementState.WALK || visual == HydeMovementState.IDLE)) {
                // Vanilla travel reports velocity after friction. Use displacement for slow AI steps.
                speed = Math.min(.14F, (float)Math.hypot(getX() - xo, getZ() - zo));
                if (speed > .017F) visual = HydeMovementState.WALK;
            }
            boolean grounded = visual == HydeMovementState.WALK || visual == HydeMovementState.TROT
                    || visual == HydeMovementState.RUN || visual == HydeMovementState.SPRINT;
            boolean flare = visual == HydeMovementState.GLIDE && level().getBlockCollisions(this,
                    getBoundingBox().move(0, -.58, 0)).iterator().hasNext();
            motion.terrain(grounded ? visualSupport(.85) : 0, grounded ? visualSupport(-.97) : 0, flare);
            motion.tick(visual, speed, getYRot(), getY() - yo, hurtTime, companion, getId());
            if (entityData.get(BITING)) motion.bite();
            motion.updateDrying(HydeEntity::clipTicks);
        } else {
            updateRestAnimation(Math.min(beforeRecovery, effort.reserve()));
            if (catchingBreath > 0) entityData.set(STATE, HydeMovementState.EXHAUSTED_EXTREME.ordinal());
            var pose = behaviour.restPose(movementState());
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
            if (drift != 0 && onGround() && tickCount % 3 == 0 && level() instanceof net.minecraft.server.level.ServerLevel server) {
                var floor = level().getBlockState(getBlockPosBelowThatAffectsMyMovement());
                if (!floor.isAir()) server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                        net.minecraft.core.particles.ParticleTypes.BLOCK, floor), getX(), getY() + .08, getZ(),
                        3, .45, .03, .45, .02);
            }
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
        if (effort.reserve() >= HydeEffort.CAPACITY * 9 / 10) restAnimation = HydeMovementState.IDLE;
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
        if (restAnimation == HydeMovementState.IDLE && reserve < effort.build().pantBelow)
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
        if (goal == null || effort.tired() || isInWater() || isInLava())
            return false;
        Vec3 delta = goal.subtract(start);
        double distance = delta.horizontalDistance();
        boolean continuing = movementState() == HydeMovementState.GLIDE && !onGround();
        if (distance < (continuing ? 4 : 10) || delta.y > (continuing ? -1 : -3)
                || !(owner != null ? hasLineOfSight(owner) : clearFlight(goal)) || getDeltaMovement().y > .01) return false;
        // Glide only downhill with a clear approach. Ground navigation takes over at the landing.
        double speed = Math.min(effort.build().sprintSpeed + HydeLocomotion.GLIDE_BONUS, distance / 14);
        double descent = Mth.clamp(-delta.y * speed / distance, .12, .55);
        Vec3 motion = new Vec3(delta.x * speed / distance, -descent, delta.z * speed / distance);
        if (onGround() && !level().noCollision(this, getBoundingBox().move(motion))) return false;
        getNavigation().stop();
        setYRot((float)Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        yBodyRot = yHeadRot = getYRot();
        setDeltaMovement(motion);
        move(MoverType.SELF, motion);
        float speedMoved = displacement(start);
        glideTicks++;
        effort.tick(false, speedMoved, false, true, false);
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
        if (rider == null || !mayRide(rider) || !isAlive()) {
            inputs.clear();
            glideRequested = false;
            if (onGround()) glideTicks = 0;
            if (climbAfterOwner()) return;
            if ((followsOwner() || !owned()) && glideAfterOwner(start)) return;
            super.travel(vanillaInput);
            float speed = displacement(start);
            boolean bursting = behaviour.chargingAfterOwner() && !isInWater();
            if (bursting) effort.burn();
            if (!isInWater()) effort.tick(onGround(), speed, behaviour.sprintingAfterOwner(), false, bursting || attack.active());
            var state = onGround() ? HydeLocomotion.gait(speed) : HydeMovementState.JUMP;
            if (onGround() && speed < .025) {
                if (behaviour.submitted()) state = HydeMovementState.SUBMITTED;
                else if (effort.tired()) state = HydeMovementState.EXHAUSTED;
                else if (behaviour.warning()) state = HydeMovementState.THREAT;
            }
            if (isInWater() && !behaviour.submitted()) state = swimState(speed, vanillaInput.horizontalDistanceSqr() > .0001);
            if (bursting && speed > .3) {
                state = HydeMovementState.CHARGE;
                if (level() instanceof ServerLevel server) server.sendParticles(CHARGE_DUST, getX(),
                        getY() + getBbHeight() * .55, getZ(), 6, getBbWidth() * .45, getBbHeight() * .3, getBbWidth() * .45, 0);
            }
            entityData.set(STATE, state.ordinal());
            return;
        }
        boolean grounded = onGround();
        long now = level().getGameTime();
        var sample = inputs.poll(now, getYRot(), grounded && !isInWater(), groundSpeed() < .017F);
        float held = inputs.charge(now);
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
        if (grounded || isInWater()) arc = Jump.NONE;
        if (isInWater()) {
            letGo();
            glideRequested = false;
            attack.cancel();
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
        boolean wantsCharge = catchingBreath == 0 && !effort.winded() && (inputs.chargeHeld(now) || sample.charge())
                && !input.brake() && !input.drift() && input.forward() > 0;
        if (!inputs.fresh(now)) attack.cancel();
        else if (!wantsCharge) attack.stopCharge();
        else if (grounded && !preparingJump) attack.startCharge(effort);
        if (sample.bite() && grounded && !preparingJump) attack.startBite(effort);
        if (attack.charging()) effort.burn();

        Jump leap = sample.launch();
        boolean jump = !attack.biting() && leap != Jump.NONE;
        if (jump && !effort.spend(effort.jumpCost(leap.charge()))) {
            // Without the breath for that height it gives the small one rather than nothing.
            leap = Jump.SHORT;
            jump = effort.spend(effort.jumpCost(0));
        }
        if (jump) {
            arc = leap;
            autoGlidePending = arc.full()
                    && friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal();
        }
        var controls = new HydeLocomotion.Intent(input.forward(), input.strafe(), input.yaw(),
                input.sprint() && !effort.winded(), input.drift(), input.brake(), jump, input.toggleGlide(),
                input.run() && !effort.winded());
        double pace = getAttributeValue(Attributes.MOVEMENT_SPEED) / .26;
        var after = HydeLocomotion.step(before, controls, grounded || jump, traction, pace, arc, effort.build().sprintSpeed, onRoad);
        if (attack.charging()) {
            var boost = HydeLocomotion.charge(before, input.yaw(), effort.build().sprintSpeed, pace, onRoad);
            // Leaps and falls stay what they were; only the run underneath is boosted.
            after = new HydeLocomotion.Motion(boost.x(), grounded && !jump ? boost.y() : after.y(), boost.z(), boost.yaw(),
                    HydeMovementState.CHARGE, false, 0);
        }
        glideRequested = after.glideRequested();
        glideTicks = after.glideTicks();
        setYRot(after.yaw());
        yBodyRot = yHeadRot = after.yaw();
        setXRot(0);
        setSpeed((float)Math.hypot(after.x(), after.z()));
        boolean glide = after.state() == HydeMovementState.GLIDE;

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
            behaviour.ram(rider, speed);
            if (level() instanceof ServerLevel server) server.sendParticles(CHARGE_DUST,
                    getX(), getY() + getBbHeight() * .55, getZ(), 6, getBbWidth() * .45, getBbHeight() * .3,
                    getBbWidth() * .45, 0);
        } else if (grounded && landingTicks > 0 && !jump && !attack.active() && !input.drift()) {
            state = HydeMovementState.LANDING;
        }
        if (landingTicks > 0) landingTicks--;
        effort.tick(grounded && !jump, speed, controls.sprint(), glide, attack.active());
        if (effort.tired() && state == HydeMovementState.IDLE) state = HydeMovementState.EXHAUSTED;
        entityData.set(STATE, state.ordinal());
        if (jump) hasImpulse = true;
        calculateEntityAnimation(false);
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
        LivingEntity owner = followsOwner() ? behaviour.followTarget() : null;
        // A wild one climbs back up to its den the same way.
        Vec3 goal = owner != null ? owner.position() : owned() ? null : behaviour.wildlife().climbGoal();
        double above = goal == null ? 0 : goal.y - getY();
        if (climbing || onWall()) {
            if (goal == null || above < -1 || !holds() || !effort.grip(true, tickCount)) {
                letGo();
                return false;
            }
        } else {
            if (above < 2 || effort.tired() || effort.reserve() < HydeEffort.CAPACITY / 4 || isInWater() || isInLava())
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
        // The collision has already dropped the blocked axis: what is left runs along the wall.
        Vec3 along = getDeltaMovement().multiply(1, 0, 1);
        double kept = along.length();
        if (kept < pace * .35) return false;
        Vec3 slide = along.scale(pace * .99 / kept);
        setDeltaMovement(slide.x, getDeltaMovement().y, slide.z);
        return true;
    }

    private float displacement(Vec3 start) {
        float speed = (float)position().subtract(start).horizontalDistance();
        entityData.set(SPEED, speed);
        return speed;
    }

    private double surfaceTraction() {
        var state = level().getBlockState(getBlockPosBelowThatAffectsMyMovement());
        if (state.is(BlockTags.ICE)) return .5;
        if (state.is(Blocks.MUD) || state.is(Blocks.MUDDY_MANGROVE_ROOTS)) return .85;
        if (state.is(BlockTags.SAND)) return .75;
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
        if (due > 0) super.hurt(damageSources().starve(), due);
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
        tag.putString("HydeRestAnimation", restAnimation.name());
        attack.save(tag);
        behaviour.save(tag);
        tag.put("HydeKin", kin.save());
        tag.putString(PHENOTYPE_TAG, entityData.get(PHENOTYPE));
        if (hasSaddle()) tag.put("HydeSaddle", getSaddleItem().save(registryAccess()));
        tag.put("CreatureBond", bond.save()); tag.putBoolean("HydeDevelopmentMount", developmentMount);
        // Preserve elapsed glide time for landing credit across chunk reloads.
        tag.putInt("HydeGlideTicks", glideTicks); tag.putBoolean("HydeGlideRequested", glideRequested);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); bond.load(tag.getCompound("CreatureBond"));
        setSaddleItem(ItemStack.parseOptional(registryAccess(), tag.getCompound("HydeSaddle")));
        // A Hyde saved with the old base of 60 grows to the new one, keeping the share of health it had.
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getBaseValue() < MAX_HEALTH) {
            float share = getHealth() / getMaxHealth();
            health.setBaseValue(MAX_HEALTH);
            setHealth(getMaxHealth() * share);
        }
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
        var spawnedBuild = effort.build();
        effort.load(savedEffort);
        if (!savedEffort.contains("Build")) effort.initialize(spawnedBuild);
        syncBuild();
        restAnimation = switch (tag.getString("HydeRestAnimation")) {
            case "EXHAUSTED_EXTREME", "EXHAUSTED" -> HydeMovementState.EXHAUSTED;
            default -> HydeMovementState.IDLE;
        };
        entityData.set(RESERVE, effort.reserve() / 10);
        entityData.set(WINDED, effort.tired());
        attack.load(tag);
        behaviour.load(tag);
        kin.load(tag.getCompound("HydeKin"));
        refreshYouth();
        if (owned()) setPersistenceRequired();
    }
    private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(
            Merlins_inferno.MODID, "animations/hyde.animation.json");

    private static int clipTicks(String name) {
        var library = software.bernie.geckolib.cache.GeckoLibCache.getBakedAnimations().get(ANIMATIONS);
        var clip = library == null ? null : library.getAnimation("animation.hyde." + name);
        return clip == null ? 0 : (int)Math.ceil(clip.length());
    }

    private static String availableClip(String name) {
        // Keep older resource packs usable as the additional animations arrive.
        if (name.startsWith("swim") || name.startsWith("climb")) {
            if (clipTicks(name) == 0) return name.endsWith("_idle") ? "idle" : "walk";
        }
        if (name.equals("exhausted_extreme") && clipTicks(name) == 0) return "exhausted";
        return name;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<HydeEntity>(this, "locomotion", 2, state -> {
            String desired = availableClip(motion.clip());
            if (!animationName.equals(desired)) {
                animationName = desired;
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
        });
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
