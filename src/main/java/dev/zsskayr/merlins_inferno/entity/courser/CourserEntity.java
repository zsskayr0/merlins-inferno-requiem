package dev.zsskayr.merlins_inferno.entity.courser;

import static dev.zsskayr.merlins_inferno.entity.courser.CourserTuning.*;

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
import dev.zsskayr.merlins_inferno.entity.creature.scene.CourserBreed;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals;
import dev.zsskayr.merlins_inferno.entity.courser.CourserLocomotion.Drive;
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
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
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
 * The Courser: what the peoples of the Evergarden ride, a feathered runner with the head of a deer. It walks and trots on two legs, and
 * goes down on all fours to run, or when it has no breath left. In the wild it goes about in families, a couple and their young, that
 * graze a while and move on. It is won with food and patience, and then ridden until it gives in. As with the Hyde, the server owns its
 * movement and takes only a rider's intent.
 */
public class CourserEntity extends CreatureMount implements GeoEntity, VesselCreature, HasCustomInventoryScreen {
    private static final EntityDataAccessor<Float> PACE = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.FLOAT);
    /** It swims; it is off the ground. */
    private static final EntityDataAccessor<Byte> WHERE = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BYTE);
    /** A clip the server named, and a count so the same one can be named twice: count * 256 + ordinal + 1, or 0 for none. */
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> MOOD = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> COAT = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> RESERVE = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MAX_RESERVE = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> WINDED = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> FRIENDSHIP = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ACTIVE_ORDER = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> INDIVIDUALITY = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> HUNGER = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> FEMALE = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BOOLEAN);
    /** Hundredths of a day lived. */
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.INT);
    /** It lies where it fell, its life given out. */
    private static final EntityDataAccessor<Boolean> DOWN = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BOOLEAN);
    /** Its owner lets it carry them off (see CourserEscape). */
    private static final EntityDataAccessor<Boolean> ESCAPE = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> SADDLE = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.ITEM_STACK);
    /** How full the leap being held is, in hundredths; -1 for none. */
    private static final EntityDataAccessor<Byte> LEAPS = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BYTE);
    /** How much of its load is taken up, in hundredths. */
    private static final EntityDataAccessor<Byte> LOAD = SynchedEntityData.defineId(CourserEntity.class, EntityDataSerializers.BYTE);

    private static final ResourceLocation TRAIT_MODIFIER = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "individuality");
    private static final HydeBehaviour.Order[] ORDERS = HydeBehaviour.Order.values();
    private static final CreatureBond.Friendship[] STAGES = CreatureBond.Friendship.values();
    private static final long DAY = CourserAge.DAY;
    private static final int DEATH_TICKS = 80;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final CreatureBond bond = new CreatureBond();
    private final HydeInputBuffer inputs = new HydeInputBuffer();
    private final CourserEffort effort = new CourserEffort();
    private final HydeVitals vitals = new HydeVitals();
    private final CourserLocomotion locomotion = new CourserLocomotion();
    private final CourserStop stop = new CourserStop();
    private final CourserTrust trust = new CourserTrust();
    private final CourserBehaviour behaviour = new CourserBehaviour(this, bond, vitals);
    private final CourserMotion motion = new CourserMotion();
    private final CourserPoise poise = new CourserPoise();
    private Individuality individuality;
    /** Client: the traits its breath was last measured by. */
    private List<Trait> told;
    private dev.zsskayr.merlins_inferno.entity.creature.individuality.Genes toldGenes;
    private long lived;
    private int actionLeft, actionSerial, stagger, airTicks, toss, tossRest, ramRest, sore;
    private boolean swims, running, sprintWas, kicks;
    private double strides;
    /** Server: who is on the back of a wild one, and the ticks until it has made up its mind. */
    private UUID breaker;
    private int breaks;
    private final SimpleContainer pack = new SimpleContainer(54) {
        @Override public boolean stillValid(Player player) { return isAlive() && packed() && mayRide(player) && player.distanceToSqr(CourserEntity.this) < 12 * 12; }
    };
    // client
    private String animationName = "";
    private int animationSerial = -1;
    private RawAnimation animation = RawAnimation.begin().thenPlay(CourserClip.IDLE.animation());

    /** Read, never saved: the breed one is to be made of, in place of that of the land. */
    public static final String BREED = "CourserBreed";
    private boolean bred;

    public CourserEntity(EntityType<? extends CourserEntity> type, Level level) {
        super(type, level);
        noCulling = true;
        if (!level.isClientSide) {
            individuality = IndividualityWeights.of(SPECIES).roll(SPECIES, getRandom());
            individuality = individuality.with(Temperament.born(individuality.personality(), getRandom()));
            vitals.hunger(40 + getRandom().nextInt(51));
            entityData.set(COAT, CourserWild.roll(getRandom()).id());
            entityData.set(FEMALE, getRandom().nextBoolean());
            lived = CourserAge.met(getRandom());
            grow(true);
            applyIndividuality();
            setHealth(getMaxHealth());
            pack.addListener(all -> loaded());
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.MOVEMENT_SPEED, .25)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE).add(Attributes.ATTACK_DAMAGE, DAMAGE).add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE).add(Attributes.STEP_HEIGHT, STEP_HEIGHT);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PACE, 0F);
        builder.define(WHERE, (byte) 0);
        builder.define(ACTION, 0);
        builder.define(MOOD, (byte) 0);
        builder.define(COAT, CourserKind.SPRING.id());
        builder.define(RESERVE, STAMINA / 10);
        builder.define(MAX_RESERVE, STAMINA / 10);
        builder.define(WINDED, false);
        builder.define(FRIENDSHIP, (byte) 0);
        builder.define(ACTIVE_ORDER, (byte) 0);
        builder.define(INDIVIDUALITY, Personality.CALM.id() + ";");
        builder.define(HUNGER, (byte) 60);
        builder.define(FEMALE, false);
        builder.define(AGE, CourserAge.Stage.ADULT.fromDay * 100);
        builder.define(DOWN, false);
        builder.define(ESCAPE, false);
        builder.define(SADDLE, ItemStack.EMPTY);
        builder.define(LEAPS, (byte) -1);
        builder.define(LOAD, (byte) 0);
    }

    /** Its own brain (CourserBehaviour) steers the one body; no goal fights it for it. */
    @Override protected void registerGoals() {}

    // ---- its size, which follows its age

    @Override public double bodyLength() { return CourserAge.LENGTH * getScale(); }
    /** Looked at now and then, since a day adds little; it only grows where there is room for the larger body. */
    private void grow(boolean atOnce) {
        var scale = getAttribute(Attributes.SCALE);
        if (scale == null) return;
        double target = CourserAge.scale(ageDays()), now = scale.getBaseValue();
        if (atOnce) {
            // Read back or newly made: whoever called puts its traits and its health on top of this.
            scale.setBaseValue(target);
            refreshDimensions();
            sized();
            tellAge();
            return;
        }
        if (Math.abs(target - now) < 1e-4) return;
        if (target > now && !fits(target)) return;
        float share = getHealth() / Math.max(1, getMaxHealth());
        scale.setBaseValue(target);
        refreshDimensions();
        sized();
        applyIndividuality();
        setHealth(share * getMaxHealth());
        // what it wore for one it is too young for by now, when its age was set back
        if (hasSaddle() && !fits(getSaddleItem())) dropSaddle();
    }
    private boolean fits(double scale) { return level().noCollision(this, getType().getDimensions().scale((float) scale).makeBoundingBox(position()).deflate(.05)); }
    private void tellAge() { entityData.set(AGE, CourserAge.told(lived)); }
    /** Health and blows follow its size and its sex; breath and pace follow them through its tuning. */
    private void sized() {
        double size = getAttributeBaseValue(Attributes.SCALE);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(6, Math.round((female() ? HER_HEALTH : HEALTH) * CourserAge.vigour(size))));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue((female() ? HER_DAMAGE : DAMAGE) * CourserAge.force(size));
    }
    /** Courser Kibble: some days of growth and nothing else, as the Hyde's. */
    private void feedKibble(Player player, ItemStack stack) {
        long oldest = CourserAge.OLDEST * DAY;
        if (lived >= oldest) {
            CourserBehaviour.tell(player, "grown");
            return;
        }
        long next = Math.min(oldest, lived + CourserAge.KIBBLE_DAYS * DAY);
        if (!fits(CourserAge.scale(next / (double) DAY))) {
            CourserBehaviour.tell(player, "no_room");
            return;
        }
        lived = next;
        grow(false);
        tellAge();
        stack.consume(1, player);
        playSound(CourserVoice.chew(), 1F, getVoicePitch());
        if (level() instanceof ServerLevel server)
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight(), getZ(), 10, getBbWidth() * .4, .4, getBbWidth() * .4, 0);
    }
    /** What it leaves follows its bulk. */
    @Override protected void dropFromLootTable(DamageSource source, boolean byPlayer) {
        double shares = CourserAge.vigour(getScale());
        int whole = (int) shares;
        if (getRandom().nextDouble() < shares - whole) whole++;
        for (int i = 0; i < whole; i++) super.dropFromLootTable(source, byPlayer);
    }
    @Override public boolean grown() { return CourserAge.grown(ageDays()); }
    /** Old enough to carry a rider and a saddle. */
    public boolean rideable() { return CourserAge.rideable(ageDays()); }
    public boolean small() { return CourserAge.small(ageDays()); }

    // ---- its young: born on their feet, one or two of them

    private static final dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term TERM = new dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term(3 * DAY, 10 * DAY, 2, .2);
    @Override public dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term term() { return TERM; }
    @Override public dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn conceives(CreatureMount father) {
        return dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn.of(this, father, CourserCoat.young(coat(), ((CourserEntity) father).coat(), getRandom()).id(), SPECIES);
    }
    /** One of these two, beside her, so many days old. Null when there is no making one. */
    CourserEntity young(dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn one, long age) {
        if (!(level() instanceof ServerLevel here)) return null;
        CourserEntity young = dev.zsskayr.merlins_inferno.registry.ModEntityTypes.COURSER.get().create(here);
        if (young == null) return null;
        young.setFemale(one.female());
        young.setCoat(CourserCoat.byId(one.coat()));
        young.setAge(age);
        Individuality nature = Individuality.decode(one.nature(), SPECIES);
        if (nature != null) young.setIndividuality(nature);
        young.setHealth(young.getMaxHealth());
        young.moveTo(position().add(0, .1, 0), getRandom().nextFloat() * 360, 0);
        for (int i = 0; i < 40; i++) {
            double way = getRandom().nextDouble() * Math.PI * 2, far = (1.4 + getRandom().nextDouble() * 2) * getScale();
            Vec3 to = position().add(Math.cos(way) * far, .1 + i % 3, Math.sin(way) * far);
            if (!here.noCollision(young, young.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(to))) continue;
            young.moveTo(to, (float) Math.toDegrees(way) + 90, 0);
            break;
        }
        return young;
    }
    /** She has those that are due, beside her. */
    void bears() {
        if (!(level() instanceof ServerLevel here)) return;
        for (var one : company.due()) {
            CourserEntity young = young(one, 0);
            if (young == null) continue;
            young.setKeeper(getOwnerUUID());
            here.addFreshEntity(young);
            young.company.born(one.mother(), one.father());
        }
        company.delivered();
        dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.hearts(this);
    }
    /** A point in its own frame: blocks ahead of its middle, and to its right, at its feet, on the model as drawn. */
    public Vec3 local(double ahead, double aside) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        ahead *= getScale();
        aside *= getScale();
        return new Vec3(getX() - Mth.sin(yaw) * ahead - Mth.cos(yaw) * aside, getY(), getZ() + Mth.cos(yaw) * ahead - Mth.sin(yaw) * aside);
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
        become(CourserNature.minute(individuality().temperament(), owned() && vitals.hungry(), away));
    }
    public CourserTuning tuning() { return effort.tuning(); }
    @Override public StatSheet traitSheet() { return tuning().sheet(); }
    /** All its colours, with what it carries of its parents'. */
    @Override public CourserCoat coat() { return CourserCoat.byId(entityData.get(COAT)); }
    public void setCoat(CourserCoat coat) { if (!level().isClientSide) entityData.set(COAT, coat.id()); }
    @Override public Component coatName() { return Component.translatable(coat().translationKey()); }
    @Override public String portrait() { return "portrait/courser/courser"; }
    @Override public String ageStageKey() { return CourserAge.Stage.of(ageDays()).translationKey(); }
    @Override public double ageDays() { return level().isClientSide ? entityData.get(AGE) / 100.0 : lived / (double) DAY; }
    @Override public double growthProgress() {
        return CourserAge.progress(ageDays());
    }
    @Override public boolean female() { return entityData.get(FEMALE); }
    @Override public String statKey(CreatureStat stat) {
        return switch (stat) {
            case CHARGE_COST -> "stat.merlins_inferno.courser_blow_cost";
            case ATTACK_DAMAGE -> "stat.merlins_inferno.courser_attack";
            default -> super.statKey(stat);
        };
    }

    public void setIndividuality(Individuality next) {
        if (level().isClientSide) return;
        float share = getHealth() / getMaxHealth();
        individuality = CourserNature.tempered(next.validated(SPECIES), getRandom());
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
        effort.initialize(new CourserTuning(sheet, getAttributeBaseValue(Attributes.SCALE), female(), spirit(), load()));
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
        // what it can do hangs on these too, and they are told after its nature
        if (level().isClientSide && effort != null && individuality != null && (FEMALE.equals(key) || AGE.equals(key) || LOAD.equals(key))) retunes();
        if (INDIVIDUALITY.equals(key) && level().isClientSide) {
            individuality = Individuality.decode(entityData.get(INDIVIDUALITY), SPECIES);
            // Its nature changes by the minute; its breath is only measured anew when its traits or its genes do.
            if (individuality != null && !(individuality.traits().equals(told) && java.util.Objects.equals(individuality.genes(), toldGenes))) {
                told = individuality.traits();
                toldGenes = individuality.genes();
                retunes();
            }
        }
    }
    private void retunes() { effort.initialize(new CourserTuning(individuality.stats(), CourserAge.scale(ageDays()), female(), spirit(), load())); }

    /** Resilient heals better from what already heals it. */
    @Override public void heal(float amount) { super.heal(amount * (float) tuning().healing()); }

    // ---- what the rest of it reads

    public CourserEffort effort() { return effort; }
    public CourserTrust trust() { return trust; }
    public CourserBehaviour behaviour() { return behaviour; }
    public CourserMotion motion() { return motion; }
    public CourserPoise poise() { return poise; }
    public HydeVitals vitals() { return vitals; }
    public double pace() { return level().isClientSide ? entityData.get(PACE) : locomotion.pace(); }
    public CourserMood mood() { return CourserMood.of(entityData.get(MOOD)); }
    @Override public boolean owned() { return isTame() && getOwnerUUID() != null; }
    public Player rider() { return getFirstPassenger() instanceof Player player ? player : null; }
    /** Server: a clip it named is still playing. */
    public boolean acting() { return actionLeft > 0; }
    public boolean swims() { return level().isClientSide ? (entityData.get(WHERE) & 1) != 0 : swims; }
    /** It goes on all fours. */
    public boolean four() { return Math.abs(pace()) > UP_AT * CourserAge.pace(getScale()); }
    public String status() {
        return behaviour.status() + " pace=" + String.format("%.2f", locomotion.pace() * 20) + " SP=" + effort.reserve() / 10 + " " + individuality().encode();
    }

    @Override public int mountStamina() { return level().isClientSide ? entityData.get(RESERVE) : effort.reserve() / 10; }
    @Override public int mountMaxStamina() { return level().isClientSide ? entityData.get(MAX_RESERVE) : effort.capacity() / 10; }
    @Override public boolean mountExhausted() { return level().isClientSide ? entityData.get(WINDED) : effort.tired(); }
    @Override public CreatureBond.Friendship friendship() {
        return level().isClientSide ? STAGES[Mth.clamp(entityData.get(FRIENDSHIP), 0, STAGES.length - 1)] : bond.friendship();
    }
    /** How full the leap that is being held is, or -1. */
    @Override public float mountChargeProgress() { return entityData.get(LEAPS) / 100F; }
    @Override public float groundSpeed() { return (float) Math.abs(pace()); }

    /** Names a clip for every client: a blow, a reaction, a call. */
    public void play(CourserClip clip) {
        int set = CourserClip.set(ageDays(), female());
        if (level().isClientSide || helpless()) return;
        actionSerial = (actionSerial + 1) & 0x7fffff;
        actionLeft = clip.has(set) ? clip.ticks(set) : CourserClip.HEAD_TOSS.ticks(set);
        entityData.set(ACTION, actionSerial << 8 | clip.ordinal() + 1);
    }
    public void mood(CourserMood next) { if (!level().isClientSide && mood() != next) entityData.set(MOOD, (byte) next.ordinal()); }

    // ---- hunger, food and care

    @Override public int hungerShown() { return level().isClientSide ? entityData.get(HUNGER) : (int) Math.round(vitals.hunger()); }
    /** It eats grass: there is nothing for it to hunt, nor for anybody to forbid it. */
    @Override public boolean huntingAllowed() { return false; }
    @Override public boolean grazes() { return true; }
    @Override public boolean mayTravel() { return friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal(); }
    @Override public boolean mayEscape() { return friendship().ordinal() >= CreatureBond.Friendship.LOYAL.ordinal(); }
    @Override public boolean escapes() { return entityData.get(ESCAPE) && mayEscape(); }
    @Override public void requestEscape(Player player, boolean allow) {
        if (level().isClientSide || !owned() || !isOwnedBy(player) || !mayEscape()) return;
        if (!(player.containerMenu instanceof CreatureProfileMenu menu) || menu.creature != this) return;
        entityData.set(ESCAPE, allow);
    }
    /** Takes its owner up from where they stand. */
    boolean carryOff(Player owner) {
        inputs.clear();
        owner.resetFallDistance();
        if (owner instanceof ServerPlayer player) player.stopFallFlying();
        return owner.startRiding(this, true);
    }
    @Override public void requestHunting(Player player, boolean allow) {}
    @Override public int foodValue(ItemStack stack) { return CourserDiet.hunger(stack); }

    private final dev.zsskayr.merlins_inferno.entity.MealMend mealMend = new dev.zsskayr.merlins_inferno.entity.MealMend();

    /** Starts the healing of a Prime Cut. */
    public void mend(float share) { mealMend.start(this, share); }

    /** Server: its owner offers it one piece. It eats (and the caller takes the piece) or turns it down, full and unhurt. */
    public boolean offerFood(ItemStack stack) { return offerFood(stack, null); }
    /** {@code friend}: another player who feeds it as it lies fallen, or null for its owner. The bond is its owner's alone. */
    boolean offerFood(ItemStack stack, Player friend) {
        int food = CourserDiet.hunger(stack);
        if (food <= 0 || !(level() instanceof ServerLevel server)) return false;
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
        if (!acting() && !helpless()) play(CourserClip.TAKE_FOOD);
        playSound(CourserVoice.chew(), 1, getVoicePitch());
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

    private void liveVitals() {
        if (down()) return;
        double speed = Math.abs(locomotion.pace());
        var activity = behaviour.fighting() || hurtTime > 0 ? HydeVitals.Activity.COMBAT : mood().lying() || mood().feeding() ? HydeVitals.Activity.REST
                : speed < .02 ? HydeVitals.Activity.IDLE : speed > tuning().trot() * 1.3 ? HydeVitals.Activity.SPRINT : HydeVitals.Activity.WALK;
        int heal = vitals.tick(activity, HydeVitals.Ground.NORMAL, getHealth(), getMaxHealth(), 1);
        if (heal > 0) heal(heal);
        entityData.set(HUNGER, (byte) Math.round(vitals.hunger()));
    }

    // ---- tack: a saddle for one or for two, and with either a chest, which is its load. It wears no armour.

    @Override public boolean hasSaddle() { return !entityData.get(SADDLE).isEmpty(); }
    @Override public ItemStack getSaddleItem() { return entityData.get(SADDLE).copy(); }
    @Override public void setSaddleItem(ItemStack stack) { entityData.set(SADDLE, isSaddleItem(stack) ? stack.copyWithCount(1) : ItemStack.EMPTY); }
    @Override public boolean isSaddleItem(ItemStack stack) { return stack.is(ModItems.MONSTER_SADDLE.get()) || great(stack); }
    private static boolean great(ItemStack stack) { return stack.is(ModItems.GREAT_MONSTER_SADDLE.get()); }
    /** The great one needs the back of a grown one. */
    @Override public boolean fitsSaddle(ItemStack stack) { return isSaddleItem(stack) && fits(stack); }
    private boolean fits(ItemStack stack) { return great(stack) ? grown() : rideable(); }
    /** Two may ride it. */
    public boolean twoSeats() { return great(entityData.get(SADDLE)); }
    /** The place for the chest is the body slot, which vanilla already saves, syncs and drops. */
    @Override public boolean isBodyArmorItem(ItemStack stack) { return stack.is(Items.CHEST); }
    public boolean packed() { return getBodyArmorItem().is(Items.CHEST); }
    @Override public boolean opensLoad() { return packed(); }
    @Override public void openLoad(Player player) { if (packed() && pack.stillValid(player)) openPack(player); }
    @Override public SimpleContainer loadContainer() { return pack; }
    @Override public int loadRows() { return packed() ? mostLoadRows() : 0; }
    /** She carries more than he does. */
    @Override public int mostLoadRows() { return female() ? HER_ROWS : ROWS; }
    private void openPack(Player player) {
        int rows = mostLoadRows();
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(rows == HER_ROWS ? MenuType.GENERIC_9x5 : MenuType.GENERIC_9x3, id, inv, pack, rows), getDisplayName()));
    }
    private double load() { return entityData.get(LOAD) / 100.0; }
    /** Something was put in or taken out. */
    private void loaded() {
        int used = 0;
        for (int i = 0; i < pack.getContainerSize(); i++) if (!pack.getItem(i).isEmpty()) used++;
        byte now = (byte) Math.min(100, used * 100 / (mostLoadRows() * 9));
        if (now == entityData.get(LOAD)) return;
        entityData.set(LOAD, now);
        effort.initialize(tuning().with(spirit(), load()));
    }
    private void spillPack() {
        if (pack.isEmpty()) return;
        Containers.dropContents(level(), this, pack);
        pack.clearContent();
    }
    private void dropSaddle() {
        spawnAtLocation(getSaddleItem());
        setSaddleItem(ItemStack.EMPTY);
    }
    /** Nothing hangs from a saddle that is off, nor lies in a chest that is, and nobody sits where there is no seat. */
    private void tack() {
        if (packed() && !hasSaddle()) {
            spawnAtLocation(getBodyArmorItem());
            setBodyArmorItem(ItemStack.EMPTY);
        }
        if (!packed()) spillPack();
        if (getPassengers().size() > 1 && !twoSeats()) getPassengers().get(1).stopRiding();
    }
    /** Puts on what the player holds. Null when that is nothing it wears, or it wears one already; otherwise what to tell them, or "" when it is on. */
    private String wear(Player player, ItemStack stack) {
        if (isSaddleItem(stack)) {
            if (stack.is(entityData.get(SADDLE).getItem())) return null;
            if (!fits(stack)) return great(stack) ? "great_saddle_young" : "mature";
            if (!level().isClientSide) {
                ItemStack old = getSaddleItem();
                setSaddleItem(stack);
                stack.consume(1, player);
                if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
                playSound(SoundEvents.HORSE_SADDLE, .75F, .9F);
            }
            return "";
        }
        if (!stack.is(Items.CHEST) || packed()) return null;
        if (!hasSaddle()) return "load_saddle";
        if (!level().isClientSide) {
            setBodyArmorItem(stack.copyWithCount(1));
            stack.consume(1, player);
            playSound(SoundEvents.DONKEY_CHEST, .9F, .9F);
        }
        return "";
    }
    @Override protected void dropEquipment() {
        super.dropEquipment();
        spillPack();
        if (hasSaddle()) dropSaddle();
    }
    @Override public int youthSeconds() { return (int) Math.ceil(Math.max(0, CourserAge.Stage.YOUNG_ADULT.fromDay - ageDays()) * 1200); }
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
        HydeBehaviour.Order order = CourserBehaviour.order(choice);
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
        if (level().isClientSide || rider() != sender || !mayRide(sender) || !isAlive() || helpless() || behaviour.escape().carries()) return;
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
        var held = bond.friendship();
        boolean changesHands = owned() && owner != null;
        ejectPassengers();
        trust.forget();
        setTame(owner != null, false);
        setOwnerUUID(owner);
        if (owner == null) bond.clear();
        else bond.begin(owner);
        if (changesHands) bond.set(held);
        setTarget(null);
        forgetHome();
        if (owner == null) note.forget();
        behaviour.leavePack();
        behaviour.tamed();
        entityData.set(MOOD, (byte) CourserMood.STAND.ordinal());
        setPersistenceRequired();
    }
    @Override public void setOrder(HydeBehaviour.Order order) {
        if (level().isClientSide || down() || !order.available(bond.friendship())) return;
        behaviour.leavePack();
        behaviour.obey(order);
        note.used();
    }

    @Override public boolean inPack() { return behaviour.inPack(); }
    @Override public CourserEntity packLeader() { return behaviour.packLeader(); }
    @Override public void takeLead() { behaviour.takeLead(); }
    @Override public void partyOrder(HydeBehaviour.Order order, dev.zsskayr.merlins_inferno.entity.creature.CreatureMount leader) {
        if (leader instanceof CourserEntity head) behaviour.packCommand(order, head);
        else setOrder(order);
    }

    // ---- called from afar

    @Override public String callCoat() { return dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.COURSER.coat(coat().cloth()); }

    // ---- among the others

    @Override public void spirited(double spirit) {
        super.spirited(spirit);
        if (!level().isClientSide) effort.initialize(tuning().with(spirit, load()));
    }
    @Override public CourserTogether together() { return behaviour.together(); }
    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        behaviour.together().tell(player);
    }
    /** Nothing it does can wait for it to be steady on its feet again. */
    boolean staggers() { return stagger > 0; }
    private Vec3 landing;
    private float landingYaw;
    /** Client: it is at something with another, and goes where that has it. What the packets say is kept for after. */
    private boolean onStage;
    /** Client: it is in a scene, which has all of it. */
    public boolean staged() { return onStage; }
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
                motion.led(null);
                if (landing != null) super.lerpTo(landing.x, landing.y, landing.z, landingYaw, 0, 3);
            }
            onStage = false;
            return;
        }
        onStage = true;
        if (part.shut()) poise.shuts();
        setPos(to);
        setYRot(dev.zsskayr.merlins_inferno.client.scene.Duets.yaw(this));
        yRotO = getYRot() - Mth.wrapDegrees(getYRot() - yRotO);
        yBodyRotO = yHeadRotO = yRotO;
        yBodyRot = yHeadRot = getYRot();
        motion.led(CourserBreed.clip(CourserBreed.COURSER.plays(part.move(), ageDays())));
    }
    /** Server: a tick of it. */
    private void led() {
        behaviour.together().walk();
        locomotion.reset(getYRot());
        yBodyRot = yHeadRot = getYRot();
        entityData.set(WHERE, (byte) 0);
        entityData.set(PACE, Math.round(behaviour.together().pace() * 200) / 200F);
        effort.tick(0, false, false);
        calculateEntityAnimation(false);
    }
    @Override public boolean mayQuarrel() { return rideable() && !helpless() && !acting() && toss == 0 && onGround(); }
    @Override public void growlsAt(CreatureMount other) { play(CourserClip.PAW_GROUND); }
    @Override public void setsOn(CreatureMount other) { behaviour.setsOn(other); }
    @Override public void letsBe() { behaviour.forgetTarget(); }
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
    @Override public void stand(double x, double y, double z) {
        inputs.clear();
        locomotion.reset(getYRot());
        setDeltaMovement(Vec3.ZERO);
        moveTo(x, y, z, getYRot(), 0);
    }
    public void setFemale(boolean female) {
        if (level().isClientSide || female() == female) return;
        entityData.set(FEMALE, female);
        // he has fewer rows: what no longer fits falls out
        for (int i = mostLoadRows() * 9; i < pack.getContainerSize(); i++) spawnAtLocation(pack.removeItemNoUpdate(i));
        loaded();
        float share = getHealth() / Math.max(1, getMaxHealth());
        sized();
        applyIndividuality();
        setHealth(share * getMaxHealth());
    }
    public long ageTicks() { return level().isClientSide ? entityData.get(AGE) * DAY / 100 : lived; }
    /** A new age at once. The larger body waits for room, as when it grows by itself. */
    public void setAge(long ticks) {
        if (level().isClientSide) return;
        lived = Math.clamp(ticks, 0, CourserAge.OLDEST * DAY);
        grow(false);
        tellAge();
    }
    /** The Soul of Serving: one stage up, as it does for the Hyde. */
    public boolean advanceCreativeBond(Player player) {
        if (level().isClientSide || player.level() != level() || !isAlive() || isVehicle() || !player.isCreative() || !mayRide(player) || !bond.advance()) return false;
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        return true;
    }
    /** It is theirs: it gave in to them, or an operator's shortcut. */
    public boolean bind(Player owner) {
        if (level().isClientSide || owned() || !isAlive() || !owner.isAlive() || owner.isSpectator()) return false;
        breaker = null;
        breaks = 0;
        trust.forget();
        setOwnerUUID(owner.getUUID());
        setTame(true, false);
        bond.begin(owner.getUUID());
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        behaviour.tamed();
        setTarget(null);
        setPersistenceRequired();
        mood(CourserMood.STAND);
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight() + .5, getZ(), 10, .8, .4, .8, 0);
        if (owner instanceof ServerPlayer player) net.minecraft.advancements.CriteriaTriggers.TAME_ANIMAL.trigger(player, this);
        CourserBehaviour.tell(owner, "tamed");
        return true;
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        if (!isAlive() || player.isSpectator() || !player.isAlive()) return InteractionResult.PASS;
        if (owned() && down()) {
            // Food and nothing else gets it up, from whoever is there to give it.
            if (client) return InteractionResult.SUCCESS;
            if (offerFood(stack, isOwnedBy(player) ? null : player)) stack.consume(1, player);
            else CourserBehaviour.tell(player, "fallen");
            return InteractionResult.SUCCESS;
        }
        if (isVehicle()) {
            // The second seat is for whoever its rider lets near: an empty hand climbs on behind.
            if (!owned() || getPassengers().size() != 1 || !twoSeats() || player.isPassenger() || !stack.isEmpty()) return InteractionResult.PASS;
            if (!client && !player.startRiding(this)) return InteractionResult.FAIL;
            return InteractionResult.sidedSuccess(client);
        }
        if (!owned()) {
            if (CourserDiet.hunger(stack) > 0) {
                if (!client) courts(player, stack);
            } else if (stack.isEmpty() && rideable()) {
                if (!client) breaks(player);
            } else return InteractionResult.PASS;
            return InteractionResult.sidedSuccess(client);
        }
        if (!mayRide(player)) return InteractionResult.PASS;
        String worn = stack.isEmpty() ? null : wear(player, stack);
        if (worn != null) {
            if (!client && !worn.isEmpty()) CourserBehaviour.tell(player, worn);
        } else if (stack.is(ModItems.COURSER_KIBBLE.get())) {
            if (!client) feedKibble(player, stack);
        } else if (CourserDiet.hunger(stack) > 0) {
            if (!client && offerFood(stack)) stack.consume(1, player);
        } else if (player.isSecondaryUseActive()) {
            if (!client) {
                if (packed()) openPack(player);
                else behaviour.petted(player);
            }
        } else if (!client) {
            if (!rideable()) {
                CourserBehaviour.tell(player, "mature");
                return InteractionResult.FAIL;
            }
            if (stagger > 0 || helpless()) return InteractionResult.FAIL;
            inputs.clear();
            behaviour.forgetTarget();
            if (!player.startRiding(this)) return InteractionResult.FAIL;
            play(CourserClip.MOUNT_RISE);
            mood(CourserMood.STAND);
        }
        return InteractionResult.sidedSuccess(client);
    }

    // ---- winning a wild one: food, a little at a time, and then its back

    private void courts(Player player, ItemStack stack) {
        long now = level().getGameTime();
        if (!behaviour.lets(player)) {
            CourserBehaviour.tell(player, "wary");
            return;
        }
        if (!trust.open(player.getUUID(), now)) {
            CourserBehaviour.tell(player, "chewing");
            return;
        }
        int food = CourserDiet.hunger(stack);
        double had = trust.of(player.getUUID()), has = trust.feeds(player.getUUID(), female(), individuality().temperament().now(Temperament.Scale.COMPANIONSHIP), food / 8.0, now);
        stack.consume(1, player);
        vitals.feed(food);
        setPersistenceRequired();
        behaviour.fed(player);
        play(CourserClip.TAKE_FOOD);
        playSound(CourserVoice.chew(), 1, getVoicePitch());
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight() + .3, getZ(), 6, .5, .3, .5, 0);
        // the young are not ridden: they go with whoever they trust wholly
        if (!rideable()) {
            if (has >= CourserTrust.FULL) bind(player);
            else CourserBehaviour.tell(player, "trust", (int) has);
        } else CourserBehaviour.tell(player, had < CourserTrust.BACK && has >= CourserTrust.BACK ? "ready" : "trust", (int) has);
    }
    private void breaks(Player player) {
        if (trust.of(player.getUUID()) < CourserTrust.BACK) {
            CourserBehaviour.tell(player, "not_yet");
            if (!acting()) play(CourserClip.REFUSE);
            return;
        }
        breaker = player.getUUID();
        breaks = 0;
        if (!player.startRiding(this)) breaker = null;
        else {
            behaviour.forgetTarget();
            play(CourserClip.BUCK);
            playSound(CourserVoice.angry(this), 1.2F, getVoicePitch());
        }
    }
    /** Every tick that somebody is on the back of a wild one. */
    private void broken() {
        if (breaker == null) return;
        Player player = rider();
        if (player == null || !player.getUUID().equals(breaker)) {
            breaker = null;
            return;
        }
        breaks++;
        int round = CourserClip.BUCK.ticks();
        if (breaks % round != 0) return;
        // the more it trusts them the fewer rounds of it: at every one it may give in, or be rid of them
        if (getRandom().nextDouble() < trust.keeps(breaker, female())) bind(player);
        else if (breaks >= round * 3 || getRandom().nextInt(2) == 0) {
            trust.threw(breaker);
            breaker = null;
            player.stopRiding();
            player.push(getRandom().nextGaussian() * .25, .55, getRandom().nextGaussian() * .25);
            player.hurtMarked = true;
            CourserBehaviour.tell(player, "thrown");
        } else {
            play(CourserClip.BUCK);
            playSound(CourserVoice.angry(this), 1, getVoicePitch());
        }
    }

    private void removeAllHarm() {
        clearFire();
        List<MobEffectInstance> harmful = new ArrayList<>();
        for (MobEffectInstance effect : getActiveEffects()) if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) harmful.add(effect);
        for (MobEffectInstance effect : harmful) removeEffect(effect.getEffect());
    }

    // ---- blows, given and taken

    @Override public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypes.IN_WALL)) return true;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.isInvulnerableTo(source);
        if (helpless()) return true;
        return fromOwner(source.getEntity()) || fromOwner(source.getDirectEntity()) || super.isInvulnerableTo(source);
    }
    /** Blocks it has to come down for its landing to be heard. */
    private static final double HEARD_FALL = 1.2;
    /** Until when no other light landing is heard: over rough ground it comes down again and again. */
    private int landed;
    private boolean fromOwner(Entity entity) { return entity instanceof Player player && owned() && isOwnedBy(player); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        if (!level().isClientSide && distance > HEARD_FALL && (tickCount >= landed || distance > SAFE_FALL)) {
            landed = tickCount + 20;
            playSound(CourserVoice.land(distance > SAFE_FALL), Math.min(1, Mth.sqrt(getScale())), getVoicePitch());
        }
        return super.causeFallDamage(Math.max(0, distance - SAFE_FALL * Mth.sqrt(getScale())) * FALL_SHARE + (distance > SAFE_FALL ? 3 : 0), multiplier, source);
    }

    @Override protected void actuallyHurt(DamageSource source, float amount) {
        float before = getHealth();
        super.actuallyHurt(source, amount);
        if (level().isClientSide) return;
        float dealt = before - getHealth();
        if (dealt <= 0) return;
        vitals.combat();
        if (source.getEntity() instanceof Player by && !owned()) trust.struck(by.getUUID());
        if (isDeadOrDying()) return;
        if (source.getEntity() instanceof LivingEntity attacker) behaviour.wounded(attacker);
        Vec3 from = source.getSourcePosition();
        boolean left = from != null && bearing(from) < 0;
        if (dealt > getMaxHealth() * .16F) {
            toss = 0;
            stagger = 12;
            play(CourserClip.HURT_HEAVY);
        } else if (!acting() && Math.abs(pace()) < .1) play(left ? CourserClip.HURT_LEFT : CourserClip.HURT_RIGHT);
    }
    /** Degrees from the way it faces to a point, positive to its right. */
    private float bearing(Vec3 point) { return Mth.wrapDegrees((float) (Mth.atan2(point.z - getZ(), point.x - getX()) * Mth.RAD_TO_DEG) - 90 - getYRot()); }

    /** Something it may strike: never one of its owner's, nor of its own family. */
    boolean fairGame(LivingEntity victim) {
        if (victim == this || !victim.isAlive() || victim.isSpectator() || hasPassenger(victim) || !canAttack(victim)) return false;
        if (victim instanceof CourserEntity other && (other.owned() == owned() && !owned() || other.behaviour.kin(this))) return false;
        if (!owned()) return true;
        if (victim instanceof Player || victim instanceof net.minecraft.world.entity.decoration.ArmorStand || victim instanceof CreatureMount other && other.owned() && !company.fights(other)) return false;
        return !(victim instanceof net.minecraft.world.entity.OwnableEntity pet && getOwnerUUID().equals(pet.getOwnerUUID())) && (getOwner() == null || !getOwner().isAlliedTo(victim));
    }
    boolean striking() { return toss > 0; }
    boolean ready() { return toss == 0 && tossRest == 0 && stagger == 0 && !helpless(); }
    /** Its antlers, or her brow, or with {@code kick} the hind legs, for what is behind it. */
    boolean strikes(boolean kick) {
        if (!ready() || !effort.spend(tuning().blowCost())) return false;
        toss = 1;
        kicks = kick;
        play(kick ? CourserClip.BUCK : CourserClip.HEAD_TOSS);
        return true;
    }
    /** Every tick of a blow, and of running with its head down. */
    private void blows() {
        if (tossRest > 0) tossRest--;
        if (ramRest > 0) ramRest--;
        if (toss > 0 && toss++ == TOSS_LANDS) {
            boolean hit = false;
            for (LivingEntity one : level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(local(kicks ? -1.7 : 2.0, 0), local(kicks ? -1.7 : 2.0, 0)).inflate(1.5 * getScale(), 0, 1.5 * getScale()).expandTowards(0, 2.6 * getScale(), 0), this::fairGame))
                hit |= hits(one, kicks ? 1.25 : 1, .9);
            if (hit) playSound(kicks ? CourserVoice.land(false) : CourserVoice.butts(this), 1.1F, getVoicePitch());
            else playSound(SoundEvents.PLAYER_ATTACK_SWEEP, .6F, .8F);
            toss = 0;
            tossRest = TOSS_REST - TOSS_LANDS;
        }
        // only the males have what it takes to run somebody down
        boolean means = behaviour.fighting() || rider() != null && sprintWas;
        if (ramRest > 0 || female() || !means || locomotion.pace() < RAM_FROM || !rideable()) return;
        for (LivingEntity one : level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(local(1.7, 0), local(1.7, 0)).inflate(1.0 * getScale(), 0, 1.0 * getScale()).expandTowards(0, 2.2 * getScale(), 0), this::fairGame)) {
            if (rider() != null && !(one instanceof net.minecraft.world.entity.monster.Enemy) && one != getTarget()) continue;
            if (!hits(one, RAM * Math.min(1.4, locomotion.pace() / tuning().run()), 1.7)) continue;
            ramRest = RAM_REST;
            playSound(CourserVoice.butts(this), 1.4F, getVoicePitch());
            break;
        }
    }
    private boolean hits(LivingEntity one, double share, double push) {
        if (!one.hurt(damageSources().mobAttack(this), (float) (getAttributeValue(Attributes.ATTACK_DAMAGE) * share))) return false;
        Vec3 way = one.position().subtract(position());
        one.knockback(push, -way.x, -way.z);
        setLastHurtMob(one);
        vitals.combat();
        if (!one.isAlive()) behaviour.killed(one);
        return true;
    }

    // ---- fallen: one that is somebody's does not die at once. It lies where it fell until it is fed or is not. As the Hyde.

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
        toss = 0;
        behaviour.fell();
        inputs.clear();
        running = sprintWas = false;
        actionLeft = stagger = 0;
        entityData.set(ACTION, 0);
        entityData.set(MOOD, (byte) CourserMood.STAND.ordinal());
        lies = dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.LIES;
        rises = 0;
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
        if (isVehicle() && (onGround() || swims)) ejectPassengers();
        if (owned() && ((ServerLevel) level()).getServer().getPlayerList().getPlayer(getOwnerUUID()) == null) return;
        if (tickCount % 10 == 0) dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.light(this);
        if (tickCount % 20 == 0) dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.fallen(this, lies);
        // The last of it is its death's, which has to find it still down.
        if (lies > 1) lies--;
        else super.hurt(damageSources().genericKill(), Float.MAX_VALUE);
    }
    private void rise() {
        lies = 0;
        rises = CourserMotion.RISES;
        entityData.set(DOWN, false);
        setHealth(Math.max(getHealth(), getMaxHealth() * dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.SAVED));
        behaviour.joined();
        note.used();
        dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.risen(this);
    }
    @Override public boolean canBeSeenAsEnemy() { return !down() && super.canBeSeenAsEnemy(); }

    @Override protected void tickDeath() {
        if (deathTime == 0 && !level().isClientSide) {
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
        return isVehicle() ? getPassengers().size() == 1 && twoSeats() : mayRide(player) || player.getUUID().equals(breaker) || level().isClientSide && !owned();
    }
    @Override protected void removePassenger(Entity passenger) {
        boolean steering = getFirstPassenger() == passenger;
        super.removePassenger(passenger);
        if (!steering) return;
        inputs.clear();
        running = sprintWas = false;
        if (!level().isClientSide) entityData.set(LEAPS, (byte) -1);
    }
    /** Whether this passenger is the one behind, on the second seat. */
    public boolean behind(Entity passenger) { return getPassengers().indexOf(passenger) > 0; }
    @Override public Vec3 getPassengerRidingPosition(Entity passenger) {
        Vec3 seat = behind(passenger) ? new Vec3(0, PILLION_HEIGHT, PILLION_AHEAD) : twoSeats() ? new Vec3(0, FRONT_HEIGHT, FRONT_AHEAD) : new Vec3(0, SEAT_HEIGHT, SEAT_AHEAD);
        return position().add(seat.scale(getScale()).yRot(-getYRot() * Mth.DEG_TO_RAD));
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        for (double out : new double[]{1.4, 2.2, 3.2}) for (int i = 0; i < 8; i++) {
            Vec3 offset = new Vec3(out, 0, 0).yRot((-getYRot() + i * 45) * Mth.DEG_TO_RAD);
            for (int dy : new int[]{0, 1, -1, 2, -2}) {
                Vec3 target = new Vec3(getX() + offset.x, Math.floor(getY()) + dy, getZ() + offset.z);
                BlockPos at = BlockPos.containing(target), floor = at.below();
                if (level().getFluidState(at).isEmpty() && level().getBlockState(floor).isFaceSturdy(level(), floor, Direction.UP)
                        && level().noCollision(passenger, passenger.getBoundingBox().move(target.subtract(passenger.position())))) return target;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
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
        if (level().isClientSide) {
            onStage();
            clientTick();
        }
    }
    private void serverTick() {
        Player rider = rider();
        if (isVehicle() && (rider == null || !mayRide(rider) && !rider.getUUID().equals(breaker))) ejectPassengers();
        broken();
        if (tickCount % 5 == 0) tack();
        lived++;
        if (tickCount % 100 == 0) {
            grow(false);
            tellAge();
        }
        if (actionLeft > 0 && --actionLeft == 0) entityData.set(ACTION, 0);
        if (stagger > 0) stagger--;
        if (down()) lie();
        else if (rises > 0) rises--;
        if (!isAlive()) return;
        blows();
        if (!isNoAi()) behaviour.tick();
        if (tickCount % 20 == 0) liveVitals();
        settles();
        mealMend.tick(this);
        entityData.set(RESERVE, effort.reserve() / 10);
        entityData.set(MAX_RESERVE, effort.capacity() / 10);
        entityData.set(WINDED, effort.tired());
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        entityData.set(ACTIVE_ORDER, (byte) behaviour.order().ordinal());
    }
    private void clientTick() {
        motion.age(ageDays(), female(), getScale());
        motion.tick(new CourserMotion.Frame(entityData.get(PACE), Mth.wrapDegrees(getYRot() - yRotO), (entityData.get(WHERE) & 2) == 0, swims(), fell, mood(),
                mountExhausted(), entityData.get(LOAD) > 55 || getPassengers().size() > 1, isDeadOrDying(), down(), entityData.get(ACTION)));
        boolean off = (entityData.get(WHERE) & 2) != 0;
        poise.tick(this, Mth.wrapDegrees(getYRot() - yRotO), off);
        if (off) fell += Math.max(0, yo - getY());
        else fell = 0;
    }
    /** Client: blocks it has come down by since it left the ground. */
    private double fell;
    @Override protected float tickHeadTurn(float yRot, float animStep) {
        yBodyRot = yHeadRot = getYRot();
        return animStep;
    }

    // ---- movement: the server's, whoever steers

    @Override public boolean isPushedByFluid(FluidType type) { return false; }
    @Override public boolean isPushable() { return !isVehicle() && !down(); }
    @Override public boolean canBeLeashed() { return owned() && !isVehicle(); }
    @Override public boolean canDrownInFluidType(FluidType type) { return false; }

    /** What is asked of the body this tick: a rider's keys, its own brain, or nothing. */
    private Drive steer() {
        long now = level().getGameTime();
        Player rider = rider();
        boolean held = stagger > 0 || isDeadOrDying() || helpless();
        entityData.set(LEAPS, (byte) -1);
        if (rider != null && behaviour.escape().carries()) {
            if (held) return new Drive(CourserLocomotion.Gait.STAND, false, getYRot(), true, 0);
            return Drive.go(CourserLocomotion.Gait.SPRINT, behaviour.escape().yaw());
        }
        if (rider != null && mayRide(rider)) {
            boolean footed = onGround() && !swims;
            var sample = inputs.poll(now, getYRot(), footed, Math.abs(locomotion.pace()) < .02);
            var intent = sample.intent();
            if (held) return new Drive(CourserLocomotion.Gait.STAND, false, getYRot(), true, 0);
            float charge = inputs.charge(now);
            if (charge > 0) entityData.set(LEAPS, (byte) (charge * 100));
            boolean paced = inputs.paced(now); // it finds its own way
            if (sample.launch() != HydeLocomotion.Jump.NONE && footed && paced) bounds();
            else if (sample.launch() != HydeLocomotion.Jump.NONE && footed) leaps(HydeLocomotion.Jump.of(sample.launch().charge(), tuning().leap()));
            if (sample.bite() && !strikes(intent.brake() || intent.forward() < 0) && effort.tired()) CourserBehaviour.tell(rider, "winded");
            // The view is the heading; the side keys lean it, and alone they turn it on the spot.
            float heading = intent.yaw() - intent.strafe() * (intent.forward() != 0 ? 35 : 90);
            boolean ahead = intent.forward() > 0, sprint = intent.sprint();
            // Its rider's own keys tell a press from a hold: see CourserControls.
            running = ahead && !intent.brake() && !effort.tired() && (sprint || intent.run());
            sprintWas = sprint && running;
            var gait = !ahead ? CourserLocomotion.Gait.STAND : intent.drift() ? CourserLocomotion.Gait.WALK
                    : !running ? CourserLocomotion.Gait.TROT : sprint ? CourserLocomotion.Gait.SPRINT : CourserLocomotion.Gait.RUN;
            return new Drive(gait, intent.forward() < 0 && locomotion.pace() < .05, heading, intent.brake() || intent.forward() < 0 && locomotion.pace() > .05,
                    paced && ahead && intent.forward() < 1 ? Math.max(.02, intent.forward() * pace(gait)) : 0);
        }
        running = sprintWas = false;
        if (held || breaker != null) return new Drive(CourserLocomotion.Gait.STAND, false, getYRot(), true, 0);
        Drive own = isNoAi() ? null : behaviour.drive();
        return own == null ? Drive.idle(getYRot()) : own;
    }
    private double pace(CourserLocomotion.Gait gait) {
        return switch (gait) {
            case STAND -> 0;
            case WALK -> tuning().walk();
            case TROT -> tuning().trot();
            case RUN -> tuning().run();
            case SPRINT -> tuning().sprint();
        };
    }
    /** What finding its way has to know of its legs, {@code asked} ticks from asking to doing. */
    public dev.zsskayr.merlins_inferno.entity.hyde.HydeLegs legs(double asked) { return tuning().legs(asked, mountExhausted()); }
    /** Over a hole on its way, with a push that takes it across however slow it came. */
    boolean bounds() {
        if (!leaps(HydeLocomotion.Jump.of(BOUND, tuning().leap()))) return false;
        locomotion.push(Math.max(locomotion.pace(), tuning().run()));
        return true;
    }
    /** Off the ground, by its own will or its rider's. */
    boolean leaps(HydeLocomotion.Jump jump) {
        if (!onGround() || swims || !effort.spend(LEAP_COST * (.5 + jump.charge()))) return false;
        locomotion.leaps(jump);
        airTicks = 10;
        playSound(CourserVoice.leap(), Mth.sqrt(getScale()), getVoicePitch());
        return true;
    }

    /** Whether it is deep enough in it to swim. */
    private double afloat;
    private void sense() {
        double water = getFluidHeight(FluidTags.WATER), deep = FLOATS * getScale();
        swims = water > deep * (swims ? .8 : 1.02);
        if (!swims) return;
        // over the water, or under it: how far it is from where it floats
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(Mth.floor(getX()), Mth.floor(getY() + water - .01), Mth.floor(getZ()));
        for (int i = 0; i < 24 && level().getFluidState(at.above()).is(FluidTags.WATER); i++) at.move(Direction.UP);
        afloat = at.getY() + level().getFluidState(at).getHeight(level(), at) - deep - getY();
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
        sense();
        Drive drive = steer();
        boolean grounded = onGround();
        if (grounded || swims) airTicks = Math.min(airTicks, 0);
        float slip = grounded ? level().getBlockState(getBlockPosBelowThatAffectsMyMovement()).getFriction(level(), getBlockPosBelowThatAffectsMyMovement(), this) : .6F;
        double grip = slip > .7F ? Math.min(1, .22 * tuning().grip()) : 1;
        if (stop.tick(locomotion.pace(), CourserTuning.DOWN_AT * CourserAge.pace(getScale()), drive.brake() || drive.gait() == CourserLocomotion.Gait.STAND, grounded && !swims))
            playSound(CourserVoice.brake(), Math.min(1, Mth.sqrt(getScale())), getVoicePitch());
        locomotion.step(drive, tuning(), grounded, swims, grip, effort.tired());
        double rise;
        if (swims) {
            locomotion.landed();
            rise = Mth.clamp(afloat * .2, -.12, .14);
            if (horizontalCollision && locomotion.pace() > 0) rise = .3;
        } else if (grounded && !locomotion.leaping()) {
            rise = -.08;
            locomotion.rise(0);
        } else {
            if (!grounded || locomotion.rise() < 0) locomotion.falls();
            rise = locomotion.rise();
            if (isInLava()) rise = Math.max(rise, .06);
        }
        float yaw = locomotion.yaw() * Mth.DEG_TO_RAD;
        double pace = locomotion.pace();
        // knocked aside, or drawn along by something, it gives way a little
        Vec3 pushed = getDeltaMovement().subtract(was);
        slide = slide.add(pushed.x, 0, pushed.z).scale(.75);
        if (slide.lengthSqr() < 1e-5) slide = Vec3.ZERO;
        if (pushed.y > .02) {
            locomotion.rise(pushed.y);
            rise = pushed.y;
        }
        Vec3 wanted = new Vec3(-Mth.sin(yaw) * pace + slide.x, rise, Mth.cos(yaw) * pace + slide.z);
        Vec3 from = position();
        setDeltaMovement(wanted);
        move(MoverType.SELF, wanted);
        Vec3 moved = position().subtract(from);
        double along = -Mth.sin(yaw) * moved.x + Mth.cos(yaw) * moved.z;
        locomotion.moved(along);
        if (onGround() && rise <= 0) locomotion.landed();
        else if (verticalCollision && rise > 0) locomotion.rise(0);
        // what somebody else adds to this before the next tick is a push
        was = new Vec3(moved.x, onGround() ? 0 : moved.y, moved.z);
        setDeltaMovement(was);
        setYRot(locomotion.yaw());
        yBodyRot = yHeadRot = getYRot();
        setXRot(0);
        // going over an edge or down a slope it is still on its feet for a moment
        airTicks = onGround() || swims ? 0 : airTicks + 1;
        effort.tick(Math.abs(locomotion.pace()), swims, mood().lying());
        if (rider() != null) behaviour.travelled(Math.abs(along));
        treads(Math.abs(along));
        entityData.set(WHERE, (byte) ((swims ? 1 : 0) | (airTicks > 4 ? 2 : 0)));
        // Quantised so a steady pace is not a packet a tick.
        entityData.set(PACE, Math.round(locomotion.pace() * 200) / 200F);
        calculateEntityAnimation(false);
    }
    private Vec3 was = Vec3.ZERO, slide = Vec3.ZERO;
    /** At a run its feet raise dust. They are heard with its clips. */
    private void treads(double along) {
        if (!onGround() || along < .01) return;
        strides += along;
        boolean fast = four();
        if (strides < (fast ? 2.4 : 1.15) * getScale()) return;
        strides = 0;
        var under = getBlockStateOn();
        if (fast && level() instanceof ServerLevel server && !under.isAir())
            server.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), getX(), getY() + .1, getZ(), 5, .3 * getScale(), .05, .3 * getScale(), .08);
    }
    @Override protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {}

    // ---- life outside the saddle

    /** They are on their way through: a family nobody has had to do with goes out of the world again. */
    /** As cattle do, they stay in the world. */
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    /** By day, on ground that something grows in or snow lies on, with room over it, and no other family near. */
    public static boolean spawns(EntityType<CourserEntity> type, net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.entity.MobSpawnType reason, BlockPos pos, net.minecraft.util.RandomSource random) {
        var under = level.getBlockState(pos.below());
        if (!under.is(net.minecraft.tags.BlockTags.DIRT) && !under.is(net.minecraft.tags.BlockTags.SNOW) && !under.is(net.minecraft.tags.BlockTags.ANIMALS_SPAWNABLE_ON) || level.getRawBrightness(pos, 0) < 9) return false;
        if (!level.isEmptyBlock(pos.above()) || !level.isEmptyBlock(pos.above(2))) return false;
        return !(level instanceof ServerLevel here) || reason != net.minecraft.world.entity.MobSpawnType.NATURAL || here.getEntitiesOfClass(CourserEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(96, 48, 96)).isEmpty();
    }
    @Override public boolean isFood(ItemStack stack) { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) { return null; }
    @Override public boolean canMate(net.minecraft.world.entity.animal.Animal other) { return false; }
    @Override public boolean isBaby() { return false; }
    @Override public void setBaby(boolean baby) {}
    @Override public boolean canAttack(LivingEntity target) {
        return !(target instanceof Player player && (player.isCreative() || player.isSpectator())) && super.canAttack(target);
    }
    /** One that comes by itself brings its family. */
    @Override public ItemStack getPickResult() {
        return switch (coat().breed) {
            case SPRING -> ModItems.SPRING_COURSER_SPAWN_EGG.toStack();
            case SUMMER -> ModItems.SUMMER_COURSER_SPAWN_EGG.toStack();
            case AUTUMN -> ModItems.AUTUMN_COURSER_SPAWN_EGG.toStack();
            case WINTER -> ModItems.WINTER_COURSER_SPAWN_EGG.toStack();
        };
    }
    @Override public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level, net.minecraft.world.DifficultyInstance difficulty,
                                                                            net.minecraft.world.entity.MobSpawnType reason, net.minecraft.world.entity.SpawnGroupData group) {
        if (!bred) CourserHerd.breeds(this, level);
        if (reason == net.minecraft.world.entity.MobSpawnType.NATURAL || reason == net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION) CourserHerd.arrives(this, level);
        return super.finalizeSpawn(level, difficulty, reason, group);
    }
    @Override protected void playHurtSound(DamageSource source) {
        if (tickCount < sore) return;
        sore = tickCount + 40 + getRandom().nextInt(30);
        super.playHurtSound(source);
    }
    @Override protected SoundEvent getAmbientSound() { return down() || mood() == CourserMood.SLEEP ? null : CourserVoice.murmur(this); }
    @Override public int getAmbientSoundInterval() { return 320; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return CourserVoice.hurt(); }
    @Override protected SoundEvent getDeathSound() { return CourserVoice.death(); }
    @Override public float getVoicePitch() { return CourserAge.voice(getScale()) * (female() ? 1.08F : .96F); }

    // ---- Soul Vessel. Everything saved travels with it; only the moment is dropped.

    @Override public void beforeVesselStore() {
        setTarget(null);
        behaviour.forgetTarget();
        inputs.clear();
        locomotion.reset(getYRot());
        setDeltaMovement(Vec3.ZERO);
        was = slide = Vec3.ZERO;
        entityData.set(ACTION, 0);
        actionLeft = stagger = toss = 0;
    }
    @Override public void afterVesselRelease(long storedTicks) {
        locomotion.reset(getYRot());
        behaviour.forgetTarget();
    }
    @Override public Component vesselVariant() { return coatName(); }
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
        // Worked out afresh from its size as it is now, beside one of its size and sex without any traits.
        double size = getScale();
        CourserTuning plain = new CourserTuning(StatSheet.NONE, size, female(), 1, 0), t = new CourserTuning(tuning().sheet(), size, female(), 1, 0);
        double rest = REST_RECOVERY * 2.0, high = HydeLocomotion.Jump.MAX_HEIGHT;
        if (!movement) return List.of(
                new ProfileReading("Maximum health", CreatureStat.MAX_HEALTH, getAttributeBaseValue(Attributes.MAX_HEALTH), getMaxHealth()),
                new ProfileReading("Healing", CreatureStat.HEALING, 100, 100 * t.healing(), "%s%%"),
                new ProfileReading("Armor", null, getAttributeBaseValue(Attributes.ARMOR), getArmorValue()),
                new ProfileReading(female() ? "Head blow" : "Antler blow", CreatureStat.ATTACK_DAMAGE, getAttributeBaseValue(Attributes.ATTACK_DAMAGE), getAttributeValue(Attributes.ATTACK_DAMAGE)),
                new ProfileReading("Maximum stamina", CreatureStat.MAX_STAMINA, plain.capacity() / 10.0, mountMaxStamina()),
                new ProfileReading("Recovery at rest", CreatureStat.STAMINA_RECOVERY, rest, rest * t.recovery(), "%s/s"),
                new ProfileReading("Load", null, mostLoadRows() * 9, mostLoadRows() * 9, "%s slots"));
        return List.of(
                new ProfileReading("Trot", null, plain.trot() * 20, t.trot() * 20, "%s blocks/s"),
                new ProfileReading("Run", null, plain.run() * 20, t.run() * 20, "%s blocks/s"),
                new ProfileReading("Sprint", CreatureStat.SPRINT_SPEED, plain.sprint() * 20, t.sprint() * 20, "%s blocks/s"),
                new ProfileReading("Acceleration", CreatureStat.ACCELERATION, 100, 100 * t.acceleration(), "%s%%"),
                new ProfileReading("Turning", CreatureStat.TURN_CONTROL, 100, 100 * t.multiplier(CreatureStat.TURN_CONTROL), "%s%%"),
                new ProfileReading("Jump height", CreatureStat.JUMP_POWER, high * plain.leap(), high * t.leap(), "%s blocks"),
                new ProfileReading("Sprint cost", CreatureStat.LOCOMOTION_COST, SPRINT_COST * 2, SPRINT_COST * 2 * t.locomotion(), "%s stamina/s"));
    }

    // ---- saving

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("CourserEffort", effort.save());
        tag.put(Individuality.TAG, individuality().save());
        tag.put(HydeVitals.TAG, vitals.save());
        tag.put("CreatureBond", bond.save());
        tag.put("CourserTrust", trust.save());
        tag.putString("CourserCoat", entityData.get(COAT));
        tag.putBoolean("CourserFemale", female());
        tag.putBoolean("CourserEscape", entityData.get(ESCAPE));
        tag.putLong("CourserLived", lived);
        tag.putDouble("CourserMax", getAttributeBaseValue(Attributes.MAX_HEALTH) * individuality().stats().multiplier(CreatureStat.MAX_HEALTH));
        if (hasSaddle()) tag.put("CourserSaddle", getSaddleItem().save(registryAccess()));
        if (!pack.isEmpty()) {
            // by its slots: with a chest's worth of rows there may be gaps
            net.minecraft.nbt.CompoundTag all = new CompoundTag();
            tag.put("CourserPack", net.minecraft.world.ContainerHelper.saveAllItems(all, pack.getItems(), registryAccess()));
        }
        if (lies > 0) tag.putInt("CourserDown", lies);
        behaviour.save(tag);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        bond.load(tag.getCompound("CreatureBond"));
        float storedHealth = tag.contains("Health", 99) ? tag.getFloat("Health") : getHealth();
        if (tag.contains("CourserCoat", 8)) entityData.set(COAT, CourserCoat.byId(tag.getString("CourserCoat")).id());
        CourserKind breed = CourserKind.byId(tag.getString(BREED));
        if (breed != null) {
            bred = true;
            setCoat(CourserWild.roll(breed, getRandom()));
        }
        entityData.set(ESCAPE, tag.getBoolean("CourserEscape"));
        if (tag.contains("CourserFemale")) entityData.set(FEMALE, tag.getBoolean("CourserFemale"));
        if (tag.contains("CourserLived", 99)) lived = Math.max(0, tag.getLong("CourserLived"));
        setSaddleItem(ItemStack.parseOptional(registryAccess(), tag.getCompound("CourserSaddle")));
        if (bond.owner() != null && getOwnerUUID() == null) setOwnerUUID(bond.owner());
        setTame(getOwnerUUID() != null, false);
        entityData.set(FRIENDSHIP, (byte) bond.friendship().ordinal());
        if (tag.contains(Individuality.TAG, 10)) {
            Individuality saved = Individuality.load(tag.getCompound(Individuality.TAG), SPECIES);
            if (saved != null) individuality = CourserNature.tempered(saved, getRandom());
        }
        grow(true);
        pack.clearContent();
        if (tag.contains("CourserPack", 10)) net.minecraft.world.ContainerHelper.loadAllItems(tag.getCompound("CourserPack"), pack.getItems(), registryAccess());
        loaded();
        applyIndividuality();
        effort.load(tag.getCompound("CourserEffort"));
        // As the Hyde does: the health vanilla just read was clamped to what this instance rolled, not what was saved.
        double savedMax = tag.contains("CourserMax", 99) ? tag.getDouble("CourserMax") : getMaxHealth();
        if (storedHealth > 0) setHealth((float) Math.min(getMaxHealth(), storedHealth / Math.max(1, savedMax) * getMaxHealth()));
        vitals.load(tag.getCompound(HydeVitals.TAG));
        trust.load(tag.getList("CourserTrust", 10));
        behaviour.load(tag);
        inputs.clear();
        lies = Mth.clamp(tag.getInt("CourserDown"), 0, dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.LIES);
        rises = 0;
        entityData.set(DOWN, lies > 0);
        if (owned()) {
            trust.forget();
            setPersistenceRequired();
        }
        entityData.set(MOOD, (byte) CourserMood.STAND.ordinal());
        locomotion.reset(getYRot());
    }

    // ---- animation

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        var body = new AnimationController<CourserEntity>(this, "body", 4, state -> {
            CourserClip desired = motion.clip();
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
        body.setOverrideEasingTypeFunction(courser -> body.getAnimationState() == AnimationController.State.TRANSITIONING
                && courser.motion.blend() >= 4 ? EasingType.EASE_IN_OUT_SINE : null);
        controllers.add(body);
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
