package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

/**
 * What tells one wyvern's flight from another's. Speeds in blocks a second, {@code pull} the turn it can hold in g,
 * {@code barrier} the speed it breaks the sound barrier at. Left alone it glides on at {@code glide}, asked to fly it goes at
 * {@code cruise}, driven it goes up to {@code sprint}, and a breath of fire at that speed throws it to {@code bolt}.
 * In a dive it throws itself down with {@code plunge}, in blocks a second squared.
 * Its wings are drawn back between the two speeds of {@code sweep}, as the prototype would have had them. One that {@code swings}
 * them breaks the barrier by its wings alone, at {@code past} times the breath, and can throw itself aside.
 * One that is {@code hooded} carries it shut along its neck and opens it to hang in the air and to brake; it is as slim, and holds
 * its feet in line with its tail when it dives.
 * {@code beat} is how fast it beats its wings against a grown one of its kind: a small one does it faster.
 * The engine itself knows no species.
 */
public record FlightSpecies(double glide, double cruise, double sprint, double bolt, double dive, double barrier, double stall, double gravity,
                            double pull, double stamina, double halfSpan, double dragOpen, double dragTucked, double plunge,
                            double[] sweep, boolean swings, double past, FlightBody.Wings wings, Bulk bulk, boolean hooded, double beat, Thirst thirst) {
    /**
     * What a great weight on four wings makes of flying. {@code beat}: how fast its wings beat, against the others';
     * {@code reach}: seconds until it cruises. Driven straight on it goes past its sprint, up to {@code top} after {@code build} seconds.
     */
    public record Bulk(double beat, double reach, double top, double build) {}
    /**
     * What flying takes out of it, in stamina a second: beating its wings {@code easy} and as hard as it can, and hanging in the air.
     * By its sprint all of that is {@code driven} times as much. {@code cruising} and {@code racing} are what comes of it in level
     * flight, for whoever reads about it.
     */
    public record Thirst(double easy, double hard, double hover, double driven, double cruising, double racing) {
        static Thirst of(double cruising, double racing) { return new Thirst(.33, 2, 3, 1, cruising, racing); }
    }

    public FlightSpecies(double glide, double cruise, double sprint, double bolt, double dive, double barrier, double stall, double gravity,
                         double pull, double stamina, double halfSpan, double dragOpen, double dragTucked, double plunge) {
        this(glide, cruise, sprint, bolt, dive, barrier, stall, gravity, pull, stamina, halfSpan, dragOpen, dragTucked, plunge, new double[]{27, 47}, false, 1, FlightBody.FOLDING, null, false, 1, Thirst.of(.33, .8));
    }
    /** Of the middle of them, and on the fast side. Much breath, and none of them spends it so fast on its wings. */
    public static final FlightSpecies SOLSTICE = new FlightSpecies(22, 52, 75, 110, 90, 86, 11, 10.5, 8, 500, 6, .0005, .001, 12,
            new double[]{27, 47}, false, 1, FlightBody.FOLDING, null, false, 1, new Thirst(.34, 3, 4.5, 2.8, .42, 3.2));
    /** The fastest, and it pulls the hardest: at its own pace it comes round sooner than a Verdant, if a little wider. */
    public static final FlightSpecies TEMPEST = new FlightSpecies(24, 65, 92, 135, 115, 86, 12, 10.5, 11.5, 400, 7, .00045, .0009, 14,
            new double[]{19, 52}, true, 2.5, FlightBody.SWINGING, null, false, 1, Thirst.of(.41, 2.9));
    /** Slow to gather way and harder still to stop; no wind moves it, and no breath throws it. */
    public static final FlightSpecies BOREAL = new FlightSpecies(18, 45, 65, 100, 70, 86, 11, 10.5, 4.6, 600, 9.5, .0006, .0011, 7,
            new double[]{34, 66}, false, 1.5, FlightBody.BROAD, new Bulk(.7, 20, 100, 60), false, 1, Thirst.of(.3, 1.6));
    /** Almost as swift as the Tempest, and the one that turns in the least room, on fewer breaths. */
    public static final FlightSpecies VERDANT = new FlightSpecies(23, 58, 82, 114, 100, 86, 11.5, 10.5, 9.2, 350, 5.85, .00048, .00095, 13,
            new double[]{27, 47}, false, 1, FlightBody.FOLDING, null, true, 1, Thirst.of(.43, .95));
    /** The barrier of the prototype, by which everything that is drawn and heard of its speed was set. */
    private static final double DRAWN = 54;

    /** A speed as the prototype would have had it: as near to its own barrier as this is to this one's. */
    public double drawn(double speed) { return speed * DRAWN / barrier; }

    /** Gliding up to {@code easy} all of its breath comes back, and from {@code work} on, still short of its cruise, none of it. */
    public double easy() { return glide + .27 * (cruise - glide); }
    public double work() { return glide + .73 * (cruise - glide); }

    /** A breath at full speed throws it on: all but the one that has only its weight to go by. */
    public boolean bolts() { return bulk == null && bolt > 0; }
    /** It passes the barrier by its wings alone. */
    public boolean passes() { return swings || bulk != null; }
    /** Four wings, and too much of it for the wind or for a blow to throw about. */
    public boolean steady() { return bulk != null; }
    /** What it goes at once driven for so long: this share of the way from its sprint to its top. */
    public double driven(double share) { return bulk == null ? sprint : sprint + (bulk.top - sprint) * share; }

    /** What a breath throws it to with no charge in it, a shower's or a thunderstorm's, for one that takes it up: the Tempest to 477, 500 and 527 km/h. */
    public double bolt(int storm) { return !swings || storm == 0 ? bolt : bolt * (storm == 1 ? 1.034 : 1.09); }

    /** How many times as much flying takes at that speed: from its cruise on it grows, up to its sprint. */
    public double pressed(double speed) { return 1 + (thirst.driven - 1) * Vec.smooth((speed - cruise) / (sprint - cruise)); }
    /** The speed from which a breath of fire throws it. */
    public double ready() { return bolts() ? sprint * .85 : Double.MAX_VALUE; }

    /** The same flight in a body that is not grown yet, or has grown old: all of it by these shares. One too young to have the bolt is thrown by nothing. */
    public FlightSpecies aged(double speed, double breath, double turn, double beat, boolean grown) {
        return new FlightSpecies(glide, cruise * speed, sprint * speed, grown || bulk != null ? bolt : 0, dive * Math.min(1, speed), barrier, stall, gravity, pull * turn, stamina * breath, halfSpan, dragOpen, dragTucked, plunge, sweep, swings, past, wings,
                bulk == null ? null : new Bulk(bulk.beat, bulk.reach, bulk.top * speed, bulk.build), hooded, beat, thirst);
    }

    /** One individual of it: faster, longer winded or handier than the rest, or less. */
    public FlightSpecies of(double speed, double breath, double turn) {
        // by its wings alone only one that swings them, or has four, passes the barrier
        return new FlightSpecies(glide, cruise * speed, passes() ? sprint * speed : Math.min(sprint * speed, barrier * .92), bolts() ? bolt : bolt * speed, dive, barrier, stall, gravity, pull * turn, stamina * breath, halfSpan, dragOpen, dragTucked, plunge, sweep, swings, past, wings,
                bulk == null ? null : new Bulk(bulk.beat, bulk.reach, bulk.top * speed, bulk.build), hooded, beat, thirst);
    }
}
