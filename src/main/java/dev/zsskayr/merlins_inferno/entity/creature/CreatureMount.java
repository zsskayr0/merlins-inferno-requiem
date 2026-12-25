package dev.zsskayr.merlins_inferno.entity.creature;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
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
import net.minecraft.world.entity.EntityType;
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
    /** What the world keeps of it, for its owner to call it by. */
    public final MountNote note = new MountNote(this);

    protected CreatureMount(EntityType<? extends CreatureMount> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HOME, Optional.empty());
        builder.define(RANGE, WyvernHome.USUAL);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        note.save(tag);
        tag.putInt("MountRange", range());
        if (home() != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, home()).result().ifPresent(at -> tag.put("MountHome", at));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        note.load(tag);
        // wyverns had theirs before the others did, under their own name
        String range = tag.contains("MountRange", 99) ? "MountRange" : "WyvernRange", home = tag.contains("MountHome") ? "MountHome" : "WyvernHome";
        entityData.set(RANGE, tag.contains(range, 99) ? WyvernHome.clamp(tag.getInt(range)) : WyvernHome.USUAL);
        entityData.set(HOME, tag.contains(home) ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(home)).result() : Optional.empty());
    }
    @Override public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        note.removed(getRemovalReason());
    }

    // ---- who it is
    public abstract Individuality individuality();
    public Personality personality() { return individuality().personality(); }
    /** The traits' sum, as the profile breaks its readings down. */
    public abstract StatSheet traitSheet();
    /** Coat, breed or colour, as the profile's heading names it. */
    public abstract Component coatName();
    /** A file under textures/gui/mount_hud, without its extension. */
    public abstract String portrait();
    public abstract String ageStageKey();
    public abstract double ageDays();
    public abstract double growthProgress();
    /** Blocks from nose to tail at the size it is now, for the profile. */
    public double bodyLength() { return getBbWidth(); }
    public abstract boolean female();
    /** What the profile calls a stat on this species: the Hyde's charge is the Krandal's roll. */
    public String statKey(CreatureStat stat) { return "stat.merlins_inferno." + stat.id(); }

    // ---- how it is doing
    public abstract int hungerShown();
    public abstract boolean huntingAllowed();
    /** Hunger a piece of this gives back; 0 when it is not food to this species. */
    public abstract int foodValue(ItemStack stack);
    public abstract int sharedExperiences();
    public abstract int requiredExperiences();
    /** The profile's second page when the species does not draw its own: condition first, then movement. */
    public List<ProfileReading> readings(boolean movement) { return List.of(); }

    // ---- tack
    public abstract boolean hasSaddle();
    public abstract ItemStack getSaddleItem();
    public abstract void setSaddleItem(ItemStack stack);
    public abstract boolean isSaddleItem(ItemStack stack);
    public abstract int youthSeconds();
    public abstract int armorYouthSeconds();
    /** Whether what it carries can be opened from its profile, by the other button on the chest it wears. */
    public boolean opensLoad() { return false; }
    public void openLoad(Player player) {}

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

    // ---- its home

    /** Null until its owner gives it one. */
    public GlobalPos home() { return entityData.get(HOME).orElse(null); }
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
