package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/** The note the world keeps of one tamed mount (see {@link WyvernRoster}), for its owner to call it by, as the animal itself keeps it up. */
public final class MountNote {
    private final CreatureMount mob;
    /** Which one of it this is: it changes when it has to come back out of its note, and the one with the older number is what was left behind. */
    private long copy;

    public MountNote(CreatureMount mob) { this.mob = mob; }

    long copy() { return copy; }
    private WyvernRoster roster() { return mob.level() instanceof ServerLevel here ? WyvernRoster.get(here.getServer()) : null; }
    WyvernRoster.Entry entry() {
        var roster = roster();
        return roster == null ? null : roster.of(mob.getUUID());
    }
    /** It has come back out of its note since: this one is no longer it. */
    public boolean leftBehind() {
        var entry = entry();
        return entry != null && !entry.real(copy);
    }
    /** Whether it has lost sight of its owner. */
    public boolean lost() {
        var entry = entry();
        return entry != null && entry.lost;
    }

    /** Once a second. */
    public void keep() {
        heed();
        var entry = note();
        if (entry != null && (entry.body == null || mob.tickCount % 100 == 0)) write();
    }
    private WyvernRoster.Entry note() {
        var roster = roster();
        if (roster == null || !mob.owned() || !mob.isAlive() || leftBehind()) return null;
        var entry = roster.note(mob.getUUID(), mob.getOwnerUUID(), mob.level().dimension(), mob.blockPosition());
        entry.copy = copy;
        entry.name = mob.hasCustomName() ? mob.getCustomName().getString() : "";
        entry.coat = mob.callCoat();
        entry.female = mob.female();
        entry.bond = mob.friendship();
        entry.life = mob.getHealth() / mob.getMaxHealth();
        entry.most = mob.getMaxHealth();
        if (mob.isVehicle()) entry.idle = 0;
        if (entry.ordered == null) entry.order = mob.activeOrder();
        entry.with = mob.roamsWithOwner();
        entry.down = mob.down();
        entry.reach = mob.reach();
        entry.home = mob.home();
        return entry;
    }
    /** The note with all of it, to be made anew from should it ever be missing. */
    private void write() {
        var entry = note();
        if (entry == null) return;
        CompoundTag tag = new CompoundTag();
        tag.putString("id", EntityType.getKey(mob.getType()).toString());
        mob.saveWithoutId(tag);
        tag.remove(Entity.PASSENGERS_TAG);
        entry.body = tag;
    }
    /** Takes the order it was given while it was out of the loaded land. */
    void heed() {
        var entry = entry();
        if (entry == null || entry.ordered == null || !entry.owner.equals(mob.getOwnerUUID())) return;
        var order = entry.ordered;
        entry.ordered = null;
        if (entry.homeward) mob.sendHome();
        else mob.setOrder(order);
        note();
    }
    public void used() {
        var entry = note();
        if (entry != null) entry.idle = 0;
    }
    /** It is nobody's any more. */
    public void forget() {
        var roster = roster();
        if (roster != null) roster.forget(mob.getUUID());
    }
    public void removed(Entity.RemovalReason why) {
        if (roster() == null || leftBehind()) return;
        if (why != null && why.shouldDestroy()) forget();
        else if (why != Entity.RemovalReason.CHANGED_DIMENSION) write();
    }

    public void save(CompoundTag tag) { if (copy != 0) tag.putLong(WyvernRoster.COPY, copy); }
    public void load(CompoundTag tag) { copy = tag.getLong(WyvernRoster.COPY); }
}
