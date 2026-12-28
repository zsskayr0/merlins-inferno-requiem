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
 * Only stable ids are stored, which is what its young have of it (see {@link Heredity}). One whose nature is made of scales has a
 * temperament as well, and its personality is then the nearest to that; the others have none. The personality is what it
 * behaves by, {@code shown} is the word a player reads. {@code genes} are null in one from before there were any, or made by hand.
 */
public record Individuality(Personality personality, List<Trait> traits, Temperament temperament, TemperWord shown, Genes genes) {
    public static final String TAG = "Individuality";
    public static final int VERSION = 1;

    public Individuality {
        java.util.Objects.requireNonNull(personality);
        traits = List.copyOf(traits);
        if (temperament == null) shown = TemperWord.of(personality);
        else if (shown == null) shown = temperament.shown(personality, null);
    }
    public Individuality(Personality personality, List<Trait> traits, Temperament temperament, TemperWord shown) { this(personality, traits, temperament, shown, null); }
    public Individuality(Personality personality, List<Trait> traits, Temperament temperament) { this(personality, traits, temperament, null); }
    public Individuality(Personality personality, List<Trait> traits) { this(personality, traits, null); }

    /** Another personality is another temperament, which its species then draws for it. */
    public Individuality with(Personality next) { return next == personality ? this : new Individuality(next, traits).with(genes); }
    public Individuality with(List<Trait> next) { return new Individuality(personality, next, temperament, shown, genes); }
    public Individuality with(Genes next) { return new Individuality(personality, traits, temperament, shown, next); }
    public Individuality with(Temperament next) {
        Personality its = next.word(personality);
        return new Individuality(its, traits, next, next.shown(its, temperament == null ? null : shown), genes);
    }

    /** The same creature with a single scale chosen by hand; the word is then read off the scales as they are, whatever it was. */
    public Individuality set(Temperament.Scale scale, int value) {
        Temperament next = temperament.set(scale, value);
        return new Individuality(next.nearest(), traits, next).with(genes);
    }

    /** A number the personalities have, for this one: as it is, or mixed by its temperament. */
    public double mix(java.util.function.ToDoubleFunction<Personality> number) {
        return temperament == null ? number.applyAsDouble(personality) : temperament.mix(number);
    }

    public StatSheet stats() { return StatSheet.of(traits, genes); }

    public boolean has(Trait trait) { return traits.contains(trait); }

    /** The same creature, made valid for a species: a load or a command can never leave it with a bad set. */
    public Individuality validated(String species) {
        List<Trait> clean = CreatureTraits.sanitize(traits, species);
        return clean.equals(traits) ? this : with(clean);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", VERSION);
        tag.putString("Personality", personality.id());
        ListTag list = new ListTag();
        for (Trait t : traits) list.add(StringTag.valueOf(t.id()));
        tag.put("Traits", list);
        if (temperament != null) {
            tag.put(Temperament.TAG, temperament.save());
            tag.putString("Shown", shown.id());
        }
        if (genes != null) tag.putString("Genes", genes.encode());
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
        Temperament temperament = tag.contains(Temperament.TAG, Tag.TAG_COMPOUND) ? Temperament.load(tag.getCompound(Temperament.TAG)) : null;
        return new Individuality(p, traits, temperament, TemperWord.fromId(tag.getString("Shown")), Genes.decode(tag.getString("Genes"))).validated(species);
    }

    /** Compact form for the client: {@code personality;trait,trait}, and {@code ;scales;word;genes} where it has them. */
    public String encode() {
        StringBuilder s = new StringBuilder(personality.id()).append(';');
        for (int i = 0; i < traits.size(); i++) s.append(i == 0 ? "" : ",").append(traits.get(i).id());
        if (temperament != null) s.append(';').append(temperament.encode()).append(';').append(shown.id());
        else if (genes != null) s.append(";;");
        if (genes != null) s.append(';').append(genes.encode());
        return s.toString();
    }

    public static Individuality decode(String text, String species) {
        if (text == null) return null;
        String[] parts = text.split(";", -1);
        Personality p = Personality.fromId(parts[0]);
        if (p == null) return null;
        List<Trait> traits = new ArrayList<>();
        if (parts.length > 1) for (String id : parts[1].split(",")) {
            Trait t = CreatureTraits.byId(id);
            if (t != null) traits.add(t);
        }
        return new Individuality(p, traits, parts.length > 2 ? Temperament.decode(parts[2]) : null,
                parts.length > 3 ? TemperWord.fromId(parts[3]) : null, parts.length > 4 ? Genes.decode(parts[4]) : null).validated(species);
    }
}
