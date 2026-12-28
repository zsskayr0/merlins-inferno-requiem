package dev.zsskayr.merlins_inferno.entity.creature;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Company;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.wyvern.MountNote;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernHome;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What every tamed mount of the mod is to the systems they share: the intent channel, the orders, the Creature Profile,
 * the mount HUD and the rider's camera. The Hyde was the first and its methods are the contract; the Krandal is the
 * second. A species keeps its own movement, combat, taming and animation.
 */
public abstract class CreatureMount extends TamableAnimal implements MountVitals {
    /** What it calls home, and how far from it it goes: a mark on WyvernHome's scale. */
    private static final EntityDataAccessor<Optional<GlobalPos>> HOME = SynchedEntityData.defineId(CreatureMount.class, EntityDataSerializers.OPTIONAL_GLOBAL_POS);
    private static final EntityDataAccessor<Integer> RANGE = SynchedEntityData.defineId(CreatureMount.class, EntityDataSerializers.INT);
    /** How well it goes by the company it has, 1 being as ever: see Company. */
    private static final EntityDataAccessor<Float> SPIRIT = SynchedEntityData.defineId(CreatureMount.class, EntityDataSerializers.FLOAT);
    /** What the world keeps of it, for its owner to call it by. */
    public final MountNote note = new MountNote(this);
    /** What it and the others of its owner are to each other. */
    public final Company company = new Company(this);
    private final Plucking plucking = new Plucking();

