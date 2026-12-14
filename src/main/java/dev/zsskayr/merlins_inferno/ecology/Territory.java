package dev.zsskayr.merlins_inferno.ecology;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/**
 * A piece of ground that one wild group calls its own, species-agnostic. It only records who lives there and when the
 * place was last emptied: what the residents do, and what "vacant long enough" means, belong to the species.
 * <p>
 * A resident that is merely unloaded stays a resident. Only an explicit death, taming, change of dimension or a long
 * unexplained absence takes the place back.
 */
public final class Territory {
    public enum State { OCCUPIED, VACANT, ABANDONED }

    /** One member. {@code lastPos} is where it was last loaded; {@code loaded} is only a hint that is reset on load. */
    public static final class Resident {
        public final UUID id;
        public String role;
        public long lastPos;
        public long lastSeen;
        public boolean loaded;
        /** Consecutive audits in which its last chunk was loaded and it was not there. */
        public int strikes;

        public Resident(UUID id, String role, long lastPos, long lastSeen) {
            this.id = id;
            this.role = role;
            this.lastPos = lastPos;
            this.lastSeen = lastSeen;
        }
    }

    private final UUID id;
    private final ResourceLocation species;
    private final BlockPos anchor;
    private final int radius;
    private final String site;
    private String social;
    private State state = State.VACANT;
    private final Map<UUID, Resident> residents = new LinkedHashMap<>();
    private long createdAt, vacantSince, nextBirth;
    private int disturbance, obstructed;

    public Territory(UUID id, ResourceLocation species, BlockPos anchor, int radius, String site, String social, long now) {
        this.id = id;
        this.species = species;
        this.anchor = anchor.immutable();
        this.radius = Math.max(4, radius);
        this.site = site;
        this.social = social;
        this.createdAt = now;
        this.vacantSince = now;
    }

    public UUID id() { return id; }
    public ResourceLocation species() { return species; }
    public BlockPos anchor() { return anchor; }
    public int radius() { return radius; }
    /** The kind of shelter ({@code "rock_shelter"}, ...) or {@code "range"} for a den-less home range. */
    public String site() { return site; }
    public boolean hasDen() { return !"range".equals(site); }
    public String social() { return social; }
    public void social(String social) { this.social = social; }
    public State state() { return state; }
    public long createdAt() { return createdAt; }
    public long vacantSince() { return vacantSince; }
    public long nextBirth() { return nextBirth; }
    public void nextBirth(long tick) { nextBirth = tick; }
    public int disturbance() { return disturbance; }
    public int obstructed() { return obstructed; }
    public Collection<Resident> residents() { return Collections.unmodifiableCollection(residents.values()); }
    public Resident resident(UUID member) { return residents.get(member); }
    public int population() { return residents.size(); }

    public boolean contains(BlockPos pos, int margin) {
        long dx = pos.getX() - anchor.getX(), dz = pos.getZ() - anchor.getZ();
        long r = radius + margin;
        return dx * dx + dz * dz <= r * r && Math.abs(pos.getY() - anchor.getY()) <= radius + margin;
    }

    /** Never re-opens an abandoned territory. */
    public boolean join(UUID member, String role, BlockPos pos, long now) {
        if (state == State.ABANDONED) return false;
        var resident = residents.computeIfAbsent(member, key -> new Resident(key, role, pos.asLong(), now));
        resident.role = role;
        resident.lastPos = pos.asLong();
        resident.lastSeen = now;
        resident.loaded = true;
        resident.strikes = 0;
        state = State.OCCUPIED;
        return true;
    }

    /** The clock for recolonisation starts when the last one leaves, not when the place was last visited. */
    public boolean leave(UUID member, long now) {
        if (residents.remove(member) == null) return false;
        if (residents.isEmpty() && state == State.OCCUPIED) {
            state = State.VACANT;
            vacantSince = now;
        }
        return true;
    }

    public void seen(UUID member, BlockPos pos, long now, boolean loaded) {
        var resident = residents.get(member);
        if (resident == null) return;
        resident.lastPos = pos.asLong();
        resident.lastSeen = now;
        resident.loaded = loaded;
        resident.strikes = 0;
    }

    /** Pure rule, shared by every species: empty, not given up on, and empty for at least {@code cooldown} ticks. */
    public boolean readyForSettlers(long now, long cooldown) {
        return state == State.VACANT && residents.isEmpty() && now - vacantSince >= cooldown;
    }

    public void disturb(int amount) { disturbance += amount; }

    /** Counts consecutive failed checks of the shelter; a sound check clears it. */
    public int obstruct(boolean blocked) {
        obstructed = blocked ? obstructed + 1 : 0;
        return obstructed;
    }

    public void abandon(long now) {
        if (state == State.ABANDONED) return;
        state = State.ABANDONED;
        vacantSince = now;
    }

    /** Debug helper: lets an abandoned or occupied place be reused right away. */
    public void forceVacant(long since) {
        residents.clear();
        state = State.VACANT;
        vacantSince = since;
        disturbance = obstructed = 0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", id);
        tag.putString("Species", species.toString());
        tag.putLong("Anchor", anchor.asLong());
        tag.putInt("Radius", radius);
        tag.putString("Site", site);
        tag.putString("Social", social);
        tag.putString("State", state.name());
        tag.putLong("Created", createdAt);
        tag.putLong("VacantSince", vacantSince);
        tag.putLong("NextBirth", nextBirth);
        tag.putInt("Disturbance", disturbance);
        tag.putInt("Obstructed", obstructed);
        ListTag list = new ListTag();
        for (Resident r : residents.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", r.id);
            entry.putString("Role", r.role);
            entry.putLong("Pos", r.lastPos);
            entry.putLong("Seen", r.lastSeen);
            entry.putInt("Strikes", r.strikes);
            list.add(entry);
        }
        tag.put("Residents", list);
        return tag;
    }

    /** {@code null} for a record that cannot be read: it is dropped rather than kept as a permanent block. */
    public static Territory load(CompoundTag tag) {
        if (!tag.hasUUID("Id")) return null;
        ResourceLocation species = ResourceLocation.tryParse(tag.getString("Species"));
        if (species == null) return null;
        Territory t = new Territory(tag.getUUID("Id"), species, BlockPos.of(tag.getLong("Anchor")), tag.getInt("Radius"),
                tag.getString("Site"), tag.getString("Social"), tag.getLong("Created"));
        try { t.state = State.valueOf(tag.getString("State")); } catch (IllegalArgumentException e) { t.state = State.VACANT; }
        t.vacantSince = tag.getLong("VacantSince");
        t.nextBirth = tag.getLong("NextBirth");
        t.disturbance = tag.getInt("Disturbance");
        t.obstructed = tag.getInt("Obstructed");
        ListTag list = tag.getList("Residents", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("Id")) continue;
            Resident r = new Resident(entry.getUUID("Id"), entry.getString("Role"), entry.getLong("Pos"), entry.getLong("Seen"));
            r.strikes = entry.getInt("Strikes");
            // Nothing is loaded the moment a save is read.
            r.loaded = false;
            t.residents.put(r.id, r);
        }
        if (t.state == State.OCCUPIED && t.residents.isEmpty()) t.state = State.VACANT;
        if (t.state == State.VACANT && !t.residents.isEmpty()) t.state = State.OCCUPIED;
        return t;
    }
}
