package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The catalogue of traits and the single place that says which may go together. Nothing else checks compatibility:
 * rolling, loading, commands and (later) inheritance all go through {@link #compatible} and {@link #sanitize}.
 */
public final class CreatureTraits {
    public static final String HYDE = "hyde";
    /** The Krandal reads the same traits: the charge is its roll, the climb its dive, the jump its breach. */
    public static final String KRANDAL = "krandal";
    /** The Courser's charge is the run it rams at, or in a female her kick. */
    public static final String COURSER = "courser";
    /** The wyverns' first. Its climb is the climb of its wings, its charge everything it does by force: strike, breath, charge. */
    public static final String SOLSTICE = "solstice";
    /** Every creature has one or two. */
    public static final int MIN = 1, MAX = 2;
    private static final Map<String, Trait> BY_ID = new LinkedHashMap<>();
    private static final Set<String> CONFLICTS = new java.util.HashSet<>();

    public static final Trait ATHLETIC = positive("athletic", "mobility", Map.of(SPRINT_SPEED, .05, LOCOMOTION_COST, -.10));
    public static final Trait ROBUST = positive("robust", "survival", Map.of(MAX_HEALTH, .15, KNOCKBACK_RESISTANCE, .10));
    public static final Trait TIRELESS = positive("tireless", "endurance", Map.of(MAX_STAMINA, .15));
    public static final Trait POWERFUL = positive("powerful", "combat", Map.of(ATTACK_DAMAGE, .12));
    public static final Trait EXPLOSIVE = positive("explosive", "burst", Map.of(ACCELERATION, .12, JUMP_POWER, .10));
    public static final Trait NIMBLE = positive("nimble", "agility", Map.of(TURN_CONTROL, .15, MOMENTUM_RETENTION, .15));
    public static final Trait RELENTLESS = positive("relentless", "charge", Map.of(CHARGE_COST, -.15));
    public static final Trait RESILIENT = positive("resilient", "toughness", Map.of(ARMOR_TOUGHNESS, 2D, HEALING, .10));
    /** Climbing and footing: a creature of the ground. */
    public static final Trait SUREFOOTED = register(new Trait("surefooted", false, "verticality", Set.of(HYDE, KRANDAL, COURSER),
            Map.of(CLIMB_COST, -.15, GRIP, .25)));
    public static final Trait SECOND_WIND = positive("second_wind", "recovery", Map.of(STAMINA_RECOVERY, .20));

    public static final Trait FRAGILE = negative("fragile", "survival", Map.of(MAX_HEALTH, -.10));
    public static final Trait SLUGGISH = negative("sluggish", "burst", Map.of(ACCELERATION, -.12));
    public static final Trait EASILY_WINDED = negative("easily_winded", "endurance", Map.of(LOCOMOTION_COST, .12));
    public static final Trait FRAIL = negative("frail", "combat", Map.of(ATTACK_DAMAGE, -.10));
    public static final Trait CLUMSY = negative("clumsy", "agility", Map.of(MOMENTUM_RETENTION, -.15));
    public static final Trait RESTLESS = negative("restless", "recovery", Map.of(STAMINA_RECOVERY, -.15));

    static {
        conflict(ROBUST, FRAGILE);
        conflict(ATHLETIC, EASILY_WINDED);
        conflict(POWERFUL, FRAIL);
        conflict(EXPLOSIVE, SLUGGISH);
        conflict(NIMBLE, CLUMSY);
        conflict(SECOND_WIND, RESTLESS);
    }

    private CreatureTraits() {}

    private static Trait positive(String id, String specialty, Map<CreatureStat, Double> effects) {
        return register(new Trait(id, false, specialty, Set.of(), effects));
    }

    private static Trait negative(String id, String specialty, Map<CreatureStat, Double> effects) {
        return register(new Trait(id, true, specialty, Set.of(), effects));
    }

    /** Species-specific traits (a Wyvern's flight, say) register here too, under their own ids. */
    public static Trait register(Trait trait) {
        if (BY_ID.putIfAbsent(trait.id(), trait) != null) throw new IllegalStateException("Duplicate trait " + trait.id());
        return trait;
    }

    private static void conflict(Trait a, Trait b) { CONFLICTS.add(key(a, b)); }

    private static String key(Trait a, Trait b) {
        return a.id().compareTo(b.id()) < 0 ? a.id() + '|' + b.id() : b.id() + '|' + a.id();
    }

    public static Trait byId(String id) { return id == null ? null : BY_ID.get(id); }

    public static Collection<Trait> all() { return java.util.Collections.unmodifiableCollection(BY_ID.values()); }

    public static List<Trait> forSpecies(String species) {
        return BY_ID.values().stream().filter(t -> t.fits(species)).toList();
    }

    public static boolean conflicts(Trait a, Trait b) { return a == b || CONFLICTS.contains(key(a, b)); }

    /** May this one join those already held, by a creature of this species? */
    public static boolean compatible(Collection<Trait> held, Trait candidate, String species) {
        if (candidate == null || !candidate.fits(species) || held.size() >= MAX) return false;
        for (Trait t : held) if (conflicts(t, candidate)) return false;
        return true;
    }

    /** Keeps the first valid traits in order and drops unknown, duplicate, foreign or contradictory ones. */
    public static List<Trait> sanitize(List<Trait> traits, String species) {
        List<Trait> kept = new ArrayList<>(MAX);
        for (Trait t : traits) if (compatible(kept, t, species)) kept.add(t);
        return List.copyOf(kept);
    }
}