    protected CreatureMount(EntityType<? extends CreatureMount> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HOME, Optional.empty());
        builder.define(RANGE, WyvernHome.USUAL);
        builder.define(SPIRIT, 1F);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        note.save(tag);
        plucking.save(tag);
        tag.putInt("MountRange", range());
        if (home() != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, home()).result().ifPresent(at -> tag.put("MountHome", at));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        note.load(tag);
        plucking.load(tag);
        // wyverns had theirs before the others did, under their own name
        String range = tag.contains("MountRange", 99) ? "MountRange" : "WyvernRange", home = tag.contains("MountHome") ? "MountHome" : "WyvernHome";
        entityData.set(RANGE, tag.contains(range, 99) ? WyvernHome.clamp(tag.getInt(range)) : WyvernHome.USUAL);
        entityData.set(HOME, tag.contains(home) ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(home)).result() : Optional.empty());
    }
    @Override public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        note.removed(getRemovalReason());
        if (!level().isClientSide && getRemovalReason() == RemovalReason.KILLED && level().getServer() != null) Favourites.of(level().getServer()).forget(getUUID());
    }

    // ---- who it is
    public abstract Individuality individuality();
    /** What happened to it stays with it for a while: so many points on a scale. */
    public void felt(dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale scale, double points) {}
    /** What it hands on: one from before there were genes has them too. */
    public final dev.zsskayr.merlins_inferno.entity.creature.individuality.Genes genes() {
        var own = individuality().genes();
        return own != null ? own : dev.zsskayr.merlins_inferno.entity.creature.individuality.Genes.settled(getUUID());
    }
    public Personality personality() { return individuality().personality(); }
    /** The traits' sum, as the profile breaks its readings down. */
    public abstract StatSheet traitSheet();
    /** Coat, breed or colour, as the profile's heading names it. */
    public abstract Component coatName();
    public abstract Coat coat();
    /** A file under textures/gui/mount_hud, without its extension. */
    public abstract String portrait();
    public abstract String ageStageKey();
    public abstract double ageDays();
    public abstract double growthProgress();
    /** Blocks from nose to tail at the size it is now, for the profile. */
    public double bodyLength() { return getBbWidth(); }
    public abstract boolean female();
    /** Whether it is of an age to have young. */
    public abstract boolean grown();

    // ---- its young (see Breeding). Server only.
    /** Whether it would have that one for its mate at all. */
    public boolean wouldPair(CreatureMount other) { return true; }
    /** How long she carries and rests; null for a kind that has its own way of it. */
    public dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding.Term term() { return null; }
    /** Whether there is somewhere about for them. */
    public boolean roomForYoung() { return true; }
    /** One of theirs, by that father. */
    public abstract dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn conceives(CreatureMount father);
    /** What the profile calls a stat on this species: the Hyde's charge is the Krandal's roll. */
    public String statKey(CreatureStat stat) { return "stat.merlins_inferno." + stat.id(); }

    // ---- how it is doing
    public abstract int hungerShown();
    public abstract boolean huntingAllowed();
    /** It eats what grows and hunts for nothing: there is no hunting to allow it. */
    public boolean grazes() { return false; }
    /** Hunger a piece of this gives back; 0 when it is not food to this species. */
    public abstract int foodValue(ItemStack stack);
    /** The profile's second page when the species does not draw its own: condition first, then movement. */
    public List<ProfileReading> readings(boolean movement) { return List.of(); }

    // ---- tack
    public abstract boolean hasSaddle();
    public abstract ItemStack getSaddleItem();
    public abstract void setSaddleItem(ItemStack stack);
    public abstract boolean isSaddleItem(ItemStack stack);
    /** A saddle that one of its size can wear. */
    public boolean fitsSaddle(ItemStack stack) { return isSaddleItem(stack); }
    public abstract int youthSeconds();
    public abstract int armorYouthSeconds();
    /** Whether what it carries can be opened from its profile, by the other button on the chest it wears. */
    public boolean opensLoad() { return false; }
    public void openLoad(Player player) {}
    /** What it carries, on the server; null for one that never carries anything. */
    public net.minecraft.world.Container loadContainer() { return null; }
    /** Rows of nine it has room for now, and the most one of its kind ever will: the same on both sides. */
    public int loadRows() { return 0; }
    public int mostLoadRows() { return 0; }

    // ---- its owner's say
    public abstract boolean mayRide(Player player);
    /** Whether somebody on it is at the reins, and not only taken along. */
    public boolean ridden() { return isVehicle(); }
    /** Whether it is they who are. */
    public boolean steeredBy(net.minecraft.world.entity.Entity one) { return one != null && getFirstPassenger() == one; }
    public abstract boolean canReceiveOrder(Player player);
    /** Nothing in hand, or only a weapon or a tool: anything else may be for the animal itself. */
    public static boolean idle(ItemStack held) {
        return held.isEmpty() || held.getItem() instanceof TieredItem || held.getItem() instanceof ProjectileWeaponItem
                || held.getItem() instanceof TridentItem || held.getItem() instanceof MaceItem;
    }
    /** Whether any of it is in plain sight: its eyes alone are often behind something when its neck or a wing is not. */
    protected boolean inSight(Player player) {
        if (player.hasLineOfSight(this) || seen(player, getBoundingBox().getCenter())) return true;
        if (getParts() != null) for (var part : getParts()) if (seen(player, part.getBoundingBox().getCenter())) return true;
        return false;
    }
    private boolean seen(Player player, Vec3 at) {
        return level().clip(new ClipContext(player.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }
    public abstract HydeBehaviour.Order activeOrder();
    public abstract void receiveOrder(Player player, int choice);
    public abstract void requestHunting(Player player, boolean allow);
    public abstract void feedFromCursor(Player player);
    public abstract void openProfile(ServerPlayer owner);
    /** The rider's intent, straight from the network: validated here, used by the server's own physics. */
    public abstract void acceptInput(Player sender, HydeLocomotion.Intent intent, int flags);

    // ---- what it and its owner are to each other (see CreatureBond). Server only.

    /** Points it costs to have next to nothing in its stomach for a day of its owner's play. */
    private static final double STARVED = 2;
    /** Blocks within which a fight is one they were in together. */
    private static final double TOGETHER = 64;
    /** What a minute on its back adds to its being the favourite. */
    private static final double MINUTE = .1;
    /** How many meals it is worth to be fed as it lies there dying. */
    protected static final double RESCUE = 3;
    private int starved;

    /** Its owner, wherever they are in the world; null while they are out of it. */
    public final ServerPlayer keeper() { return level().getServer() == null || getOwnerUUID() == null ? null : level().getServer().getPlayerList().getPlayer(getOwnerUUID()); }
    /** What they have played in this world, in ticks. */
    public static long played(ServerPlayer player) { return player.getStats().getValue(net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.PLAY_TIME)); }

    /** It lived through something with its owner; {@code weight}: how many times over. */
    public final void lives(CreatureBond.Experience what, double weight) {
        ServerPlayer owner = level().isClientSide || !owned() ? null : keeper();
        if (owner == null || what == CreatureBond.Experience.DEFEND && (owner.level() != level() || distanceToSqr(owner) > TOGETHER * TOGETHER)) return;
        var was = bond().friendship();
        long now = played(owner);
        company.tended(what == CreatureBond.Experience.CARE || what == CreatureBond.Experience.PLAY ? .25 : 0, now);
        endears(owner, bond().live(what, weight, individuality().temperament(), now), now);
        if (bond().friendship() != was) tellBond(owner);
    }
    /** A hand on its neck: worth nothing by itself, but it is not forgotten. */
    protected final void attended() {
        ServerPlayer owner = level().isClientSide || !owned() ? null : keeper();
        if (owner == null) return;
        bond().attend(played(owner));
        company.tended(.1, played(owner));
    }
    private void endears(ServerPlayer owner, double worth, long now) {
        if (Favourites.of(owner.server).live(owner.getUUID(), getUUID(), worth, now)) company.favoured();
    }
    public final boolean favourite() {
        return level().getServer() != null && getOwnerUUID() != null && getUUID().equals(Favourites.of(level().getServer()).of(getOwnerUUID()));
    }
    /** Gives back what it cost. */
    public final double wronged(ServerPlayer owner, double by) {
        var was = bond().friendship();
        double cost = bond().harm(by, played(owner));
        if (bond().friendship() != was) tellBond(owner);
        return cost;
    }
    public final void mended(ServerPlayer owner, double by) {
        var was = bond().friendship();
        bond().mend(by);
        if (bond().friendship() != was) tellBond(owner);
    }
    private void tellBond(ServerPlayer owner) {
        String kind = EntityType.getKey(getType()).getPath();
        owner.displayClientMessage(Component.translatable("message.merlins_inferno." + (kind.endsWith("wyvern") ? "wyvern" : kind) + ".bond",
                Component.translatable("message.merlins_inferno.hyde." + bond().friendship().name().toLowerCase(java.util.Locale.ROOT))), true);
    }

    @Override public void setOwnerUUID(java.util.UUID owner) {
        var had = getOwnerUUID();
        super.setOwnerUUID(owner);
        if (had == null || had.equals(owner) || level().isClientSide || level().getServer() == null) return;
        Favourites.of(level().getServer()).forget(getUUID());
        plucking.forget();
        company.part();
        if (owner == null) spirited(1);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive() || !owned()) return;
        company.tick();
        if ((tickCount + getId()) % 1200 == 0) minute();
    }
    private void minute() {
        company.minute();
        ServerPlayer owner = keeper();
        if (owner == null) return;
        long now = played(owner);
        bond().starts(now);
        if (steeredBy(owner)) {
            bond().attend(now);
            endears(owner, MINUTE, now);
        }
        company.minute(owner, now);
        starved = vitals().condition() == dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Condition.VERY_HUNGRY && !down() ? starved + 1 : 0;
        if (starved < CreatureBond.DAY / 1200) return;
        starved = 0;
        wronged(owner, STARVED);
    }
    /** From this stage of the bond to the next, in hundredths. */
    public final int bondProgress() {
        ServerPlayer owner = keeper();
        return owner == null ? 0 : (int) Math.round(bond().progress(played(owner), !company.left()) * 100);
    }

    // ---- what its owner takes off it (see Plucking)

    /** One scale, scute or tuft of its own; empty for one that has none to give, or not yet. */
    protected ItemStack plucked() { return ItemStack.EMPTY; }
    /** How it takes having one pulled out: it lets it pass, or it minds. */
    protected void feelsPluck(boolean minds) {}
    /** Its owner, crouched, puts the shears to it. False when that is not what they are doing. */
    protected final boolean plucks(Player player, InteractionHand hand) {
        ItemStack shears = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive() || !shears.is(net.neoforged.neoforge.common.Tags.Items.TOOLS_SHEAR)
                || !owned() || !isOwnedBy(player) || down() || isVehicle() || foe() != null) return false;
        if (!(player instanceof ServerPlayer owner)) return true;
        ItemStack piece = plucked();
        var nature = individuality().temperament();
        long now = played(owner);
        if (piece.isEmpty()) tellPluck(owner, "young");
        else if (bond().friendship() == CreatureBond.Friendship.UNEASY) {
            feelsPluck(true);
            tellPluck(owner, "uneasy");
        } else if (!plucking.lets(nature, now)) {
            feelsPluck(true);
            tellPluck(owner, "enough");
        } else {
            double cost = plucking.take(nature, now);
            // at their feet, not under its belly
            var dropped = spawnAtLocation(piece, 0);
            if (dropped != null) {
                dropped.setPos(owner.position());
                dropped.setNoPickUpDelay();
            }
            shears.hurtAndBreak(1, owner, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
            playSound(net.minecraft.sounds.SoundEvents.SHEEP_SHEAR, 1, .8F);
            feelsPluck(cost > 0);
            if (cost > 0) {
                tellPluck(owner, "minds");
                wronged(owner, cost);
            }
        }
        return true;
    }
    private static void tellPluck(ServerPlayer owner, String key) {
        owner.displayClientMessage(Component.translatable("message.merlins_inferno.mount.pluck_" + key), true);
    }

    // ---- among the others (see Company)

    /** The same on both sides. */
    public final double spirit() { return entityData.get(SPIRIT); }
    /** It goes better, or worse, than it did. */
    public void spirited(double spirit) { entityData.set(SPIRIT, (float) spirit); }
    /** Whom it is fighting just now, or null. */
    public LivingEntity foe() { return getTarget(); }
    /** Whether it is of an age, and somewhere, to have a quarrel with another. Server only, as are the rest. */
    public abstract boolean mayQuarrel();
    public abstract void growlsAt(CreatureMount other);
    /** It goes for that one now, and it lets it be again. */
    public abstract void setsOn(CreatureMount other);
    public abstract void letsBe();
    /** A friend of its was hurt by that. */
    public abstract void backs(LivingEntity against);
    @Override public void die(net.minecraft.world.damagesource.DamageSource source) {
        boolean lived = !dead;
        super.die(source);
        if (lived && dead) company.died();
    }

    // ---- its home

    /** Null until its owner gives it one. */
    public GlobalPos home() { return entityData.get(HOME).orElse(null); }
    /** The nest a wild one belongs to. */
    public void nestsAt(net.minecraft.core.BlockPos nest) { entityData.set(HOME, Optional.of(GlobalPos.of(level().dimension(), nest))); }
    protected void forgetHome() { entityData.set(HOME, Optional.empty()); }
    public int range() { return entityData.get(RANGE); }
    /** Blocks it goes from its home, or from its owner where they are that. */
    public int reach() { return WyvernHome.reach(range(), individuality()); }
    /** It stands still on the ground: where it is can be made its home. */
    public boolean settled() { return isAlive() && !isVehicle() && onGround() && Math.hypot(getX() - xo, getZ() - zo) < .015; }
    public void requestHome(Player player) {
        if (level().isClientSide || !canReceiveOrder(player) || !settled()) return;
        entityData.set(HOME, Optional.of(GlobalPos.of(level().dimension(), blockPosition())));
        note.used();
    }
    public void requestRange(Player player, int mark) {
        if (level().isClientSide || !canReceiveOrder(player)) return;
        entityData.set(RANGE, WyvernHome.clamp(mark));
        note.used();
    }

    /** It watched its home when last asked. */
    private boolean atHome;
    /**
     * On guard it is a guard that goes about: while its owner is within reach of its home (or away from the game) it watches
     * that; further off, or without a home, its owner is what it guards, and it goes with them. Server only.
     */
    public boolean guardsHome() {
        var home = home();
        if (!(level() instanceof net.minecraft.server.level.ServerLevel here) || activeOrder() != HydeBehaviour.Order.GUARD
                || home == null || !home.dimension().equals(here.dimension())) return atHome = false;
        var owner = getOwnerUUID() == null ? null : here.getServer().getPlayerList().getPlayer(getOwnerUUID());
        return atHome = owner == null || owner.level() == here && WyvernHome.guards(
                Math.hypot(owner.getX() - home.pos().getX() - .5, owner.getZ() - home.pos().getZ() - .5), reach(), atHome);
    }
    /** Whether it goes with its owner: told to follow, or on guard away from home. */
    public boolean goesAlong() {
        var order = activeOrder();
        return order == HydeBehaviour.Order.FOLLOW || order == HydeBehaviour.Order.GUARD && !guardsHome();
    }

    // ---- one of a party (see Party). Server only.

    /** It took its last order as one of a pack, and whom it keeps to in that while they are about, or null. */
    public boolean inPack() { return false; }
    public CreatureMount packLeader() { return null; }
    /** Orders are given from this one: it keeps to nobody. */
    public void takeLead() {}
    /** An order given to all of them from this one's back. */
    public void partyOrder(HydeBehaviour.Order order, CreatureMount leader) { setOrder(order); }

    // ---- sent somewhere with its rider on its back

    /** Whether it knows them well enough for that; never for one that cannot find its own way. */
    public boolean mayTravel() { return false; }
    /** Server: it is on its way by itself, as its rider's machine tells. */
    public void travels(Player from, boolean on) {}

    // ---- called from afar (see WyvernCalls). Server only.

    public abstract boolean owned();
    /** Its life has given out and it lies where it fell, for its owner to save. */
    public boolean down() { return false; }
    /** Quick Escape, for those that have it: whether its owner may allow it yet, whether they do, and their saying so from its profile. */
    public boolean mayEscape() { return false; }
    public boolean escapes() { return false; }
    public void requestEscape(Player player, boolean allow) {}
    /** Its coat as its note has it: see CallKind. */
    public abstract String callCoat();
    /** An order it hears from however far. */
    public abstract void command(HydeBehaviour.Order order, Player by);
    /** Its owner called: it comes to them, whatever its order. */
    public abstract void summon();
    /** Still on its way to its owner because they called. */
    public abstract boolean coming();
    /** Let wander, it has its owner for a home. */
    public abstract boolean roamsWithOwner();
    /** Its owner sent it home: from now on it wanders about there, and goes there first. */
    public final void sendHome() {
        setOrder(HydeBehaviour.Order.WANDER);
        homeward();
        note.used();
    }
    protected abstract void homeward();
    /** Still on its way there. */
    public abstract boolean homing();
    /** Its owner missed it no less than it did them: it is near them now. */
    public void joined() {}
    /** Stands it somewhere else, whatever it was at. */
    public abstract void stand(double x, double y, double z);

    // ---- the Beast Editor's hand (see creature.editor.BeastEdits, which has already asked who may). Server only.
    public abstract CreatureBond bond();
    /** What it is at with another of its owner's; null for one that does nothing of the kind. */
    public dev.zsskayr.merlins_inferno.entity.creature.scene.Together together() { return null; }
    public abstract dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals vitals();
    /** Its breath, as a share of all it holds; whatever tiredness it was under is gone. */
    public abstract void setStaminaShare(double share);
    /** Whose it is from now on, or nobody's. One that only changes hands keeps the friendship it had. */
    public abstract void setKeeper(java.util.UUID owner);
    /** What it is to do, without a word to anyone. One it is not trusting enough for is not taken. */
    public abstract void setOrder(HydeBehaviour.Order order);

    // ---- what the rider's view reads
    public abstract float groundSpeed();
    /** Which way it goes and how fast, blocks a tick: what whoever leaves it in the air takes along. */
    public net.minecraft.world.phys.Vec3 going() { return getKnownMovement(); }
    /** How far it stands up a wall, 0 to 1; only a climber ever does. */
    public float wallAmount(float partial) { return 0; }
}
