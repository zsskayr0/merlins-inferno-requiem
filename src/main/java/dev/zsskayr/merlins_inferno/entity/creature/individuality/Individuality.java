package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * Who a creature is: its personality and its traits. Rolled once, saved with the creature and never rolled again; it
 * goes with it through taming, growing up, chunk and dimension changes, the Soul Vessel and a change of owner.
 * Only stable ids are stored, which is what future inheritance will pass on.
 */
public record Individuality(Personality personality, List<Trait> traits) {
    public static final String TAG = "Individuality";
    public static final int VERSION = 1;

    public Individuality {
        java.util.Objects.requireNonNull(personality);
        traits = List.copyOf(traits);
    }

    public StatSheet stats() { return StatSheet.of(traits); }

    public boolean has(Trait trait) { return traits.contains(trait); }

    /** The same creature, made valid for a species: a load or a command can never leave it with a bad set. */
    public Individuality validated(String species) {
        List<Trait> clean = CreatureTraits.sanitize(traits, species);
        return clean.equals(traits) ? this : new Individuality(personality, clean);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", VERSION);
        tag.putString("Personality", personality.id());
        ListTag list = new ListTag();
        for (Trait t : traits) list.add(StringTag.valueOf(t.id()));
        tag.put("Traits", list);
        return tag;
    }

    /** Null when there is nothing usable to read: the caller then migrates or keeps what it rolled. */
    public static Individuality load(CompoundTag tag, String species) {
        Personality p = Personality.fromId(tag.getString("Personality"));
        if (p == null) return null;
        List<Trait> traits = new ArrayList<>();
        for (Tag t : tag.getList("Traits", Tag.TAG_STRING)) {
            Trait trait = CreatureTraits.byId(t.getAsString());
            if (trait != null) traits.add(trait);
        }
        return new Individuality(p, traits).validated(species);
    }

    /** Compact form for the client: {@code personality;trait,trait}. */
    public String encode() {
        StringBuilder s = new StringBuilder(personality.id()).append(';');
        for (int i = 0; i < traits.size(); i++) s.append(i == 0 ? "" : ",").append(traits.get(i).id());
        return s.toString();
    }

    public static Individuality decode(String text, String species) {
        if (text == null) return null;
        int split = text.indexOf(';');
        Personality p = Personality.fromId(split < 0 ? text : text.substring(0, split));
        if (p == null) return null;
        List<Trait> traits = new ArrayList<>();
        if (split >= 0) for (String id : text.substring(split + 1).split(",")) {
            Trait t = CreatureTraits.byId(id);
            if (t != null) traits.add(t);
        }
        return new Individuality(p, traits).validated(species);
    }
}
