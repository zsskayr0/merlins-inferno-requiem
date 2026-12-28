package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Where every owned mount of the world, wyvern or not, was last seen, so one can be called from beyond the loaded land, and what it was
 * like then. The animal itself is the one in its own chunk; only when it is not there, as after a game that ended without
 * being saved, does it come back out of its note, and from then on any older one of it that turns up is no longer it.
 */
public final class WyvernRoster extends SavedData {
    private static final String KEY = "merlins_inferno_wyverns";
    private static final Factory<WyvernRoster> FACTORY = new Factory<>(WyvernRoster::new, WyvernRoster::load, null);
    /** Ticks of its owner's play without being ridden, ordered or called before it is left out: twenty days. */
    public static final long FORGOTTEN = 20 * 24000;

    /** Under what one keeps which one of it it is. */
    static final String COPY = "WyvernCopy";
    /** Ticks one is looked for before it is given up: in all, and with the land it should be in there. */
    static final int LOOKING = 400, MISSED = 60;

    /** How many of one owner's may have their land kept loaded. */
    public static final int KEPT_MOST = 3;

    /** One of them. {@code idle}: its owner's ticks in the world since it was last of use. */
    public static final class Entry {
        public final UUID id, owner;
        public String name = "", coat = "";
        public boolean female;
        public Friendship bond = Friendship.UNEASY;
        public ResourceKey<Level> dimension;
        public BlockPos pos;
        /** The share of its life it has left, and all of it: 0 where that was never written down. */
        public float life = 1, most;
        public long idle;
        /** Its home, or null; and whether it was sent there and is still on its way, which is counted from where it was. */
        GlobalPos home;
        boolean homeward;
        /** It lies where it fell: it does not come, and is not brought. */
        public boolean down;
        /** Its owner wants the land around it kept loaded. */
        public boolean keeps;
        /** What it was last known to be at, or null; and an order given while it was out of the loaded land, for when it is back in it. */
        Order order, ordered;
        /** On its way to its owner, and how far it has got. {@code joins}: to follow them, not to be mounted. */
        boolean called, joins;
        double wayX, wayZ;
        /** It wanders with its owner for a home, up to this many blocks from them, and whether it has lost sight of them. */
        boolean with, lost;
        int reach;
        /** Ticks before it can miss them again; not kept. */
        int rests;
        /** Times there was nowhere near its owner to put it; not kept. */
        int blocked;
        /** Ticks it has been looked for where it was last seen, and how many of them with that land there to look in; not kept. */
        int sought, missed;
        /** All of it, as it was when it was last seen, or null; and which one of it is the real one: the latest to come back out of its note. */
        CompoundTag body;
        long copy;
        /** Where its owner was a second ago, to keep up with one who is flying; not kept. */
        double lastX = Double.NaN, lastZ;

