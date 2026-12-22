package dev.zsskayr.merlins_inferno.entity.celestial.mikhael;

/** Mikha'el's numbers outside his moves: the body, the phases, how his blows meet armour, how he carries himself. */
public final class MikhaelTuning {
    private MikhaelTuning() {
    }

    // --- the body ---
    public static final double MAX_HEALTH = 900, ARMOR = 10, ARMOR_TOUGHNESS = 4, KNOCKBACK_RESISTANCE = 1, FOLLOW_RANGE = 56,
            STEP_HEIGHT = 1.5;
    /** The attribute; on the ground it comes to about 6.2 blocks a second at full pace. */
    public static final double MOVEMENT_SPEED = .38;
    /** The attribute; in the air it comes to about 7 blocks a second. */
    public static final double FLYING_SPEED = .6;
    public static final float WIDTH = 1.6f, HEIGHT = 4.95f, EYE_HEIGHT = 4.5f;
    public static final int DEATH_TICKS = 100;

    // --- phases: the Executor, Celestial Wrath, the Unanswered ---
    public static final float PHASE_2_AT = .65f, PHASE_3_AT = .30f;

    public static int phase(float health, float maxHealth) {
        if (health <= maxHealth * PHASE_3_AT) return 3;
        return health <= maxHealth * PHASE_2_AT ? 2 : 1;
    }

    /** The next threshold under {@code health}: no single blow takes him past it. 0 once there is none left. */
    public static float phaseFloor(float health, float maxHealth) {
        float second = maxHealth * PHASE_2_AT, third = maxHealth * PHASE_3_AT;
        return health > second ? second : health > third ? third : 0;
    }

    // --- his blows against armour ---
    /**
     * The share of a victim's armour that still counts. Full Circle II armour turns away four fifths of any blow under
     * 70; without this he could only threaten by numbers no one could read. Enchantments and resistances are untouched.
     */
    public static final float ARMOUR_KEPT_PHYSICAL = .60f, ARMOUR_KEPT_CELESTIAL = .45f;
    /**
     * What other creatures take, against a blow as written for a player. His numbers are sized for a player's twenty
     * hearts and a dodge; a creature has neither, and nothing that walks the Circles stands up to an archangel.
     */
    public static final float MOB_DAMAGE = 3, BOSS_DAMAGE = 3;

    // --- being struck ---
    /**
     * What a blow from a creature does to him, and what it takes from his poise, against the same blow from a player
     * (or from a player's own beast). The care he asks is a player's to take; a monster swinging at him earns little.
     */
    public static final float FROM_CREATURES = .5f, POISE_FROM_CREATURES = .35f;
    /** How much more he takes while staggered. */
    public static final float STAGGER_VULNERABILITY = 1.25f;
    /** The poise a Divine Smite takes, whatever it dealt. */
    public static final double SMITE_POISE = 40;

    // --- between blows ---
    /** Paces: he stalks when close and runs down whoever keeps away. */
    public static final double STALK = .8, PURSUE = 1.0, FLY = 1.0;
    /** Inside this gap he stops and only turns: the fists do the rest. */
    public static final double HOLD_GAP = 2.2;
    public static final float NEUTRAL_TURN = 10;
    /** Where he fights from in the air: this high over his target's feet and this far off, out of a sword's reach. */
    public static final double SKY_HEIGHT = 4.5, SKY_DISTANCE = 8;
    /** Where he comes down to once a flight is spent, and from how high over the ground he lets himself land. */
    public static final double LOW_HEIGHT = 1, LOW_DISTANCE = 4.5, LAND_FROM = 2.5;
    /** The room over his head he wants before he chooses to fly. */
    public static final double SKY_HEADROOM = 6;
    /** While he stands off he lets his target come no nearer on his account, and walks in only past this gap. */
    public static final double RANGE_FAR = 12;
    /** He takes to the air after this long without a way to his target, or with it this far overhead. */
    public static final int TAKEOFF_AFTER_UNREACHABLE = 60;
    public static final double TAKEOFF_HEIGHT = 5;
    /** However the fight goes, he is not kept in the air past this without touching ground when there is ground under him. */
    public static final int MAX_AIR_TICKS = 700;
    public static final int RETARGET_EVERY = 20;
}
