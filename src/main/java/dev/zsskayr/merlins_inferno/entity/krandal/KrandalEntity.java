package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.ProfileReading;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.IndividualityWeights;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import dev.zsskayr.merlins_inferno.entity.creature.scene.KrandalBreed;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Drive;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import dev.zsskayr.merlins_inferno.vessel.VesselCreature;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Krandal: the long hunter of the Oblivion's Soul Lava trenches, and the mount it becomes for whoever beats it down
 * three times and feeds it each time. Built on what the Hyde established: the server owns its movement and takes only a
 * rider's intent, it has a temperament and traits of its own, a bond that grows, hunger, breath and orders. Where the
 * Hyde charges, this one rolls.
 */
public class KrandalEntity extends CreatureMount implements GeoEntity, VesselCreature, HasCustomInventoryScreen {
    private static final EntityDataAccessor<Boolean> BED = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> MEDIUM = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> PACE = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LIFT = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.FLOAT);
    /** A clip the server named, and a count so the same one can be named twice: count * 256 + ordinal + 1, or 0 for none. */
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> MOOD = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> VARIANT = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> RESERVE = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MAX_RESERVE = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> WINDED = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> FRIENDSHIP = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ACTIVE_ORDER = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> INDIVIDUALITY = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> HUNGER = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> HUNTING = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FEMALE = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BOOLEAN);
    /** Hundredths of a day lived, for the profile. */
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.INT);
    /** It lies where it fell, its life given out. */
    private static final EntityDataAccessor<Boolean> DOWN = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> SADDLE = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.ITEM_STACK);
    /** How much of the roll's rest is left, in hundredths; -1 while it rolls. */
    private static final EntityDataAccessor<Byte> ROLL_REST = SynchedEntityData.defineId(KrandalEntity.class, EntityDataSerializers.BYTE);

    private static final ResourceLocation TRAIT_MODIFIER = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "individuality");
    private static final HydeBehaviour.Order[] ORDERS = HydeBehaviour.Order.values();
    private static final CreatureBond.Friendship[] STAGES = CreatureBond.Friendship.values();
    private static final long DAY = 24000;
    private static final int DEATH_TICKS = 90;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final KrandalPart[] parts;
    private final CreatureBond bond = new CreatureBond();
    private final HydeInputBuffer inputs = new HydeInputBuffer();
    private final KrandalEffort effort = new KrandalEffort();
    private final HydeVitals vitals = new HydeVitals();
    private final KrandalLocomotion locomotion = new KrandalLocomotion();
    private final KrandalTaming taming = new KrandalTaming();
    private final KrandalCombat combat = new KrandalCombat(this);
    private final KrandalBehaviour behaviour = new KrandalBehaviour(this, bond, vitals);
    private final KrandalMotion motion = new KrandalMotion();
    private Individuality individuality;
    /** Client: the traits its breath was last measured by. */
    private List<Trait> told;
    private dev.zsskayr.merlins_inferno.entity.creature.individuality.Genes toldGenes;
    private Medium medium = Medium.LAND;
    private KrandalTaming.Phase shownPhase = KrandalTaming.Phase.NONE;
    private long lived;
    /** The stage whose plates it has already shed, so each moult happens once. */
    private int moulted = -1;
    private int actionLeft, actionSerial, stagger, airTicks, blockedTicks, detourTicks, detourSide = 1, moodHold;
    private float tilt;
    private int spun;
    private boolean bed, going, sport, wasAir;
    private int sportRoll, plunge;
    /** What it carries while it wears a chest: closed to anyone who is not near it, and to everyone once the chest is off. */
    private final SimpleContainer pack = new SimpleContainer(27) {
        @Override public boolean stillValid(Player player) {
            return isAlive() && packed() && mayRide(player) && player.distanceToSqr(KrandalEntity.this) < 12 * 12;
        }
    };
    private boolean leaping, sprintWasDown, rollWasDown, inWaterNotLava, rollLeftNext;
    private double side, surface;
    private float tailYaw;
    private KrandalMood pendingMood;
    // client
    private String animationName = "";
    private int animationSerial = -1;
    private RawAnimation animation = RawAnimation.begin().thenPlay(KrandalClip.IDLE.animation());

    public KrandalEntity(EntityType<? extends KrandalEntity> type, Level level) {
        super(type, level);
        //            ahead  above  width  height
        parts = new KrandalPart[] {
                new KrandalPart(this, 4.7, .35, 1.5F, 1.3F),   // head
                new KrandalPart(this, 2.6, .15, 2.0F, 1.7F),   // neck and shoulders
                new KrandalPart(this, -2.5, .1, 2.2F, 1.8F),   // hips
                new KrandalPart(this, -4.5, .2, 1.7F, 1.4F),   // tail, from its root
                new KrandalPart(this, -6.1, .3, 1.3F, 1.1F),
                new KrandalPart(this, -7.6, .35, 1.0F, .9F)    // to its fin
        };
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        noCulling = true;
        if (!level.isClientSide) {
            individuality = IndividualityWeights.of(SPECIES).roll(SPECIES, getRandom());
            individuality = individuality.with(Temperament.born(individuality.personality(), getRandom()));
            applyIndividuality();
            setHealth(getMaxHealth());
            vitals.hunger(30 + getRandom().nextInt(61));
            entityData.set(VARIANT, KrandalWild.roll(getRandom()).id());
            entityData.set(FEMALE, getRandom().nextBoolean());
            lived = KrandalAge.met(getRandom());
            grow(true);
            applyIndividuality();
            setHealth(getMaxHealth());
        }
        tailYaw = getYRot();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, MAX_HEALTH).add(Attributes.MOVEMENT_SPEED, .2)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE).add(Attributes.ATTACK_DAMAGE, BITE_DAMAGE)
                .add(Attributes.ARMOR, ARMOR).add(Attributes.ARMOR_TOUGHNESS, TOUGHNESS)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE).add(Attributes.STEP_HEIGHT, STEP_HEIGHT);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MEDIUM, (byte) 0);
        builder.define(BED, false);
        builder.define(PACE, 0F);
        builder.define(LIFT, 0F);
        builder.define(ACTION, 0);
        builder.define(MOOD, (byte) 0);
        builder.define(VARIANT, KrandalVariant.BLIGHT.id());
        builder.define(RESERVE, STAMINA / 10);
        builder.define(MAX_RESERVE, STAMINA / 10);
        builder.define(WINDED, false);
        builder.define(FRIENDSHIP, (byte) 0);
        builder.define(ACTIVE_ORDER, (byte) 0);
        builder.define(INDIVIDUALITY, Personality.CALM.id() + ";");
        builder.define(HUNGER, (byte) 60);
        builder.define(HUNTING, true);
        builder.define(FEMALE, false);
        builder.define(AGE, KrandalAge.told(KrandalAge.drawnAge()));
        builder.define(ROLL_REST, (byte) 0);
        builder.define(SADDLE, ItemStack.EMPTY);
        builder.define(DOWN, false);
    }

    /** Its own brain (KrandalBehaviour) steers the one body; no goal fights it for it. */
    @Override protected void registerGoals() {}

    // ---- the long body (as the Cinder's)

    @Override public boolean isMultipartEntity() { return true; }
    @Override public KrandalPart[] getParts() { return parts; }
    @Override public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }

    /** Head and shoulders go where it faces; the tail comes round a little late. */
    private void placeParts() {
        tailYaw += Mth.wrapDegrees(getYRot() - tailYaw) * .25F;
        if (!level().isClientSide) {
            // The same line the drawing tips the body to, worked out here for what can be hit and where its riders are.
            if (medium != Medium.AIR) slopeFromLava = medium.lava();
            boolean free = (medium.lava() && !bed || medium == Medium.AIR && slopeFromLava) && !isDeadOrDying() && !helpless();
            double pace = Math.abs(locomotion.pace()), lift = locomotion.lift();
            double ahead = Math.max(Math.sqrt(Math.max(0, pace * pace - lift * lift)), .3 - pace);
            float line = behaviour.together().leads() ? (float) behaviour.together().tilt() : !free || Math.abs(lift) < .03 ? 0 : (float) Mth.clamp(Math.atan2(lift, ahead), -Mth.HALF_PI, Mth.HALF_PI);
            slope += .3F * (line - slope);
            if (line == 0 && Math.abs(slope) < .01F) slope = 0;
        }
        Vec3 hips = local(-2.5, 0);
        double size = getScale();
        if (size != partSize) {
            partSize = size;
            for (KrandalPart part : parts) part.refreshDimensions();
        }
        for (KrandalPart part : parts) {
            double half = part.drawnHeight() / 2;
            double[] tipped = tipped(part.ahead, part.above + half);
            Vec3 at;
            if (part.ahead >= -2.5) at = local(tipped[0], 0);
            else {
                float yaw = tailYaw * Mth.DEG_TO_RAD;
                double behind = (-2.5 - tipped[0]) * size;
                at = new Vec3(hips.x + Mth.sin(yaw) * behind, getY(), hips.z - Mth.cos(yaw) * behind);
            }
            part.xo = part.xOld = part.getX();
            part.yo = part.yOld = part.getY();
            part.zo = part.zOld = part.getZ();
            part.setPos(at.x, getY() + (tipped[1] - half) * size, at.z);
        }
    }

    private float slope;
    private boolean slopeFromLava;
    private double partSize = 1;

    /** Blocks from snout to fin, at the age it is. */
    @Override public double bodyLength() { return KrandalAge.DRAWN * getScale(); }
    /**
     * Its size follows its age. Looked at now and then, since a day adds little; it only grows where there is room
     * for the larger body, and waits where there is not.
     */
    private void grow(boolean atOnce) {
        var scale = getAttribute(Attributes.SCALE);
        if (scale == null) return;
        double target = KrandalAge.scale(lived, female()), now = scale.getBaseValue();
        if (atOnce) {
            // Read back or newly made: whoever called puts its traits and its health on top of this.
            scale.setBaseValue(target);
            refreshDimensions();
            sized();
            tellAge();
            return;
        }
        if (Math.abs(target - now) < 1e-4) return;
        if (target > now && !level().noCollision(this,
                getType().getDimensions().scale((float) target).makeBoundingBox(position()).deflate(.05))) return;
        float share = getHealth() / Math.max(1, getMaxHealth());
        scale.setBaseValue(target);
        refreshDimensions();
        sized();
        applyIndividuality();
        setHealth(share * getMaxHealth());
    }
    /**
     * Plates off a tamed one's back: a few as it comes into each stage, and one now and then once it is Friends with
     * its owner. A wild one keeps the count without leaving any, so taming an old one does not empty its back at once.
     */
    private void shed() {
        int stage = KrandalAge.Stage.of(lived / (double) DAY).ordinal();
        if (moulted < 0) moulted = stage;
        int plates = 0;
        while (moulted < stage) plates += KrandalAge.moult(KrandalAge.Stage.values()[++moulted]);
        if (!owned()) return;
        if (rideable() && friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal()
                && getRandom().nextInt(KrandalAge.SHED_EVERY) == 0) plates++;
        if (plates == 0) return;
        spawnAtLocation(new ItemStack(ModItems.KRANDAL_SCUTE.get(), plates), getBbHeight());
        playSound(SoundEvents.ARMADILLO_SCUTE_DROP, 1F, .5F);
    }
    @Override protected ItemStack plucked() { return rideable() ? new ItemStack(ModItems.KRANDAL_SCUTE.get()) : ItemStack.EMPTY; }
    @Override protected void feelsPluck(boolean minds) { play(minds ? KrandalClip.GROWL : KrandalClip.JAW_CLACK); }
    /** Its scutes, shed, taken or left at its death, keep its colours. */
    @Override public net.minecraft.world.entity.item.ItemEntity spawnAtLocation(ItemStack stack, float up) {
        var colours = dev.zsskayr.merlins_inferno.registry.ModDataComponents.SCUTE_COLOURS.get();
        if (stack.is(ModItems.KRANDAL_SCUTE.get()) && !stack.has(colours)) stack.set(colours, ScuteColours.of(coat()));
        return super.spawnAtLocation(stack, up);
    }
    /** Its age goes out with its size: a client that has one without the other draws the body of another age. */
    private void tellAge() { entityData.set(AGE, KrandalAge.told(lived)); }
    /** The days old that clients take it to be. */
    public double toldDays() { return entityData.get(AGE) / 100.0; }
    /** Health and bite follow its size; breath, pace and the roll's blows follow it through its tuning. */
    private void sized() {
        double size = getAttributeBaseValue(Attributes.SCALE);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.round(MAX_HEALTH * KrandalAge.vigour(size)));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(BITE_DAMAGE * KrandalAge.bite(size));
    }
    /**
     * Krandal Kibble: some days of growth and nothing else, as the Hyde's. Refused when it has done growing, or when
     * the larger body would not fit where it is.
     */
    private void feedKibble(Player player, ItemStack stack) {
        long oldest = KrandalAge.OLDEST * KrandalAge.DAY;
        if (lived >= oldest) {
            KrandalBehaviour.tell(player, "grown");
            return;
        }
        long next = Math.min(oldest, lived + KrandalAge.KIBBLE_DAYS * KrandalAge.DAY);
        if (!level().noCollision(this, getType().getDimensions().scale((float) KrandalAge.scale(next, female()))
                .makeBoundingBox(position()).deflate(.05))) {
            KrandalBehaviour.tell(player, "no_room");
            return;
        }
        lived = next;
        grow(false);
        tellAge();
        stack.consume(1, player);
        playSound(ModSounds.KRANDAL_CHEW.get(), 1F, getVoicePitch());
        if (level() instanceof net.minecraft.server.level.ServerLevel server)
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight(), getZ(),
                    10, getBbWidth() * .4, .4, getBbWidth() * .4, 0);
    }
    /**
     * What it leaves follows its bulk. The table is one share, what an animal the size of the drawn model gives: a
     * larger one gives that so many times over, a small one perhaps nothing at all.
     */
    @Override protected void dropFromLootTable(DamageSource source, boolean byPlayer) {
        double shares = KrandalAge.vigour(getScale());
        int whole = (int) shares;
        if (getRandom().nextDouble() < shares - whole) whole++;
        for (int i = 0; i < whole; i++) super.dropFromLootTable(source, byPlayer);
        // One plate off its back comes away whole, whatever its size, once it is grown enough to be worth the taking.
        if (rideable()) spawnAtLocation(new ItemStack(ModItems.KRANDAL_SCUTE.get()));
    }
    /** Still without arms: it keeps to the lava. */
    public boolean tadpole() { return KrandalAge.tadpole(ageDays()); }
    @Override public boolean grown() { return ageDays() >= KrandalAge.Stage.ADULT.fromDay; }

    // ---- its young: they leave their eggs in her, and her in the lava they live in until they have arms

    private static final dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term TERM = new dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term(2 * DAY, 10 * DAY, 3, .35);
    /** Blocks to the lava she has them in at the most. */
    private static final int POOL = 24;
    @Override public dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term term() { return TERM; }
    @Override public boolean roomForYoung() { return pool() != null; }
    @Override public dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn conceives(CreatureMount father) {
        return dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn.of(this, father, KrandalCoat.young(coat(), ((KrandalEntity) father).coat(), getRandom()).id(), SPECIES);
    }
    /** The nearest lava with room for a young one, or null. */
    BlockPos pool() {
        BlockPos best = null, at = blockPosition();
        double near = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-POOL, -8, -POOL), at.offset(POOL, 4, POOL))) {
            double off = p.distSqr(at);
            if (off >= near || !level().isLoaded(p) || !holds(p)) continue;
            near = off;
            best = p.immutable();
        }
        return best;
    }
    private boolean holds(BlockPos p) {
        if (!lava(p) || !lava(p.below())) return false;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) if (!lava(p.relative(side))) return false;
        return true;
    }
    private boolean lava(BlockPos p) { return level().getFluidState(p).is(FluidTags.LAVA); }
    /** She has those that are due, beside her in the lava. */
    void bears() {
        if (!(level() instanceof ServerLevel here)) return;
        for (var one : company.due()) {
            KrandalEntity young = dev.zsskayr.merlins_inferno.registry.ModEntityTypes.KRANDAL.get().create(here);
            if (young == null) continue;
            young.setFemale(one.female());
            young.setCoat(KrandalCoat.byId(one.coat()));
            young.setAge(0L);
            Individuality nature = Individuality.decode(one.nature(), SPECIES);
            if (nature != null) young.setIndividuality(nature);
            young.setHealth(young.getMaxHealth());
            young.moveTo(position().add(0, .3, 0), getRandom().nextFloat() * 360, 0);
            for (int i = 0; i < 40; i++) {
                double way = getRandom().nextDouble() * Math.PI * 2, far = (2 + getRandom().nextDouble() * 3) * getScale();
                Vec3 to = position().add(Math.cos(way) * far, .3, Math.sin(way) * far);
                if (!lava(BlockPos.containing(to)) || !here.noCollision(young, young.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(to))) continue;
                young.moveTo(to, (float) Math.toDegrees(way) - 90, 0);
                break;
            }
            young.setKeeper(getOwnerUUID());
            here.addFreshEntity(young);
            young.company.born(one.mother(), one.father());
        }
        company.delivered();
        dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.hearts(this);
    }
    /** Old enough to carry a rider and a saddle. */
    public boolean rideable() { return KrandalAge.rideable(ageDays()); }
    /** The point the drawn body tips about (the body bone's pivot): blocks ahead of its middle, and over its feet. */
    private static final double TIP_AHEAD = -3 / 16.0, TIP_ABOVE = 19 / 16.0;
    /** The line the body is tipped to on this side, radians, nose up positive. */
    public float slope() { return level().isClientSide ? pitchNow : slope; }
    /** Where a point of the level body is once the body is tipped to its line: {ahead, above}. */
    public double[] tipped(double ahead, double above) {
        float angle = slope();
        if (angle == 0) return new double[]{ahead, above};
        double along = ahead - TIP_AHEAD, up = above - TIP_ABOVE, cos = Math.cos(angle), sin = Math.sin(angle);
        return new double[]{TIP_AHEAD + along * cos - up * sin, TIP_ABOVE + along * sin + up * cos};
    }
    /** How far tipping has carried this passenger's seat from its place at rest, in the world's axes. */
    public Vec3 seatShift(Entity passenger) {
        boolean back = behind(passenger);
        double ahead = back ? -PILLION_BACK : SEAT_AHEAD, above = back ? PILLION_HEIGHT : SEAT_HEIGHT;
        double[] now = tipped(ahead, above);
        return new Vec3(0, now[1] - above, now[0] - ahead).scale(getScale()).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    /** A point in its own frame: blocks ahead of its middle, and to its right, at its feet, on the model as drawn. */
    public Vec3 local(double ahead, double aside) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        ahead *= getScale();
        aside *= getScale();
        return new Vec3(getX() - Mth.sin(yaw) * ahead - Mth.cos(yaw) * aside, getY(),
                getZ() + Mth.cos(yaw) * ahead - Mth.sin(yaw) * aside);
    }

    // ---- who it is

    @Override public Individuality individuality() {
        if (individuality == null) individuality = Individuality.decode(entityData.get(INDIVIDUALITY), SPECIES);
        return individuality;
    }
    /** What happened to it with its owner stays with it for a while: so many points on a scale. */
    @Override public void felt(Temperament.Scale scale, double points) {
        if (!level().isClientSide && owned()) become(individuality().temperament().felt(scale, points));
    }
    /** Its body stays as it is: only its nature is told again. */
    private void become(Temperament next) {
        individuality = individuality.with(next);
        entityData.set(INDIVIDUALITY, individuality.encode());
    }
    /** Once a minute: time draws it back to what it was born as, and the company it has, or has not, tells on it. */
    private void settles() {
        if ((tickCount + getId()) % 1200 != 0) return;
        Player owner = owned() ? ((ServerLevel) level()).getServer().getPlayerList().getPlayer(getOwnerUUID()) : null;
        double away = owner == null ? Double.NaN : owner.level() == level() ? distanceTo(owner) : Double.POSITIVE_INFINITY;
        if (down()) return;
        become(KrandalNature.minute(individuality().temperament(), owned() && vitals.hungry(), away));
    }
    public KrandalTuning tuning() { return effort.tuning(); }
    @Override public StatSheet traitSheet() { return tuning().sheet(); }
    /** All its colours, with what it carries of its parents'. */
    @Override public KrandalCoat coat() { return KrandalCoat.byId(entityData.get(VARIANT)); }
    public void setCoat(KrandalCoat coat) { if (!level().isClientSide) entityData.set(VARIANT, coat.id()); }
    @Override public Component coatName() { return Component.translatable(coat().translationKey()); }
    @Override public String portrait() { return "portrait/krandal/krandal"; }
    @Override public String ageStageKey() { return KrandalAge.Stage.of(ageDays()).translationKey(); }
    @Override public double ageDays() { return level().isClientSide ? toldDays() : lived / (double) DAY; }
    @Override public double growthProgress() {
        return KrandalAge.grown(level().isClientSide ? entityData.get(AGE) * DAY / 100 : lived);
    }
    @Override public boolean female() { return entityData.get(FEMALE); }
    /** The Hyde's charge, climb and jump are this animal's roll, dive and breach. */
    @Override public String statKey(CreatureStat stat) {
        return switch (stat) {
            case CHARGE_COST -> "stat.merlins_inferno.roll_cost";
            case CLIMB_COST -> "stat.merlins_inferno.dive_cost";
            case JUMP_POWER -> "stat.merlins_inferno.breach_power";
            case GRIP -> "stat.merlins_inferno.footing";
            case ATTACK_DAMAGE -> "stat.merlins_inferno.krandal_attack";
            case SPRINT_SPEED -> "stat.merlins_inferno.krandal_speed";
            case MOMENTUM_RETENTION -> "stat.merlins_inferno.krandal_momentum";
            case LOCOMOTION_COST -> "stat.merlins_inferno.krandal_locomotion";
            default -> super.statKey(stat);
        };
    }

    public void setIndividuality(Individuality next) {
        if (level().isClientSide) return;
        float share = getHealth() / getMaxHealth();
        individuality = KrandalNature.tempered(next.validated(SPECIES), getRandom());
        applyIndividuality();
        setHealth(getMaxHealth() * share);
    }

    /** Native attributes take what they can carry; the rest goes into its own systems through its tuning. */
    private void applyIndividuality() {
        var sheet = individuality.stats();
        modify(Attributes.MAX_HEALTH, sheet.multiplier(CreatureStat.MAX_HEALTH) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modify(Attributes.ATTACK_DAMAGE, sheet.multiplier(CreatureStat.ATTACK_DAMAGE) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modify(Attributes.KNOCKBACK_RESISTANCE, sheet.multiplier(CreatureStat.KNOCKBACK_RESISTANCE) - 1,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modify(Attributes.ARMOR_TOUGHNESS, sheet.flat(CreatureStat.ARMOR_TOUGHNESS), AttributeModifier.Operation.ADD_VALUE);
        effort.initialize(new KrandalTuning(sheet, getAttributeBaseValue(Attributes.SCALE), spirit()));
        entityData.set(INDIVIDUALITY, individuality.encode());
        entityData.set(MAX_RESERVE, effort.capacity() / 10);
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
            individuality = Individuality.decode(entityData.get(INDIVIDUALITY), SPECIES);
            // Its nature changes by the minute; its breath is only measured anew when its traits or its genes do.
            if (individuality != null && !(individuality.traits().equals(told) && java.util.Objects.equals(individuality.genes(), toldGenes))) {
                told = individuality.traits();
                toldGenes = individuality.genes();
                effort.initialize(new KrandalTuning(individuality.stats()));
            }
        }
    }

    /** Resilient heals better from what already heals it. */
    @Override public void heal(float amount) { super.heal(amount * (float) tuning().healing()); }

    // ---- what the rest of it reads

    public KrandalEffort effort() { return effort; }
    public KrandalTaming taming() { return taming; }
    public KrandalCombat combat() { return combat; }
    public KrandalBehaviour behaviour() { return behaviour; }
    public KrandalMotion motion() { return motion; }
    public HydeVitals vitals() { return vitals; }
    /** Walking the bed of the lava instead of swimming over it. */
    public boolean onBed() { return level().isClientSide ? entityData.get(BED) : bed; }
    /** Feet on something: dry ground, or the bed of the lava. */
    public boolean footed() { return medium() == Medium.LAND || onBed(); }
    /** Whether there is a floor close enough under it to go down and lie on. */
    public boolean bedBelow() { return !level().noCollision(this, getBoundingBox().move(0, -6, 0)); }
    public Medium medium() { return level().isClientSide ? Medium.of(entityData.get(MEDIUM)) : medium; }
    public double pace() { return level().isClientSide ? entityData.get(PACE) : locomotion.pace(); }
    public KrandalMood mood() { return KrandalMood.of(entityData.get(MOOD)); }
    @Override public boolean owned() { return isTame() && getOwnerUUID() != null; }
    public Player rider() { return getFirstPassenger() instanceof Player player ? player : null; }
    /** Server: a clip it named is still playing. */
    public boolean acting() { return actionLeft > 0; }
    public String status() {
        return behaviour.status() + " " + medium + " pace=" + String.format("%.2f", locomotion.pace()) + " SP=" + effort.reserve() / 10
                + " " + individuality().encode() + " taming=" + taming.phase() + "/" + taming.rounds();
    }

    @Override public int mountStamina() { return level().isClientSide ? entityData.get(RESERVE) : effort.reserve() / 10; }
    @Override public int mountMaxStamina() { return level().isClientSide ? entityData.get(MAX_RESERVE) : effort.capacity() / 10; }
    @Override public boolean mountExhausted() { return level().isClientSide ? entityData.get(WINDED) : effort.tired(); }
    @Override public CreatureBond.Friendship friendship() {
        return level().isClientSide ? STAGES[Mth.clamp(entityData.get(FRIENDSHIP), 0, STAGES.length - 1)] : bond.friendship();
    }
    /** 0 while the roll may be used, up to 1 right after one. */
    public float rollRest() { return level().isClientSide ? Math.max(0, entityData.get(ROLL_REST)) / 100F : combat.rollRest(); }
    public boolean rolling() { return level().isClientSide ? entityData.get(ROLL_REST) < 0 : combat.rolling(); }
    /** The roll's row, as the Hyde's charge has one: the breath left while it turns, then its rest running out. */
    @Override public float mountChargeProgress() {
        if (rolling()) return mountStamina() / (float) Math.max(1, mountMaxStamina());
        float rest = rollRest();
        return rest > 0 ? 1 - rest : -1;
    }
    @Override public float groundSpeed() { return (float) Math.abs(pace()); }

    /** Names a clip for every client: a blow, a reaction, a call, a step of the submission. What is heard goes with it there. */
    public void play(KrandalClip clip) {
        if (level().isClientSide || helpless()) return;
        actionSerial = (actionSerial + 1) & 0x7fffff;
        actionLeft = clip.ticks;
        entityData.set(ACTION, actionSerial << 8 | clip.ordinal() + 1);
    }

    /** How it holds itself; the passage between two bearings plays first. */
    public void mood(KrandalMood next) {
        if (level().isClientSide || mood() == next) return;
        KrandalClip passage = KrandalMood.passage(mood(), next);
        entityData.set(MOOD, (byte) next.ordinal());
        if (passage != null && !acting() && footed()) play(passage);
    }

    // ---- hunger, food and care

    @Override public int hungerShown() { return level().isClientSide ? entityData.get(HUNGER) : (int) Math.round(vitals.hunger()); }
    @Override public boolean huntingAllowed() { return level().isClientSide ? entityData.get(HUNTING) : vitals.allowHunting(); }
    @Override public int foodValue(ItemStack stack) { return KrandalDiet.hunger(stack); }

    @Override public void requestHunting(Player player, boolean allow) {
        if (level().isClientSide || !owned() || !isOwnedBy(player)) return;
        if (!(player.containerMenu instanceof CreatureProfileMenu menu) || menu.creature != this) return;
        vitals.allowHunting(allow);
        if (!allow) behaviour.forgetTarget();
        entityData.set(HUNTING, allow);
    }

    private final dev.zsskayr.merlins_inferno.entity.MealMend mealMend = new dev.zsskayr.merlins_inferno.entity.MealMend();

    /** Starts the healing of a Prime Cut. */
    public void mend(float share) { mealMend.start(this, share); }

    /** Server: its owner offers it one piece. It eats (and the caller takes the piece) or turns it down, full and unhurt. */
    public boolean offerFood(ItemStack stack) { return offerFood(stack, null); }
    /** {@code friend}: another player who feeds it as it lies fallen, or null for its owner. The bond is its owner's alone. */
    boolean offerFood(ItemStack stack, Player friend) {
        int food = KrandalDiet.hunger(stack);
        if (food <= 0 || !(level() instanceof ServerLevel server) || combat.busy()) return false;
        float share = dev.zsskayr.merlins_inferno.entity.MealMend.share(stack);
        if (down()) {
            behaviour.eats(food, share);
            if (friend != null) company.saved(friend);
            else {
                together().cared();
                lives(CreatureBond.Experience.CARE, RESCUE);
            }
            felt(Temperament.Scale.COMPANIONSHIP, 6);
            felt(Temperament.Scale.COURAGE, 3);
            rise();
        } else if (!behaviour.care(food, share)) return false;
        if (!acting() && !helpless()) play(KrandalClip.FEED);
        else playSound(ModSounds.KRANDAL_CHEW.get(), 1, getVoicePitch());
        server.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight() + .4, getZ(), 4, .8, .2, .8, 0);
        return true;
    }

    @Override public void feedFromCursor(Player player) {
        if (level().isClientSide || !owned() || !isOwnedBy(player)) return;
        if (!(player.containerMenu instanceof CreatureProfileMenu menu) || menu.creature != this) return;
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty() || !offerFood(carried)) return;
        if (!player.hasInfiniteMaterials()) carried.shrink(1);
        menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        menu.broadcastChanges();
    }

    /** Hunger burns with what it is doing; health comes back slowly, fastest in the Soul Lava it was born in. */
    private void liveVitals() {
        if (down()) return;
        boolean fighting = combat.busy() || behaviour.fighting() || hurtTime > 0;
        double speed = Math.abs(locomotion.pace());
        var activity = combat.rolling() ? HydeVitals.Activity.CHARGE : fighting ? HydeVitals.Activity.COMBAT
                : mood().lying() || taming.yielding() ? HydeVitals.Activity.REST : speed < .02 ? HydeVitals.Activity.IDLE
                : locomotion.hard() ? HydeVitals.Activity.SPRINT : HydeVitals.Activity.WALK;
        var ground = !isInLava() ? HydeVitals.Ground.NORMAL
                : getFluidTypeHeight(dev.zsskayr.merlins_inferno.registry.ModFluids.SOUL_LAVA_TYPE.get()) > 0
                ? HydeVitals.Ground.SOUL_LAVA : HydeVitals.Ground.LAVA;
        int heal = taming.duelling() ? 0 : vitals.tick(activity, ground, getHealth(), getMaxHealth(), 1);
        if (heal > 0) heal(heal);
        entityData.set(HUNGER, (byte) Math.round(vitals.hunger()));
        entityData.set(HUNTING, vitals.allowHunting());
    }

    // ---- tack: a saddle, and one more place for a second saddle or a chest. It wears no armour.

    @Override public boolean hasSaddle() { return !entityData.get(SADDLE).isEmpty(); }
    @Override public ItemStack getSaddleItem() { return entityData.get(SADDLE).copy(); }
    @Override public void setSaddleItem(ItemStack stack) {
        entityData.set(SADDLE, isSaddleItem(stack) ? stack.copyWithCount(1) : ItemStack.EMPTY);
    }
    @Override public boolean isSaddleItem(ItemStack stack) { return stack.is(ModItems.MONSTER_SADDLE.get()); }
    /** The other place is the body slot, which vanilla already saves, syncs and drops: a saddle or a chest goes in it. */
    @Override public boolean isBodyArmorItem(ItemStack stack) { return isSaddleItem(stack) || stack.is(Items.CHEST); }
    /** A second saddle: somebody else may ride behind. */
    public boolean pillion() { return isSaddleItem(getBodyArmorItem()); }
    /** A chest: it carries a pack of its own. */
    public boolean packed() { return getBodyArmorItem().is(Items.CHEST); }
    public SimpleContainer pack() { return pack; }
    @Override public boolean opensLoad() { return packed(); }
    @Override public void openLoad(Player player) { if (packed() && pack.stillValid(player)) openPack(player); }
    @Override public SimpleContainer loadContainer() { return pack; }
    @Override public int loadRows() { return packed() ? mostLoadRows() : 0; }
    @Override public int mostLoadRows() { return 3; }

    private void openPack(Player player) {
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, pack), getDisplayName()));
    }

    /** Whatever it carried falls where it is: when the chest comes off, and when it dies. */
    private void spillPack() {
        if (!pack.isEmpty()) Containers.dropContents(level(), this, pack);
    }

    @Override protected void dropEquipment() {
        super.dropEquipment();
        spillPack();
        if (hasSaddle()) {
            spawnAtLocation(getSaddleItem());
            setSaddleItem(ItemStack.EMPTY);
        }
    }
    @Override public int youthSeconds() { return (int) Math.ceil(Math.max(0, KrandalAge.Stage.YOUNG.fromDay - ageDays()) * 1200); }
    @Override public int armorYouthSeconds() { return youthSeconds(); }

    // ---- its owner's say

    @Override public boolean mayRide(Player player) { return player.isAlive() && !player.isSpectator() && isOwnedBy(player); }
    @Override public boolean canReceiveOrder(Player player) {
        return owned() && mayRide(player) && isAlive() && !down() && !isVehicle() && idle(player.getMainHandItem())
                && player.distanceToSqr(this) < 16 * 16 && inSight(player);
    }
    @Override public HydeBehaviour.Order activeOrder() {
        return level().isClientSide ? ORDERS[Mth.clamp(entityData.get(ACTIVE_ORDER), 0, ORDERS.length - 1)] : behaviour.order();
    }
    @Override public void receiveOrder(Player player, int choice) {
        HydeBehaviour.Order order = KrandalBehaviour.order(choice);
        if (level().isClientSide || order == null) return;
        // From the saddle the order is for the rest of the party, as it is on a Hyde.
        if (player instanceof ServerPlayer owner && rider() == player) {
            if (owned() && mayRide(player) && !down()) dev.zsskayr.merlins_inferno.entity.creature.Party.order(owner, this, order);
            return;
        }
        if (canReceiveOrder(player) && !company.declines(player, order)) command(order, player);
    }
    @Override public void openCustomInventoryScreen(Player player) {
        if (player instanceof ServerPlayer owner && player.getVehicle() == this && mayRide(player) && isAlive()) openProfile(owner);
    }
    @Override public void openProfile(ServerPlayer owner) {
        if (owner.containerMenu != owner.inventoryMenu) return;
        owner.openMenu(new SimpleMenuProvider((id, inv, p) -> new CreatureProfileMenu(id, inv, this), getDisplayName()), buf -> {
            buf.writeVarInt(getId());
            buf.writeUUID(getUUID());
        });
    }
    @Override public void acceptInput(Player sender, HydeLocomotion.Intent intent, int flags) {
        if (level().isClientSide || rider() != sender || !mayRide(sender) || !isAlive() || helpless()) return;
        inputs.offer(intent, flags, level().getGameTime());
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
        boolean changesHands = owned() && owner != null;
        ejectPassengers();
        taming.forget();
        setTame(owner != null, false);
        setOwnerUUID(owner);
        if (owner == null) bond.clear();
        else bond.begin(owner);
        if (changesHands) bond.set(trust);
        setTarget(null);
        forgetHome();
        if (owner == null) note.forget();
        behaviour.leavePack();
        behaviour.tamed();
        entityData.set(MOOD, (byte) KrandalMood.NEUTRAL.ordinal());
        setPersistenceRequired();
    }
    @Override public void setOrder(HydeBehaviour.Order order) {
        if (level().isClientSide || down() || !order.available(bond.friendship())) return;
        behaviour.leavePack();
        behaviour.obey(order);
        note.used();
    }

    @Override public boolean inPack() { return behaviour.inPack(); }
    @Override public KrandalEntity packLeader() { return behaviour.packLeader(); }
    @Override public void takeLead() { behaviour.takeLead(); }
    @Override public void partyOrder(HydeBehaviour.Order order, dev.zsskayr.merlins_inferno.entity.creature.CreatureMount leader) {
        if (leader instanceof KrandalEntity head) behaviour.packCommand(order, head);
        else setOrder(order);
    }

    // ---- called from afar

    @Override public String callCoat() { return dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.KRANDAL.coat(coat().cloth()); }
    // ---- among the others

    @Override public void spirited(double spirit) {
        super.spirited(spirit);
        if (!level().isClientSide) effort.initialize(new KrandalTuning(tuning().sheet(), getAttributeBaseValue(Attributes.SCALE), spirit));
    }
    @Override public KrandalTogether together() { return behaviour.together(); }
    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        behaviour.together().tell(player);
    }
    /** Nothing it does can wait for it to be steady on its feet again. */
    boolean staggers() { return stagger > 0; }
    /** It is held like that at once, without what leads there. */
    void bears(KrandalMood next) { if (mood() != next) entityData.set(MOOD, (byte) next.ordinal()); }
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
        var part = to == null ? null : dev.zsskayr.merlins_inferno.client.scene.Duets.part(this, 1);
        if (part == null) {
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
        motion.led(KrandalBreed.clip(KrandalBreed.KRANDAL.plays(part.move(), ageDays())), part.shut(true), part.shut(false));
    }
    /** Server: a tick of it. */
    private void led() {
        behaviour.together().walk();
        locomotion.reset(getYRot());
        medium = behaviour.together().medium();
        bed = false;
        side = 0;
        yBodyRot = yHeadRot = getYRot();
        entityData.set(MEDIUM, (byte) medium.ordinal());
        entityData.set(BED, false);
        entityData.set(PACE, Math.round(behaviour.together().pace() * 200) / 200F);
        entityData.set(LIFT, 0F);
        effort.tick(medium == Medium.LAND, false, false, 0, false);
        calculateEntityAnimation(false);
    }
    @Override public boolean mayQuarrel() { return !tadpole() && medium() != Medium.AIR && !helpless() && !acting() && !combat.busy(); }
    @Override public void growlsAt(CreatureMount other) { play(KrandalClip.GROWL); }
    @Override public void setsOn(CreatureMount other) { behaviour.setsOn(other); }
    @Override public void letsBe() {
        combat.cancel();
        behaviour.forgetTarget();
    }
    @Override public void backs(LivingEntity against) { behaviour.backs(against); }

    @Override public void command(HydeBehaviour.Order order, Player by) {
        behaviour.command(order, by);
        note.used();
    }
    @Override public void summon() { behaviour.summon(); }
    @Override public boolean coming() { return behaviour.coming(); }
    @Override public boolean roamsWithOwner() { return behaviour.roamsWithOwner(); }
    @Override protected void homeward() { behaviour.homeward(); }
    @Override public boolean homing() { return behaviour.homing(); }
    @Override public void joined() { behaviour.joined(); }
    /** It lives in lava: lying still in it is as good as on the ground. */
    @Override public boolean settled() { return isAlive() && !helpless() && !isVehicle() && medium() != Medium.AIR && groundSpeed() < .02; }
    @Override public void stand(double x, double y, double z) {
        combat.cancel();
        inputs.clear();
        locomotion.reset(getYRot());
        setDeltaMovement(Vec3.ZERO);
        moveTo(x, y, z, getYRot(), 0);
        placeParts();
    }
    public void setFemale(boolean female) { if (!level().isClientSide) entityData.set(FEMALE, female); }
    public long ageTicks() { return level().isClientSide ? entityData.get(AGE) * DAY / 100 : lived; }
    /** A new age at once. The larger body waits for room, as when it grows by itself; no plates are shed for it. */
    public void setAge(long ticks) {
        if (level().isClientSide) return;
        lived = Math.clamp(ticks, 0, KrandalAge.OLDEST * KrandalAge.DAY);
        moulted = KrandalAge.Stage.of(lived / (double) DAY).ordinal();
        grow(false);
        tellAge();
    }

    /** The Soul of Serving: one stage up, as it does for the Hyde. */
    public boolean advanceCreativeBond(Player player) {
        if (level().isClientSide || player.level() != level() || !isAlive() || isVehicle() || !player.isCreative()
                || !mayRide(player) || !bond.advance()) return false;
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        return true;
    }

    /** It is theirs: the end of the third round, or an operator's shortcut. The bond starts where the Hyde's does. */
    public boolean bind(Player owner) {
        if (level().isClientSide || owned() || !isAlive() || !owner.isAlive() || owner.isSpectator()) return false;
        taming.forget();
        setOwnerUUID(owner.getUUID());
        setTame(true, false);
        bond.begin(owner.getUUID());
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        setHealth(Math.max(getHealth(), getMaxHealth() * TAMED_HEALTH));
        removeAllHarm();
        behaviour.tamed();
        setTarget(null);
        setPersistenceRequired();
        entityData.set(MOOD, (byte) KrandalMood.TAMED.ordinal());
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight() + .5,
                getZ(), 12, 1.6, .4, 1.6, 0);
        if (owner instanceof ServerPlayer player) net.minecraft.advancements.CriteriaTriggers.TAME_ANIMAL.trigger(player, this);
        KrandalBehaviour.tell(owner, "tamed");
        return true;
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isAlive() || player.isSpectator() || !player.isAlive()) return InteractionResult.PASS;
        if (owned() && down()) {
            // Food and nothing else gets it up, from whoever is there to give it.
            if (level().isClientSide) return InteractionResult.SUCCESS;
            if (offerFood(stack, isOwnedBy(player) ? null : player)) stack.consume(1, player);
            else KrandalBehaviour.tell(player, "fallen");
            return InteractionResult.SUCCESS;
        }
        if (isVehicle()) {
            // The second saddle is for whoever its rider lets near: an empty hand climbs on behind.
            if (getPassengers().size() != 1 || !pillion() || player.isPassenger() || !stack.isEmpty()) return InteractionResult.PASS;
            if (!level().isClientSide && !player.startRiding(this)) return InteractionResult.FAIL;
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!owned()) {
            // Only a beaten one takes anything, and only from the one who beat it.
            if (!taming.yielding() || stack.isEmpty()) return InteractionResult.PASS;
            if (!level().isClientSide) offered(player, stack);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!mayRide(player)) return InteractionResult.PASS;
        if (plucks(player, hand)) return InteractionResult.sidedSuccess(level().isClientSide);
        if (stack.is(ModItems.KRANDAL_KIBBLE.get())) {
            if (!level().isClientSide) feedKibble(player, stack);
        } else if (KrandalDiet.hunger(stack) > 0) {
            if (!level().isClientSide && offerFood(stack)) stack.consume(1, player);
        } else if (isSaddleItem(stack) && (!hasSaddle() || getBodyArmorItem().isEmpty())) {
            if (!rideable()) {
                if (!level().isClientSide) KrandalBehaviour.tell(player, "mature");
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            if (!level().isClientSide) {
                if (!hasSaddle()) setSaddleItem(stack);
                else setBodyArmorItem(stack.copyWithCount(1));
                stack.consume(1, player);
                playSound(SoundEvents.HORSE_SADDLE, .75F, .8F);
            }
        } else if (stack.is(Items.CHEST) && getBodyArmorItem().isEmpty()) {
            if (!level().isClientSide) {
                setBodyArmorItem(stack.copyWithCount(1));
                stack.consume(1, player);
                playSound(SoundEvents.DONKEY_CHEST, .9F, .8F);
            }
        } else if (player.isSecondaryUseActive()) {
            // Crouching opens what it carries.
            if (!packed()) return InteractionResult.PASS;
            if (!level().isClientSide) openPack(player);
        } else if (!level().isClientSide) {
            if (!rideable()) {
                KrandalBehaviour.tell(player, "mature");
                return InteractionResult.FAIL;
            }
            if (combat.busy() || stagger > 0 || helpless()) return InteractionResult.FAIL;
            inputs.clear();
            behaviour.forgetTarget();
            entityData.set(MOOD, (byte) KrandalMood.NEUTRAL.ordinal());
            if (!player.startRiding(this)) return InteractionResult.FAIL;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // ---- taming by submission

    private void offered(Player player, ItemStack stack) {
        KrandalTaming.Refusal refusal = taming.offer(player.getUUID(), KrandalDiet.hunger(stack) > 0, Math.sqrt(distanceToSqr(player)) - 5);
        if (refusal == null) {
            stack.consume(1, player);
            vitals.feed(KrandalDiet.hunger(stack) + 20);
            if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.2, getZ(), 8, 1, .3, 1, .01);
            return;
        }
        switch (refusal) {
            case NOT_CHALLENGER -> KrandalBehaviour.tell(player, "not_yours");
            case NOT_FOOD -> KrandalBehaviour.tell(player, "not_food");
            case TOO_FAR -> KrandalBehaviour.tell(player, "closer");
            default -> { }
        }
    }

    private boolean challengerNear() {
        UUID id = taming.challenger();
        Player player = id == null ? null : level().getPlayerByUUID(id);
        return player != null && player.isAlive() && !player.isSpectator() && player.distanceToSqr(this) <= CHALLENGER_RANGE * CHALLENGER_RANGE;
    }

    private void tickTaming() {
        if (owned()) return;
        if (!taming.duelling() && !taming.yielding()) return;
        UUID challenger = taming.challenger();
        Player player = challenger == null ? null : level().getPlayerByUUID(challenger);
        KrandalTaming.Event event = taming.tick(challengerNear());
        switch (event) {
            case FED -> {
                // The meal of rounds one and two gives part of its strength back; the third it does not need.
                if (taming.phase() == KrandalTaming.Phase.RECOVER)
                    setHealth(Math.max(getHealth(), getMaxHealth() * KrandalTaming.recovery(taming.rounds() + 1)));
            }
            case RESUMED -> {
                entityData.set(MOOD, (byte) KrandalMood.NEUTRAL.ordinal());
                if (player != null) {
                    KrandalBehaviour.tell(player, "round", taming.rounds(), TAMING_CYCLES);
                    behaviour.provoke(player);
                }
            }
            case ABANDONED -> {
                entityData.set(MOOD, (byte) KrandalMood.NEUTRAL.ordinal());
                setHealth(Math.max(getHealth(), getMaxHealth() * RESET_HEALTH));
                if (player != null) {
                    KrandalBehaviour.tell(player, "lost");
                    if (player.isAlive() && player.distanceToSqr(this) < 24 * 24) behaviour.provoke(player);
                }
            }
            case TAMED -> {
                taming.forget();
                if (player == null || !bind(player)) entityData.set(MOOD, (byte) KrandalMood.NEUTRAL.ordinal());
            }
            default -> { }
        }
        KrandalTaming.Phase phase = taming.phase();
        if (phase != shownPhase) {
            shownPhase = phase;
            if (phase == KrandalTaming.Phase.WAIT) {
                // Down and waiting: the loop is its bearing, not an action.
                entityData.set(ACTION, 0);
                actionLeft = 0;
            } else if (phase.clip != null) play(phase.clip);
        }
        if (taming.yielding()) {
            removeAllHarm();
            if (taming.waiting() && player != null && tickCount % 60 == 0) KrandalBehaviour.tell(player, "yields", taming.rounds() + 1, TAMING_CYCLES);
        }
    }

    /** It gives up the fight: nothing in flight or still burning may finish it or break the sequence. */
    private void surrender() {
        combat.cancel();
        behaviour.forgetTarget();
        setTarget(null);
        stagger = 0;
        entityData.set(MOOD, (byte) KrandalMood.SUBMIT.ordinal());
        removeAllHarm();
        shownPhase = taming.phase();
        play(KrandalClip.SUBMIT_ENTER);
    }

    private void removeAllHarm() {
        clearFire();
        if (getActiveEffects().isEmpty()) return;
        List<MobEffectInstance> harmful = new ArrayList<>();
        for (MobEffectInstance effect : getActiveEffects())
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) harmful.add(effect);
        for (MobEffectInstance effect : harmful) removeEffect(effect.getEffect());
    }

    // ---- being hurt

    @Override public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypes.FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN)) return true;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.isInvulnerableTo(source);
        // From the moment it yields until it is back in the fight nothing reaches it, whoever swings.
        if (taming.yielding() || helpless()) return true;
        return fromOwner(source.getEntity()) || fromOwner(source.getDirectEntity()) || super.isInvulnerableTo(source);
    }
    private boolean fromOwner(Entity entity) { return entity instanceof Player player && owned() && isOwnedBy(player); }

    @Override protected void actuallyHurt(DamageSource source, float amount) {
        float before = getHealth();
        super.actuallyHurt(source, amount);
        if (level().isClientSide) return;
        float dealt = before - getHealth();
        if (dealt <= 0) return;
        vitals.combat();
        boolean yielded = false;
        if (!owned()) {
            Entity by = source.getEntity();
            taming.struck(by instanceof Player player ? player.getUUID() : null, dealt);
            float max = getMaxHealth();
            if (getHealth() <= KrandalTaming.threshold(max) && taming.victor() != null) {
                // The blow that would have gone further stops here: it is beaten, not killed.
                setHealth(Math.max(getHealth(), KrandalTaming.floor(max)));
            }
            if (taming.wounded(getHealth(), max) == KrandalTaming.Event.YIELDED) {
                surrender();
                yielded = true;
            }
        }
        if (yielded || isDeadOrDying()) return;
        if (source.getEntity() instanceof LivingEntity attacker) behaviour.wounded(attacker);
        // A heavy blow breaks what it was doing and lets go of what it held; a light one only shows.
        Vec3 from = source.getSourcePosition();
        boolean left = from != null && bearing(from) < 0;
        if (dealt > getMaxHealth() * .1F && !combat.rolling()) {
            combat.cancel();
            stagger = KrandalClip.HURT_HEAVY_LEFT.ticks;
            play(left ? KrandalClip.HURT_HEAVY_LEFT : KrandalClip.HURT_HEAVY_RIGHT);
        } else if (!acting() && !combat.busy()) play(left ? KrandalClip.HURT_LEFT : KrandalClip.HURT_RIGHT);
    }

    /** Degrees from the way it faces to a point, positive to its right. */
    private float bearing(Vec3 point) {
        return Mth.wrapDegrees((float) (Mth.atan2(point.z - getZ(), point.x - getX()) * Mth.RAD_TO_DEG) - 90 - getYRot());
    }

    /** A blow of its own landed. */
    void landed(LivingEntity victim) {
        vitals.combat();
        if (!victim.isAlive()) behaviour.killed(victim);
    }

    /** The roll is over; one that found something, under a rider, is practice shared. */
    void rolled(boolean hit) {
        if (hit && rider() != null) behaviour.share(CreatureBond.Experience.TRAIN);
    }

    /** A blow that throws the body forward, and for the ambush upward out of the lava. */
    void lunge(double pace, boolean up) {
        if (medium == Medium.LAND) pace = Math.min(pace, .32);
        locomotion.pace(Math.max(locomotion.pace(), pace));
        if (up && medium.lava()) {
            locomotion.lift(BREACH_LIFT * tuning().breach());
            leaping = true;
        }
    }

    /** Left far behind, it shoots after. */
    void dart() { if (locomotion.burst(medium)) play(KrandalClip.UNDERWATER_BURST); }

    /** Rolling on the spot it works its way sideways; driven forward, the roll goes where it is headed. */
    void rollDrift(boolean left) { if (Math.abs(locomotion.pace()) < SWIM_SLOW) side = left ? -ROLL_DRIFT : ROLL_DRIFT; }

    // ---- fallen: one that is somebody's does not die at once. It lies on its back where it fell, or floats so in the lava, until it is fed or is not. As the Hyde.

    /** Server: ticks it still has; and those until it is itself again, in which nothing touches it. */
    private int lies, rises;
    @Override public boolean down() { return level().isClientSide ? entityData.get(DOWN) : lies > 0; }
    /** It lies there, or is still getting up: it has neither reins nor a will of its own. */
    boolean helpless() { return down() || rises > 0; }

    @Override public void die(DamageSource source) {
        if (!level().isClientSide && !dead) {
            if (owned() && !down() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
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
        combat.cancel();
        behaviour.fell();
        inputs.clear();
        going = sport = leaping = sprintWasDown = false;
        actionLeft = stagger = 0;
        entityData.set(ACTION, 0);
        entityData.set(MOOD, (byte) KrandalMood.NEUTRAL.ordinal());
        lies = dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.LIES;
        rises = 0;
        shore = null;
        entityData.set(DOWN, true);
        setHealth(1);
        removeAllHarm();
        setTarget(null);
        for (Mob hunter : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(48), one -> one.getTarget() == this)) hunter.setTarget(null);
        note.used();
        dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.fallen(this, lies);
    }
    /** Every tick it lies there. Nothing is taken off its time while its owner is not in the game to come. */
    private void lie() {
        setTarget(null);
        // Its riders stay on its back while there is only lava beside it, and are set down at the first dry ground.
        if (isVehicle() && medium != Medium.AIR && (!isInLava() || tickCount % 10 == 0 && getFirstPassenger() instanceof LivingEntity one && dry(one) != null)) ejectPassengers();
        if (owned() && ((ServerLevel) level()).getServer().getPlayerList().getPlayer(getOwnerUUID()) == null) return;
        if (tickCount % 10 == 0) dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.light(this);
        if (tickCount % 20 == 0) dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.fallen(this, lies);
        // The last of it is its death's, which has to find it still down.
        if (lies > 1) lies--;
        else super.hurt(damageSources().genericKill(), Float.MAX_VALUE);
    }
    private void rise() {
        lies = 0;
        rises = KrandalMotion.RISES;
        entityData.set(DOWN, false);
        setHealth(Math.max(getHealth(), getMaxHealth() * dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.SAVED));
        behaviour.joined();
        note.used();
        dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.risen(this);
    }
    @Override public boolean canBeSeenAsEnemy() { return !down() && super.canBeSeenAsEnemy(); }

    /** The bank nearest to it as it drifts, or null with none in reach. */
    private Vec3 shore;
    /** The lava carries it to the bank, where somebody can get at it: blocks a tick, along the surface. */
    private Vec3 drift() {
        if (tickCount % 40 == 0 || shore == null && tickCount % 10 == 0) shore = shore();
        if (shore == null) return Vec3.ZERO;
        Vec3 way = shore.subtract(position()).multiply(1, 0, 1);
        return way.length() < getBbWidth() / 2 + 1 ? Vec3.ZERO : way.normalize().scale(DRIFT);
    }
    private Vec3 shore() {
        int top = Mth.floor(surface);
        for (int out = 1; out <= DRIFT_REACH; out++) for (int i = 0, around = Math.min(24, 8 + out); i < around; i++) {
            double turn = Math.PI * 2 * i / around;
            BlockPos at = BlockPos.containing(getX() + Math.cos(turn) * out, top, getZ() + Math.sin(turn) * out);
            if (!level().isLoaded(at)) continue;
            for (int up = 0; up <= 2; up++) if (stands(at.above(up))) return Vec3.atBottomCenterOf(at.above(up));
        }
        return null;
    }
    /** Dry ground with room over it. */
    private boolean stands(BlockPos at) {
        return level().getFluidState(at).isEmpty() && !level().getBlockState(at).blocksMotion()
                && level().getBlockState(at.below()).isFaceSturdy(level(), at.below(), Direction.UP);
    }

    @Override protected void tickDeath() {
        if (deathTime == 0 && !level().isClientSide) {
            combat.cancel();
            ejectPassengers();
        }
        if (++deathTime >= DEATH_TICKS && !level().isClientSide && !isRemoved()) {
            level().broadcastEntityEvent(this, EntityEvent.POOF);
            remove(RemovalReason.KILLED);
        }
    }

    // ---- riding

    // As with the Hyde, no vanilla controlling passenger: the validated intent channel is the only control path.
    @Override public LivingEntity getControllingPassenger() { return null; }
    @Override public boolean isControlledByLocalInstance() { return !level().isClientSide; }
    @Override protected boolean canAddPassenger(Entity passenger) {
        if (!(passenger instanceof Player player) || !rideable() || helpless()) return false;
        return isVehicle() ? getPassengers().size() == 1 && pillion() : mayRide(player);
    }
    @Override protected void removePassenger(Entity passenger) {
        boolean steering = getFirstPassenger() == passenger;
        super.removePassenger(passenger);
        if (!steering) return;
        inputs.clear();
        sprintWasDown = false;
        if (!level().isClientSide) combat.cancel();
    }
    /** Whether this passenger is the one behind, on the second saddle. */
    public boolean behind(Entity passenger) { return getPassengers().indexOf(passenger) > 0; }
    @Override public Vec3 getPassengerRidingPosition(Entity passenger) {
        Vec3 seat = behind(passenger) ? new Vec3(0, PILLION_HEIGHT, -PILLION_BACK) : new Vec3(0, SEAT_HEIGHT, SEAT_AHEAD);
        // Tipped up or down, the seat goes round with the body: the rider is where the neck is, on both sides.
        return position().add(seat.scale(getScale()).yRot(-getYRot() * Mth.DEG_TO_RAD)).add(seatShift(passenger));
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 dry = dry(passenger);
        return dry != null ? dry : super.getDismountLocationForPassenger(passenger);
    }
    /** Dry ground beside it, as far out as it takes to find some beside a body this size; null when there is none. */
    private Vec3 dry(LivingEntity passenger) {
        for (double out : new double[]{2.2, 3.4, 4.8}) for (int i = 0; i < 8; i++) {
            Vec3 offset = new Vec3(out, 0, 0).yRot((getYRot() + i * 45) * Mth.DEG_TO_RAD);
            for (int dy = 3; dy >= -1; dy--) {
                Vec3 target = new Vec3(getX() + offset.x, Math.floor(getY()) + dy, getZ() + offset.z);
                BlockPos at = BlockPos.containing(target), floor = at.below();
                if (level().getFluidState(at).isEmpty() && level().getBlockState(floor).isFaceSturdy(level(), floor, Direction.UP)
                        && level().noCollision(passenger, passenger.getBoundingBox().move(target.subtract(passenger.position())))) return target;
            }
        }
        return null;
    }

    /** Whoever rides it goes where it goes, under the Soul Lava too. */
    private void shelter(Player rider) {
        rider.clearFire();
        rider.resetFallDistance();
        if (tickCount % 20 == 0) rider.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, false));
    }

    // ---- one tick

    @Override public void tick() {
        if (!level().isClientSide && isAlive()) {
            if (note.leftBehind()) {
                discard();
                return;
            }
            if (tickCount % 20 == 0) note.keep();
            serverTick();
        }
        super.tick();
        if (level().isClientSide) onStage();
        placeParts();
        if (level().isClientSide) clientTick();
    }

    private void serverTick() {
        Player rider = rider();
        if (isVehicle() && (rider == null || !mayRide(rider))) {
            ejectPassengers();
            rider = null;
        }
        for (Entity passenger : getPassengers()) if (passenger instanceof Player carried) shelter(carried);
        // Round and round: kept up too long, it turns the stomach of anyone not yet used to it.
        spun = combat.rolling() && isVehicle() ? spun + 1 : sport ? spun : Math.max(0, spun - 2);
        int queasy = queasyAfter(friendship().ordinal());
        if (queasy >= 0 && spun >= queasy && combat.rolling() && tickCount % 10 == 0)
            for (Entity passenger : getPassengers()) if (passenger instanceof Player carried)
                carried.addEffect(new MobEffectInstance(MobEffects.CONFUSION, ROLL_NAUSEA, 0, true, false, true));
        if (getPassengers().size() > 1 && !pillion()) getPassengers().get(1).stopRiding();
        if (!packed()) spillPack();
        effort.pushable(rider != null && friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal());
        lived++;
        shed();
        if (actionLeft > 0 && --actionLeft == 0 && !taming.yielding()) entityData.set(ACTION, 0);
        if (stagger > 0) stagger--;
        if (down()) lie();
        else if (rises > 0) rises--;
        if (!isAlive()) return;
        tickTaming();
        combat.tick();
        if (!isNoAi()) behaviour.tick();
        float due = effort.collect();
        if (due > 0 && getHealth() > due + 1) setHealth(getHealth() - due);
        if (tickCount % 20 == 0) liveVitals();
        settles();
        mealMend.tick(this);
        clearFire();
        resetFallDistance();
        entityData.set(RESERVE, effort.reserve() / 10);
        entityData.set(MAX_RESERVE, effort.capacity() / 10);
        entityData.set(WINDED, effort.tired());
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        entityData.set(ACTIVE_ORDER, (byte) behaviour.order().ordinal());
        entityData.set(ROLL_REST, combat.rolling() ? (byte) -1 : (byte) Math.round(combat.rollRest() * 100));
        if ((tickCount + getId()) % 200 == 0) grow(false);
        if (tickCount % 100 == 0) tellAge();
    }

    /**
     * The ground under five places along it, in blocks above its own feet: snout, shoulders, hips, the root of the
     * tail and its end. On land the drawn body is laid to these instead of standing out stiff over a ledge. Drawing only.
     */
    public static final double[] GROUND_AT = {4.2, 2.2, -2.5, -5, -7.5};
    private final float[] groundNow = new float[GROUND_AT.length], groundWas = new float[GROUND_AT.length];
    private float groundShare, groundShareWas;
    public float ground(int place, float partial) {
        return (groundWas[place] + partial * (groundNow[place] - groundWas[place]))
                * (groundShareWas + partial * (groundShare - groundShareWas));
    }
    private float groundUnder(double ahead) {
        Vec3 at = local(ahead, 0);
        double reach = 3 + 4 * getScale();
        var pos = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(getY() + 2.5); y >= Mth.floor(getY() - reach); y--) {
            pos.set(Mth.floor(at.x), y, Mth.floor(at.z));
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (!shape.isEmpty()) return (float) (y + shape.max(Direction.Axis.Y) - getY());
        }
        return (float) -reach;
    }
    private boolean fromLava;
    private float pitchSpeed, lineWas, heaveNow, heaveWas, heaveSpeed;
    /** How far the view has been left above the animal, in blocks: low in a pull up, high tipping over. Drawing only. */
    public float heave(float partial) { return heaveWas + partial * (heaveNow - heaveWas); }
    private float pitchNow, pitchWas, pitchShare, bankNow, bankWas, rushNow, rushWas, swayNow, swayWas, swaySpeed;
    /** How far the view has swung to the animal's left, in blocks: out wide in a turn and back past the middle. Drawing only. */
    public float sway(float partial) { return swayWas + partial * (swayNow - swayWas); }
    /** The lean into a turn, in degrees, positive turning right. Drawing only. */
    public float bank(float partial) { return bankWas + partial * (bankNow - bankWas); }
    /** How hard it is going, 0 at rest and 1 at its fast swim, eased: what the view answers to. Drawing only. */
    public float rush(float partial) { return rushWas + partial * (rushNow - rushWas); }
    /** The line it is swimming, in radians, nose up positive: what the body is tipped to. Drawing only. */
    public float pitch(float partial) { return pitchWas + partial * (pitchNow - pitchWas); }

    private void clientTick() {
        pitchWas = pitchNow;
        bankWas = bankNow;
        rushWas = rushNow;
        swayWas = swayNow;
        heaveWas = heaveNow;
        groundShareWas = groundShare;
        boolean grounded = onGround() && (medium() == Medium.LAND || onBed());
        groundShare += .15F * ((grounded ? 1 : 0) - groundShare);
        if (groundShare < .01F) groundShare = 0;
        for (int i = 0; i < GROUND_AT.length; i++) {
            groundWas[i] = groundNow[i];
            if (grounded) groundNow[i] += .25F * (groundUnder(GROUND_AT[i]) - groundNow[i]);
        }
        // Only swimming free: on the ground, on the bed and in the air the clips hold the body.
        // And through the air out of the lava, where the arc of a leap is the line: up, over and down again.
        if (medium() != Medium.AIR) fromLava = medium().lava();
        boolean free = (medium().lava() && !onBed() || medium() == Medium.AIR && fromLava) && !isDeadOrDying() && !down();
        pitchShare += .2F * ((free ? 1 : 0) - pitchShare);
        double pace = Math.abs(entityData.get(PACE)), lift = entityData.get(LIFT);
        // The line it is really on: the way ahead is what the climb leaves of the pace, down to none at all.
        double ahead = Math.max(Math.sqrt(Math.max(0, pace * pace - lift * lift)), .3 - pace);
        float line = Math.abs(lift) < .03 ? 0 : (float) Mth.clamp(Math.atan2(lift, ahead), -Mth.HALF_PI, Mth.HALF_PI);
        float going = (float) Mth.clamp(pace / SWIM_FAST, 0, 1.5);
        float lean = Mth.wrapDegrees(getYRot() - yRotO) * (BANK_SLOW + (BANK_FAST - BANK_SLOW) * Math.min(1, going));
        bankNow += BANK_EASE * (Mth.clamp(lean, -BANK_MOST, BANK_MOST) * pitchShare - bankNow);
        if (!free && Math.abs(bankNow) < .2F) bankNow = 0;
        float pull = (float) Mth.clamp(pace / SWIM_FAST, 0, 1.8);
        float rush = pull <= 1 ? pull * RUSH_CRUISE : RUSH_CRUISE + (pull - 1) * RUSH_PAST;
        // Quicker out than back: the surge is felt at once, and lets go slowly.
        rushNow += (rush > rushNow ? .16F : .07F) * ((free ? rush : 0) - rushNow);
        // Turning right throws the view out to the left, and the other way; a loose spring brings it back and over.
        float wide = Mth.clamp(Mth.wrapDegrees(getYRot() - yRotO) * SWAY * Math.min(1.2F, going), -SWAY_MOST, SWAY_MOST) * pitchShare;
        swaySpeed += SWAY_SPRING * (wide - swayNow) - SWAY_DAMP * swaySpeed;
        swayNow += swaySpeed;
        float tall = Mth.clamp(-(line - lineWas) * Mth.RAD_TO_DEG * HEAVE * Math.min(1.2F, going), -HEAVE_MOST, HEAVE_MOST) * pitchShare;
        lineWas = line;
        heaveSpeed += SWAY_SPRING * (tall - heaveNow) - SWAY_DAMP * heaveSpeed;
        heaveNow += heaveSpeed;
        // The body has weight too: it swings to its line, a little past it, and settles.
        pitchSpeed += PITCH_SPRING * (line * pitchShare - pitchNow) - PITCH_DAMP * pitchSpeed;
        pitchNow = Mth.clamp(pitchNow + pitchSpeed, -Mth.HALF_PI, Mth.HALF_PI);
        // Out of the lava there is no line to hold: nothing is left over once it has eased out.
        if (!free && Math.abs(pitchNow) < .01F) pitchNow = 0;
        boolean heat = getFluidHeight(FluidTags.LAVA) > 0 || level().getFluidState(blockPosition().below()).is(FluidTags.LAVA);
        motion.age(ageDays(), female(), getScale());
        motion.fallen(down(), isVehicle());
        motion.tick(new KrandalMotion.Frame(medium(), entityData.get(PACE), entityData.get(LIFT),
                Mth.wrapDegrees(getYRot() - yRotO), getY() - yo, mood(), isDeadOrDying(), entityData.get(ACTION), heat, getId(), onBed()));
    }

    @Override protected float tickHeadTurn(float yRot, float animStep) {
        // One long spine: the body is where it heads, and the clips turn the head.
        yBodyRot = yHeadRot = getYRot();
        return animStep;
    }

    // ---- movement: the server's, whoever steers

    @Override public boolean isPushedByFluid(FluidType type) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean canDrownInFluidType(FluidType type) { return false; }
    @Override protected boolean isAffectedByFluids() { return false; }

    /** Where it is: on the ground, at the surface of a fluid deep enough to swim, well under it, or off both. */
    private Medium sense() {
        double lava = getFluidHeight(FluidTags.LAVA), water = getFluidHeight(FluidTags.WATER), fluid = Math.max(lava, water);
        inWaterNotLava = water > lava;
        // Both depths are the drawn animal's: a small one floats shallower than a grown one wades.
        if (fluid >= WADE_DEPTH * getScale()) {
            surface = surfaceAbove(getY() + fluid);
            airTicks = 0;
            if (leaping && locomotion.lift() <= 0) leaping = false;
            return surface - getY() > DEEP_BELOW * getScale() ? Medium.DEEP : Medium.SURFACE;
        }
        if (onGround() || fluid > 0) {
            airTicks = 0;
            leaping = false;
            return Medium.LAND;
        }
        // A step down a slope is still walking; a leap out of the lava is in the air at once.
        return leaping || medium == Medium.AIR || medium.lava() || ++airTicks > 4 ? Medium.AIR : Medium.LAND;
    }

    /** The top of the fluid over a point already known to be in it, looking no further than a trench is deep. */
    private double surfaceAbove(double from) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(getX()), Mth.floor(from - .01), Mth.floor(getZ()));
        for (int i = 0; i < 48; i++) {
            FluidState here = level().getFluidState(pos);
            if (here.isEmpty()) return pos.getY();
            FluidState above = level().getFluidState(pos.above());
            if (above.isEmpty()) return pos.getY() + here.getHeight(level(), pos);
            pos.move(Direction.UP);
        }
        return pos.getY();
    }

    /** The surface of the fluid in a column near a height, for its own wandering; the height itself when there is none. */
    public double surfaceY(BlockPos near) {
        BlockPos.MutableBlockPos pos = near.mutable();
        for (int i = 0; i < 8 && level().getFluidState(pos).isEmpty(); i++) pos.move(Direction.DOWN);
        if (level().getFluidState(pos).isEmpty()) return near.getY();
        for (int i = 0; i < 48 && !level().getFluidState(pos.above()).isEmpty(); i++) pos.move(Direction.UP);
        return pos.getY() + level().getFluidState(pos).getHeight(level(), pos);
    }

    /** Dry ground to climb onto, just ahead and no higher than it can heave itself. */
    private boolean bankAhead() {
        if (tadpole()) return false;
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        int base = Mth.floor(surface);
        for (double reach : new double[]{1.8, 2.6}) {
            int x = Mth.floor(getX() - Mth.sin(yaw) * reach), z = Mth.floor(getZ() + Mth.cos(yaw) * reach);
            for (int dy = 0; dy <= 2; dy++) {
                BlockPos at = new BlockPos(x, base + dy, z), floor = at.below();
                if (level().getFluidState(at).isEmpty() && !level().getBlockState(at).blocksMotion()
                        && level().getBlockState(floor).isFaceSturdy(level(), floor, Direction.UP)) return true;
            }
        }
        return false;
    }

    /** What is asked of the body this tick: a rider's keys, its own brain, or nothing. */
    private Drive steer() {
        long now = level().getGameTime();
        Player rider = rider();
        boolean held = taming.yielding() || stagger > 0 || isDeadOrDying() || helpless();
        if (rider != null && mayRide(rider)) {
            if (!held && medium.lava() && !onGround() && !inputs.fresh(now)) {
                // Its rider's hands are elsewhere: a menu, the inventory, its own profile. It carries on as it was
                // going, on the heading and at the depth it had, and nothing it was doing is taken from it.
                // Never past its breath while nobody is at the reins: that would be paid in health.
                if (sport) sport = medium.lava() && effort.reserve() > ROLL_BURN * 2 && effort.burn(ROLL_BURN * tuning().rollBurn());
                return new Drive(going ? 1 : 0, getYRot(), false, false, false, false, false, 0, sport);
            }
            var sample = inputs.poll(now, getYRot(), onGround() || medium.lava(), Math.abs(locomotion.pace()) < .02);
            var intent = sample.intent();
            if (held) return new Drive(0, getYRot(), false, false, true, false, false);
            // Swimming is being afloat: standing in the shallows with its feet down, it is walked as on land, key by key.
            boolean wading = onGround() && Math.max(getFluidHeight(FluidTags.LAVA), getFluidHeight(FluidTags.WATER)) < 1.1 * getScale();
            boolean lava = medium.lava() && !wading;
            // The camera is the heading; the side keys lean it, and alone they turn it on the spot.
            float heading = intent.yaw() - intent.strafe() * (intent.forward() != 0 ? 35 : 90);
            // On land the keys are a walker's: space is nothing, the sprint key runs. In lava it cruises by itself, the
            // jump key kicks it faster and the sprint key lifts it, as the walk key sinks it.
            boolean space = inputs.jumpHeld(now), sprint = intent.sprint(), kick = lava && space, rise = lava ? sprint : space;
            boolean charge = sample.charge() || inputs.chargeHeld(now);
            // On land it is walked as ever, key by key; what it was doing there is only what it carries into the lava.
            if (!lava) {
                sport = false;
                going = intent.forward() > 0;
            } else if (intent.forward() > 0 || kick) going = true;
            else if (intent.forward() < 0 || intent.brake() && Math.abs(locomotion.pace()) < .05) going = false;
            if (kick && !sprintWasDown && locomotion.pace() > SWIM * .7 && locomotion.burstReady() && !combat.busy()) {
                // The first hard kick of a run shows; nothing is thrown forward by it any more.
                locomotion.burstRested();
                play(KrandalClip.UNDERWATER_BURST);
            }
            sprintWasDown = kick;
            if (lava) {
                // Its sporting way of going: paid for once to begin and by the tick after, with a roll now and then.
                boolean was = sport;
                sport = charge && !effort.winded() && (was || effort.spend(tuning().rollCost()))
                        && effort.burn(ROLL_BURN * tuning().rollBurn());
                if (charge && !sport && !rollWasDown) KrandalBehaviour.tell(rider, effort.tired() ? "winded" : "roll_spent");
                if (!sport) sportRoll = 0;
                else {
                    going = true;
                    // The first at once; after it they come when they come, to either side, with no beat to them.
                    if (!combat.busy() && (sportRoll == 0 || random.nextInt(SPORT_ROLL_EVERY) == 0)
                            && combat.spin(intent.strafe() != 0 ? intent.strafe() > 0 : random.nextBoolean()))
                        sportRoll = 1;
                }
            } else if (sample.charge() && combat.rollReady()) {
                boolean left = intent.strafe() > 0 || intent.strafe() == 0 && (rollLeftNext = !rollLeftNext);
                // Told once a press, not for as long as the key is held.
                if (!combat.roll(left) && !rollWasDown) KrandalBehaviour.tell(rider, effort.tired() ? "winded" : "roll_spent");
            }
            rollWasDown = charge;
            // The view tips it up and down. Looking about freely it holds its depth and its heading: the view is
            // only a view then, wherever it is turned.
            if (inputs.freeLook(now)) tilt = 0;
            else {
                double look = -rider.getXRot(), past = Math.abs(look) - TILT_DEAD;
                tilt = past <= 0 ? 0 : (float) (Math.signum(look) * Math.min(1, past / (TILT_FULL - TILT_DEAD)));
            }
            if (medium == Medium.AIR) plunge = LEAP_DIVE;
            else if (plunge > 0) plunge--;
            if (medium == Medium.SURFACE && tilt < 0 && tilt > -SURFACE_DIVE && !intent.drift() && plunge == 0) tilt = 0;
            if (sample.bite() && combat.ready()) mountedAttack(intent.brake(), intent.drift(), rise);
            float forward = intent.forward();
            // In lava it goes on going: only the brake stops it, and from a stop a touch forward or a kick sets it off.
            if (lava && forward >= 0) forward = going ? 1 : 0;
            if (combat.busy() && !combat.rolling() && medium == Medium.LAND) forward = 0;
            return new Drive(forward, heading, lava ? kick && going : sprint, intent.drift() && !lava,
                    intent.brake() && (lava || !combat.busy()), rise && lava, intent.drift() && lava, lava ? tilt : 0, sport);
        }
        sprintWasDown = false;
        going = sport = false;
        if (held) return new Drive(0, getYRot(), false, false, true, false, false);
        Drive own = isNoAi() ? null : behaviour.drive();
        if (own == null) return Drive.idle(getYRot());
        if (combat.busy() && medium == Medium.LAND) return Drive.idle(getYRot());
        // No path finding on a body this long: held against something, it works its way round it.
        if (detourTicks > 0) {
            detourTicks--;
            return new Drive(own.forward(), own.heading() + 75 * detourSide, false, own.creep(), false, own.rise(), own.dive());
        }
        if (own.moving() && horizontalCollision && medium == Medium.LAND) {
            if (++blockedTicks > 40) {
                blockedTicks = 0;
                detourTicks = 30 + getRandom().nextInt(30);
                detourSide = getRandom().nextBoolean() ? 1 : -1;
            }
        } else if (blockedTicks > 0) blockedTicks--;
        return own;
    }

    /** A rider's click: the blow that fits what is in reach, where it is and which keys are held. */
    private void mountedAttack(boolean heavy, boolean sweep, boolean rising) {
        LivingEntity target = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity near : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(10, 5, 10), combat::fairGame)) {
            double d = near.distanceToSqr(local(3, 0));
            if (d < best) {
                best = d;
                target = near;
            }
        }
        double ahead = 6, aside = 0, reach = .3;
        boolean above = rising && medium == Medium.DEEP, small = false;
        if (target != null) {
            Vec3 to = target.position().subtract(position());
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            ahead = -Mth.sin(yaw) * to.x + Mth.cos(yaw) * to.z;
            aside = -Mth.cos(yaw) * to.x - Mth.sin(yaw) * to.z;
            reach = target.getBbWidth() / 2;
            above |= medium == Medium.DEEP && target.getY() > getY() + 1.5;
            small = target.getBbWidth() <= SEIZE_MAX_WIDTH && target.getMaxHealth() <= SEIZE_MAX_HEALTH;
        }
        var situation = new KrandalAttack.Situation(ahead, aside, reach, medium, above, small, 0, effort.share(),
                getHealth() / getMaxHealth(), personality(), combat.seizeReady(), 0);
        boolean fast = locomotion.pace() > WALK * 1.6;
        combat.begin(KrandalAttack.mounted(situation, target != null, heavy, sweep, fast));
    }

    @Override public void travel(Vec3 input) {
        if (level().isClientSide) {
            calculateEntityAnimation(false);
            return;
        }
        if (behaviour.together().leads()) {
            led();
            return;
        }
        medium = sense();
        Drive drive = steer();
        KrandalTuning tuning = tuning();
        // On the bed of the lava it walks. Its own wanderings keep to the bed while they do not climb or hurry; a rider
        // has it walk by holding it down, or by standing it there.
        boolean pressed = rider() == null || drive.dive() || drive.forward() == 0 || drive.tilt() < -.3F;
        bed = medium.lava() && pressed && !drive.rise() && drive.tilt() <= .15F && !drive.sprint() && !leaping
                && !combat.rolling() && !sport && !isDeadOrDying() && !down() && locomotion.lift() <= .02
                && !level().noCollision(this, getBoundingBox().move(0, -BED_REACH, 0));
        locomotion.step(drive, medium, tuning, effort.winded(), (inWaterNotLava ? WATER_PACE : 1) * (bed ? BED_PACE : 1));
        if (locomotion.snapStarted() != 0 && !combat.busy())
            play(locomotion.snapStarted() < 0 ? KrandalClip.SNAP_TURN_LEFT : KrandalClip.SNAP_TURN_RIGHT);
        boolean ridden = rider() != null;
        double cap = behaviour.paceCap();
        if (!ridden && cap > 0 && medium.lava() && locomotion.pace() > cap) locomotion.pace(cap);
        if (locomotion.breached()) {
            leaping = true;
            // Ridden, a leap is only its own swimming carried out into the air: no set piece is played over it.
            if (!combat.busy() && !ridden) play(KrandalClip.BREACH);
        }
        double fluid = inWaterNotLava ? WATER_PACE : 1, now = locomotion.pace();
        if (ridden && medium.lava() && !drive.brake() && !bed) {
            // Kicking takes it past the fast swim towards the burst, for as long as there is breath for it.
            double top = 0;
            if (drive.sprint() && !effort.winded() && now >= SWIM_FAST * tuning.speed() * fluid * .9 && effort.burn(KICK_BURN))
                top = BURST * tuning.speed() * fluid * (sport ? SPORT_KICK : 1);
            // Its sporting way of going drives it on by itself, past its fast swim.
            if (sport) top = Math.max(top, SWIM_FAST * tuning.speed() * fluid * ROLL_BOOST);
            if (now < top) locomotion.pace(Math.min(top, Math.max(now, 0) + (sport ? ROLL_SURGE : KICK_SURGE)));
            // Back into the lava out of a leap, it comes away with a little more than it went in with.
            if (sport && wasAir) locomotion.pace(locomotion.pace() * 1.08);
        } else if (ridden && combat.rolling() && medium == Medium.LAND && !drive.brake()) {
            double top = LAND_SPRINT * tuning.landPace() * tuning.speed() * ROLL_BOOST;
            if (now < top) locomotion.pace(Math.min(top, Math.max(now, 0) + LAND_ROLL_SURGE));
        } else if (medium == Medium.LAND && now > LAND_SPRINT * 1.6) {
            // Come down on dry ground out of a leap, it ploughs to a walk instead of sliding on at a swimmer's pace.
            locomotion.pace(now * .82);
        }
        wasAir = medium == Medium.AIR;
        // Rolling, or held in its sporting way of going between one roll and the next, it rams through what is ahead.
        if (combat.rolling() || sport) KrandalGrief.plough(this, locomotion.pace(), medium.lava() ? locomotion.lift() : 0);
        effort.tick(medium == Medium.LAND, locomotion.hard(), locomotion.vertical(), Math.abs(locomotion.pace()), combat.busy());

        double rise;
        boolean wet = getFluidHeight(FluidTags.LAVA) > .05 || getFluidHeight(FluidTags.WATER) > .05;
        boolean hauling = wet && horizontalCollision && drive.forward() > 0 && !drive.brake() && bankAhead();
        if (medium.lava()) {
            rise = locomotion.lift();
            if (isDeadOrDying()) rise = -.04;
            else if (down() && medium == Medium.DEEP) rise = FLOATS_UP;
            else if (medium == Medium.SURFACE && !leaping) {
                // It floats low, eyes and back out: held to that line unless it is on its way down.
                double line = surface - FLOAT_DEPTH * getScale() - getY();
                if (!bed && !drive.dive() && drive.tilt() > -.15F) {
                    if (rise > 0 && line <= 0) rise = 0;
                    rise += Mth.clamp(line * .2, -.14, .14);
                }
            }
            // Only a breach takes it out of the lava. Any other climb, however steep or fast, ends at its float line:
            // without this a steep line at a fast swim carried it straight through the surface and into the sky.
            if (!leaping && rise > 0 && !isDeadOrDying()) {
                double room = surface - FLOAT_DEPTH * getScale() - getY();
                if (rise > room) {
                    if (ridden && !bed && locomotion.pace() >= LEAP_PACE * fluid && rise >= LEAP_RISE) {
                        // Fast and steep enough, it goes on out: a dolphin's leap, further in its sporting way.
                        leaping = true;
                        rise = Math.min(rise * (sport ? LEAP_SPORT_GAIN : 1), sport ? LEAP_SPORT : LEAP_MOST);
                        locomotion.lift(rise);
                    } else {
                        rise = Math.max(0, room);
                        locomotion.lift(Math.min(locomotion.lift(), rise));
                    }
                }
            }
            if (bed) rise = -.08;
            if (hauling) rise = Math.max(rise, .24);
        } else if (medium == Medium.AIR) {
            rise = Math.max(-1.6, locomotion.lift());
        } else {
            rise = onGround() ? -.08 : Math.max(-1.6, getDeltaMovement().y - .08);
            if (hauling) rise = .24;
        }
        side *= .7;
        if (Math.abs(side) < .01) side = 0;
        float yaw = locomotion.yaw() * Mth.DEG_TO_RAD;
        double pace = locomotion.pace(), whole = pace;
        // Swimming, its pace is along the line it swims: what goes into climbing or diving comes off the way ahead,
        // all of it when it goes straight up or down.
        if (medium.lava() && !bed && pace > 0) pace = Math.sqrt(Math.max(0, pace * pace - rise * rise));
        double share = whole > 0 ? pace / whole : 1;
        Vec3 wanted = new Vec3(-Mth.sin(yaw) * pace - Mth.cos(yaw) * side, rise, Mth.cos(yaw) * pace - Mth.sin(yaw) * side);
        if (down() && medium.lava()) wanted = wanted.add(drift());
        Vec3 from = position();
        setDeltaMovement(wanted);
        move(MoverType.SELF, wanted);
        Vec3 moved = position().subtract(from);
        double along = -Mth.sin(yaw) * moved.x + Mth.cos(yaw) * moved.z;
        // What a wall took is judged on the whole pace, not on the part of it that was going ahead.
        locomotion.moved(share > .2 ? along / share : whole, moved.y);
        if (medium == Medium.LAND) locomotion.lift(onGround() ? 0 : moved.y);
        setDeltaMovement(moved.x, medium == Medium.LAND && onGround() ? 0 : moved.y, moved.z);
        setYRot(locomotion.yaw());
        yBodyRot = yHeadRot = getYRot();
        setXRot(0);
        if (rider() != null) behaviour.travelled(Math.abs(along));
        entityData.set(MEDIUM, (byte) medium.ordinal());
        entityData.set(BED, bed);
        // Quantised so a steady pace is not a packet a tick.
        entityData.set(PACE, Math.round(locomotion.pace() * 200) / 200F);
        entityData.set(LIFT, Math.round(locomotion.lift() * 50) / 50F);
        calculateEntityAnimation(false);
    }

    // ---- life outside the saddle

    @Override public boolean removeWhenFarAway(double distance) {
        return !owned() && !hasCustomName() && !taming.duelling() && distance > 96 * 96;
    }
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) { return null; }
    @Override public boolean canMate(net.minecraft.world.entity.animal.Animal other) { return false; }
    @Override public boolean isBaby() { return false; }
    @Override public void setBaby(boolean baby) {}
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return !(taming.yielding() && effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) && super.canBeAffected(effect);
    }
    @Override public boolean canAttack(LivingEntity target) {
        return !(target instanceof Player player && (player.isCreative() || player.isSpectator())) && super.canAttack(target);
    }
    private int sore;
    /** It cries out at a blow once in five seconds or so, not at each. */
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount < sore) return;
        sore = tickCount + 100 + getRandom().nextInt(50);
        super.playHurtSound(source);
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.KRANDAL_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.KRANDAL_DEATH.get(); }
    @Override public float getVoicePitch() { return KrandalAge.voice(getScale()); }
    @Override protected float getSoundVolume() { return 1.6F; }

    // ---- Soul Vessel. Everything saved travels with it; only the moment is dropped.

    @Override public void beforeVesselStore() {
        setTarget(null);
        combat.cancel();
        behaviour.forgetTarget();
        inputs.clear();
        locomotion.reset(getYRot());
        setDeltaMovement(Vec3.ZERO);
        entityData.set(ACTION, 0);
        actionLeft = stagger = 0;
    }
    @Override public void afterVesselRelease(long storedTicks) {
        locomotion.reset(getYRot());
        behaviour.forgetTarget();
    }
    @Override public Component vesselVariant() { return coatName(); }
    /** Lava is where it floats: set down on it, it is put at its float line. */
    @Override public double vesselSurface(Level level, BlockPos floor) {
        FluidState fluid = level.getFluidState(floor);
        if (vesselSwims(fluid)) {
            // Under the surface it is let out where the vessel was aimed; at the surface, at its float line.
            if (!level.getFluidState(floor.above()).isEmpty()) return floor.getY() + 1;
            return floor.getY() + fluid.getOwnHeight() - FLOAT_DEPTH * getScale();
        }
        return VesselCreature.super.vesselSurface(level, floor);
    }
    /** It swims lava and water alike, so it may be let out in either. */
    @Override public boolean vesselSwims(FluidState fluid) { return fluid.is(FluidTags.LAVA) || fluid.is(FluidTags.WATER); }
    @Override public void vesselProfile(List<Component> lines) {
        lines.add(Component.translatable("item.merlins_inferno.soul_vessel.order",
                Component.translatable("gui.merlins_inferno.orders." + behaviour.order().name().toLowerCase(java.util.Locale.ROOT))));
        lines.add(Component.translatable("item.merlins_inferno.soul_vessel.personality", Component.translatable(individuality().shown().translationKey())));
        var traits = Component.empty();
        for (Trait trait : individuality().traits()) {
            if (!traits.getSiblings().isEmpty()) traits.append(", ");
            traits.append(Component.translatable(trait.translationKey()));
        }
        lines.add(Component.translatable("item.merlins_inferno.soul_vessel.traits", traits));
    }

    // ---- the profile's second page

    @Override public List<ProfileReading> readings(boolean movement) {
        // Worked out afresh from its size as it is now: on this side the tuning kept is not told when it grows.
        double size = getScale(), swift = KrandalAge.pace(size);
        KrandalTuning t = new KrandalTuning(tuning().sheet(), size);
        var toughness = getAttribute(Attributes.ARMOR_TOUGHNESS);
        double roll = ROLL_DAMAGE * 3 * KrandalAge.bite(size), rest = REST_RECOVERY * 2.0;
        if (!movement) return List.of(
                new ProfileReading("Maximum health", CreatureStat.MAX_HEALTH, getAttributeBaseValue(Attributes.MAX_HEALTH), getMaxHealth()),
                new ProfileReading("Healing", CreatureStat.HEALING, 100, 100 * t.healing(), "%s%%"),
                new ProfileReading("Armor", null, getAttributeBaseValue(Attributes.ARMOR), getArmorValue()),
                new ProfileReading("Toughness", CreatureStat.ARMOR_TOUGHNESS, toughness.getBaseValue(), toughness.getValue()),
                new ProfileReading("Bite damage", CreatureStat.ATTACK_DAMAGE, getAttributeBaseValue(Attributes.ATTACK_DAMAGE),
                        getAttributeValue(Attributes.ATTACK_DAMAGE)),
                new ProfileReading("Roll damage", CreatureStat.ATTACK_DAMAGE, roll,
                        ROLL_DAMAGE * 3 * t.strength() * (friendship() == CreatureBond.Friendship.BONDED ? ROLL_BONDED : 1), "up to %s"),
                new ProfileReading("Maximum stamina", CreatureStat.MAX_STAMINA, STAMINA / 10.0 * KrandalAge.breath(size), mountMaxStamina()),
                new ProfileReading("Recovery at rest", CreatureStat.STAMINA_RECOVERY, rest, rest * t.recovery(), "%s/s"));
        return List.of(
                new ProfileReading("Cruising swim", null, SWIM * 20, SWIM * 20, "%s blocks/s"),
                new ProfileReading("Fast swim", CreatureStat.SPRINT_SPEED, SWIM_FAST * 20 * swift, SWIM_FAST * 20 * t.speed(), "%s blocks/s"),
                new ProfileReading("Burst", CreatureStat.SPRINT_SPEED, BURST * 20 * swift, BURST * 20 * t.speed(), "%s blocks/s"),
                new ProfileReading("Run on land", CreatureStat.SPRINT_SPEED, LAND_SPRINT * 20 * swift, LAND_SPRINT * 20 * t.speed() * t.landPace(), "%s blocks/s"),
                new ProfileReading("Acceleration", CreatureStat.ACCELERATION, 100, 100 * t.acceleration(), "%s%%"),
                new ProfileReading("Turning", CreatureStat.TURN_CONTROL, 100, 100 * t.turn(), "%s%%"),
                new ProfileReading("Breach", CreatureStat.JUMP_POWER, 100, 100 * t.breach(), "%s%%"),
                new ProfileReading("Fast swim cost", CreatureStat.LOCOMOTION_COST, SWIM_FAST_COST * 2.0, SWIM_FAST_COST * 2.0 * t.locomotion(), "%s stamina/s"),
                new ProfileReading("Roll", CreatureStat.CHARGE_COST, ROLL_COST / 10.0, t.rollCost() / 10.0,
                        "%s + " + Math.round(ROLL_BURN * 2 * t.rollBurn()) + "/s"));
    }

    // ---- saving

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("KrandalEffort", effort.save());
        tag.put(Individuality.TAG, individuality().save());
        tag.put(HydeVitals.TAG, vitals.save());
        tag.put("CreatureBond", bond.save());
        tag.put("KrandalTaming", taming.save());
        tag.putString("KrandalVariant", entityData.get(VARIANT));
        tag.putBoolean("KrandalFemale", entityData.get(FEMALE));
        tag.putLong("KrandalLived", lived);
        tag.putBoolean("KrandalAged", true);
        tag.putInt("KrandalMoulted", moulted);
        tag.putByte("KrandalMood", entityData.get(MOOD));
        if (hasSaddle()) tag.put("KrandalSaddle", getSaddleItem().save(registryAccess()));
        if (!pack.isEmpty()) tag.put("KrandalPack", pack.createTag(registryAccess()));
        if (lies > 0) tag.putInt("KrandalDown", lies);
        behaviour.save(tag);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        bond.load(tag.getCompound("CreatureBond"));
        // As the Hyde does: the health vanilla just read was clamped to what this instance rolled, not what was saved.
        var health = getAttribute(Attributes.MAX_HEALTH);
        health.removeModifier(TRAIT_MODIFIER);
        double untraited = Math.max(1, health.getValue());
        float storedHealth = tag.contains("Health", 99) ? tag.getFloat("Health") : getHealth();
        // One saved under an older balance takes today's base; its health keeps the share it had.
        health.setBaseValue(MAX_HEALTH);
        // What it was saved at, without its traits: its health keeps the share of that it had.
        if (tag.contains("KrandalVariant", 8)) entityData.set(VARIANT, KrandalCoat.byId(tag.getString("KrandalVariant")).id());
        if (tag.contains("KrandalFemale")) entityData.set(FEMALE, tag.getBoolean("KrandalFemale"));
        setSaddleItem(ItemStack.parseOptional(registryAccess(), tag.getCompound("KrandalSaddle")));
        pack.clearContent();
        if (tag.contains("KrandalPack", 9)) pack.fromTag(tag.getList("KrandalPack", 10), registryAccess());
        if (tag.contains("KrandalLived", 99)) lived = Math.max(0, tag.getLong("KrandalLived"));
        // One from before size followed age stays the size it was: it is taken to be the age that size belongs to.
        if (!tag.getBoolean("KrandalAged")) lived = Math.max(lived, KrandalAge.drawnAge());
        grow(true);
        // One from before plates were shed has shed those of the stage it is in.
        moulted = tag.contains("KrandalMoulted", 99) ? tag.getInt("KrandalMoulted") : -1;
        if (bond.owner() != null && getOwnerUUID() == null) setOwnerUUID(bond.owner());
        setTame(getOwnerUUID() != null, false);
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        double savedMax = untraited;
        if (tag.contains(Individuality.TAG, 10)) {
            Individuality saved = Individuality.load(tag.getCompound(Individuality.TAG), SPECIES);
            if (saved != null) {
                individuality = KrandalNature.tempered(saved, getRandom());
                savedMax *= saved.stats().multiplier(CreatureStat.MAX_HEALTH);
            }
        }
        applyIndividuality();
        effort.load(tag.getCompound("KrandalEffort"));
        if (storedHealth > 0) setHealth((float) Math.min(getMaxHealth(), storedHealth / Math.max(1, savedMax) * getMaxHealth()));
        vitals.load(tag.getCompound(HydeVitals.TAG));
        behaviour.load(tag);
        inputs.clear();
        lies = Mth.clamp(tag.getInt("KrandalDown"), 0, dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.LIES);
        rises = 0;
        entityData.set(DOWN, lies > 0);
        if (owned()) {
            taming.forget();
            setPersistenceRequired();
            entityData.set(MOOD, (byte) KrandalMood.NEUTRAL.ordinal());
        } else {
            taming.load(tag.getCompound("KrandalTaming"));
            shownPhase = taming.phase();
            entityData.set(MOOD, (byte) (taming.yielding() ? KrandalMood.SUBMIT : KrandalMood.NEUTRAL).ordinal());
            if (taming.duelling()) setPersistenceRequired();
        }
        locomotion.reset(getYRot());
        tailYaw = getYRot();
    }

    // ---- animation

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        var body = new AnimationController<KrandalEntity>(this, "body", 4, state -> {
            KrandalClip desired = motion.clip();
            if (!animationName.equals(desired.id()) || animationSerial != motion.serial()) {
                if (animationName.equals(desired.id())) state.getController().forceAnimationReset();
                animationName = desired.id();
                animationSerial = motion.serial();
                state.getController().transitionLength(motion.blend());
                // Loop and hold are the modes authored in the animation file.
                animation = RawAnimation.begin().thenPlay(desired.animation());
            }
            return state.setAndContinue(animation);
        }) {
            private double previousTick;
            private double phase;

            @Override protected double adjustTick(double tick) {
                // Integrate the rate tick by tick, as the Hyde does: slowing down never runs a planted foot backwards.
                if (shouldResetTick || tick < previousTick) {
                    super.adjustTick(tick);
                    phase = 0;
                } else {
                    phase += (tick - previousTick) * (getAnimationState() == State.RUNNING ? motion.rate() : 1);
                }
                previousTick = tick;
                return phase;
            }
        };
        body.setOverrideEasingTypeFunction(krandal -> body.getAnimationState() == AnimationController.State.TRANSITIONING
                && krandal.motion.blend() >= 4 ? EasingType.EASE_IN_OUT_SINE : null);
        controllers.add(body);
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
