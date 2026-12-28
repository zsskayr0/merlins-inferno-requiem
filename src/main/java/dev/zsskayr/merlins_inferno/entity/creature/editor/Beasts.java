package dev.zsskayr.merlins_inferno.entity.creature.editor;

import dev.zsskayr.merlins_inferno.entity.courser.CourserAge;
import dev.zsskayr.merlins_inferno.entity.courser.CourserCoat;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserWild;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCoat;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeHabitat;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalCoat;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalWild;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernWild;
import java.util.Arrays;
import java.util.List;
import net.minecraft.util.RandomSource;

/** What each species has for the Beast Editor to choose from, on either side, and how each choice is made. */
public final class Beasts {
    public record Stage(String nameKey, int fromDay) {}

    private static final List<Stage> HYDE_AGES = Arrays.stream(HydeAge.Stage.values()).map(s -> new Stage(s.translationKey(), s.fromDay)).toList();
    private static final List<Stage> WYVERN_AGES = Arrays.stream(WyvernAge.Stage.values()).map(s -> new Stage(s.translationKey(), s.fromDay)).toList();
    private static final List<Stage> KRANDAL_AGES = Arrays.stream(KrandalAge.Stage.values()).map(s -> new Stage(s.translationKey(), s.fromDay)).toList();
    private static final List<Stage> COURSER_AGES = Arrays.stream(CourserAge.Stage.values()).map(s -> new Stage(s.translationKey(), s.fromDay)).toList();
    public static final long DAY = 24000;

    private Beasts() {}

    /** The name of its traits, its banners and its symbol. */
    public static String species(CreatureMount beast) {
        return beast instanceof HydeEntity ? CreatureTraits.HYDE : beast instanceof KrandalEntity ? CreatureTraits.KRANDAL : beast instanceof CourserEntity ? CreatureTraits.COURSER
                : beast instanceof WyvernEntity wyvern ? WyvernSpecies.of(wyvern.getType()).id() : "";
    }

    /** Its colours, written as its species writes them. */
    public static String dyes(CreatureMount beast) {
        return beast instanceof WyvernEntity wyvern ? wyvern.coat().id() : beast instanceof HydeEntity hyde ? hyde.coat().id()
                : beast instanceof KrandalEntity krandal ? krandal.coat().id() : beast instanceof CourserEntity courser ? courser.coat().id() : "";
    }
    /** What those colours are called. */
    public static String coatKey(CreatureMount beast, String dyes) {
        return beast instanceof HydeEntity ? HydeCoat.byId(dyes).translationKey() : beast instanceof KrandalEntity ? KrandalCoat.byId(dyes).translationKey() : beast instanceof CourserEntity ? CourserCoat.byId(dyes).translationKey()
                : WyvernCoat.byId(dyes).translationKey();
    }
    static void dyes(CreatureMount beast, String dyes) {
        if (beast instanceof HydeEntity hyde && HydeCoat.read(dyes) != null) hyde.setCoat(HydeCoat.read(dyes));
        else if (beast instanceof KrandalEntity krandal && KrandalCoat.read(dyes) != null) krandal.setCoat(KrandalCoat.read(dyes));
        else if (beast instanceof CourserEntity courser && CourserCoat.read(dyes) != null) courser.setCoat(CourserCoat.read(dyes));
        else if (beast instanceof WyvernEntity wyvern) wyvern.setCoat(WyvernCoat.read(dyes));
    }
    static void anyCoat(CreatureMount beast, RandomSource random) {
        if (beast instanceof WyvernEntity wyvern) wyvern.setCoat(WyvernWild.roll(wyvern.kind(), random));
        else if (beast instanceof HydeEntity hyde) hyde.setCoat(HydeHabitat.of(beast.level().dimension()).rollCoat(random));
        else if (beast instanceof KrandalEntity krandal) krandal.setCoat(KrandalWild.roll(random));
        else if (beast instanceof CourserEntity courser) courser.setCoat(CourserWild.roll(random));
    }

    static void female(CreatureMount beast, boolean female) {
        if (beast instanceof HydeEntity hyde) {
            hyde.kin().sex(female ? HydeSocial.Sex.FEMALE : HydeSocial.Sex.MALE);
            if (!female) hyde.kin().gestation(0);
        } else if (beast instanceof KrandalEntity krandal) krandal.setFemale(female);
        else if (beast instanceof CourserEntity courser) courser.setFemale(female);
        else if (beast instanceof WyvernEntity wyvern) wyvern.setFemale(female);
    }

    static void nature(CreatureMount beast, Individuality nature) {
        if (beast instanceof HydeEntity hyde) hyde.setIndividuality(nature);
        else if (beast instanceof KrandalEntity krandal) krandal.setIndividuality(nature);
        else if (beast instanceof CourserEntity courser) courser.setIndividuality(nature);
        else if (beast instanceof WyvernEntity wyvern) wyvern.setIndividuality(nature);
    }

    // ---- age

    public static List<Stage> stages(CreatureMount beast) {
        return beast instanceof HydeEntity ? HYDE_AGES : beast instanceof KrandalEntity ? KRANDAL_AGES : beast instanceof CourserEntity ? COURSER_AGES : beast instanceof WyvernEntity ? WYVERN_AGES : List.of();
    }
    /** The day its body stops changing, where the ruler ends. */
    public static int grownDay(CreatureMount beast) {
        return beast instanceof HydeEntity ? (int) (HydeAge.GROWTH_CAP / DAY) : beast instanceof KrandalEntity ? KrandalAge.OLDEST : beast instanceof CourserEntity ? CourserAge.OLDEST : beast instanceof WyvernEntity ? WyvernAge.OLDEST : 0;
    }
    public static long age(CreatureMount beast) {
        return beast instanceof HydeEntity hyde ? hyde.ageTicks() : beast instanceof KrandalEntity krandal ? krandal.ageTicks() : beast instanceof CourserEntity courser ? courser.ageTicks() : beast instanceof WyvernEntity wyvern ? wyvern.ageTicks() : -1;
    }
    static void age(CreatureMount beast, long ticks) {
        long held = Math.clamp(ticks, 0, grownDay(beast) * DAY);
        if (beast instanceof HydeEntity hyde) hyde.setAge(held);
        else if (beast instanceof KrandalEntity krandal) krandal.setAge(held);
        else if (beast instanceof CourserEntity courser) courser.setAge(held);
        else if (beast instanceof WyvernEntity wyvern) wyvern.setAge(held);
    }
    static long anyAge(CreatureMount beast, RandomSource random) {
        double part = random.nextDouble();
        return beast instanceof KrandalEntity ? KrandalAge.met(random) : beast instanceof CourserEntity ? CourserAge.met(random) : beast instanceof WyvernEntity ? WyvernAge.met(random) : Math.round(part * part * grownDay(beast) * DAY);
    }
}
