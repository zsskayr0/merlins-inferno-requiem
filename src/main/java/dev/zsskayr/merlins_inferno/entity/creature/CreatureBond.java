package dev.zsskayr.merlins_inferno.entity.creature;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Reusable relationship data only. Species acquisition, movement and care remain separate systems. */
public final class CreatureBond {
    public enum Friendship { UNEASY, TOLERANT, FRIENDS, LOYAL, BONDED }
    public enum Experience { EXPLORE, TRAIN, CARE, DEFEND }
    private int experiences;
    private UUID owner;
    private Friendship friendship = Friendship.UNEASY;
    public UUID owner() { return owner; }
    public int sharedCount() { return Integer.bitCount(experiences); }
    public int requiredCount() { return friendship.ordinal() < 2 ? 2 : 3; }

    public Friendship friendship() { return friendship; }
    public boolean belongsTo(UUID player) { return player != null && player.equals(owner); }
    public void clear() {
        owner = null;
        experiences = 0;
        friendship = Friendship.UNEASY;
    }
    public void begin(UUID player) {
        owner = java.util.Objects.requireNonNull(player);
        experiences = 0;
        friendship = Friendship.UNEASY;
    }
    /** Each stage needs different shared experiences. There is no upkeep timer. */
    public boolean share(Experience experience) {
        if (owner == null || friendship == Friendship.BONDED) return false;
        experiences |= 1 << experience.ordinal();
        return sharedCount() >= requiredCount() && advance();
    }

    /** Complete exactly one stage. Experiences count only toward the current stage. */
    public boolean advance() {
        if (owner == null || friendship == Friendship.BONDED) return false;
        friendship = Friendship.values()[friendship.ordinal() + 1];
        experiences = 0;
        return true;
    }

    /** Straight to a stage, up or down: the Beast Editor's. What was shared towards the next one is kept only if nothing changes. */
    public void set(Friendship stage) {
        if (owner == null || friendship == stage) return;
        friendship = stage;
        experiences = 0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", 2);
        tag.putInt("Experiences", experiences);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("Friendship", friendship.name());
        return tag;
    }
    public void load(CompoundTag tag) {
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        experiences = tag.getInt("Experiences") & ((1 << Experience.values().length) - 1);
        if (owner == null) {
            friendship = Friendship.UNEASY;
            experiences = 0;
            return;
        }
        try { friendship = Friendship.valueOf(tag.getString("Friendship")); }
        catch (IllegalArgumentException ignored) { friendship = Friendship.UNEASY; }
    }
}