        Entry(UUID id, UUID owner, ResourceKey<Level> dimension, BlockPos pos) {
            this.id = id;
            this.owner = owner;
            this.dimension = dimension;
            this.pos = pos;
        }
        public boolean called() { return called; }
        public CallKind kind() { return CallKind.of(coat); }
        Order order() { return ordered != null ? ordered : order; }
        /** Whether it still answers its owner: from Friends on, as long as it is near. */
        public boolean answers() { return trusts(Friendship.FRIENDS) && idle < FORGOTTEN; }
        /** A Loyal one hears them from however far. */
        public boolean hearsAfar() { return answers() && trusts(Friendship.LOYAL); }
        /** The land around a Bonded one may be kept loaded. */
        public boolean mayStay() { return answers() && trusts(Friendship.BONDED); }
        private boolean trusts(Friendship least) { return bond.ordinal() >= least.ordinal(); }
        void call() {
            called = true;
            homeward = false;
            depart();
        }
        /** Off to its home: from here on it is not with its owner any more. */
        void leave() {
            homeward = true;
            called = lost = with = false;
            depart();
        }
        boolean homed() { return home != null && home.dimension().equals(dimension); }
        private void depart() {
            joins = false;
            wayX = pos.getX() + .5;
            wayZ = pos.getZ() + .5;
            sought = missed = blocked = 0;
            lastX = Double.NaN;
            idle = 0;
        }
        /** Looks for it once more, {@code ticks} after the last time, and tells whether to give up: soon if it would have been there by now. */
        boolean gone(int ticks, boolean landed) {
            sought += ticks;
            if (landed) missed += ticks;
            return missed > MISSED || sought > LOOKING;
        }
        /** Whether one that turned up is the real one and not what was left behind. */
        boolean real(long its) { return its >= copy; }
        /** All of it to make it anew from, under a number no older one has; from what little is known of it when it was never written down. */
        CompoundTag remade(long now) {
            CompoundTag tag;
            if (body != null) tag = body.copy();
            else {
                CallKind kind = kind();
                tag = new CompoundTag();
                tag.putString("id", dev.zsskayr.merlins_inferno.Merlins_inferno.MODID + ":" + CallKind.symbol(coat) + (kind.flies() ? "_wyvern" : ""));
                tag.putUUID("Owner", owner);
                CompoundTag trust = new CompoundTag();
                trust.putInt("Version", 2);
                trust.putUUID("Owner", owner);
                trust.putString("Friendship", bond.name());
                tag.put("CreatureBond", trust);
                String its = coat.substring(coat.indexOf('/') + 1);
                switch (kind) {
                    case HYDE -> {
                        tag.putString("HydePhenotype", its);
                        if (order != null) tag.putString("HydeOrder", order.name());
                    }
                    case KRANDAL -> {
                        tag.putString("KrandalVariant", its);
                        tag.putBoolean("KrandalFemale", female);
                        if (order != null) tag.putString("KrandalOrder", order.name());
                    }
                    case COURSER -> {
                        tag.putString("CourserCoat", its);
                        tag.putBoolean("CourserFemale", female);
                        if (order != null) tag.putString("CourserOrder", order.name());
                    }
                    case WYVERN -> {
                        tag.putString("WyvernCoat", WyvernCoat.byId(coat).id());
                        tag.putBoolean("WyvernFemale", female);
                        if (order != null) tag.putByte("WyvernOrder", (byte) order.ordinal());
                    }
                }
            }
            tag.putUUID("UUID", id);
            tag.putLong(COPY, Math.max(now, copy + 1));
            return tag;
        }
        /** A second of the way: at its own pace, or faster than an owner who is getting away from it. */
        void follow(double x, double z) {
            double gone = Double.isNaN(lastX) ? 0 : Math.hypot(x - lastX, z - lastZ);
            lastX = x;
            lastZ = z;
            double pace = kind().pace;
            advance(x, z, gone < 1 || gone > 100 ? pace : Math.max(pace, gone + 10));
        }
        double left(double x, double z) { return Math.hypot(x - wayX, z - wayZ); }
        /** Goes this many blocks towards a place. */
        void advance(double x, double z, double blocks) {
            double left = left(x, z), share = left <= blocks ? 1 : blocks / left;
            wayX += (x - wayX) * share;
            wayZ += (z - wayZ) * share;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Id", id);
            tag.putUUID("Owner", owner);
            tag.putString("Name", name);
            tag.putString("Coat", coat);
            tag.putBoolean("Female", female);
            tag.putByte("Bond", (byte) bond.ordinal());
            tag.putString("Dimension", dimension.location().toString());
            tag.putLong("Pos", pos.asLong());
            tag.putFloat("Life", life);
            tag.putFloat("Most", most);
            tag.putLong("Idle", idle);
            tag.putBoolean("Keeps", keeps);
            tag.putLong("Copy", copy);
            if (body != null) tag.put("Body", body);
            if (order != null) tag.putByte("Order", (byte) order.ordinal());
            if (ordered != null) tag.putByte("Ordered", (byte) ordered.ordinal());
            if (with) {
                tag.putBoolean("Lost", lost);
                tag.putInt("With", reach);
            }
            if (home != null) GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, home).result().ifPresent(at -> tag.put("Home", at));
            if (homeward) tag.putBoolean("Homeward", true);
            if (down) tag.putBoolean("Down", true);
            if (called || homeward) {
                tag.putBoolean("Joins", joins);
                tag.putDouble("WayX", wayX);
                tag.putDouble("WayZ", wayZ);
            }
            return tag;
        }
        static Entry load(CompoundTag tag) {
            ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("Dimension"));
            if (!tag.hasUUID("Id") || !tag.hasUUID("Owner") || dimension == null) return null;
            Entry entry = new Entry(tag.getUUID("Id"), tag.getUUID("Owner"), ResourceKey.create(Registries.DIMENSION, dimension), BlockPos.of(tag.getLong("Pos")));
            entry.name = tag.getString("Name");
            entry.coat = tag.getString("Coat");
            entry.female = tag.getBoolean("Female");
            // the first notes only told whether it was Bonded
            entry.bond = tag.contains("Bond") ? Friendship.values()[Math.clamp(tag.getByte("Bond"), 0, Friendship.values().length - 1)]
                    : tag.getBoolean("Bonded") ? Friendship.BONDED : Friendship.UNEASY;
            entry.life = tag.getFloat("Life");
            entry.most = tag.getFloat("Most");
            entry.idle = tag.getLong("Idle");
            entry.keeps = tag.getBoolean("Keeps");
            entry.copy = tag.getLong("Copy");
            entry.body = tag.contains("Body", Tag.TAG_COMPOUND) ? tag.getCompound("Body") : null;
            // the first notes had it only in all that was written down of the animal
            CompoundTag body = tag.getCompound("Body");
            Tag home = tag.contains("Home") ? tag.get("Home") : body.contains("MountHome") ? body.get("MountHome") : body.get("WyvernHome");
            entry.home = home == null ? null : GlobalPos.CODEC.parse(NbtOps.INSTANCE, home).result().orElse(null);
            entry.homeward = tag.getBoolean("Homeward");
            entry.down = tag.getBoolean("Down");
            entry.called = !entry.homeward && tag.contains("WayX") && tag.contains("WayZ");
            entry.joins = tag.getBoolean("Joins");
            entry.with = tag.contains("With");
            entry.reach = tag.getInt("With");
            entry.lost = tag.getBoolean("Lost");
            entry.order = tag.contains("Order") ? WyvernBehaviour.order(tag.getByte("Order")) : null;
            entry.ordered = tag.contains("Ordered") ? WyvernBehaviour.order(tag.getByte("Ordered")) : null;
            entry.wayX = tag.getDouble("WayX");
            entry.wayZ = tag.getDouble("WayZ");
            return entry;
        }
    }

    private final Map<UUID, Entry> all = new HashMap<>();

    public static WyvernRoster get(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(FACTORY, KEY); }

    java.util.Collection<Entry> all() { return all.values(); }
    public Entry of(UUID id) { return all.get(id); }
    /** All of this player's, the last one of use first. */
    public List<Entry> owned(UUID owner) {
        return all.values().stream().filter(e -> e.owner.equals(owner)).sorted(Comparator.comparingLong((Entry e) -> e.idle).thenComparing(e -> e.id)).toList();
    }
    /** The ones that answer this player, the last one of use first. */
    public List<Entry> answering(UUID owner) {
        return all.values().stream().filter(e -> e.owner.equals(owner) && e.answers())
                .sorted(Comparator.comparingLong((Entry e) -> e.idle).thenComparing(e -> e.id)).toList();
    }
    /** The note of one, a new one when it has none or has changed hands. */
    Entry note(UUID id, UUID owner, ResourceKey<Level> dimension, BlockPos pos) {
        Entry entry = all.get(id);
        if (entry == null || !entry.owner.equals(owner)) all.put(id, entry = new Entry(id, owner, dimension, pos));
        entry.dimension = dimension;
        entry.pos = pos;
        setDirty();
        return entry;
    }
    void forget(UUID id) { if (all.remove(id) != null) setDirty(); }

    static WyvernRoster load(CompoundTag tag, HolderLookup.Provider registries) {
        WyvernRoster roster = new WyvernRoster();
        for (Tag each : tag.getList("Wyverns", Tag.TAG_COMPOUND)) {
            Entry entry = Entry.load((CompoundTag) each);
            if (entry != null) roster.all.put(entry.id, entry);
        }
        return roster;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry entry : all.values()) list.add(entry.save());
        tag.put("Wyverns", list);
        return tag;
    }
}
