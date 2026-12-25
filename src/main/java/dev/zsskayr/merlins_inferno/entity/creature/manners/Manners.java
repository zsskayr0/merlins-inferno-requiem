package dev.zsskayr.merlins_inferno.entity.creature.manners;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * How a creature speaks with its owner, by its personality: how likely it is to do each thing when there is reason for it,
 * and how many seconds go by, about, before it looks for a reason of its own. Shared by every species, like Personality. One whose
 * nature is made of scales has manners mixed from these, and leaning to wherever its own scales go past them.
 */
public final class Manners {
    //        tends shows leads spins triumph alarm  show  spin
    public static final Manners BOLD = new Manners("BOLD", .45,  .5,  .8,   .7,    .8,    .6,    70,  120, Map.of("joy", 1.6, "rider", .9),
            Map.of(Sight.Kind.PEAK, 3.0, Sight.Kind.PLACE, 2.0, Sight.Kind.DEN, 1.5, Sight.Kind.KIN, 1.5));
    public static final Manners CALM = new Manners("CALM", .8,   .5,  .2,   .15,   .15,   .1,    75,  300, Map.of("scenery", 1.3, "joy", .6, "small", 1.4),
            Map.of(Sight.Kind.SKY, 3.0, Sight.Kind.LAND, 2.5, Sight.Kind.LAVA, 2.0, Sight.Kind.KIN, 1.5));
    public static final Manners AGGRESSIVE = new Manners("AGGRESSIVE", .3,   .25, .5,   .35,   1,     .95,   80,  160, Map.of("rider", .5, "joy", .6, "scenery", 1.2),
            Map.of(Sight.Kind.PREY, 3.0, Sight.Kind.BEAST, 1.5, Sight.Kind.KIN, 2.0));
    public static final Manners CAUTIOUS = new Manners("CAUTIOUS", 1,     .35, .15,  0,     .1,    .5,    75,  600, Map.of("rider", 2.0, "checkup", 1.6, "joy", .5),
            Map.of(Sight.Kind.HOME, 4.0, Sight.Kind.PEOPLE, 2.0, Sight.Kind.LAND, 1.5));
    public static final Manners CURIOUS = new Manners("CURIOUS", .6,  1,    .6,   .8,    .4,    .3,    45,  100, Map.of("scenery", 1.8, "joy", 1.3),
            Map.of(Sight.Kind.PLACE, 3.0, Sight.Kind.DEN, 2.0, Sight.Kind.BEAST, 2.5, Sight.Kind.PEOPLE, 2.0, Sight.Kind.KIN, 2.0));

    /** Looks to see whether its owner is well; points out what it likes; insists on being followed there; rolls for the fun of it. */
    public final double tends, shows, leads, spins;
    /** Roars over a fallen enemy, and at one it has just seen. */
    public final double triumph, alarm;
    private final String name;
    private final double showEvery, spinEvery;
    /** What its own attention leans to in idle moments, over the moods of its species. */
    public final Map<String, Double> nature;
    private final Map<Sight.Kind, Double> fond;

    private Manners(String name, double tends, double shows, double leads, double spins, double triumph, double alarm, double showEvery, double spinEvery,
            Map<String, Double> nature, Map<Sight.Kind, Double> fond) {
        this.name = name;
        this.tends = tends;
        this.shows = shows;
        this.leads = leads;
        this.spins = spins;
        this.triumph = triumph;
        this.alarm = alarm;
        this.showEvery = showEvery;
        this.spinEvery = spinEvery;
        this.nature = nature;
        this.fond = fond;
    }

    public static Manners of(Personality personality) {
        return switch (personality) {
            case BOLD -> BOLD;
            case CALM -> CALM;
            case AGGRESSIVE -> AGGRESSIVE;
            case CAUTIOUS -> CAUTIOUS;
            case CURIOUS -> CURIOUS;
        };
    }
    public static Manners of(Individuality its) {
        Temperament own = its.temperament();
        if (own == null) return of(its.personality());
        Map<String, Double> nature = new HashMap<>();
        Map<Sight.Kind, Double> fond = new EnumMap<>(Sight.Kind.class);
        for (Personality p : Personality.values()) for (String mood : of(p).nature.keySet())
            nature.computeIfAbsent(mood, m -> own.mix(q -> of(q).nature.getOrDefault(m, 1.0)));
        for (Sight.Kind kind : Sight.Kind.values()) fond.put(kind, own.mix(p -> of(p).fond(kind)));
        return new Manners(its.personality().name(),
                leaning(own, m -> m.tends, Scale.COMPANIONSHIP), leaning(own, m -> m.shows, Scale.CURIOSITY), leaning(own, m -> m.leads, Scale.COMPANIONSHIP),
                leaning(own, m -> m.spins, Scale.PLAY), leaning(own, m -> m.triumph, Scale.AGGRESSION), leaning(own, m -> m.alarm, Scale.COURAGE),
                own.mix(p -> of(p).showEvery), own.mix(p -> of(p).spinEvery), Map.copyOf(nature), Map.copyOf(fond));
    }
    private static double leaning(Temperament own, ToDoubleFunction<Manners> much, Scale scale) {
        return Math.clamp(own.mix(p -> much.applyAsDouble(of(p))) * Math.clamp(1 + own.over(scale) / 100, .5, 1.5), 0, 1);
    }
    /** The personality they go by. */
    public String name() { return name; }
    /** It tells of danger under its breath, and does not roar at it. */
    public boolean warnsQuietly() { return name.equals("CAUTIOUS"); }
    /** How much it is taken with this kind of thing. */
    public double fond(Sight.Kind kind) { return fond.getOrDefault(kind, 1.0); }

    /** A likelihood, by how close the two of them are. Nothing is ever certain. */
    public static double by(Friendship friendship, double likely) {
        return Math.min(.9, likely * switch (friendship) {
            case UNEASY -> .3;
            case TOLERANT -> .6;
            case FRIENDS -> 1;
            case LOYAL -> 1.1;
            case BONDED -> 1.25;
        });
    }
    /** Ticks until it next looks for something to show, and until it next feels like rolling. {@code roll} from 0 to 1. */
    public int nextShow(double roll) { return ticks(showEvery, roll); }
    public int nextSpin(double roll) { return ticks(spinEvery, roll); }
    private static int ticks(double seconds, double roll) { return (int) Math.round(seconds * 20 * (.6 + roll)); }
}
