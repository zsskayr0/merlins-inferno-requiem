package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.MealMend;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.ProfileReading;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.IndividualityWeights;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.TemperWord;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeGrowth;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDiet;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightJourney;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightTrack;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import dev.zsskayr.merlins_inferno.network.WyvernFlightPayload;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import dev.zsskayr.merlins_inferno.vessel.VesselCreature;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sign;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A wyvern, grown, of whichever kind (WyvernSpecies). On the ground its clips are its state (WyvernOnFoot); on the wing
 * it is a body with mass (WyvernFlight over FlightSim). The server owns both. Clients are told the name of every clip and
 * gesture as it starts, and in flight one moment of the body a tick, which they play back and hang the skeleton on.
 */
public class WyvernEntity extends CreatureMount implements HasCustomInventoryScreen, VesselCreature {
    /** The name of the flight it is in; 0 on the ground. */
    private static final EntityDataAccessor<Integer> FLIGHT = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    /** What it was last told to play: a count, then a bit for a gesture of the air, then its number. */
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> PACE = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> BLOWING = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WALLING = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<org.joml.Vector3f> AIM = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<String> COAT = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> FEMALE = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> RESERVE = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MAX_RESERVE = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> FRIENDSHIP = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ACTIVE_ORDER = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> INDIVIDUALITY = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> HUNGER = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BYTE);
    /** The rain's charge in it: none, that of a shower, that of a thunderstorm. */
    private static final EntityDataAccessor<Byte> STORM = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BYTE);
    /** Out of sight, and whoever is on its back. */
    private static final EntityDataAccessor<Boolean> VEILED = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HUNTING = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BOOLEAN);
    /** How it likes to travel by itself: the blocks over the ground, twice, and {@link #LANDS} when it comes down at the end. */
    private static final EntityDataAccessor<Integer> HABITS = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    private static final int LANDS = 1;
    /** Whether it may carry its owner off when they are badly hurt; and whether it is doing so, with the reins its own. */
    private static final EntityDataAccessor<Boolean> ESCAPE = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ESCAPING = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BOOLEAN);
    /** Its age, in hundredths of a day. */
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> SADDLE = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.ITEM_STACK);
    /** How full what it carries is, in hundredths. */
    private static final EntityDataAccessor<Byte> LOAD = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DOWN = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BOOLEAN);
    /** What it says with its head: a count, then which {@link Sign}; and what it means by it, a being or else a place. */
    private static final EntityDataAccessor<Integer> SIGN = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SIGN_WHO = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<org.joml.Vector3f> SIGN_AT = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.VECTOR3);
    /** What it has in its mouth, of its owner's. */
    /** How it comes out of its egg: since when, where that is, and which way with its heights and how far. */
    private static final EntityDataAccessor<Integer> BIRTH = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> CRADLE = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<org.joml.Quaternionf> CLIMB = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.QUATERNION);
    private static final EntityDataAccessor<ItemStack> HOLDS = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.ITEM_STACK);

    private static final ResourceLocation TRAIT_MODIFIER = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "individuality");
    private static final HydeBehaviour.Order[] ORDERS = HydeBehaviour.Order.values();
    private static final CreatureBond.Friendship[] STAGES = CreatureBond.Friendship.values();
    private static final FlightSim.Event[] EVENTS = FlightSim.Event.values();
    private static final int GESTURE = 256, SERIAL = 9, DEATH_TICKS = 90;
    /** Told to the clients as it lets go of a single shot. */
    private static final byte SHOT_FIRED = 90;
    /** A rider's eyes over the seat, and how far off what they look at is taken to be, in blocks. */
    private static final double EYES = 1.17, AIMED_AT = 28;

    private final WyvernSpecies kind = WyvernSpecies.of(getType());
    private final WyvernPart[] parts;
    private final CreatureBond bond = new CreatureBond();
    private final HydeInputBuffer inputs = new HydeInputBuffer();
    private final HydeVitals vitals = new HydeVitals();
    private final MealMend mend = new MealMend();
    private final WyvernOnFoot ground = new WyvernOnFoot(this);
    private final WyvernGround land = new WyvernGround(this);
    private final WyvernWay way = new WyvernWay(land);
    private final WyvernFlight flight = new WyvernFlight(this);
    private final WyvernVoice voice = new WyvernVoice(this);
    private final WyvernFrost frost = new WyvernFrost(this);
    private final WyvernRoots roots = new WyvernRoots(this);
    private final WyvernVeil veil = new WyvernVeil(this);
    private final WyvernBehaviour behaviour = new WyvernBehaviour(this, bond);
    private final WyvernManners manners = new WyvernManners(this);
    private final WyvernCradle cradle = new WyvernCradle(this);
    private final WyvernTack tack = new WyvernTack(this);
    private Individuality individuality;
    private int serial, flamed;

    // what the drawing side keeps
    private final FlightTrack track = new FlightTrack();
    /** Whoever draws it hangs its own memory here. */
    public Object drawing;
    private boolean aloft;
    private Vec3 landing, catchUp = Vec3.ZERO;
    private float landingYaw;
    private WyvernLibrary.Clip clip = kind.library.clip("idle"), gesture;
    private int clipSerial, gestureSerial, gestureAt;
    private final WyvernEffort effort = new WyvernEffort();
    private Vec3 mouth, breath;
    private int mouthAt = -9;
    private boolean blasted;

    public WyvernEntity(EntityType<? extends WyvernEntity> type, Level level) {
        super(type, level);
        parts = new WyvernPart[kind.parts.length];
        for (int i = 0; i < parts.length; i++) {
            double[] p = kind.parts[i];
            parts[i] = new WyvernPart(this, p[0], p[1], p[2], p[3], p[4], (float) p[5], (float) p[6]);
        }
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
        refreshDimensions();
        if (level.isClientSide) return;
        individuality = tempered(IndividualityWeights.of(kind.id()).roll(kind.id(), getRandom()));
        lived = WyvernAge.met(getRandom());
        applyIndividuality();
        grow(true);
        setHealth(getMaxHealth());
        vitals.hunger(40 + getRandom().nextInt(51));
        setFemale(getRandom().nextBoolean());
        setCoat(WyvernWild.roll(kind, getRandom()));
    }

    private static final double MOST_HEALTH = 10_000;
    public static AttributeSupplier.Builder createAttributes(WyvernSpecies kind) {
        var might = kind.might;
        // the oldest of them have more health than the game lets anything have
        if (Attributes.MAX_HEALTH.value() instanceof net.minecraft.world.entity.ai.attributes.RangedAttribute health && health.getMaxValue() < MOST_HEALTH)
            ((dev.zsskayr.merlins_inferno.mixin.RangedAttributeAccessor) health).merlins_inferno$setMaxValue(MOST_HEALTH);
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, might.health()).add(Attributes.MOVEMENT_SPEED, .2)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE).add(Attributes.ATTACK_DAMAGE, might.bite())
                .add(Attributes.ARMOR, might.armor()).add(Attributes.ARMOR_TOUGHNESS, might.toughness())
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE).add(Attributes.STEP_HEIGHT, STEP)
                .add(Attributes.SCALE, kind.size(false));
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        var kind = WyvernSpecies.of(getType()); // asked for before there is a field
        builder.define(FLIGHT, 0);
        builder.define(ACTION, kind.library.clip("idle").index());
        builder.define(PACE, 0F);
        builder.define(BLOWING, false);
        builder.define(WALLING, false);
        builder.define(AIM, new org.joml.Vector3f());
        builder.define(COAT, "");
        builder.define(STORM, (byte) 0);
        builder.define(FEMALE, false);
        builder.define(RESERVE, (int) kind.flight.stamina());
        builder.define(MAX_RESERVE, (int) kind.flight.stamina());
        builder.define(FRIENDSHIP, (byte) 0);
        builder.define(ACTIVE_ORDER, (byte) 0);
        builder.define(INDIVIDUALITY, Personality.CALM.id() + ";");
        builder.define(HUNGER, (byte) 60);
        builder.define(HUNTING, true);
        builder.define(ESCAPE, false);
        builder.define(ESCAPING, false);
        builder.define(VEILED, false);
        builder.define(DOWN, false);
        builder.define(SIGN, 0);
        builder.define(SIGN_WHO, 0);
        builder.define(SIGN_AT, new org.joml.Vector3f());
        builder.define(AGE, WyvernAge.ADULT * 100);
        builder.define(SADDLE, ItemStack.EMPTY);
        builder.define(HOLDS, ItemStack.EMPTY);
        builder.define(BIRTH, -1);
        builder.define(CRADLE, BlockPos.ZERO);
        builder.define(CLIMB, new org.joml.Quaternionf());
        builder.define(PERCH, 0);
        builder.define(LOAD, (byte) 0);
        builder.define(HABITS, habits(FlightJourney.USUAL, false));
    }
    /** Its own mind (WyvernBehaviour) steers it. */
    @Override protected void registerGoals() {}

    // ---- the parts of the body

    @Override public boolean isMultipartEntity() { return true; }
    @Override public WyvernPart[] getParts() { return parts; }
    @Override public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }
    /** The body's own axes in the world, on either side: right, up, forward. */
    private double[][] axes() {
        if (level().isClientSide) {
            FlightState now = moment();
            if (now != null) return new double[][]{now.right(), now.up(), now.forward()};
        } else if (flight.flying()) return flight.sim.axes();
        double yaw = Vec.fromGameYaw(getYRot());
        return new double[][]{Vec.heading(yaw - Math.PI / 2, 0), {0, 1, 0}, Vec.heading(yaw, 0)};
    }
    /** The point it turns about. */
    public Vec3 core() { return position().add(0, coreUp(), 0); }
    /** How far over its feet that is, at its size. */
    public double coreUp() { return CORE_UP * getScale(); }
    private Vec3 at(double[][] axes, double side, double up, double ahead) {
        double[] r = axes[0], u = axes[1], f = axes[2];
        double size = getScale();
        side *= size;
        up *= size;
        ahead *= size;
        return core().add(r[0] * side + u[0] * up + f[0] * ahead, r[1] * side + u[1] * up + f[1] * ahead, r[2] * side + u[2] * up + f[2] * ahead);
    }
    /** A place on its body: aside, over and ahead of its core, in the drawn model's blocks. */
    Vec3 onBody(double side, double up, double ahead) { return at(axes(), side, up, ahead); }
    /** About where its teeth are. */
    Vec3 teeth() { return at(axes(), 0, kind.neckUp(flying()), kind.neckAhead() + kind.reach() + .1); }
    /** The animal it has in its jaws, as long as that one says so. */
    Quarry quarry;
    public Quarry quarry() { return quarry != null && !quarry.isRemoved() && quarry.holder() == this ? quarry : null; }
    /** It is in a fight. */
    void fought() { vitals.combat(); }
    private float partSize;
    private void placeParts() {
        if (partSize != getScale()) {
            partSize = getScale();
            for (WyvernPart part : parts) part.refreshDimensions();
        }
        double[][] axes = axes();
        boolean flying = flying();
        for (WyvernPart part : parts) {
            Vec3 at = at(axes, flying ? part.side : part.side * .3, flying ? part.airUp : part.up, flying ? part.airAhead : part.ahead);
            part.xo = part.xOld = part.getX();
            part.yo = part.yOld = part.getY();
            part.zo = part.zOld = part.getZ();
            part.setPos(at.x, at.y - part.getBbHeight() / 2, at.z);
        }
    }

    // ---- who it is

    @Override public Individuality individuality() {
        if (individuality == null) individuality = Individuality.decode(entityData.get(INDIVIDUALITY), kind.id());
        return individuality;
    }
    @Override public StatSheet traitSheet() { return individuality().stats(); }
    public void setIndividuality(Individuality next) {
        if (level().isClientSide) return;
        float share = getHealth() / getMaxHealth();
        individuality = tempered(next.validated(kind.id()));
        applyIndividuality();
        flight.minded();
        manners.known();
        setHealth(getMaxHealth() * share);
    }
    /** One saved before the scales, or given a personality by hand, gets a temperament nearest to that one. */
    private Individuality tempered(Individuality one) {
        return one.temperament() != null ? one : one.with(Temperament.born(one.personality(), getRandom()));
    }
    /** What happened to it with its owner stays with it for a while: so many points on a scale. */
    @Override public void felt(Temperament.Scale scale, double points) {
        if (!level().isClientSide && owned()) become(individuality().temperament().felt(scale, points));
    }
    private void become(Temperament next) {
        TemperWord was = individuality.shown();
        individuality = individuality.with(next);
        if (owned() && individuality.shown() != was) manners.differs(was);
        entityData.set(INDIVIDUALITY, individuality.encode());
    }
    /** Once a minute: time draws it back to what it was born as, and the company it has, or has not, tells on it. */
    private void settles() {
        if ((tickCount + getId()) % 1200 != 0) return;
        Temperament next = individuality().temperament().settled(1);
        if (owned() && !down()) {
            if (vitals.hungry()) next = next.felt(Temperament.Scale.AGGRESSION, .2).felt(Temperament.Scale.PLAY, -.2);
            Player owner = ((ServerLevel) level()).getServer().getPlayerList().getPlayer(getOwnerUUID());
            if (owner != null) {
                boolean with = owner.level() == level() && distanceToSqr(owner) < 48 * 48;
                if (with) next = next.felt(Temperament.Scale.COMPANIONSHIP, .05).felt(Temperament.Scale.PLAY, .03);
                else if (owner.level() != level() || distanceToSqr(owner) > 500 * 500) next = next.felt(Temperament.Scale.COMPANIONSHIP, -.1);
            }
        }
        become(next);
        flight.minded();
    }
    private void applyIndividuality() {
        StatSheet sheet = individuality.stats();
        modify(Attributes.MAX_HEALTH, sheet.multiplier(CreatureStat.MAX_HEALTH) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modify(Attributes.ATTACK_DAMAGE, sheet.multiplier(CreatureStat.ATTACK_DAMAGE) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modify(Attributes.ARMOR_TOUGHNESS, sheet.flat(CreatureStat.ARMOR_TOUGHNESS), AttributeModifier.Operation.ADD_VALUE);
        tunedLoad = load();
        flight.tune(tuned(), sheet.multiplier(CreatureStat.LOCOMOTION_COST), sheet.multiplier(CreatureStat.CLIMB_COST));
        tuned = lived;
        entityData.set(INDIVIDUALITY, individuality.encode());
        entityData.set(MAX_RESERVE, (int) Math.round(flight.sim.capacity));
    }
    /** Never saved, so a load can only ever put back the one copy. */
    private void modify(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double amount,
                        AttributeModifier.Operation operation) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(TRAIT_MODIFIER);
        if (amount != 0) instance.addTransientModifier(new AttributeModifier(TRAIT_MODIFIER, amount, operation));
    }
    public double effortCost() { return traitSheet().multiplier(CreatureStat.CHARGE_COST); }
    double swiftness() { return traitSheet().multiplier(CreatureStat.SPRINT_SPEED) * spirit(); }
    @Override public void heal(float amount) { super.heal(amount * (float) traitSheet().multiplier(CreatureStat.HEALING)); }

    /** Its colours, those it was given or read with last. */
    private WyvernCoat coat;
    @Override public WyvernCoat coat() {
        String told = entityData.get(COAT);
        if (coat == null || !coat.id().equals(told)) {
            coat = WyvernCoat.read(told);
            if (coat == null || coat.species != kind) coat = WyvernCoat.of(kind);
        }
        return coat;
    }
    /** Another species' is no coat of its own, and changes nothing. */
    public void setCoat(WyvernCoat coat) { if (!level().isClientSide && coat != null && coat.species == kind) entityData.set(COAT, coat.id()); }
    public void setFemale(boolean female) {
        if (level().isClientSide) return;
        entityData.set(FEMALE, female);
        grow(true);
    }
    @Override public boolean female() { return entityData.get(FEMALE); }
    @Override public Component coatName() { return Component.translatable(coat().translationKey()); }
    @Override public String portrait() { return "portrait/" + kind.id() + "/" + kind.id(); }
    @Override public double bodyLength() { return kind.body.length() * getScale(); }

    // ---- its age, and the body that goes with it

    /** Ticks it has lived, on the server; and those it had when its flight was last made to fit. */
    private long lived = WyvernAge.ADULT * WyvernAge.DAY, tuned = -1;
    private static final int GROWS_EVERY = 100;

    @Override public double ageDays() { return level().isClientSide ? entityData.get(AGE) / 100.0 : lived / (double) WyvernAge.DAY; }
    @Override public String ageStageKey() { return WyvernAge.Stage.of(ageDays()).translationKey(); }
    @Override public double growthProgress() { return Math.min(1, WyvernAge.size(ageDays())); } // it goes on growing, but it is grown
    public long ageTicks() { return level().isClientSide ? entityData.get(AGE) * WyvernAge.DAY / 100 : lived; }
    /** A new age at once. The larger body waits for room, as when it grows by itself. */
    public void setAge(long ticks) {
        if (level().isClientSide) return;
        lived = Math.clamp(ticks, 0, WyvernAge.OLDEST * WyvernAge.DAY);
        moulted = stage(); // set to an age it has not lived up to it, and leaves nothing
        if (!rideable()) {
            ejectPassengers();
            if (flying()) touchDown();
        }
        grow(false);
        refit();
        tack.outgrown();
    }
    /** Old enough to fly, and to have somebody on its back. */
    public boolean rideable() { return WyvernAge.flies(ageDays()); }
    private double health() { return Math.round(kind.might.health() * WyvernAge.health(ageDays())); }
    /** Its measures follow its age. It only grows where there is room for it, unless {@code atOnce}; everything else does not wait. */
    private void grow(boolean atOnce) {
        double days = ageDays(), size = kind.size(female()) * WyvernAge.size(days), hide = WyvernAge.hide(days);
        entityData.set(AGE, (int) (lived * 100 / WyvernAge.DAY));
        var scale = getAttribute(Attributes.SCALE);
        if (scale.getBaseValue() != size && (atOnce || size < scale.getBaseValue() || flying() || HydeGrowth.room(this, size))) {
            scale.setBaseValue(size);
            refreshDimensions();
        }
        float share = getHealth() / getMaxHealth();
        if (getAttributeBaseValue(Attributes.MAX_HEALTH) != health()) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(health());
            if (isAlive()) setHealth(Math.max(Math.min(1, getHealth()), getMaxHealth() * share));
        }
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.might.bite() * WyvernAge.bite(days));
        getAttribute(Attributes.ARMOR).setBaseValue(Math.round(kind.might.armor() * hide));
        getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(Math.round(kind.might.toughness() * hide));
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(KNOCKBACK_RESISTANCE * WyvernAge.steady(days));
        getAttribute(Attributes.STEP_HEIGHT).setBaseValue(Math.max(.6, STEP * Math.min(1, Math.sqrt(WyvernAge.size(days)))));
    }
    /** Its flight made anew for the age it has come to: never while it is in one. */
    private void refit() {
        if (!flying() && (tunedLoad != load() || Math.abs(WyvernAge.along(tuned / (double) WyvernAge.DAY) - WyvernAge.along(ageDays())) > .002)) applyIndividuality();
    }
    private void live() {
        long was = lived;
        lived = Math.min(WyvernAge.OLDEST * WyvernAge.DAY, lived + WyvernAgeCommands.rate());
        if ((tickCount + getId()) % GROWS_EVERY != 0) return;
        if (lived != was || getAttributeBaseValue(Attributes.SCALE) != kind.size(female()) * WyvernAge.size(ageDays())) grow(false);
        refit();
    }
    // ---- what it leaves of itself

    /** The stage whose scales it has already shed, so that each is shed once. */
    private int moulted = -1;
    private int stage() { return WyvernAge.Stage.of(lived / (double) WyvernAge.DAY).ordinal(); }
    /** Some as it comes into a stage, and one now and then once it is Friends with its owner. A wild one keeps count without leaving any. */
    private void shed() {
        if (flying() || down()) return; // what is due waits until somebody can find it
        int stage = stage(), scales = moulted < 0 ? 0 : WyvernParts.moults(moulted, stage);
        moulted = stage;
        if (!owned()) return;
        if (rideable() && friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal() && getRandom().nextInt(WyvernParts.SHED_EVERY) == 0) scales++;
        if (scales == 0) return;
        spawnAtLocation(new ItemStack(scale(), scales), getBbHeight() * .5F);
        playSound(net.minecraft.sounds.SoundEvents.ARMADILLO_SCUTE_DROP, 1, voice.pitch() * .8F);
    }
    private net.minecraft.world.item.Item scale() {
        return (switch (kind) {
            case SOLSTICE -> dev.zsskayr.merlins_inferno.registry.ModItems.SOLSTICE_SCALE;
            case TEMPEST -> dev.zsskayr.merlins_inferno.registry.ModItems.TEMPEST_SCALE;
            case BOREAL -> dev.zsskayr.merlins_inferno.registry.ModItems.BOREAL_SCALE;
            case VERDANT -> dev.zsskayr.merlins_inferno.registry.ModItems.VERDANT_SCALE;
        }).get();
    }
    @Override protected ItemStack plucked() { return rideable() ? new ItemStack(scale()) : ItemStack.EMPTY; }
    @Override protected void feelsPluck(boolean minds) {
        if (minds) ground.act("roar");
        else ground.show("snort_ground");
    }
    /** Its scales, shed, taken or left at its death, keep its colours. */
    @Override public net.minecraft.world.entity.item.ItemEntity spawnAtLocation(ItemStack stack, float up) {
        var colours = dev.zsskayr.merlins_inferno.registry.ModDataComponents.SCALE_COLOURS.get();
        if (stack.is(scale()) && !stack.has(colours)) stack.set(colours, ScaleColours.of(coat()));
        return super.spawnAtLocation(stack, up);
    }
    /** What it leaves follows its size: an adult gives its table once, a larger one more often, a small one perhaps nothing. */
    @Override protected void dropFromLootTable(DamageSource source, boolean byPlayer) {
        double shares = WyvernParts.shares(ageDays());
        int whole = (int) shares;
        if (getRandom().nextDouble() < shares - whole) whole++;
        for (int i = 0; i < whole; i++) super.dropFromLootTable(source, byPlayer);
    }
    /** Some days of growth and nothing else. Refused when it has done growing, or when the larger body has no room there. */
    private void feedKibble(Player player, ItemStack stack) {
        if (flying() || ground.tumbling() || ground.rising()) return;
        long oldest = WyvernAge.OLDEST * WyvernAge.DAY, next = Math.min(oldest, lived + WyvernParts.KIBBLE_DAYS * WyvernAge.DAY);
        if (lived >= oldest) {
            WyvernBehaviour.tell(player, "grown");
            return;
        }
        double size = kind.size(female()) * WyvernAge.size(next / (double) WyvernAge.DAY);
        if (size > getAttributeBaseValue(Attributes.SCALE) && !HydeGrowth.room(this, size)) {
            WyvernBehaviour.tell(player, "no_room_to_grow");
            return;
        }
        lived = next;
        grow(false);
        refit();
        stack.consume(1, player);
        ground.act("eat");
        playSound(ModSounds.WYVERN_EAT.get(), 1, voice.pitch());
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight(), getZ(), 10, getBbWidth() * .4, .4, getBbWidth() * .4, 0);
    }
    /** How fast it goes on its feet, an adult being 1. */
    double goes() { return WyvernAge.goes(ageDays()); }
    WyvernWay way() { return way; }
    /** A step on its way to a place, round whatever stands before it. The speed is a grown one's. */
    Step goes(Vec3 to, double speed) {
        var aim = way.to(getX(), getY(), getZ(), ground.yaw, to.x, to.z, tickCount);
        return Step.go(aim.yaw(), Math.min(speed, aim.most()));
    }
    /** Whether it has room to stand there, near the height it is at. */
    boolean stands(double x, double z, double from) { return !Double.isNaN(land.stands(x, z, from)); }
    /** How far its breath goes, at its age. */
    /** What its breath fills just now, on either side: far and wide on the wing, narrow and hard on the ground. */
    public BreathShape breathShape() { return BreathShape.of(kind.breath.reach() * WyvernAge.flame(ageDays()), flying()); }
    double breathReach() { return breathShape().reach(); }
    double shotReach() { return kind.breath.shot() * (flying() ? BreathShape.SHOT_FURTHER : 1); }
    @Override public String statKey(CreatureStat stat) {
        return switch (stat) {
            case SPRINT_SPEED -> "stat.merlins_inferno.wyvern_speed";
            case CLIMB_COST -> "stat.merlins_inferno.wyvern_climb_cost";
            case CHARGE_COST -> "stat.merlins_inferno.wyvern_effort_cost";
            default -> super.statKey(stat);
        };
    }

    // ---- what the rest of it reads

    WyvernOnFoot ground() { return ground; }
    WyvernFlight flight() { return flight; }
    @Override public boolean owned() { return isTame() && getOwnerUUID() != null; }
    /** Whoever flies it: its owner, and nobody else, whoever got on first. */
    public Player rider() {
        for (Entity one : getPassengers()) if (steeredBy(one)) return (Player) one;
        return null;
    }
    @Override public boolean steeredBy(Entity one) { return one instanceof Player && one.getVehicle() == this && one.getUUID().equals(getOwnerUUID()); }
    /** Somebody only taken along is no rider: with them on its back it goes about as it would alone. */
    @Override public boolean ridden() { return rider() != null; }
    /** Whether they sit in the second seat, and are only taken along. */
    public boolean behind(Entity passenger) { return passenger.getVehicle() == this && !steeredBy(passenger); }
    /** On this side: as it is on the server, as it is drawn on a client. */
    public boolean flying() { return level().isClientSide ? aloft : flight.flying(); }
    @Override public int mountStamina() { return level().isClientSide ? entityData.get(RESERVE) : (int) Math.ceil(flight.sim.stamina); }
    @Override public int mountMaxStamina() { return level().isClientSide ? entityData.get(MAX_RESERVE) : (int) Math.round(flight.sim.capacity); }
    @Override public boolean mountExhausted() { return mountStamina() <= 0; }
    @Override public float mountFireProgress() {
        return walling() ? -1 : burnt();
    }
    private float burnt() { return level().isClientSide && (blowing() || breathing()) ? effort.fire(mountStamina(), kind.breath.cost() * effortCost()) : -1; }
    /** On foot its charge; on the wing, its strike out of a dive. */
    @Override public float mountChargeProgress() {
        if (!level().isClientSide) return -1;
        if (kind.vanishes()) return veiled() ? 1 - Math.min(1, (tickCount - veiledAt) / (float) VEIL_LASTS) : -1;
        if (kind.walls()) return walling() ? burnt() : -1;
        if (!aloft) return effort.charge(clip.name(), tickCount);
        return gesture == null ? -1 : WyvernEffort.strike(gesture.name(), tickCount - gestureAt);
    }
    /** Only once it has been seen to come back: one just met may never have vanished. */
    @Override public float mountRestedProgress() {
        return level().isClientSide && kind.vanishes() && !veiled() && veiledAt > 0 ? WyvernVeil.rested(tickCount - veiledAt) : -1;
    }
    @Override public CreatureBond.Friendship friendship() {
        return level().isClientSide ? STAGES[Mth.clamp(entityData.get(FRIENDSHIP), 0, STAGES.length - 1)] : bond.friendship();
    }
    @Override public float groundSpeed() {
        FlightState now = level().isClientSide ? moment() : null;
        return now != null ? (float) Vec.len(now.v) / 20 : flying() ? (float) flight.sim.speed / 20 : pace() / 20;
    }
    /** How its kind flies at its age, whatever this one is better or worse at. */
    public FlightSpecies species() {
        double days = ageDays();
        if (aged == null || days != agedAt) {
            agedAt = days;
            aged = kind.flight.aged(WyvernAge.wings(days), WyvernAge.stamina(days), WyvernAge.turn(days), WyvernAge.quick(days), WyvernAge.grown(days));
        }
        return aged;
    }
    private FlightSpecies aged;
    private double agedAt;
    /** Its kind's flight with what is its own in it. */
    public FlightSpecies tuned() {
        StatSheet own = traitSheet();
        return species().of(own.multiplier(CreatureStat.SPRINT_SPEED) * WyvernTack.pace(kind, load() / 100.0), own.multiplier(CreatureStat.MAX_STAMINA), own.multiplier(CreatureStat.TURN_CONTROL));
    }
    public WyvernSpecies kind() { return kind; }
    /** 0, 1 in the rain and for a while after it, 2 in a thunderstorm. */
    public int storm() { return entityData.get(STORM); }
    /** Blocks a second on its feet. */
    public float pace() { return level().isClientSide ? entityData.get(PACE) : (float) ground.pace(); }
    @Override public int hungerShown() { return level().isClientSide ? entityData.get(HUNGER) : (int) Math.round(vitals.hunger()); }
    @Override public boolean huntingAllowed() { return level().isClientSide ? entityData.get(HUNTING) : vitals.allowHunting(); }
    @Override public int foodValue(ItemStack stack) { return KrandalDiet.hunger(stack); }

    /** What leans the choice between one clip and its variations. */
    Set<String> moods() {
        Set<String> m = new HashSet<>();
        if (!owned()) m.add("wild");
        else if (bond.friendship() == CreatureBond.Friendship.BONDED) m.add("bonded");
        switch (personality()) {
            case AGGRESSIVE -> m.add("aggressive");
            case BOLD -> m.add("brave");
            case CURIOUS -> m.add("curious");
            default -> { }
        }
        if (flight.sim.stamina < flight.sim.capacity * .2) m.add("tired");
        else if (owned() && vitals.hunger() > 60 && getHealth() > getMaxHealth() * .8F) m.add("joy");
        if (!rideable()) m.add("young");
        else if (ageDays() >= WyvernAge.Stage.OLD.fromDay) m.add("old");
        if (vitals.hungry()) m.add("hungry");
        if (getHealth() < getMaxHealth() * .35F) m.add("weak");
        if (level().isNight()) m.add("night");
        if (isInWaterOrRain()) m.add("wet");
        if (behaviour.target() != null) m.add("hunting");
        if (owned() && getOwner() != null && distanceToSqr(getOwner()) < 100) m.add("near_owner");
        return m;
    }

    // ---- telling the clients

    void showClip(String name) {
        act(kind.library.clip(name).index());
        voice.began(name);
    }
    void showGesture(String name) {
        act(GESTURE | kind.library.gesture(name).index());
        voice.began(name);
    }
    private void act(int what) {
        if (level().isClientSide) return;
        serial = (serial + 1) & 0x3fffff;
        entityData.set(ACTION, serial << SERIAL | what);
    }
    void sendFlight(FlightState state) {
        PacketDistributor.sendToPlayersTrackingEntity(this, new WyvernFlightPayload(getId(), WyvernFlightPayload.MOMENT, flight.id(), state));
    }
    void tellRider(byte kind, int name, FlightState state) {
        if (rider() instanceof ServerPlayer rider) PacketDistributor.sendToPlayer(rider, new WyvernFlightPayload(getId(), kind, name, state));
    }
    void flightBegan() { entityData.set(FLIGHT, flight.id()); }
    /** Server: its rider's machine tells how the flight goes. */
    public void flown(Player from, WyvernFlightPayload told) {
        if (!level().isClientSide && rider() == from && mayRide(from) && isAlive() && !down() && !escaping())
            flight.told(told.flight(), told.state(), told.kind() == WyvernFlightPayload.LANDED);
    }
    /** Enough breath and wits about it to spring up from under a rider, whatever it was doing. */
    public boolean mayLeap() { return isAlive() && !down() && !ground.rising() && rideable() && flight.sim.stamina > 2 && !ground.spent() && !ground.in("stunned"); }

    /** From Friends on it goes on past its breath, for as long as there is life enough; the same on both sides. */
    public boolean driven() {
        return friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal() && (lastsToTheEnd() || getHealth() > getMaxHealth() * LIFE_FLOOR);
    }
    /** Only a Bonded one throws itself after its owner in the air, and takes them on its back. */
    boolean catches() { return !down() && rideable() && friendship() == CreatureBond.Friendship.BONDED; }
    boolean lastsToTheEnd() { return friendship() == CreatureBond.Friendship.BONDED; }
    /** What it wants in the air when nobody flies it. */
    FlightInput wish() { return isNoAi() ? FlightInput.glide(Vec.yawOf(flight.sim.axes()[2])) : behaviour.fly(); }
    WyvernVoice voice() { return voice; }
    WyvernManners manners() { return manners; }
    WyvernBehaviour behaviour() { return behaviour; }
    /** Says something with its head: about somebody, or about a place when {@code who} is null. */
    void sign(Sign sign, Entity who, Vec3 at) {
        entityData.set(SIGN_WHO, who == null ? 0 : who.getId());
        entityData.set(SIGN_AT, at.toVector3f());
        entityData.set(SIGN, ((entityData.get(SIGN) >> 4) + 1 & 0xffffff) << 4 | sign.ordinal());
    }
    // client: what its head says, and about what
    public int signSerial() { return entityData.get(SIGN) >> 4; }
    public Sign sign() { return Sign.of(entityData.get(SIGN) & 15); }
    /** Null when it means nothing in particular. */
    public Vec3 signed(float partial) {
        int who = entityData.get(SIGN_WHO);
        Entity one = who == 0 ? null : level().getEntity(who);
        if (one != null) return one.getEyePosition(partial);
        var at = entityData.get(SIGN_AT);
        return who != 0 || at.lengthSquared() == 0 ? null : new Vec3(at.x, at.y, at.z);
    }
    /** Server: a figure of its own under a rider, whose machine flies it. */
    void rolls(dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightFigure figure, int dir) {
        tellRider(WyvernFlightPayload.PLAY, figure.ordinal() << 1 | (dir > 0 ? 1 : 0), flight.sim.state());
    }
    /** Every sound it makes goes along with it, however fast it flies. */
    @Override public void playSound(SoundEvent sound, float volume, float pitch) {
        if (!isSilent()) level().playSound(null, this, sound, getSoundSource(), volume, pitch);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide) return;
        if (INDIVIDUALITY.equals(key)) individuality = null;
        if (BIRTH.equals(key)) cradle.told(entityData.get(BIRTH));
        if (CRADLE.equals(key)) cradle.egg(entityData.get(CRADLE));
        if (CLIMB.equals(key)) cradle.way(entityData.get(CLIMB));
        if (BLOWING.equals(key) && blowing()) effort.lit(mountStamina());
        if (VEILED.equals(key)) {
            veiledAt = tickCount;
            if (tickCount > 1) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.petals(core(), 5 * getScale(), getDeltaMovement().scale(.3), getRandom());
        }
        if (!ACTION.equals(key)) return;
        int action = entityData.get(ACTION);
        if ((action & GESTURE) != 0) {
            var next = kind.library.gesture(action & 255);
            // a held fire that comes while it is being thrown is the same fire
            gestureGoesOn = kind.breath.fire() && next.held() && gesture != null && gesture.name().equals(BOLT) && tickCount - gestureAt < gesture.ticks();
            gesture = next;
            gestureSerial = action >>> SERIAL;
            gestureAt = tickCount - (gestureGoesOn ? (int) Math.ceil(next.from() * 20) : 0);
        } else {
            String before = clip.name();
            clip = kind.library.clip(action & 255);
            effort.began(clip.name(), before, tickCount);
            clipSerial = action >>> SERIAL;
        }
    }
    // client: what is playing
    public WyvernLibrary.Clip clip() { return clip; }
    public int clipSerial() { return clipSerial; }
    public WyvernLibrary.Clip gesture() { return gesture; }
    public int gestureSerial() { return gestureSerial; }
    /** Whether it took over from the one before it, and began where that one was. */
    public boolean gestureGoesOn() { return gestureGoesOn; }
    private boolean gestureGoesOn;
    public FlightTrack track() { return track; }
    private double[] carried;
    private int carriedAt;
    /** Client: how its rider was flying when it took them just now, or null when it caught them out of a fall. Told once. */
    public double[] carried() {
        double[] on = carried != null && tickCount - carriedAt < 40 ? carried : null;
        carried = null;
        return on;
    }
    public void receive(WyvernFlightPayload told) {
        if (told.kind() == WyvernFlightPayload.CARRY) {
            carried = told.state().v;
            carriedAt = tickCount;
        } else if (told.kind() != WyvernFlightPayload.MOMENT) {
            if (piloted != null && corrected != null) corrected.accept(told);
        } else if (piloted == null) track.receive(told.state());
    }
    /** The rider's own machine: the flight being worked out here, and who hears when the server has something to say about it. */
    public FlightSim piloted;
    public java.util.function.Consumer<WyvernFlightPayload> corrected;
    public int flightId() { return entityData.get(FLIGHT); }
    /** Client: the moment of its flight as it is on this side right now; null on the ground. */
    public FlightState moment() { return piloted != null ? piloted.state() : aloft ? track.now() : null; }
    public FlightState moment(float partial) { return piloted != null ? piloted.state() : aloft ? track.at(partial) : null; }
    public Vec3 mouth() { return mouth; }
    /** Where its mouth was last drawn and which way it blew, for the flame. */
    public void mouth(Vec3 at, Vec3 along) {
        mouth = at;
        breath = along;
        mouthAt = tickCount;
    }

    // ---- up and down

    boolean canTakeWing() {
        Vec3 core = core();
        return !isDeadOrDying() && !down() && !ground.rising() && rideable() && flight.sim.stamina > 8 && FlightRoom.clear(level(), this, new double[]{core.x, core.y, core.z}, 4);
    }
    void takeWing(double ahead, double up) {
        Vec3 core = core();
        flight.begin(ground.yaw, new double[]{core.x, core.y, core.z}, ahead, up);
        flightBegan();
        if (!ridden() && behaviour.target() != null) behaviour.forgetTarget();
    }
    /** Its owner called it from near enough to fly over. */
    @Override public void summon() { behaviour.summon(); }
    @Override public boolean coming() { return behaviour.coming(); }
    Player falling() { return behaviour.falling(); }
    dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightEscort escort() { return behaviour.escort(); }
    WyvernHerd herd() { return behaviour.herd(); }
    /** It has its owner, in the middle of the air. */
    void seize(Player owner) {
        inputs.clear();
        behaviour.forgetTarget();
        owner.resetFallDistance();
        if (owner instanceof ServerPlayer player) player.stopFallFlying();
        boolean flees = behaviour.escape().after() == owner;
        if (!owner.startRiding(this, true)) return;
        flight.caught();
        if (flees) behaviour.escape().taken(owner);
        voice.say(WyvernVoice.CALL);
    }
    /** Blocks from which somebody gets hold of it in the air. */
    public static final double GRASP = 8;
    /** Whether its owner can swing onto its back as it flies: no call and no landing needed for that. */
    public boolean boards(Player player) {
        if (!flying() || !isAlive() || ridden() || down() || !rideable() || !mayRide(player) || player.isPassenger() || player.isSecondaryUseActive()) return false;
        Vec3 eye = player.getEyePosition();
        double near = getBoundingBox().distanceToSqr(eye);
        for (WyvernPart part : parts) near = Math.min(near, part.getBoundingBox().distanceToSqr(eye));
        return near <= GRASP * GRASP;
    }
    public void board(Player player) {
        if (level().isClientSide || !boards(player) || !inSight(player)) return;
        inputs.clear();
        behaviour.forgetTarget();
        player.resetFallDistance();
        if (player instanceof ServerPlayer flyer) flyer.stopFallFlying();
        if (player.startRiding(this, true)) flight.boarded();
    }
    /** It has come a long way to its owner's call: here it is, in the air and on its way in, with breath left. */
    void arrive(double x, double y, double z, float yaw, double speed) {
        if (flight.flying()) flight.stop();
        moveTo(x, y, z, yaw, 0);
        flight.sim.stamina = Math.max(flight.sim.stamina, flight.sim.capacity * .5);
        takeWing(speed, 0);
    }
    void touchDown() {
        settle();
        FlightSim sim = flight.sim;
        double level = Math.hypot(sim.v[0], sim.v[2]);
        Set<String> moods = moods();
        if (sim.v[1] < -5) moods.add("fast_fall");
        if (level > 7) moods.add("fast");
        if (sim.stamina < sim.capacity * .1) moods.add("spent");
        double yaw = level > 3 ? Math.atan2(-sim.v[0], -sim.v[2]) : Vec.yawOf(sim.axes()[2]);
        boolean on = rider() != null && inputs.running(level().getGameTime());
        flight.stop();
        entityData.set(FLIGHT, 0);
        if (on && level > 5 && sim.stamina > 0) ground.landRunning(yaw, level);
        else ground.land(kind.library.pick("land", getRandom().nextDouble(), moods), yaw, level);
        behaviour.landed();
        playSound(ModSounds.WYVERN_LAND.get(), 1.6F, voice.pitch());
    }

    /** Stands it on the ground it came down to, clear of the walls: in the air it is allowed closer to both. */
    void settle() {
        double floor = floorUnder(getX(), getZ());
        double x = getX(), z = getZ(), y = Math.max(getY(), floor);
        for (double up : new double[]{0, 1}) for (double out : new double[]{0, .5, 1}) for (int i = 0; i < (out == 0 ? 1 : 8); i++) {
            double a = i * Math.PI / 4, nx = x + Math.cos(a) * out, nz = z + Math.sin(a) * out;
            if (!level().noCollision(this, getDimensions(getPose()).makeBoundingBox(nx, y + up, nz).deflate(1e-4))) continue;
            setPos(nx, y + up, nz);
            return;
        }
        setPos(x, y, z);
    }

    /** The top of whatever is under a place, water and lava included; far below when there is nothing near. */
    public double floorUnder(double x, double z) {
        double from = getY() + 1.2 * getScale();
        if (!FlightRoom.there(level(), BlockPos.containing(x, from, z))) return getY() - 64;
        Vec3 top = new Vec3(x, from, z);
        HitResult hit = level().clip(new ClipContext(top, top.add(0, -96, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        return hit.getType() == HitResult.Type.MISS ? from - 96 : hit.getLocation().y;
    }
    /** The top of the solid ground under a place, looked for from this far over its feet, in its own size, to a leg's reach below. */
    public double standingUnder(double x, double z, double over) {
        double from = getY() + over * getScale(), deep = getY() - 2 * getScale();
        if (!FlightRoom.there(level(), BlockPos.containing(x, from, z))) return getY();
        HitResult hit = level().clip(new ClipContext(new Vec3(x, from, z), new Vec3(x, deep, z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? deep : hit.getLocation().y;
    }
    public boolean dryUnder() {
        return dryUnder(getX(), getZ());
    }
    boolean dryUnder(double x, double z) {
        BlockPos at = BlockPos.containing(x, floorUnder(x, z) - .05, z);
        return FlightRoom.there(level(), at) && level().getFluidState(at).isEmpty();
    }
    private int boxedAt = -100;
    private boolean boxed;
    /** Walls all round it, nearer than it can fly out between: the only way is up. */
    boolean boxed() {
        if (tickCount - boxedAt < 5 && tickCount >= boxedAt) return boxed;
        boxedAt = tickCount;
        Vec3 from = core().add(0, -1.2 * getScale(), 0);
        int walls = 0;
        for (int i = 0; i < 8; i++) {
            Vec3 to = from.add(Math.cos(i * Math.PI / 4) * WyvernLanding.BOXED, 0, Math.sin(i * Math.PI / 4) * WyvernLanding.BOXED);
            if (!FlightRoom.there(level(), BlockPos.containing(to))) continue;
            var hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (hit.getType() != HitResult.Type.MISS && !level().getBlockState(hit.getBlockPos()).is(net.minecraft.tags.BlockTags.LEAVES)) walls++;
        }
        return boxed = walls >= 6;
    }
    /** Whether it can go straight up from where it is. */
    boolean openAbove() {
        Vec3 core = core();
        return FlightRoom.clear(level(), this, new double[]{core.x, core.y, core.z}, 3);
    }
    /** Whether nothing stands between it and a place it means to come down to. */
    boolean sees(WyvernLanding.Spot spot) {
        return level().clip(new ClipContext(core(), new Vec3(spot.x(), spot.y() + coreUp() + .5, spot.z()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
    boolean wallAhead(double seconds) {
        double[] v = flight.sim.v;
        Vec3 from = core(), to = from.add(v[0] * seconds, v[1] * seconds, v[2] * seconds);
        return FlightRoom.there(level(), BlockPos.containing(to))
                && level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
    }

    // ---- its blows

    public boolean fairGame(LivingEntity victim) {
        if (victim == this || !victim.isAlive() || victim.isInvulnerable() || victim instanceof ArmorStand || victim.isSpectator()
                || hasPassenger(victim) || !canAttack(victim)) return false;
        if (!owned() || company.fights(victim)) return true;
        if (victim instanceof Player || victim instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        LivingEntity owner = getOwner();
        return owner == null || !owner.isAlliedTo(victim);
    }
    private float strength() { return (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) / kind.might.bite()); }
    private boolean strike(LivingEntity victim, double damage, double push) {
        if (!victim.hurt(damageSources().mobAttack(this), (float) damage)) return false;
        vitals.combat();
        if (push > 0) {
            victim.knockback(push, getX() - victim.getX(), getZ() - victim.getZ());
            victim.hurtMarked = true;
        }
        if (rider() != null) behaviour.share(CreatureBond.Experience.TRAIN);
        return true;
    }
    /** The jaws close on the nearest thing in front of them. */
    void bite() {
        Vec3 jaws = at(axes(), 0, kind.neckUp(true) - (flying() ? .05 : .15), kind.neckAhead() + kind.reach() + .1);
        LivingEntity best = null;
        double near = 4 * Math.clamp(WyvernAge.size(ageDays()), .35, 1.6);
        NestWatch nest = behaviour.watch();
        boolean nests = nest.on();
        if (nests && nest.takes(jaws, near)) {
            playSound(voice.bite(), 1.4F, voice.pitch());
            return;
        }
        if (nests && nest.swoops()) near = NestSwoop.narrow(kind);
        double wide = 2 * near + .5;
        LivingEntity only = ridden() ? null : nests && nest.swoops() ? nest.foe() : behaviour.game(); // what it hunts, and not what stands beside it
        boolean idle = (owned() || nests) && !ridden() && only == null && behaviour.target() == null; // what it bit at is dead: nobody else is meant
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(jaws, wide, wide, wide), one -> !idle && (only == null || one == only) && fairGame(one))) {
            double d = Math.sqrt(victim.getBoundingBox().distanceToSqr(jaws));
            if (d < near) {
                near = d;
                best = victim;
            }
        }
        reveal();
        playSound(voice.bite(), 1.4F, voice.pitch());
        if (best != null) strike(best, getAttributeValue(Attributes.ATTACK_DAMAGE), .6);
    }
    /** Charging on its feet: whatever the horns meet first, or nothing. */
    LivingEntity ram(double damage) {
        Vec3 horns = at(axes(), 0, -.3, 2.6);
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(horns, 3.5, 3.5, 3.5), this::fairGame))
            if (strike(victim, damage * strength(), 1.9)) {
                playSound(voice.bite(), 1.6F, voice.pitch());
                return victim;
            }
        return null;
    }
    /** Striking out of a dive: everything on its way, once each. */
    void strikeThrough(Set<Entity> struck, double damage) {
        AABB way = getBoundingBox().inflate(2.2).expandTowards(getDeltaMovement());
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, way, this::fairGame))
            if (struck.add(victim) && strike(victim, damage * strength(), 1.6)) playSound(voice.bite(), 1.8F, voice.pitch());
    }
    /** Cutting with its wings: everything in line with them, from tip to tip, once each. */
    void cutThrough(Set<Entity> struck, double damage) {
        double[][] axes = axes();
        double[] r = axes[0], u = axes[1], f = axes[2];
        double size = getScale(), half = CUT_HALF * size, on = Math.max(2, getDeltaMovement().length()) * .75;
        Vec3 core = core();
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(core, 2, 2, 2).inflate(half + on), this::fairGame)) {
            Vec3 to = victim.getBoundingBox().getCenter().subtract(core);
            double wide = victim.getBbWidth() / 2, tall = victim.getBbHeight() / 2, out = Math.max(wide, tall);
            double side = to.x * r[0] + to.y * r[1] + to.z * r[2], over = to.x * u[0] + to.y * u[1] + to.z * u[2], ahead = to.x * f[0] + to.y * f[1] + to.z * f[2];
            if (Math.abs(side) > half + wide || Math.abs(over) > 1.5 * size + out || Math.abs(ahead) > 1.6 * size + on + wide) continue;
            if (struck.add(victim) && strike(victim, damage * strength(), .9)) {
                playSound(ModSounds.WYVERN_CUT.get(), 2, voice.pitch());
                if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY(.6), victim.getZ(), 1, 0, 0, 0, 0);
            }
        }
    }
    /** It ran or flew into something at this many blocks a second. */
    void crash(double speed) {
        if (speed > 12) manners.shaken(1);
        playSound(ModSounds.WYVERN_LAND.get(), 1.8F, voice.pitch());
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.4, getZ(), 14, 1, .7, 1, .05);
        float harm = (float) (speed - 9) * .3F;
        if (harm > 0 && getHealth() > harm + 1) hurt(damageSources().flyIntoWall(), harm);
    }

    boolean breathe(boolean asked) {
        if (tickCount < shotAgain || down()) return false;
        if (!rideable() || held >= WyvernAge.holds(ageDays())) return false;
        if (flight.sim.stamina < 2 * kind.breath.cost() * effortCost()) {
            if (asked && rider() != null) WyvernBehaviour.tell(rider(), "winded");
            return false;
        }
        boolean drawn = flight.flying() ? flight.breathe() : ground.breathe();
        if (drawn) reveal();
        return drawn;
    }
    /** Without a rider: fire for this many ticks. */
    boolean breatheFor(int ticks) {
        if (!breathe(false)) return false;
        blowFor = ticks;
        entityData.set(BLOWING, true);
        return true;
    }
    /** Breath it gets back a second while it glides slowly; none while there is fire in its chest. */
    public double glideRest() { return blowing() || breathing() ? 0 : GLIDE_REST * traitSheet().multiplier(CreatureStat.STAMINA_RECOVERY); }
    private int blowFor, held;
    /** Whether the fire is held: by its rider's hand, or its own will. It goes out while there is still enough in it to fly on. */
    public boolean blowing() { return entityData.get(BLOWING); }
    /** Whether the breath it holds, or held last, is the one that raises a wall. */
    public boolean walling() { return entityData.get(WALLING); }
    /** The key of its second breath, held; the first goes before it. */
    private boolean asksForWall(long now) { return kind.walls() && inputs.chargeHeld(now) && !inputs.breathHeld(now); }
    private void hold() {
        if (blowFor > 0) blowFor--;
        long now = level().getGameTime();
        boolean wall = rider() != null && asksForWall(now);
        if (wall || rider() == null || inputs.breathHeld(now)) entityData.set(WALLING, wall);
        boolean asked = down() ? false : rider() != null ? (flight.flying() || !ground.clip().equals("run")) && (wall || inputs.breathHeld(now)) : blowFor > 0;
        // the young run out of breath long before they run out of fire
        held = !asked ? 0 : blowing() ? held + 1 : held;
        entityData.set(BLOWING, asked && held < WyvernAge.holds(ageDays()) && flight.sim.stamina > (blowing() ? 1 : 2) * kind.breath.cost() * effortCost());
    }
    /** Filling its chest or blowing, on either side. */
    public boolean breathing() {
        if (!level().isClientSide) return flight.breathing() || !flight.flying() && ground.clip().startsWith("breath");
        if (!aloft) return clip.name().startsWith("breath") && isAlive();
        return burning(0, 0);
    }
    /** Client, on the wing: whether it is this far into a breath of fire, with this much of it left. */
    private boolean burning(double in, double left) {
        if (gesture == null || !gesture.name().startsWith("fire")) return false;
        double age = (tickCount - gestureAt) / 20.0;
        return age >= in && (gesture.held() ? blowing() || kind.breath.shot() > 0 && age < kind.draws() + .15 : age < gesture.seconds() - left);
    }
    /**
     * Where the flame goes: to what its rider looks at, or its prey, as far round as the neck turns. The rider's own machine
     * works it out from the view as it is; everyone else's is told by the server.
     */
    public Vec3 aim(float partial) {
        double[][] axes = axes();
        double[] r = axes[0], u = axes[1], f = axes[2];
        Player rider = rider();
        Vec3 front = at(axes, 0, kind.neckUp(true) + .05, kind.neckAhead() + 1.6), to;
        if (level().isClientSide && (rider == null || !rider.isLocalPlayer())) {
            var told = entityData.get(AIM);
            return told.lengthSquared() < .5F ? new Vec3(f[0], f[1], f[2]) : new Vec3(told.x, told.y, told.z);
        }
        if (rider != null) {
            Vec3 eyes = seat(axes, 0).add(u[0] * EYES, u[1] * EYES, u[2] * EYES);
            to = eyes.add(rider.calculateViewVector(rider.getViewXRot(partial), rider.getViewYRot(partial)).scale(AIMED_AT)).subtract(front);
        } else if (behaviour.target() != null) to = behaviour.target().getBoundingBox().getCenter().subtract(front);
        else to = new Vec3(f[0], f[1], f[2]);
        double x = to.x * r[0] + to.y * r[1] + to.z * r[2], y = to.x * u[0] + to.y * u[1] + to.z * u[2], z = to.x * f[0] + to.y * f[1] + to.z * f[2];
        double yaw = Vec.clamp(Math.atan2(x, z), -1.35, 1.35), pitch = Vec.clamp(Math.atan2(y, Math.hypot(x, z)), -1.15, .95);
        x = Math.sin(yaw) * Math.cos(pitch);
        y = Math.sin(pitch);
        z = Math.cos(yaw) * Math.cos(pitch);
        return new Vec3(r[0] * x + u[0] * y + f[0] * z, r[1] * x + u[1] * y + f[1] * z, r[2] * x + u[2] * y + f[2] * z);
    }
    /** About where the mouth is with the neck turned that way. */
    Vec3 muzzle(Vec3 along) {
        double[][] axes = axes();
        double[] f = axes[2];
        return at(axes, 0, kind.neckUp(flying()), kind.neckAhead()).add(along.add(f[0] * .6, f[1] * .6, f[2] * .6).normalize().scale(kind.reach() * getScale()));
    }
    /** How far the flame gets from here before it meets a block. */
    public double flameReach(Vec3 from, Vec3 along) {
        return clear(from, along, kind.breath.shot() > 0 && !blowing() ? shotReach() : breathReach());
    }
    double clear(Vec3 from, Vec3 along, double most) {
        if (!FlightRoom.there(level(), BlockPos.containing(from.add(along.scale(most))))) return most;
        HitResult wall = level().clip(new ClipContext(from, from.add(along.scale(most)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return wall.getType() == HitResult.Type.MISS ? most : wall.getLocation().distanceTo(from);
    }
    /**
     * One tick of the flame: a stream that burns and shoves. Whoever fire cannot hurt still takes the shove's share, which is
     * the part that armour answers.
     */
    void burn(boolean spending) {
        boolean first = tickCount - burnt > 1;
        burnt = tickCount;
        if (!kind.breath.fire()) {
            if (first) {
                flamed = 0;
                single = spending && !blowing();
                if (single && walling()) return; // let go of before any of it came
                else if (single && kind.breath.ice()) spines();
                else if (single && kind.breath.spring()) {
                    loosing = -1;
                    thorns();
                }
                else if (single) shoot();
            }
            if (!single && kind.breath.ice()) freeze(spending);
            else if (!single && kind.breath.spring()) flourish(spending);
            else if (!single) gust(spending);
            return;
        }
        if (spending) flight.sim.stamina = Math.max(0, flight.sim.stamina - kind.breath.cost() / 20 * effortCost());
        if (flamed++ % 5 != 0) return;
        Vec3 along = aim(1), from = muzzle(along);
        double most = breathReach(), open = clear(from, along, most);
        if (open < most) {
            Vec3 end = from.add(along.scale(open + .4));
            WyvernFrost.melt((ServerLevel) level(), end, Math.clamp(breathShape().wide(open), 2.3, 4));
            WyvernGrief.scorch(this, (ServerLevel) level(), from.add(along.scale(open - .3)), along, breathShape().wide(open));
        }
        Set<LivingEntity> met = new HashSet<>();
        for (LivingEntity victim : streamed(from, along)) {
            met.add(victim);
            if (!scorched(victim, BREATH)) continue;
            victim.push(along.x * .22, .04, along.z * .22);
            victim.hurtMarked = true;
        }
        if (blowing()) for (LivingEntity victim : near()) if (!met.contains(victim) && scorched(victim, BREATH * AROUND_SHARE)) thrown(victim, FIRE_THROWS, .12);
    }
    /** Whoever its stream is on, with nothing between the two. */
    java.util.List<LivingEntity> streamed(Vec3 from, Vec3 along) {
        BreathShape shape = breathShape();
        return level().getEntitiesOfClass(LivingEntity.class, new AABB(from, from.add(along.scale(shape.reach()))).inflate(shape.wide(shape.reach()) + 1), victim -> {
            Vec3 to = victim.getBoundingBox().getCenter().subtract(from);
            double half = victim.getBbWidth() / 2, off = to.length();
            // what is half behind something is still in it
            return shape.holds(to, along, half) && fairGame(victim) && (off < 1 || clear(from, to.scale(1 / off), off) > off - half - 1.3);
        });
    }
    private static float spared(LivingEntity victim) { return victim instanceof Player || victim instanceof OwnableEntity pet && pet.getOwnerUUID() != null ? SPARES : 1; }
    private boolean scorched(LivingEntity victim, float damage) {
        float whole = damage * strength() * breathShape().force() * spared(victim);
        victim.invulnerableTime = 0;
        boolean struck = victim.hurt(damageSources().mobAttack(this), whole * .4F);
        if (!victim.fireImmune()) {
            victim.invulnerableTime = 0;
            struck |= victim.hurt(damageSources().source(DamageTypes.ON_FIRE, this), whole * .6F);
            victim.igniteForSeconds(BREATH_BURN);
        }
        if (struck) vitals.combat();
        return struck;
    }

    // ---- all round it, while it holds its breath

    /** How far from its core that goes. */
    public double around() { return AROUND * getScale(); }
    /** Whoever is that near it with nothing between them. */
    java.util.List<LivingEntity> near() {
        Vec3 core = core();
        double most = around();
        return level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(core, 2 * most, 2 * most, 2 * most), victim -> {
            if (!fairGame(victim) || victim.getBoundingBox().distanceToSqr(core) > most * most) return false;
            Vec3 way = victim.getBoundingBox().getCenter().subtract(core);
            double far = way.length();
            return far < 1 || clear(core, way.scale(1 / far), far) > far - .6;
        });
    }
    /** Away from it, the harder the nearer. */
    void thrown(LivingEntity victim, double hard, double up) {
        Vec3 out = away(core(), victim.position(), getForward());
        double push = hard * (1 - .4 * Math.min(1, victim.position().subtract(core()).horizontalDistance() / around())) * (1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        victim.push(out.x * push, up * push / hard, out.z * push);
        victim.hurtMarked = true;
    }
    /** The flat way from one to the other; from right over it, behind it. */
    static Vec3 away(Vec3 from, Vec3 to, Vec3 ahead) {
        Vec3 out = to.subtract(from).multiply(1, 0, 1);
        return out.lengthSqr() > .01 ? out.normalize() : ahead.multiply(-1, 0, -1).normalize();
    }

    // ---- the wind it breathes, and the lightning the rain makes of it

    private int burnt = -9, shotAgain, chargedUntil;
    /** The breath under way is one shot, let go as soon as its key was. */
    private boolean single;

    /** Where rain falls on it, it takes up its charge, and keeps it for a while. */
    private void gather() {
        if (!kind.breath.wind() || !landHere()) return;
        int now = level().isRainingAt(BlockPos.containing(getX(), getY() + coreUp() + 1, getZ())) ? level().isThundering() ? 2 : 1 : 0;
        if (now > 0) {
            chargedUntil = tickCount + CHARGE_LASTS;
            entityData.set(STORM, (byte) now);
        } else if (storm() > 0 && tickCount > chargedUntil) entityData.set(STORM, (byte) 0);
    }
    boolean blown(LivingEntity victim, float damage, int storm) {
        victim.invulnerableTime = 0;
        if (!victim.hurt(storm > 0 ? damageSources().source(DamageTypes.LIGHTNING_BOLT, this) : damageSources().mobAttack(this), damage * strength() * breathShape().force() * spared(victim))) return false;
        vitals.combat();
        if (rider() != null) behaviour.share(CreatureBond.Experience.TRAIN);
        return true;
    }
    /** A single shot: the first thing in its way is thrown back, and a charged one leaps on from it. */
    private void shoot() {
        int storm = storm();
        shotAgain = tickCount + SHOT_WAIT - (int) (kind.draws() * 20);
        flight.sim.stamina = Math.max(0, flight.sim.stamina - SHOT_COST * effortCost());
        level().broadcastEntityEvent(this, SHOT_FIRED);
        Vec3 along = aim(1), from = muzzle(along);
        double reach = clear(from, along, shotReach());
        LivingEntity first = inTheWay(from, along, reach);
        if (first == null) return;
        Set<LivingEntity> hit = new HashSet<>();
        for (LivingEntity victim = first; victim != null && hit.size() <= LEAPS; ) {
            hit.add(victim);
            if (blown(victim, SHOT[storm], storm) && victim == first) {
                double held = 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
                victim.push(along.x * 1.5 * held, (.35 + Math.max(0, along.y) * .6) * held, along.z * 1.5 * held);
                victim.hurtMarked = true;
            }
            if (storm == 0) return;
            Vec3 at = victim.getBoundingBox().getCenter();
            LivingEntity next = null;
            double best = LEAP_FAR;
            for (LivingEntity one : level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, 2 * LEAP_FAR, 2 * LEAP_FAR, 2 * LEAP_FAR), this::fairGame)) {
                double d = one.getBoundingBox().getCenter().distanceTo(at);
                if (hit.contains(one) || d >= best || !victim.hasLineOfSight(one)) continue;
                best = d;
                next = one;
            }
            if (next != null && hit.size() <= LEAPS) arc((ServerLevel) level(), at, next.getBoundingBox().getCenter());
            victim = next;
        }
    }
    /** The first thing a shot would meet. */
    LivingEntity inTheWay(Vec3 from, Vec3 along, double reach) {
        double near = reach + 1, wide = flying() ? BreathShape.SHOT_WIDER : BreathShape.SHOT_WIDE;
        LivingEntity first = null;
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, new AABB(from, from.add(along.scale(reach))).inflate(3 + wide), this::fairGame)) {
            Vec3 to = victim.getBoundingBox().getCenter().subtract(from);
            double far = to.dot(along);
            if (far < 0 || far > near || to.subtract(along.scale(far)).length() > wide + Math.max(victim.getBbWidth(), victim.getBbHeight()) / 2) continue;
            near = far;
            first = victim;
        }
        return first;
    }
    /** Lightning leaping between two places, for everyone about to see. */
    private void arc(ServerLevel server, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        var spark = net.minecraft.core.particles.ColorParticleOption.create(dev.zsskayr.merlins_inferno.registry.ModParticles.WYVERN_ARC.get(), 0xFF000000 | coat().neon());
        // none of them at a speed of so much is one of them at that very speed
        for (var player : server.players()) server.sendParticles(player, spark, true, from.x, from.y, from.z, 0, way.x, way.y, way.z, 1);
    }
    private void spines() {
        shotAgain = tickCount + SPINES_WAIT - (int) (kind.draws() * 20);
        flight.sim.stamina = Math.max(0, flight.sim.stamina - SPINES_COST * effortCost());
        level().broadcastEntityEvent(this, SHOT_FIRED);
        frost.spines();
    }
    /** Until its thorns leave the tail that swings, in ticks. */
    private int loosing = -1;
    void loose() {
        loosing = THORNS_LOOSE;
        shotAgain = tickCount + THORNS_WAIT;
    }
    private void thorns() {
        shotAgain = Math.max(shotAgain, tickCount + THORNS_WAIT - THORNS_LOOSE);
        flight.sim.stamina = Math.max(0, flight.sim.stamina - THORNS_COST * effortCost());
        level().broadcastEntityEvent(this, SHOT_FIRED);
        roots.thorns();
    }
    private void flourish(boolean spending) {
        if (spending) flight.sim.stamina = Math.max(0, flight.sim.stamina - kind.breath.cost() / 20 * effortCost());
        roots.blow(flamed++);
    }
    private void freeze(boolean spending) {
        if (spending) flight.sim.stamina = Math.max(0, flight.sim.stamina - kind.breath.cost() / 20 * effortCost());
        frost.blow(flamed++, walling());
    }
    /** One tick of the gust, which lets go of a wave every half second. */
    private void gust(boolean spending) {
        if (spending) flight.sim.stamina = Math.max(0, flight.sim.stamina - kind.breath.cost() / 20 * effortCost());
        if (flamed++ % WindPulse.EVERY != 0) return;
        Vec3 along = aim(1), carried = flying() ? getDeltaMovement() : Vec3.ZERO;
        WindPulse pulse = WindPulse.of(muzzle(along), along, carried, breathShape());
        waves.add(new Wave(pulse, tickCount, storm(), new HashSet<>()));
        for (LivingEntity victim : near()) {
            Vec3 at = victim.getBoundingBox().getCenter();
            if (pulse.meets(at.subtract(pulse.from()), victim.getBbWidth() / 2)) continue; // the wave itself does
            blown(victim, WIND_BEAT * GUST[storm()] * AROUND_SHARE, storm());
            thrown(victim, WIND_THROWS, .45);
            if (storm() > 0) arc((ServerLevel) level(), core(), at);
        }
        playSound((storm() == 0 ? ModSounds.WYVERN_GUST : storm() == 1 ? ModSounds.WYVERN_GUST_RAIN : ModSounds.WYVERN_GUST_STORM).get(), 2.2F, voice.pitch());
    }
    private record Wave(WindPulse pulse, int born, int storm, Set<LivingEntity> struck) {}
    private final java.util.List<Wave> waves = new java.util.ArrayList<>();
    /** The grass its waves have gone over, and how often; forgotten once it has let the place be for a while. */
    private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap worn = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
    private static final int LETS_BE = 100, WORN_MOST = 8192;
    /** The waves on their way: each throws back whatever its front goes over, once, and in the rain burns through it besides. */
    private void rollWaves() {
        waves.removeIf(wave -> tickCount - wave.born > WindPulse.LASTS);
        if (!worn.isEmpty() && (tickCount - burnt > LETS_BE || worn.size() > WORN_MOST)) worn.clear();
        for (Wave wave : waves) {
            WindPulse pulse = wave.pulse;
            double t = tickCount - wave.born;
            if (t < 1) continue;
            Vec3 from = pulse.mouth(t), along = pulse.along();
            double open = clear(from, along, pulse.reach()) + .8;
            WyvernGrief.tear(this, (ServerLevel) level(), from, along, t < 2 ? 0 : pulse.ahead(t - 1), pulse.ahead(t), 1.5 + pulse.wide(pulse.ahead(t)), worn);
            for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, new AABB(pulse.mouth(t - 1), from.add(along.scale(pulse.ahead(t)))).inflate(pulse.strikes(pulse.reach()) + 1), this::fairGame)) {
                Vec3 to = victim.getBoundingBox().getCenter().subtract(from);
                double far = to.dot(along), wide = victim.getBbWidth() / 2;
                if (far > open + wide || !pulse.passes(far - wide, t) && !pulse.passes(far, t) || !pulse.meets(to, wide)) continue;
                if (!wave.struck.add(victim)) continue;
                double push = .75 * (1 - .5 * Math.max(0, far) / pulse.reach()) * (1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                blown(victim, WIND_BEAT * GUST[wave.storm], wave.storm);
                victim.push(along.x * push, (.4 + Math.max(0, along.y) * .5) * push, along.z * push);
                victim.hurtMarked = true;
                if (wave.storm > 0) arc((ServerLevel) level(), pulse.front(t), victim.getBoundingBox().getCenter());
            }
        }
    }

    // ---- out of sight

    public boolean veiled() { return entityData.get(VEILED); }
    void veil(boolean on) { entityData.set(VEILED, on); }
    /** It, or whoever is on its back, while it is out of sight. */
    public static boolean unseen(LivingEntity one) { return one instanceof WyvernEntity it && it.veiled() || one.getVehicle() instanceof WyvernEntity under && under.veiled()
            || dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem.hides(one); }
    public static void lost(Level level, AABB there) { WyvernVeil.lost(level, there); }
    /** Asked for with this rider's key, or by itself with none. */
    void vanish(Player rider) {
        if (WyvernAge.grown(ageDays())) veil.ask(rider);
        else WyvernBehaviour.tell(rider, "not_grown");
    }
    /** One of the two has given both away. */
    public void reveal() { if (!level().isClientSide) veil.broken(); }
    /** Hurt with nobody on its back it may well slip out of sight. */
    boolean slips() {
        if (!kind.vanishes() || !WyvernAge.grown(ageDays()) || ridden() || !veil.ready() || getRandom().nextBoolean()) return false;
        veil.ask(null);
        return true;
    }
    LivingEntity hunted() { return behaviour.target(); }
    void forget() { behaviour.forgetTarget(); }
    /** A young one of its owner's was hurt by this one. */
    void guards(LivingEntity by) { behaviour.guards(by); }
    /** Client: since when, and how far it is gone by now. */
    private int veiledAt;
    private float gone, goneO;
    public float gone(float partial) { return Mth.lerp(partial, goneO, gone); }
    @Override public boolean isInvisible() { return veiled() || super.isInvisible(); }

    // ---- thrown aside

    private int untouchable = -1, dodgeAgain;
    /** It has just thrown itself aside: for a moment nothing finds it, nor whoever is on its back. */
    void dodged() {
        flight.sim.stamina = Math.max(0, flight.sim.stamina - DODGE_COST * effortCost());
        playSound(ModSounds.WYVERN_DODGE.get(), 2.5F, voice.pitch());
        if (tickCount < dodgeAgain) return; // the rider's machine may not be the judge of that
        dodgeAgain = tickCount + (int) (FlightSim.AGAIN * 20) - 4;
        untouchable = tickCount + UNTOUCHED;
    }
    public boolean untouchable() { return tickCount <= untouchable; }

    // ---- being hurt

    @Override public boolean isInvulnerableTo(DamageSource source) {
        if (kind.breath.ice() && source.is(DamageTypeTags.IS_FREEZING)) return true;
        if (source.is(DamageTypes.FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN)) return true;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.isInvulnerableTo(source);
        return down() || emerging() || perched() && source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || untouchable() || fromOwner(source.getEntity()) || fromOwner(source.getDirectEntity()) || super.isInvulnerableTo(source);
    }
    private boolean fromOwner(Entity entity) { return entity instanceof Player player && owned() && isOwnedBy(player); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) { resetFallDistance(); }

    @Override protected void actuallyHurt(DamageSource source, float amount) {
        float before = getHealth();
        super.actuallyHurt(source, amount);
        float dealt = before - getHealth();
        if (level().isClientSide || dealt <= 0 || isDeadOrDying()) return;
        vitals.combat();
        if (source.getEntity() instanceof LivingEntity attacker) behaviour.wounded(attacker);
        if (source.is(DamageTypes.FLY_INTO_WALL)) return;
        manners.shaken(dealt / getMaxHealth());
        behaviour.together().stop();
        if (behaviour.shield().open()) {
            behaviour.shield().struck(source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile);
            return;
        }
        Vec3 from = source.getSourcePosition();
        double share = dealt / getMaxHealth(), off = from == null ? 0 : Vec.wrap(ground.bearing(from) - Vec.fromGameYaw(getYRot()));
        // -1 when it came from its right, 1 from its left, 0 from ahead, behind or nowhere
        double side = Math.abs(Math.sin(off)) < .4 || from == null ? 0 : Math.signum(off);
        if (flight.flying()) flight.knocked(side, share);
        else if (share > .02 && !slips()) ground.flinch(share > .08 ? "hurt_heavy" : side > 0 || side == 0 && getRandom().nextBoolean() ? "hurt_left" : "hurt_right");
    }
    @Override public void die(DamageSource source) {
        if (!level().isClientSide && !dead) {
            if (source.getEntity() instanceof LivingEntity by && by != this) behaviour.guarded(by);
            if (owned() && !down() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                felt(Temperament.Scale.COURAGE, -5);
                felt(Temperament.Scale.AGGRESSION, -2);
                fall();
                return;
            }
            behaviour.fetch().dies();
            behaviour.watch().dies();
            drop(true);
            if (down()) WyvernCalls.risen(this);
            lies = 0;
            entityData.set(DOWN, false);
        }
        super.die(source);
    }
    private void drop(boolean dies) {
        FlightSim sim = flight.sim;
        boolean falling = flight.flying();
        double yaw = falling ? Vec.yawOf(sim.axes()[2]) : ground.yaw, pace = Math.hypot(sim.v[0], sim.v[2]);
        flight.stop();
        entityData.set(FLIGHT, 0);
        if (dies) ground.die(falling, yaw, pace, sim.v[1]);
        else ground.fell(falling, yaw, pace, sim.v[1]);
    }
    /** It gave everything it had to whoever is on its back. */
    void lastFlight() {
        makeSound(getDeathSound());
        fall();
    }

    // ---- fallen: one that is somebody's does not die at once, it lies where it fell until they come and feed it, or do not

    /** Server: ticks it still has. */
    private int lies;
    @Override public boolean down() { return level().isClientSide ? entityData.get(DOWN) : lies > 0; }
    int lies() { return lies; }
    private void fall() {
        lies = LIES;
        entityData.set(DOWN, true);
        setHealth(1);
        clearFire();
        reveal();
        inputs.clear();
        blowFor = 0;
        loosing = -1;
        drop(false);
        behaviour.fell();
        setTarget(null);
        for (Mob hunter : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(FOLLOW_RANGE), one -> one.getTarget() == this)) hunter.setTarget(null);
        note.used();
        WyvernCalls.fallen(this, lies);
    }
    /** Every tick it lies there. Nothing is taken off its time while its owner is not in the game to come. */
    private void lie() {
        setTarget(null);
        if (ground.tumbling()) for (Entity passenger : getPassengers()) passenger.resetFallDistance();
        else ejectPassengers();
        if (owned() && ((ServerLevel) level()).getServer().getPlayerList().getPlayer(getOwnerUUID()) == null) return;
        if (tickCount % 10 == 0) WyvernCalls.light(this);
        if (tickCount % 20 == 0) WyvernCalls.fallen(this, lies);
        // the last of it is its death's, which has to find it still down
        if (lies > 1) lies--;
        else hurt(damageSources().genericKill(), Float.MAX_VALUE);
    }
    private void rise(float share) {
        lies = 0;
        entityData.set(DOWN, false);
        setHealth(Math.max(getHealth(), getMaxHealth() * SAVED));
        untouchable = tickCount + ground.rise();
        if (share > 0) mend.start(this, share);
        note.used();
        WyvernCalls.risen(this);
    }
    void struckGround() { playSound(ModSounds.WYVERN_LAND.get(), 1.8F, voice.pitch()); }
    @Override public boolean canBeSeenAsEnemy() { return !down() && super.canBeSeenAsEnemy(); }
    @Override protected void tickDeath() {
        if (level().isClientSide) {
            deathTime = Math.min(deathTime + 1, 10);
            return;
        }
        // Shot down, it carries its rider to the ground before it lets go of anything.
        if (ground.clip().equals("death_fall")) {
            for (Entity passenger : getPassengers()) passenger.resetFallDistance();
            return;
        }
        ejectPassengers();
        if (++deathTime < DEATH_TICKS || isRemoved()) return;
        level().broadcastEntityEvent(this, EntityEvent.POOF);
        remove(RemovalReason.KILLED);
    }

    // ---- hunger, food and care

    @Override public void requestHunting(Player player, boolean allow) {
        if (level().isClientSide || !owned() || !isOwnedBy(player)) return;
        if (!(player.containerMenu instanceof CreatureProfileMenu menu) || menu.creature != this) return;
        vitals.allowHunting(allow);
        entityData.set(HUNTING, allow);
    }
    // ---- Quick Escape: see WyvernEscape

    public boolean mayEscape() { return friendship().ordinal() >= CreatureBond.Friendship.LOYAL.ordinal(); }
    public boolean escapes() { return entityData.get(ESCAPE) && mayEscape(); }
    public void requestEscape(Player player, boolean allow) {
        if (level().isClientSide || !owned() || !isOwnedBy(player) || !mayEscape()) return;
        if (!(player.containerMenu instanceof CreatureProfileMenu menu) || menu.creature != this) return;
        entityData.set(ESCAPE, allow);
    }
    /** It carries its owner off just now, and nobody else has the reins; on both sides. */
    public boolean escaping() { return entityData.get(ESCAPING); }
    void escaping(boolean on) { entityData.set(ESCAPING, on); }

    // ---- journeys on its own

    public int habits() { return entityData.get(HABITS); }
    public static int habits(int height, boolean lands) { return Mth.clamp(height, FlightJourney.LOWEST, FlightJourney.HIGHEST) << 1 | (lands ? LANDS : 0); }
    public static int height(int habits) { return habits >> 1; }
    public static boolean lands(int habits) { return (habits & LANDS) != 0; }
    /** Whether it knows this rider well enough to be sent somewhere. */
    @Override public boolean mayTravel() { return friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal(); }
    public void requestHabits(Player player, int habits) {
        if (level().isClientSide || !owned() || !isOwnedBy(player) || !mayTravel()) return;
        if (!(player.containerMenu instanceof CreatureProfileMenu menu) || menu.creature != this) return;
        habit(habits);
    }
    /** Server: it flies its rider somewhere by itself, as their machine tells. */
    private boolean travels;
    boolean travels() { return travels && ridden(); }
    @Override public void travels(Player from, boolean on) { if (!level().isClientSide && rider() == from) travels = on; }
    private void habit(int habits) { entityData.set(HABITS, habits(height(habits), lands(habits))); }

    // ---- its home, and what it does when it is called

    @Override public boolean settled() { return isAlive() && !flying() && !ridden() && pace() < .3; }
    @Override public String callCoat() { return coat().id(); }
    @Override public void command(HydeBehaviour.Order order, Player by) { behaviour.command(order, by); }
    @Override public boolean roamsWithOwner() { return behaviour.with(); }
    @Override protected void homeward() { behaviour.homeward(); }
    @Override public boolean homing() { return behaviour.homing(); }
    @Override public void joined() { behaviour.joined(); }
    @Override public void stand(double x, double y, double z) {
        if (flight.flying()) flight.stop();
        entityData.set(FLIGHT, 0);
        moveTo(x, y, z, getYRot(), 0);
        behaviour.landed();
    }
    public void used() { note.used(); }

    public boolean offerFood(ItemStack stack) { return offerFood(stack, null); }
    /** {@code friend}: another player who feeds it as it lies fallen, or null for its owner. The bond is its owner's alone. */
    boolean offerFood(ItemStack stack, Player friend) {
        int food = KrandalDiet.hunger(stack);
        float share = MealMend.share(stack);
        if (food <= 0 || !(level() instanceof ServerLevel server) || ground.tumbling() || !down() && vitals.full() && getHealth() >= getMaxHealth()) return false;
        vitals.feed(food);
        if (down()) {
            if (friend != null) company.saved(friend);
            else lives(CreatureBond.Experience.CARE, RESCUE);
            felt(Temperament.Scale.COMPANIONSHIP, 6);
            felt(Temperament.Scale.COURAGE, 3);
            rise(share);
        }
        else if (share > 0) mend.start(this, share);
        if (friend == null) behaviour.cared();
        if (!flying()) ground.act("eat");
        playSound(ModSounds.WYVERN_EAT.get(), 1, voice.pitch());
        server.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight() + .4, getZ(), 4, .8, .2, .8, 0);
        return true;
    }
    /** Takes one piece off the ground, on its own account: no care of its owner's in that. */
    void eats(net.minecraft.world.entity.item.ItemEntity item) {
        ItemStack stack = item.getItem();
        int food = KrandalDiet.hunger(stack);
        if (food <= 0 || !item.isAlive()) return;
        vitals.feed(food);
        if (MealMend.share(stack) > 0) mend.start(this, MealMend.share(stack));
        ItemStack rest = stack.copy();
        rest.shrink(1);
        if (rest.isEmpty()) item.discard();
        else item.setItem(rest);
        company.ate();
        playSound(ModSounds.WYVERN_EAT.get(), 1, voice.pitch());
    }
    /** What it has in its mouth; for whoever draws it, not to be changed. */
    public ItemStack held() { return entityData.get(HOLDS); }
    void holds(ItemStack stack) { entityData.set(HOLDS, stack.copy()); }

    // ---- among the others

    @Override public boolean mayQuarrel() { return WyvernAge.fights(ageDays()) && !flying() && onGround() && behaviour.idles(); }
    @Override public void growlsAt(CreatureMount other) { ground.act("roar"); }
    @Override public void setsOn(CreatureMount other) { behaviour.setsOn(other); }
    @Override public void letsBe() { behaviour.leavesFight(); }
    @Override public void backs(LivingEntity against) { behaviour.guards(against); }

    @Override public void feedFromCursor(Player player) {
        if (level().isClientSide || !owned() || !isOwnedBy(player)) return;
        if (!(player.containerMenu instanceof CreatureProfileMenu menu) || menu.creature != this) return;
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty() || !offerFood(carried)) return;
        if (!player.hasInfiniteMaterials()) carried.shrink(1);
        menu.setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
        menu.broadcastChanges();
    }
    private void liveVitals() {
        boolean fighting = behaviour.target() != null || hurtTime > 0;
        var activity = fighting ? HydeVitals.Activity.COMBAT : flight.flying() ? flight.sim.power > .5 ? HydeVitals.Activity.SPRINT : HydeVitals.Activity.WALK
                : ground.in("lie") || ground.in("sleep") ? HydeVitals.Activity.REST : ground.pace() > 8 ? HydeVitals.Activity.SPRINT
                : Math.abs(ground.pace()) > .2 ? HydeVitals.Activity.WALK : HydeVitals.Activity.IDLE;
        int heal = vitals.tick(activity, HydeVitals.Ground.NORMAL, getHealth(), getMaxHealth(), 1);
        if (heal > 0) heal(heal);
        entityData.set(HUNGER, (byte) Math.round(vitals.hunger()));
        entityData.set(HUNTING, vitals.allowHunting());
    }

    // ---- tack: it is ridden without any. A saddle takes a chest, which is its load, and the great one a second rider

    @Override public boolean hasSaddle() { return !entityData.get(SADDLE).isEmpty(); }
    @Override public ItemStack getSaddleItem() { return entityData.get(SADDLE).copy(); }
    @Override public void setSaddleItem(ItemStack stack) { entityData.set(SADDLE, WyvernTack.saddle(stack) ? stack.copyWithCount(1) : ItemStack.EMPTY); }
    @Override public boolean isSaddleItem(ItemStack stack) { return WyvernTack.fits(stack, ageDays()); }
    /** The other place is the body slot, which vanilla already saves, syncs and drops. */
    @Override public boolean isBodyArmorItem(ItemStack stack) { return stack.is(Items.CHEST) && hasSaddle(); }
    @Override public int youthSeconds() { return (int) Math.ceil(Math.max(0, WyvernAge.ADULT - ageDays()) * WyvernAge.DAY / 20); }
    @Override public int armorYouthSeconds() { return youthSeconds(); }
    void letDown(Entity passenger) { tack.letDown(passenger); }
    public boolean twoSeats() { return WyvernTack.great(entityData.get(SADDLE)); }
    public boolean packed() { return getBodyArmorItem().is(Items.CHEST); }
    @Override public boolean opensLoad() { return packed(); }
    @Override public net.minecraft.world.SimpleContainer loadContainer() { return tack.pack; }
    @Override public int loadRows() { return packed() ? WyvernTack.rows(kind, ageDays()) : 0; }
    @Override public int mostLoadRows() { return WyvernTack.rows(kind, WyvernAge.Stage.OLD.fromDay); }
    @Override public void openLoad(Player player) { if (packed() && tack.pack.stillValid(player)) tack.open(player); }
    /** How full what it carries is, in hundredths. */
    public int load() { return entityData.get(LOAD); }
    private int tunedLoad;
    void loaded(double share) { entityData.set(LOAD, (byte) Math.ceil(share * 100)); }
    @Override protected void dropEquipment() {
        super.dropEquipment();
        tack.dropAll();
    }

    // ---- its owner's say

    @Override public boolean mayRide(Player player) { return player.isAlive() && !player.isSpectator() && owned() && isOwnedBy(player); }
    @Override public boolean canReceiveOrder(Player player) {
        return mayRide(player) && isAlive() && !down() && !ridden() && idle(player.getMainHandItem())
                && player.distanceToSqr(this) < 24 * 24 && inSight(player);
    }
    @Override public HydeBehaviour.Order activeOrder() {
        return level().isClientSide ? ORDERS[Mth.clamp(entityData.get(ACTIVE_ORDER), 0, ORDERS.length - 1)] : behaviour.order();
    }
    @Override public void receiveOrder(Player player, int choice) {
        HydeBehaviour.Order order = WyvernBehaviour.order(choice);
        if (level().isClientSide || order == null) return;
        // from the saddle it is for the others
        if (player instanceof ServerPlayer owner && rider() == player) {
            if (mayRide(player)) dev.zsskayr.merlins_inferno.entity.creature.Party.order(owner, this, order);
        } else if (canReceiveOrder(player) && !company.declines(player, order)) behaviour.command(order, player);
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
        if (level().isClientSide || rider() != sender || !mayRide(sender) || !isAlive() || down()) return;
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
    @Override public HydeVitals vitals() { return vitals; }
    @Override public void setStaminaShare(double share) { flight.sim.stamina = flight.sim.capacity * Mth.clamp(share, 0, 1); }
    @Override public void setKeeper(java.util.UUID owner) {
        if (!(level() instanceof ServerLevel here) || java.util.Objects.equals(owner, getOwnerUUID())) return;
        var trust = bond.friendship();
        boolean changesHands = owned() && owner != null;
        ejectPassengers();
        setTame(owner != null, false);
        setOwnerUUID(owner);
        if (owner == null) {
            bond.clear();
            note.forget();
        } else bond.begin(owner);
        if (changesHands) bond.set(trust);
        setTarget(null);
        behaviour.obey(HydeBehaviour.Order.STAY);
        forgetHome();
        setPersistenceRequired();
        used();
    }
    @Override public void setOrder(HydeBehaviour.Order order) {
        if (level().isClientSide || !order.available(bond.friendship())) return;
        behaviour.obey(order);
        used();
    }
    public boolean advanceCreativeBond(Player player) {
        if (level().isClientSide || player.level() != level() || !isAlive() || ridden() || !player.isCreative()
                || !mayRide(player) || !bond.advance()) return false;
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        behaviour.tellBond(player);
        return true;
    }
    /** A grown wild one is never tamed: this is the Soul of Serving's shortcut, until there are eggs. */
    public boolean bind(Player owner) {
        if (level().isClientSide || owned() || !isAlive() || !owner.isAlive() || owner.isSpectator()) return false;
        setOwnerUUID(owner.getUUID());
        setTame(true, false);
        forgetHome();
        bond.begin(owner.getUUID());
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        behaviour.forgetTarget();
        setTarget(null);
        setPersistenceRequired();
        if (!flying()) ground.act("greet");
        if (owner instanceof ServerPlayer player) net.minecraft.advancements.CriteriaTriggers.TAME_ANIMAL.trigger(player, this);
        WyvernBehaviour.tell(owner, "tamed");
        return true;
    }

    // ---- fresh out of the egg

    /** Whom it takes for its mother, until the first meal makes it so; null once it is somebody's, or when it takes anybody. */
    private java.util.UUID expects;
    private boolean hatchling;
    /** Out of its egg, at the first of its days, for whoever planted it to feed. */
    public void hatches(WyvernCoat coat, boolean female, java.util.UUID keeper) {
        setFemale(female);
        setCoat(coat);
        setAge(0L);
        setHealth(getMaxHealth());
        vitals.hunger(45);
        hatchling = true;
        expects = keeper;
        setPersistenceRequired();
    }
    /** Out of an egg of a wild nest: nobody's, and not to be anybody's. */
    void bornWild(BlockPos bed, java.util.UUID mother, java.util.UUID father) {
        hatchling = false;
        expects = null;
        nestsAt(bed);
        if (mother != null || father != null) company.descends(mother, father);
    }
    void leavesHome() { forgetHome(); }
    /** It went on growing while its land was put away, until it was grown. */
    void growsOn(long ticks) {
        long most = (long) WyvernAge.ADULT * WyvernAge.DAY;
        if (ticks <= 0 || lived >= most) return;
        lived = Math.min(most, lived + ticks);
        grow(false);
        refit();
    }
    /** What it has of its parents, which are told. */
    public void takesAfter(dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn line) {
        var nature = Individuality.decode(line.nature(), kind.id());
        if (nature != null) setIndividuality(nature);
        setHealth(getMaxHealth());
        company.born(line.mother(), line.father());
    }
    @Override public boolean grown() { return ageDays() >= WyvernAge.ADULT; }
    private static final dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term TERM = new dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term(WyvernAge.DAY, 10 * WyvernAge.DAY, 2, .2);
    @Override public dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term term() { return TERM; }
    @Override public boolean roomForYoung() { return dev.zsskayr.merlins_inferno.nest.NestBlockEntity.free(level(), position(), WyvernLaying.WITHIN, kind) != null; }
    @Override public dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn conceives(CreatureMount father) {
        return dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn.of(this, father, WyvernCoat.young(coat(), ((WyvernEntity) father).coat(), getRandom()).id(), kind.id());
    }
    /** Whether any of it is there. */
    public boolean over(net.minecraft.world.phys.AABB box) {
        for (var part : parts) if (part.getBoundingBox().intersects(box)) return true;
        return getBoundingBox().intersects(box);
    }
    /** Laid in the egg there, which has been hatching for so many ticks. Gives back which way it will climb out, in radians from south to east. */
    public float rises(BlockPos egg, boolean nested, float front, Player keeper, int since) {
        float way = cradle.begin(egg, nested, front, keeper, since);
        company.hatched(egg);
        ground.yaw = Vec.fromGameYaw(getYRot());
        tellCradle();
        return way;
    }
    /** Out of its egg and nobody's yet: it stays where it climbed out until it is fed. */
    private boolean awaitsKeeper() { return hatchling && !owned() && !flight.flying(); }
    // ---- on a shoulder

    private static final EntityDataAccessor<Integer> PERCH = SynchedEntityData.defineId(WyvernEntity.class, EntityDataSerializers.INT);
    private final WyvernPerch perch = new WyvernPerch(this);
    public boolean perched() { return perchedOn() != 0; }
    /** The id of whoever it sits on, or 0. */
    int perchedOn() { return entityData.get(PERCH); }
    void perchedOn(int id) { entityData.set(PERCH, id); }
    HydeBehaviour.Order order() { return behaviour.order(); }
    @Override public boolean isPickable() { return !perched() && super.isPickable(); }
    /** Client, once everything has moved: it goes where its keeper is drawn. */
    public void clientPerch() {
        if (!perched() || !(level().getEntity(perchedOn()) instanceof Player owner)) return;
        Vec3 from = WyvernPerch.shoulder(new Vec3(owner.xo, owner.yo, owner.zo), owner.yBodyRotO);
        perch.follow();
        xo = xOld = from.x;
        yo = yOld = from.y;
        zo = zOld = from.z;
        yRotO = yBodyRotO = yHeadRotO = owner.yBodyRotO;
    }

    /** The first meal, from the one it waits for: it is theirs from then on. */
    private InteractionResult adopts(Player player, ItemStack stack) {
        boolean food = KrandalDiet.hunger(stack) > 0;
        if (level().isClientSide) return food ? InteractionResult.SUCCESS : InteractionResult.PASS;
        if (!food) return InteractionResult.PASS;
        if (expects != null && !expects.equals(player.getUUID())) {
            WyvernBehaviour.tell(player, "not_its_mother");
            return InteractionResult.FAIL;
        }
        if (!bind(player)) return InteractionResult.FAIL;
        hatchling = false;
        expects = null;
        if (offerFood(stack)) stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    /** All that anybody but its owner can do for it, as it lies fallen: feed it. */
    private InteractionResult saves(Player friend, ItemStack stack) {
        if (!level().isClientSide) {
            if (offerFood(stack, friend)) stack.consume(1, friend);
            else if (KrandalDiet.hunger(stack) <= 0) WyvernBehaviour.tell(friend, "fallen");
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isAlive() || emerging() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (ridden()) {
            // the second seat is for whoever its rider lets near: an empty hand climbs on behind
            if (flying() || !twoSeats() || getPassengers().size() != 1 || player.isPassenger() || player.isSecondaryUseActive() || !stack.isEmpty()) return InteractionResult.PASS;
            if (!level().isClientSide && !player.startRiding(this)) return InteractionResult.FAIL;
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!owned() && (hatchling || level().isClientSide && ageDays() < 5)) return adopts(player, stack);
        if (!mayRide(player)) return owned() && down() ? saves(player, stack) : InteractionResult.PASS;
        if (stack.is(net.neoforged.neoforge.common.Tags.Items.TOOLS_SHEAR) && !flying() && plucks(player, hand)) return InteractionResult.sidedSuccess(level().isClientSide);
        String worn = down() ? null : tack.wear(player, stack);
        if (worn != null) {
            if (!level().isClientSide && !worn.isEmpty()) WyvernBehaviour.tell(player, worn);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!down() && stack.is(dev.zsskayr.merlins_inferno.registry.ModItems.WYVERN_KIBBLE.get())) {
            if (!level().isClientSide) feedKibble(player, stack);
        } else if (KrandalDiet.hunger(stack) > 0) {
            if (!level().isClientSide && offerFood(stack)) stack.consume(1, player);
        } else if (down()) {
            if (level().isClientSide) return InteractionResult.SUCCESS;
            WyvernBehaviour.tell(player, "fallen");
        } else if (player.isSecondaryUseActive()) {
            if (!stack.isEmpty()) return InteractionResult.PASS;
            // at its side, what it carries; at its head, a hand on its neck
            if (packed() && !atHead(player)) {
                openLoad(player);
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            if (!level().isClientSide && !flying() && ground.act("pet")) behaviour.cared();
        } else if (!level().isClientSide) {
            if (!flying() && (ground.spent() || ground.rising())) return InteractionResult.FAIL;
            if (stack.isEmpty() && perch.climbs(player)) return InteractionResult.SUCCESS;
            if (!rideable()) {
                WyvernBehaviour.tell(player, "too_young");
                return InteractionResult.FAIL;
            }
            if (flying()) {
                board(player);
                return ridden() ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
            inputs.clear();
            behaviour.forgetTarget();
            if (!player.startRiding(this)) return InteractionResult.FAIL;
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private boolean atHead(Player player) {
        double[] f = axes()[2];
        return (player.getX() - getX()) * f[0] + (player.getZ() - getZ()) * f[2] > (kind.neckAhead() + CORE_AHEAD) * getScale() + 1;
    }

    // ---- riding

    // No vanilla controlling passenger: the validated intent channel is the only way to steer it.
    @Override public LivingEntity getControllingPassenger() { return null; }
    @Override public boolean isControlledByLocalInstance() { return !level().isClientSide; }
    @Override protected boolean canAddPassenger(Entity passenger) {
        if (!(passenger instanceof Player player) || down() || !rideable()) return false;
        // its owner always has the first seat; they let others onto the second, who may stay on it without them
        return (!isVehicle() || getPassengers().size() == 1 && twoSeats()) && (ridden() || level().isClientSide || mayRide(player));
    }
    /** From the flight itself: on the server a ridden one moves as its rider's word of it comes in, by fits and starts. */
    @Override public Vec3 going() {
        double[] v = flight.sim.v;
        return flying() ? new Vec3(v[0], v[1], v[2]).scale(.05) : super.going();
    }
    @Override protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (!level().isClientSide && steeredBy(passenger)) manners.mounted();
    }
    @Override protected void removePassenger(Entity passenger) {
        boolean steered = passenger instanceof Player && passenger.getUUID().equals(getOwnerUUID());
        super.removePassenger(passenger);
        if (!steered) return;
        inputs.clear();
        if (level().isClientSide) return;
        behaviour.leftHere();
        if (flight.flying()) behaviour.leftAloft();
    }
    @Override public Vec3 getPassengerRidingPosition(Entity passenger) { return seat(axes(), behind(passenger) ? kind.apart() / getScale() : 0); }
    private Vec3 seat(double[][] axes, double behind) {
        double deep = WyvernAge.back(ageDays());
        return at(axes, 0, (kind.body.seatY() / 16 - CORE_UP) * deep, (-kind.body.seatZ() / 16 - CORE_AHEAD) * deep - behind);
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (!flying()) for (double out : new double[]{2.6, 3.7, 5}) for (int i = 0; i < 8; i++) {
            Vec3 offset = new Vec3(out, 0, 0).yRot((getYRot() + i * 45) * Mth.DEG_TO_RAD);
            for (int dy = 3; dy >= -1; dy--) {
                Vec3 target = new Vec3(getX() + offset.x, Math.floor(getY()) + dy, getZ() + offset.z);
                BlockPos at = BlockPos.containing(target), floor = at.below();
                if (level().getFluidState(at).isEmpty() && level().getBlockState(floor).isFaceSturdy(level(), floor, Direction.UP)
                        && level().noCollision(passenger, passenger.getBoundingBox().move(target.subtract(passenger.position())))) return target;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    // ---- one tick

    /**
     * With a rider it goes on over land that is not there yet: it outflies whatever makes it. An animal in such land is
     * otherwise not ticked, and on the server is not even known to anybody until the land has come, its rider included.
     */
    private boolean carries;
    @Override public boolean isAlwaysTicking() { return carries; }
    /** Only over land that is alive, where it makes no difference to whoever keeps count of what ticks. */
    private void carry() {
        boolean rides = getFirstPassenger() instanceof Player;
        if (rides != carries && (level() instanceof ServerLevel here ? here.isPositionEntityTicking(blockPosition()) : landHere())) carries = rides;
    }
    private boolean landHere() { return FlightRoom.there(level(), blockPosition()); }
    /** On the wing with its rider where nothing has been made yet. */
    public boolean aheadOfTheLand() { return flying() && isVehicle() && !landHere(); }

    @Override public void tick() {
        carry();
        if (level() instanceof ServerLevel here && isAlive()) {
            if (note.leftBehind()) {
                discard();
                return;
            }
            serverTick();
            // there is nothing to live in yet, only the flight goes on
            if (aheadOfTheLand()) {
                travel(Vec3.ZERO);
                placeParts();
                return;
            }
        }
        super.tick();
        if (level().isClientSide) clientTick();
        placeParts();
    }
    /** Still coming out of its egg. */
    public boolean emerging() { return cradle.lies(); }
    /** Seconds since its egg began to hatch, or -1 when it is out of it. */
    public double born(float partial) { return cradle.born(partial); }
    /** How long it walks on once it is over the rim; less than nothing when it stays in its bed. */
    public double onward() { return cradle.onward(); }
    private void tellCradle() {
        entityData.set(CRADLE, cradle.egg());
        entityData.set(CLIMB, cradle.way());
        entityData.set(BIRTH, cradle.ticks());
    }
    private void serverTick() {
        if (cradle.lies()) {
            clearFire();
            voice.tick();
            return;
        }
        Player rider = rider();
        if (rider != null && !mayRide(rider)) rider.stopRiding();
        if (rider == null) travels = false;
        tack.tick();
        for (Entity passenger : getPassengers()) if (passenger instanceof Player carried) {
            carried.clearFire();
            carried.resetFallDistance();
            // the land is loaded around where a rider was last heard from, and one who has outflown it is not heard from
            if (carried instanceof ServerPlayer player && !player.getLastSectionPos().equals(net.minecraft.core.SectionPos.of(player))) player.serverLevel().getChunkSource().move(player);
            if (tickCount % 20 == 0) carried.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, false));
        }
        hold();
        perch.tick();
        if (down()) lie();
        else if (!isNoAi() && !awaitsKeeper() && !perched()) behaviour.tick();
        manners.tick();
        if (!down()) liveVitals();
        if (tickCount % 20 == 0) note.keep();
        if (!down()) mend.tick(this);
        clearFire();
        if (tickCount % 5 == 0) gather();
        if (kind.vanishes()) veil.tick();
        if (loosing >= 0 && loosing-- == 0 && isAlive()) thorns();
        if (!waves.isEmpty()) rollWaves();
        voice.tick();
        live();
        settles();
        shed();
        FlightSim sim = flight.sim;
        sim.recovery = glideRest();
        if (!flight.flying()) {
            double rest = REST * traitSheet().multiplier(CreatureStat.STAMINA_RECOVERY);
            boolean working = ground.charging() || ground.flaming() || ground.pace() > 8;
            if (!working) sim.stamina = Math.min(sim.capacity, sim.stamina + rest / 20);
            sim.fatigue = Math.max(0, sim.fatigue - .01);
            sim.awake = Math.min(1, sim.awake + .015);
        }
        if (breathing() || loosing >= 0) entityData.set(AIM, aim(1).toVector3f());
        entityData.set(RESERVE, (int) Math.ceil(sim.stamina));
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        entityData.set(ACTIVE_ORDER, (byte) behaviour.order().ordinal());
        entityData.set(PACE, flight.flying() ? 0F : Math.round(ground.pace() * 10) / 10F);
    }

    @Override public void travel(Vec3 input) {
        if (level().isClientSide) {
            calculateEntityAnimation(false);
            return;
        }
        if (cradle.lies()) {
            if (!cradle.tick()) ground.yaw = Vec.fromGameYaw(getYRot());
            if (!cradle.lies() || tickCount % 20 == 0) tellCradle();
            calculateEntityAnimation(false);
            return;
        }
        if (perched()) {
            perch.follow();
            calculateEntityAnimation(false);
            return;
        }
        Player rider = isAlive() && !down() ? rider() : null;
        long now = level().getGameTime();
        Vec3 from = position();
        if (flight.flying()) {
            if (rider != null) flight.deeds(rider, inputs, now);
            flight.tick(rider);
        } else if (rider == null && behaviour.together().leads() && isAlive() && !down() && !isVehicle()) behaviour.together().walk();
        else {
            Step step = rider != null ? walked(rider, now) : isNoAi() || isDeadOrDying() || down() || awaitsKeeper() ? Step.stand(ground.yaw) : behaviour.step();
            ground.tick(hasEffect(dev.zsskayr.merlins_inferno.registry.ModEffects.ROOTED) ? step.dragging(1 - dev.zsskayr.merlins_inferno.effect.RootedEffect.DRAG) : step);
        }
        if (rider != null) behaviour.travelled(position().distanceTo(from));
        yBodyRot = yHeadRot = getYRot();
        calculateEntityAnimation(false);
    }
    /** The rider's keys on the ground: W walks, Ctrl runs, A and D turn it, the charge key charges. The leap into the air is the rider's own machine's. */
    private Step walked(Player rider, long now) {
        var sample = inputs.poll(now, getYRot(), true, false);
        if (!inputs.fresh(now)) return Step.stand(ground.yaw);
        var keys = sample.intent();
        if (sample.bite()) ground.act("bite");
        boolean fights = WyvernAge.fights(ageDays());
        if (kind.vanishes() && sample.charge()) vanish(rider);
        boolean forward = keys.forward() > 0, running = forward && !keys.brake() && keys.sprint();
        // it can blow at a walk, not at a run
        boolean breath = keys.toggleGlide() || kind.walls() && sample.charge();
        if ((breath || blowing() && ground.free()) && !running && ground.pace() < WALK * 1.6) breathe(breath);
        double side = keys.strafe(), look = Vec.fromGameYaw(keys.yaw());
        boolean charge = kind.charges() && fights && (sample.charge() || ground.charging() && inputs.chargeHeld(now));
        if (charge && !ground.charging() && flight.sim.stamina < 6) {
            WyvernBehaviour.tell(rider, "winded");
            charge = false;
        }
        // steps back: it keeps facing where it does, but for what it is turned by hand
        if (keys.forward() < 0 && !keys.brake() && !charge) return Step.go(ground.yaw + side * 1.2, BACK * keys.forward());
        double yaw = forward || side == 0 ? look + side * .7 : ground.yaw + side * 1.2;
        double speed = forward && !keys.brake() ? (running ? RUN * swiftness() : WALK) * Math.min(1, keys.forward()) : 0;
        return new Step(yaw, speed, !forward && side != 0, false, charge, false, false);
    }

    @Override protected float tickHeadTurn(float yRot, float animStep) {
        yBodyRot = yHeadRot = getYRot();
        return animStep;
    }

    // ---- the drawing side

    /**
     * While a flight is played back its moments say where it is; what the vanilla packets say is kept for the landing. Called
     * from afar it is first told of where it was, in land that is not there on this side: nothing in it is ever ticked, and it
     * would never come out of it by easing over. It is put where it is told to be at once.
     */
    @Override public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (cradle.lies() || perched()) return; // it is where the clock of its egg has it, or on a shoulder
        if (piloted == null && !landHere()) moveTo(x, y, z, yRot, xRot);
        if (aloft || piloted != null) {
            landing = new Vec3(x, y, z);
            landingYaw = yRot;
        } else if (staged) {
            landing = new Vec3(x, y, z);
            landingYaw = yRot;
        } else super.lerpTo(x, y, z, yRot, xRot, steps);
    }
    /** Client: it is at something with another, and goes where that has it. */
    private boolean staged;
    private void onStage() {
        Vec3 to = aloft || piloted != null ? null : dev.zsskayr.merlins_inferno.client.scene.Duets.feet(this);
        if (to == null) {
            if (staged && landing != null && !aloft && piloted == null) super.lerpTo(landing.x, landing.y, landing.z, landingYaw, 0, 3);
            staged = false;
            return;
        }
        if (!staged) landing = null;
        staged = true;
        setPos(to);
        setYRot(dev.zsskayr.merlins_inferno.client.scene.Duets.yaw(this));
        yRotO = getYRot() - Mth.wrapDegrees(getYRot() - yRotO);
        yBodyRotO = yRotO;
        yBodyRot = yHeadRot = getYRot();
    }
    private void clientTick() {
        cradle.tick();
        onStage();
        boolean told = entityData.get(FLIGHT) != 0;
        if (piloted != null) {
            aloft = true;
            catchUp = Vec3.ZERO;
        } else if (!aloft && told && track.ready()) {
            aloft = true;
            landing = null;
            track.tick(true, this::happened);
            catchUp = position().subtract(drawn(track.now()));
        } else if (aloft) track.tick(told, this::happened);
        if (piloted == null && aloft && (!told && track.played() || track.now() == null)) {
            track.clear();
            grounded();
        }
        FlightState now = piloted != null ? null : moment(); // the rider's own is placed every frame
        if (now != null) {
            catchUp = catchUp.lengthSqr() > 64 ? Vec3.ZERO : catchUp.scale(.75);
            Vec3 at = drawn(now).add(catchUp);
            setPos(at.x, at.y, at.z);
            setDeltaMovement(now.v[0] / 20, now.v[1] / 20, now.v[2] / 20);
            double[] f = now.forward();
            if (Math.hypot(f[0], f[2]) > .15) setYRot(Vec.toGameYaw(Vec.yawOf(f)));
            // the turn is played by the body itself; the vanilla angle only has to follow without a jump
            yRotO = getYRot() - Mth.wrapDegrees(getYRot() - yRotO);
            yBodyRotO = yRotO;
            yBodyRot = yHeadRot = getYRot();
        } else if (track.ready() && !told) track.clear();
        goneO = gone;
        gone = Mth.clamp(gone + (veiled() ? .125F : -.125F), 0, 1);
        flame();
        if (kind.breath.wind()) thunder();
    }
    /** Client: when lightning last went into it, when it may again, and what it was charged with and doing a tick ago. */
    private int struck = -999, strikes, charged;
    private boolean hurled;
    /** Client: the ends of its wings and of its tail where they were last drawn, and where the trail has got to. */
    private Vec3[] ends, trailed;
    private int endsAt = -99;
    public int struck() { return struck; }
    public void ends(Vec3[] at) {
        ends = at;
        endsAt = tickCount;
    }
    /** A thunderstorm finds it: as it takes up its charge, now and then after that, and whenever it throws itself on. */
    private void thunder() {
        int storm = isAlive() ? storm() : 0;
        FlightState now = moment();
        boolean thrown = storm > 0 && aloft && now != null && now.has(FlightState.BOLT);
        if (storm == 2 && (charged != 2 || tickCount >= strikes || thrown && !hurled) && level().isThundering() && level().canSeeSky(BlockPos.containing(getX(), getY() + coreUp() + 1, getZ()))) {
            struck = tickCount;
            strikes = tickCount + 140 + getRandom().nextInt(180);
            dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.strike(() -> position().add(0, coreUp() + .4 * getScale(), 0), lightning());
            own(net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_IMPACT, 3);
            own(net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, 2.5F);
        }
        Vec3[] here = thrown && tickCount - endsAt <= 2 ? ends : null;
        if (here != null && trailed != null && here != trailed && here[0].distanceToSqr(trailed[0]) < 400) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.trail(trailed, here, lightning());
        trailed = here;
        charged = storm;
        hurled = thrown;
    }
    /** Client: this machine flies it from here on. */
    public void takeOver(FlightSim sim, java.util.function.Consumer<WyvernFlightPayload> heard) {
        piloted = sim;
        corrected = heard;
        aloft = true;
        landing = null;
    }
    /** Client: puts it, its parts and whoever rides it where this frame has them, with nothing left to blend. */
    public void frame(FlightState now, double[] slack) {
        setPos(now.p[0] + slack[0], now.p[1] - coreUp() + slack[1], now.p[2] + slack[2]);
        double[] f = now.forward();
        if (Math.hypot(f[0], f[2]) > .15) setYRot(Vec.toGameYaw(Vec.yawOf(f)));
        setDeltaMovement(now.v[0] / 20, now.v[1] / 20, now.v[2] / 20);
        yBodyRot = yHeadRot = yRotO = yBodyRotO = yHeadRotO = getYRot();
        still(this);
        placeParts();
        for (Entity passenger : getPassengers()) {
            positionRider(passenger);
            still(passenger);
        }
    }
    private static void still(Entity entity) {
        entity.xo = entity.xOld = entity.getX();
        entity.yo = entity.yOld = entity.getY();
        entity.zo = entity.zOld = entity.getZ();
    }
    private void grounded() {
        aloft = false;
        gesture = null;
        if (landing != null) super.lerpTo(landing.x, landing.y, landing.z, landingYaw, 0, 3);
    }
    /** Client: its flight is over on this machine, and goes on as the server tells it. */
    public void handBack() {
        if (piloted == null) return;
        FlightState last = piloted.state();
        piloted = null;
        corrected = null;
        track.clear();
        if (flightId() == 0) { // down: from here on its feet are the server's, without a tick's wait
            grounded();
            return;
        }
        track.receive(last);
        track.tick(true, s -> { });
    }
    private Vec3 drawn(FlightState s) { return new Vec3(s.p[0], s.p[1] - coreUp(), s.p[2]); }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level().playLocalSound(getX(), getY() + 1.5, getZ(), sound, SoundSource.NEUTRAL, volume, pitch, false);
    }
    /** Client: a sound of its own, which goes along with it. */
    private void own(SoundEvent sound, float volume) {
        level().playLocalSound(this, sound, SoundSource.NEUTRAL, volume, voice.pitch());
    }
    /** Client: a moment of the flight has just gone by. */
    public void happened(FlightState s) {
        if (drawing instanceof FlightListener listener) listener.passed(s);
        for (FlightSim.Event event : EVENTS) if ((s.happened & 1 << event.ordinal()) != 0) switch (event) {
            case BEAT -> { if (patter.beats(ageDays(), level().getGameTime())) own(voice.flap(), .5F + .9F * (float) s.power); }
            case BOOM -> {
                sound(voice.boom(), 6, voice.pitch());
                double[] f = s.forward(), r = s.right(), u = s.up();
                if (!kind.breath.fire()) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.barrier(vec(s.p), vec(f), vec(s.v), lightning());
                else for (int i = 0; i < 90; i++) { // the ring it leaves behind
                    double a = Vec.TAU * i / 90, c = Math.cos(a), k = Math.sin(a), out = 2.2 * getScale(), away = .9 + getRandom().nextDouble() * .3;
                    double x = r[0] * c + u[0] * k, y = r[1] * c + u[1] * k, z = r[2] * c + u[2] * k;
                    level().addAlwaysVisibleParticle(ParticleTypes.CLOUD, true, s.p[0] + x * out, s.p[1] + y * out, s.p[2] + z * out,
                            x * away + f[0] * .25, y * away + f[1] * .25, z * away + f[2] * .25);
                }
            }
            case SUBSONIC -> own(voice.flap(), 2);
            default -> { }
        }
    }
    private static Vec3 vec(double[] v) { return new Vec3(v[0], v[1], v[2]); }
    /** Client: when its fire last streamed. */
    private int streamed = -99;
    /** Client: whether it does still. */
    public boolean streaming() { return tickCount - streamed <= 2; }
    /** Client: the charge in its breath, which burns in the colour of its eyes. */
    private dev.zsskayr.merlins_inferno.client.wyvern.WyvernGale.Charge lightning() { return new dev.zsskayr.merlins_inferno.client.wyvern.WyvernGale.Charge(storm(), coat().neon()); }
    /** Client: when it let go of the last wave of its gust. */
    private int pulsed = -99;
    /** The flame, as long as the clip or the gesture blows it, from wherever the mouth was drawn. */
    private void flame() {
        boolean blowing;
        if (aloft) {
            blowing = burning(kind.draws(), SPENT);
        } else blowing = kind.library.pool("breath").contains(clip.name()) && isAlive();
        if (!blowing) {
            blasted = false;
            return;
        }
        double[][] axes = axes();
        Vec3 from = tickCount - mouthAt <= 2 && mouth != null ? mouth : at(axes, 0, kind.neckUp(aloft), kind.neckAhead() + kind.reach() + .1);
        Vec3 along = tickCount - mouthAt <= 2 && breath != null ? breath : new Vec3(axes[2][0], axes[2][1], axes[2][2]);
        // how far this tick takes it, which its own rider's machine does frame by frame
        Vec3 carried = piloted != null ? getDeltaMovement() : new Vec3(getX() - xo, getY() - yo, getZ() - zo);
        if (carried.lengthSqr() > 25) carried = Vec3.ZERO;
        var random = getRandom();
        if (aloft && gesture.name().equals(BOLT) && !blasted) { // the shot it flies through
            blasted = true;
            if (!kind.breath.fire()) {
                dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.burst(from, vec(axes[2]), carried, lightning());
                if (kind.breath.spring()) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.petals(from.add(vec(axes[2]).scale(3)), 5 * getScale(), carried.scale(.6), random);
                own((kind.breath.spring() ? ModSounds.VERDANT_BOLT : storm() > 0 ? ModSounds.WYVERN_WIND_BOLT_CHARGED : ModSounds.WYVERN_WIND_BOLT).get(), 4);
                return;
            }
            sound(ModSounds.WYVERN_BLAST.get(), 4, voice.pitch());
            own(ModSounds.WYVERN_SHOT.get(), 4);
            Vec3 heart = from.add(carried.scale(2)).add(along.scale(4));
            level().addAlwaysVisibleParticle(ParticleTypes.EXPLOSION_EMITTER, true, heart.x, heart.y, heart.z, 0, 0, 0);
            for (int i = 0; i < 120; i++) {
                double[] out = Vec.unit(new double[]{random.nextGaussian(), random.nextGaussian(), random.nextGaussian()});
                double fast = .35 + random.nextDouble() * .5;
                level().addAlwaysVisibleParticle((i % 4 == 0 ? dev.zsskayr.merlins_inferno.registry.ModParticles.WYVERN_SPARK : dev.zsskayr.merlins_inferno.registry.ModParticles.WYVERN_FLAME).get(), true, heart.x, heart.y, heart.z,
                        out[0] * fast + carried.x * .5, out[1] * fast + carried.y * .5, out[2] * fast + carried.z * .5);
            }
        }
        // on the wing each of them still strikes all round, but only what leaves its mouth is seen
        if (kind.breath.ice() || kind.breath.spring()) {
            if (!blowing() || aloft && gesture.name().equals(BOLT)) return; // a tap throws spines or thorns, and those are told
            boolean cold = streaming();
            streamed = tickCount;
            if (!cold) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFireSound.light(this);
            if (kind.breath.ice()) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.frost(from, along, carried, random);
            else dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.spring(from, along, carried, random);
            dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.stream(kind.breath.kind(), from, along, carried, breathShape(), clear(from, along, breathReach()), random);
            if (!aloft) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.around(core(), coreUp(), around(), carried, kind.breath.kind(), random);
        } else if (kind.breath.fire()) {
            if (!aloft || !gesture.name().equals(BOLT)) { // that one has its own blast
                boolean lit = streaming();
                streamed = tickCount;
                if (!lit) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFireSound.light(this);
            }
            dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.blow(from, along, carried, random);
            if (blowing()) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.stream(kind.breath.kind(), from, along, carried, breathShape(), clear(from, along, breathReach()), random);
            if (blowing() && !aloft) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.around(core(), coreUp(), around(), carried, kind.breath.kind(), random);
        }
        else if (blowing() && tickCount - pulsed >= WindPulse.EVERY) { // a single shot has its own waves, and so has the one that throws it
            pulsed = tickCount;
            dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.gust(WindPulse.of(from, along, carried, breathShape()), breathShape(), clear(from, along, breathReach()), lightning(), random);
            if (!aloft) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.swept(core(), coreUp(), around(), carried, lightning());
        }
    }
    @Override public void handleEntityEvent(byte event) {
        if (event != SHOT_FIRED) {
            super.handleEntityEvent(event);
            return;
        }
        if (kind.breath.ice()) {
            Vec3 end = frost.end(aim(1));
            for (Vec3 tip : ends != null && tickCount - endsAt <= 2 ? ends : frost.tips()) dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.spine(tip, end);
            own(ModSounds.BOREAL_SPINES.get(), 3);
            return;
        }
        if (kind.breath.spring()) {
            double[][] axes = axes();
            dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.thorns(ends != null && tickCount - endsAt <= 2 ? ends : new Vec3[]{at(axes, 0, -.4, -4.5), at(axes, 0, -.4, -5.2)}, roots.end(), THORNS_WIDE);
            own(ModSounds.VERDANT_THORNS.get(), 3);
            return;
        }
        Vec3 along = aim(1), from = tickCount - mouthAt <= 2 && mouth != null ? mouth : muzzle(along);
        double far = clear(from, along, shotReach());
        LivingEntity met = inTheWay(from, along, far);
        if (met != null) far = Math.clamp(met.getBoundingBox().getCenter().subtract(from).dot(along), 0, far);
        dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.shot(from, along, far, met != null, getDeltaMovement(), lightning());
        own((storm() == 0 ? ModSounds.WYVERN_PRESSURE : storm() == 1 ? ModSounds.WYVERN_PRESSURE_RAIN : ModSounds.WYVERN_PRESSURE_STORM).get(), 3);
    }
    /** Hears each moment of the flight once, whatever the frame rate. */
    public interface FlightListener { void passed(FlightState state); }

    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 256 * 256; }
    /** All that it may reach with its wings spread, whichever way it lies: out of the view, it is not drawn. */
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(WyvernTuning.reachAround(kind.body.length()) * getScale()); }

    // ---- life outside the saddle

    @Override public boolean isPushedByFluid(FluidType type) { return false; }
    @Override public boolean isPushable() { return false; }
    /** Cobwebs and bushes give way to it. */
    @Override public void makeStuckInBlock(BlockState state, Vec3 slowed) {}
    @Override protected void pushEntities() {}
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean canDrownInFluidType(FluidType type) { return false; }
    @Override protected boolean isAffectedByFluids() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) { return null; }
    @Override public boolean canMate(net.minecraft.world.entity.animal.Animal other) { return false; }
    @Override public boolean isBaby() { return false; }
    @Override public void setBaby(boolean baby) {}
    @Override public boolean canAttack(LivingEntity target) {
        return !(target instanceof Player player && (player.isCreative() || player.isSpectator())) && super.canAttack(target);
    }
    @Override protected SoundEvent getAmbientSound() { return emerging() ? null : voice.murmur(); }
    @Override public int getAmbientSoundInterval() { return 400; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return voice.hurt(); }
    @Override protected SoundEvent getDeathSound() { return voice.death(); }
    @Override public float getVoicePitch() { return voice.pitch(); }
    @Override protected float getSoundVolume() { return 1.2F; }
    private final WyvernPatter patter = new WyvernPatter();
    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        if (patter.steps(ageDays(), level().getGameTime(), getX(), getZ())) playSound(voice.step(), ground.pace() > 8 ? 1 : .7F, voice.pitch());
    }
    /** A footfall for every half of the stride it is in; a Boreal's are so long and heavy that there is one to a stride, to be felt one by one. */
    @Override protected float nextStep() { return moveDist + (float) Math.max(Math.min(1, .3 + WyvernAge.size(ageDays())), ground.stride() * (kind == WyvernSpecies.BOREAL ? getScale() : .5 * WyvernAge.size(ageDays())) * .6); }

    /** How far it is to its next footfall, and that. */
    double footfall() { return nextStep() - moveDist; }
    void stepSound() {
        BlockPos under = getOnPos();
        playStepSound(under, level().getBlockState(under));
    }
    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        behaviour.together().tell(player);
    }
    @Override public dev.zsskayr.merlins_inferno.entity.creature.scene.Together together() { return behaviour.together(); }

    // ---- the profile's second page

    @Override public List<ProfileReading> readings(boolean movement) {
        StatSheet t = traitSheet();
        FlightSpecies k = species();
        double grown = WyvernAge.bite(ageDays()), run = RUN * goes();
        double speed = t.multiplier(CreatureStat.SPRINT_SPEED), thrift = t.multiplier(CreatureStat.LOCOMOTION_COST);
        var toughness = getAttribute(Attributes.ARMOR_TOUGHNESS);
        var bites = new ProfileReading("Bite damage", CreatureStat.ATTACK_DAMAGE, getAttributeBaseValue(Attributes.ATTACK_DAMAGE), getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (!movement) return List.of(
                new ProfileReading("Maximum health", CreatureStat.MAX_HEALTH, getAttributeBaseValue(Attributes.MAX_HEALTH), getMaxHealth()),
                new ProfileReading("Healing", CreatureStat.HEALING, 100, 100 * t.multiplier(CreatureStat.HEALING), "%s%%"),
                new ProfileReading("Armor", null, getAttributeBaseValue(Attributes.ARMOR), getArmorValue()),
                new ProfileReading("Toughness", CreatureStat.ARMOR_TOUGHNESS, toughness.getBaseValue(), toughness.getValue()),
                bites, kind.charges() ? new ProfileReading("Charge damage", CreatureStat.ATTACK_DAMAGE, kind.might.charge() * grown, kind.might.charge() * strength())
                        : kind.breath.spring() ? new ProfileReading("Thorns", CreatureStat.ATTACK_DAMAGE, THORNS * grown, THORNS * strength())
                        : new ProfileReading("Ice spines", CreatureStat.ATTACK_DAMAGE, 4 * SPINE * grown, 4 * SPINE * strength()),
                new ProfileReading("Maximum stamina", CreatureStat.MAX_STAMINA, k.stamina(), mountMaxStamina()),
                new ProfileReading("Recovery at rest", CreatureStat.STAMINA_RECOVERY, REST, REST * t.multiplier(CreatureStat.STAMINA_RECOVERY), "%s/s"));
        return List.of(
                new ProfileReading("Cruising flight", CreatureStat.SPRINT_SPEED, k.cruise(), k.cruise() * speed, "%s blocks/s"),
                new ProfileReading("Fast flight", CreatureStat.SPRINT_SPEED, k.driven(1), k.driven(1) * speed, k.steady() ? "up to %s blocks/s" : "%s blocks/s"),
                new ProfileReading("Dive", null, k.dive(), k.dive(), "up to %s blocks/s"),
                new ProfileReading("Run on land", CreatureStat.SPRINT_SPEED, run, run * speed, "%s blocks/s"),
                new ProfileReading("Turning", CreatureStat.TURN_CONTROL, 100, 100 * t.multiplier(CreatureStat.TURN_CONTROL), "%s%%"),
                new ProfileReading("Cruise cost", CreatureStat.LOCOMOTION_COST, k.thirst().cruising(), k.thirst().cruising() * thrift, "%s stamina/s"),
                new ProfileReading("Fast flight cost", CreatureStat.LOCOMOTION_COST, k.thirst().racing(), k.thirst().racing() * thrift, "%s stamina/s"),
                new ProfileReading(switch (kind.breath.kind()) { case FIRE -> "Fire breath"; case WIND -> "Gust"; case ICE -> "Ice breath"; case SPRING -> "Spring breath"; }, CreatureStat.CHARGE_COST, kind.breath.cost(), kind.breath.cost() * effortCost(), "%s stamina/s"));
    }

    // ---- Soul Vessel. Everything saved travels with it; only the moment is dropped.

    @Override public void beforeVesselStore() {
        setTarget(null);
        behaviour.forgetTarget();
        inputs.clear();
        setDeltaMovement(Vec3.ZERO);
    }
    @Override public void afterVesselRelease(long storedTicks) { behaviour.forgetTarget(); }
    @Override public Component vesselVariant() { return coatName(); }
    @Override public void vesselProfile(List<Component> lines) {
        lines.add(Component.translatable("item.merlins_inferno.soul_vessel.order",
                Component.translatable("gui.merlins_inferno.orders." + behaviour.order().name().toLowerCase(java.util.Locale.ROOT))));
        lines.add(Component.translatable("item.merlins_inferno.soul_vessel.personality", Component.translatable(individuality().shown().translationKey())));
        var traits = Component.empty();
        for (var trait : individuality().traits()) {
            if (!traits.getSiblings().isEmpty()) traits.append(", ");
            traits.append(Component.translatable(trait.translationKey()));
        }
        lines.add(Component.translatable("item.merlins_inferno.soul_vessel.traits", traits));
    }

    // ---- saving

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put(Individuality.TAG, individuality().save());
        tag.put(HydeVitals.TAG, vitals.save());
        tag.put("CreatureBond", bond.save());
        tag.putString("WyvernCoat", coat().id());
        tag.putBoolean("WyvernFemale", female());
        tag.putLong("WyvernAge", lived);
        tag.putInt("WyvernMoulted", moulted);
        if (hatchling) tag.putBoolean("WyvernHatchling", true);
        cradle.save(tag);
        if (expects != null) tag.putUUID("WyvernExpects", expects);
        tag.putDouble("WyvernStamina", flight.sim.stamina);
        tag.putInt("WyvernTravel", habits());
        tag.putBoolean("WyvernEscape", entityData.get(ESCAPE));
        if (lies > 0) tag.putInt("WyvernDown", lies);
        if (hasSaddle()) tag.put("WyvernSaddle", getSaddleItem().save(registryAccess()));
        if (!tack.pack.isEmpty()) {
            CompoundTag held = new CompoundTag();
            net.minecraft.world.ContainerHelper.saveAllItems(held, tack.pack.getItems(), registryAccess());
            tag.put("WyvernPack", held);
        }
        behaviour.save(tag);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        float stored = tag.contains("Health", 99) ? tag.getFloat("Health") : getHealth();
        // one from before they were made larger and hardier comes back as they are now, as hurt as it was
        var life = getAttribute(Attributes.MAX_HEALTH);
        lived = tag.contains("WyvernAge", 99) ? Math.clamp(tag.getLong("WyvernAge"), 0, WyvernAge.OLDEST * WyvernAge.DAY) : WyvernAge.ADULT * WyvernAge.DAY;
        moulted = tag.contains("WyvernMoulted", 99) ? tag.getInt("WyvernMoulted") : -1; // from before it was counted: all of it is behind it
        hatchling = tag.getBoolean("WyvernHatchling");
        expects = tag.hasUUID("WyvernExpects") ? tag.getUUID("WyvernExpects") : null;
        double most = health();
        if (life.getBaseValue() != most) {
            stored *= (float) (most / life.getBaseValue());
            life.setBaseValue(most);
        }
        grow(true);
        setSaddleItem(ItemStack.parseOptional(registryAccess(), tag.getCompound("WyvernSaddle")));
        tack.pack.clearContent();
        net.minecraft.world.ContainerHelper.loadAllItems(tag.getCompound("WyvernPack"), tack.pack.getItems(), registryAccess());
        tack.pack.setChanged();
        bond.load(tag.getCompound("CreatureBond"));
        if (bond.owner() != null && getOwnerUUID() == null) setOwnerUUID(bond.owner());
        setTame(getOwnerUUID() != null, false);
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        if (tag.contains("WyvernCoat", 8)) setCoat(WyvernCoat.read(tag.getString("WyvernCoat")));
        if (tag.contains("WyvernTravel", 99)) habit(tag.getInt("WyvernTravel"));
        entityData.set(ESCAPE, tag.getBoolean("WyvernEscape"));
        if (tag.contains("WyvernFemale")) setFemale(tag.getBoolean("WyvernFemale"));
        if (tag.contains(Individuality.TAG, 10)) {
            Individuality saved = Individuality.load(tag.getCompound(Individuality.TAG), kind.id());
            if (saved != null) individuality = tempered(saved);
        }
        applyIndividuality();
        // vanilla clamped the health it read to what this instance had rolled before its own traits were back
        if (stored > 0) setHealth(Math.min(getMaxHealth(), stored));
        if (tag.contains("WyvernStamina", 99)) flight.sim.stamina = Mth.clamp(tag.getDouble("WyvernStamina"), 0, flight.sim.capacity);
        if (tag.contains(HydeVitals.TAG, 10)) vitals.load(tag.getCompound(HydeVitals.TAG));
        behaviour.load(tag);
        lies = Mth.clamp(tag.getInt("WyvernDown"), 0, LIES);
        entityData.set(DOWN, lies > 0);
        inputs.clear();
        if (owned()) setPersistenceRequired();
        ground.yaw = Vec.fromGameYaw(getYRot());
        cradle.load(tag);
        tellCradle();
    }
    @Override public void moveTo(double x, double y, double z, float yRot, float xRot) {
        super.moveTo(x, y, z, yRot, xRot);
        if (ground != null) ground.yaw = Vec.fromGameYaw(yRot);
    }
}
