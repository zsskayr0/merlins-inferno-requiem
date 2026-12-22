package dev.zsskayr.merlins_inferno.entity.celestial.mikhael;

import java.util.function.Predicate;

import dev.zsskayr.merlins_inferno.entity.combat.kernel.Hit;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Link;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef.EndMode;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef.Flag;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveSet;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.RootMotion;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Situation;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.SocketTrack;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Volume;

/**
 * Everything Mikha'el can do, as data: each move's timeline in server ticks, the space its blows occupy, what they do,
 * and what may follow. Both sides read this table - the server to resolve, the client to draw - and the animation
 * clips are cut to the same numbers (the handoff's section 6).
 * <p>
 * Ids travel over the network and are never reused: a new move takes the next free number. Every tick range here
 * includes both of its ends.
 */
public final class MikhaelMoves {
    private MikhaelMoves() {
    }

    public static final String
            ONSLAUGHT_1 = "onslaught_1", ONSLAUGHT_2 = "onslaught_2", ONSLAUGHT_2_DELAYED = "onslaught_2_delayed",
            HAMMER = "onslaught_3_hammer", BACKHAND = "onslaught_3_backhand",
            BREAKER = "judgment_breaker", BREAKER_2 = "judgment_breaker_2",
            DASH = "execution_dash", DASH_2 = "execution_dash_2", DASH_3 = "execution_dash_3",
            DASH_HIT = "execution_dash_hit", DASH_MISS = "execution_dash_miss",
            PIVOT_1 = "execution_dash_pivot", PIVOT_2 = "execution_dash_pivot_2", CRASH = "crash",
            REPRISAL = "wing_reprisal", REPRISAL_FAST = "wing_reprisal_fast",
            WRATH = "heavens_wrath", REBUKE = "divine_rebuke", REBUKE_AIR = "divine_rebuke_air", AERIAL_DASH = "aerial_dash",
            VERDICT = "verdict_rise", VERDICT_COLUMNS = "verdict_columns", VERDICT_DASH = "verdict_dash",
            VERDICT_WINGS = "verdict_reply_wings", VERDICT_REBUKE = "verdict_reply_rebuke", VERDICT_WRATH = "verdict_wrath",
            EXHAUSTED = "verdict_exhausted",
            VOLLEY = "radiant_volley", VOLLEY_AIR = "radiant_volley_air", ORBS = "seeking_lights", BEAM = "dawn_ray",
            EVADE = "evade", WING_HOP = "wing_hop", TAKEOFF = "takeoff", LANDING = "landing",
            PHASE_2 = "phase_2", PHASE_3 = "phase_3", STAGGER = "stagger", MANIFESTATION = "manifestation";

    // --- the numbers the tests and the handoff quote ---

    /** Raw health, before armour. */
    public static final float FIST = 12, HAMMER_DAMAGE = 20, BACKHAND_DAMAGE = 16, BREAKER_DAMAGE = 26, WAVE = 14,
            DASH_DAMAGE = 24, WINGS = 14, WRATH_CORE = 30, REBUKE_DAMAGE = 20, COLUMN = 12;
    /** Blocks a tick. */
    public static final double DASH_SPEED = 1.8, DASH_OVERSHOOT = 3, DASH_MAX = 19.8, DASH_HALF_WIDTH = .4;
    public static final double WRATH_RISE = 8, WRATH_CORE_RADIUS = 2.5, WRATH_WAVE_RADIUS = 7, MARK_TRAIL = .25;
    public static final double BREAKER_REACH = 3.2, BREAKER_WAVE_RADIUS = 9, WAVE_THICKNESS = 1, WAVE_HEIGHT = .75;
    public static final double REPRISAL_RADIUS = 4.8, REPRISAL_BLIND_HALF = 30, BACKHAND_RADIUS = 3.6, REBUKE_LENGTH = 11, REBUKE_HALF = 30;
    public static final double COLUMN_RADIUS = 1.8, VERDICT_RISE = 4;
    public static final int COLUMN_FALL = 22;

    /** Conjured light: a blade and an orb each, and the ray for every stretch of it one stands in. */
    public static final float BLADE_DAMAGE = 9, ORB_DAMAGE = 11, BEAM_DAMAGE = 8;
    public static final double BEAM_LENGTH = 24, BEAM_RADIUS = 1.2;
    /** How many blades and orbs he conjures in each phase. */
    public static final int[] BLADES = {6, 9, 12}, ORB_COUNT = {3, 4, 6};
    /** Blades are all hanging by {@link #VOLLEY_READY} and loosed in three waves; orbs hang until {@link #ORBS_LOOSED}. */
    public static final int VOLLEY_READY = 16, ORBS_READY = 14, ORBS_LOOSED = 18;
    public static final int[] VOLLEY_WAVES = {22, 36, 50};

    public static final MoveSet SET = build();

    private static SocketTrack rightHook(int first) {
        return SocketTrack.of(first, 2.2, 2.3, .8, first + 1, 1.9, 1.9, 2.0, first + 2, .3, 1.5, 3.0, first + 3, -1.3, 1.6, 2.0);
    }

    private static SocketTrack leftHook(int first) {
        return SocketTrack.of(first, -2.2, 2.3, .8, first + 1, -1.2, 1.8, 2.2, first + 2, -.2, 1.5, 3.2, first + 3, .9, 1.6, 2.4);
    }

    /** Both fists from overhead into the ground ahead; {@code first} is the tick before they start down. */
    private static SocketTrack overhead(int first, double side, double reach) {
        return SocketTrack.of(first, side, 5.3, .5, first + 1, side, 2.8, reach - .5, first + 2, side, 1.0, reach, first + 3, side, .25, reach);
    }

    private static Predicate<Link.Context> always() {
        return c -> true;
    }

    private static boolean within(double value, double low, double high) {
        return value >= low && value <= high;
    }

    /** A target the body can simply walk up to and strike. */
    private static boolean inReach(Situation s, double gap, double halfDeg) {
        return !s.airborne() && s.sight() && s.gap() <= gap && s.ahead(halfDeg) && within(s.heightDiff(), -2.5, 2.5);
    }

    private static MoveSet build() {
        MoveSet set = new MoveSet();

        // --- Celestial Onslaught: fast fists, a finisher chosen by where the target went ---

        set.add(MoveDef.move(1, ONSLAUGHT_1, 34).lock(9).track(14, 6, 5).cooldown(70)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY).armour(9, 14)
                .motion(RootMotion.Step.forward(8, 12, 1.8, 1.6))
                .window(12, 14, new Volume.Sweep(rightHook(11), .9), Hit.physical(FIST).knockback(.2))
                .link(18, 22, ONSLAUGHT_2_DELAYED, c -> (c.hit() || c.situation().gap() <= 5.5) && c.roll() < .35)
                .link(18, 22, ONSLAUGHT_2, c -> (c.hit() || c.situation().gap() <= 5.5) && c.roll() < .9)
                .clip(ONSLAUGHT_1)
                .fit(s -> inReach(s, 4.5, 60) ? 2.0 : 0)
                .build());

        set.add(onslaughtTwo(2, ONSLAUGHT_2, 0, 1));
        set.add(onslaughtTwo(3, ONSLAUGHT_2_DELAYED, 8, 2));

        set.add(MoveDef.move(4, HAMMER, 52).lock(14).track(10, 8, 3)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY).armour(14, 20)
                .motion(RootMotion.Step.forward(10, 16, 1.0, 2.0))
                .window(18, 20, new Volume.Sweep(overhead(17, 0, 3.0), 1.1), Hit.physical(HAMMER_DAMAGE).heavyBlow().knockback(.4))
                .clip(HAMMER)
                .build());

        set.add(MoveDef.move(5, BACKHAND, 44).lock(10).track(4)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY, Flag.SIDED).armour(10, 17)
                .window(14, 17, new Volume.Arc(90, 85, BACKHAND_RADIUS, 3), Hit.physical(BACKHAND_DAMAGE).knockback(1.0))
                .clip("onslaught_3_backhand_{s}")
                .build());

        // --- Judgment Breaker: a fist into the ground and the wave it sends out ---

        set.add(breaker(6, BREAKER, 0)
                .cooldown(160)
                .link(44, 50, BREAKER_2, c -> c.situation().gap() <= 6.5 && c.situation().ahead(60))
                .link(44, 50, WING_HOP, c -> c.situation().phase() >= 2 && c.situation().backFree() && c.roll() < .7)
                .fit(s -> !inReach(s, 6, 50) || !s.targetGround() ? 0 : 1.2 * (s.read().blocking() ? 1.8 : 1) * (s.crowd() >= 2 ? 1.4 : 1))
                .build());
        set.add(breaker(7, BREAKER_2, -4).phase(3).build());

        // --- Execution Dash: a committed line; it does not steer, and a wall ends it badly ---

        set.add(dash(8, DASH, 14, 17, 27, "execution_dash_start", PIVOT_1, 2)
                .cooldown(140)
                .fit(s -> s.airborne() || !s.sight() || !s.corridor() || !within(s.gap(), 8, 20) || !s.ahead(60) || !within(s.heightDiff(), -2.5, 2.5) ? 0
                        : 1.6 * (s.read().retreating() || s.read().healing() || s.read().ranged() ? 1.5 : 1))
                .build());
        set.add(dash(9, DASH_2, 6, 9, 19, "execution_dash_restart", PIVOT_2, 3).build());
        set.add(dash(10, DASH_3, 6, 9, 19, "execution_dash_restart", null, 3).build());

        set.add(MoveDef.move(11, DASH_HIT, 17).flags(Flag.GROUND_ONLY).track(10).lock(3)
                .link(3, 9, ONSLAUGHT_2, c -> c.situation().gap() <= 5 && c.situation().ahead(50))
                .link(3, 9, REPRISAL, c -> c.situation().gap() <= REPRISAL_RADIUS - 1)
                .clip(DASH_HIT).build());
        set.add(MoveDef.move(12, DASH_MISS, 31).flags(Flag.GROUND_ONLY).clip(DASH_MISS).build());
        set.add(pivot(13, PIVOT_1, DASH_2));
        set.add(pivot(14, PIVOT_2, DASH_3));
        set.add(MoveDef.move(15, CRASH, 45).flags(Flag.EXPOSED).ends(EndMode.GROUND).clip(CRASH).build());

        // --- Wing Reprisal: the answer to whoever stands at his flank or his back ---

        set.add(reprisal(16, REPRISAL, 12, 40)
                .cooldown(120)
                .link(24, 28, REBUKE, c -> c.situation().phase() >= 2 && c.hit() && c.situation().sight() && within(c.situation().distance(), 5, 12))
                .fit(s -> s.airborne() || s.gap() > REPRISAL_RADIUS - 1 || !within(s.heightDiff(), -2.5, 3) ? 0
                        : !s.ahead(40) ? 2.2 * (s.read().circling() ? 1.3 : 1) : s.crowd() >= 2 ? 1.6 : 0)
                .build());
        // Only ever an answer to blows traded outside a recovery, which is why its warning may be this short.
        set.add(reprisal(17, REPRISAL_FAST, 8, 36).cooldown(100).build());

        // --- Heaven's Wrath: up, a mark that follows, and down onto where the mark stopped ---

        set.add(MoveDef.move(18, WRATH, 78).lock(24).track(12).cooldown(300)
                .flags(Flag.OFFENSIVE).armour(24, 41).ends(EndMode.GROUND)
                .trail(15, MARK_TRAIL)
                .motion(new RootMotion.Rise(0, 14, WRATH_RISE))
                .motion(new RootMotion.Dive(25, 39))
                .window(40, 41, new Volume.Disc(1, WRATH_CORE_RADIUS, 3), Hit.celestial(WRATH_CORE).heavyBlow().knockback(.6).group(1), 15)
                .window(40, 49, new Volume.Ring(1, WRATH_CORE_RADIUS, .5, WRATH_WAVE_RADIUS, WAVE_THICKNESS, WAVE_HEIGHT),
                        Hit.celestial(WAVE).knockback(.5).group(1), 24)
                .then(24, 24, LANDING, Link.Context::aborted)
                .clip(0, "heavens_wrath_rise", false).clip(15, "heavens_wrath_hover", true)
                .clip(24, "heavens_wrath_dive", false).clip(40, "heavens_wrath_land", false)
                .fit(s -> !s.sky() || !within(s.distance(), 6, 24) ? 0
                        : (s.read().ranged() || s.read().healing() || s.read().retreating() ? 1.6 : 1.0)
                        * (s.read().unreachableTicks() > 40 || s.read().airborne() ? 2 : 1))
                .build());

        // --- the light he conjures: blades that hang and then fly, lights that seek, and the ray ---

        set.add(MoveDef.move(37, VOLLEY, 64).lock(20).track(8, 10, 2).cooldown(220)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY)
                .clip(VOLLEY)
                .fit(s -> s.airborne() || !s.sight() || !s.ahead(75) || !within(s.distance(), 3, 30) ? 0
                        : (1.5 + .2 * (s.phase() - 1)) * (s.read().ranged() || s.read().retreating() || s.read().healing() ? 1.6 : 1)
                        * (s.crowd() > 1 ? 1.3 : 1))
                .build());
        set.add(MoveDef.move(38, VOLLEY_AIR, 64).lock(20).track(8, 10, 2).cooldown(160)
                .flags(Flag.OFFENSIVE, Flag.AIR_ONLY)
                .clip(VOLLEY_AIR)
                .fit(s -> s.airborne() && s.sight() && within(s.distance(), 5, 30) ? 1.5 : 0)
                .build());
        set.add(MoveDef.move(39, ORBS, 40).lock(ORBS_LOOSED).track(6).cooldown(280)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY)
                .clip(ORBS)
                .fit(s -> s.airborne() || !s.sight() || !s.ahead(75) || s.distance() > 30 ? 0 : (1.3 + .2 * (s.phase() - 1)) * (s.crowd() > 1 ? 1.5 : 1))
                .build());
        Volume ray = new Volume.Beam(BEAM_LENGTH, BEAM_RADIUS, 3.2, .8);
        set.add(MoveDef.move(40, BEAM, 86).lock(19).track(10, 8, 2).cooldown(320).phase(2)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY).armour(19, 56).aim(MoveDef.Aim.TARGET_BODY)
                .window(26, 35, ray, Hit.celestial(BEAM_DAMAGE).knockback(.5), 6)
                .window(36, 45, ray, Hit.celestial(BEAM_DAMAGE).knockback(.5), 36)
                .window(46, 56, ray, Hit.celestial(BEAM_DAMAGE).knockback(.5), 46)
                .clip(BEAM)
                .fit(s -> s.airborne() || !s.sight() || !within(s.distance(), 5, 22) || !within(s.heightDiff(), -4, 6) ? 0
                        : 1.7 * (s.read().ranged() || s.read().retreating() || s.read().healing() ? 1.5 : 1))
                .build());

        // --- Divine Rebuke: a cone of force from the open hand ---

        set.add(MoveDef.move(19, REBUKE, 50).lock(16).track(10, 8, 1.5f).cooldown(180)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY).armour(16, 27).aim(MoveDef.Aim.TARGET_BODY)
                .window(23, 27, new Volume.Cone(REBUKE_LENGTH, REBUKE_HALF, 3.2, .8), Hit.celestial(REBUKE_DAMAGE).knockback(.8), 8)
                .link(32, 36, DASH, c -> c.situation().phase() >= 3 && c.situation().sight() && c.situation().corridor() && within(c.situation().gap(), 8, 20))
                .clip(REBUKE)
                .fit(s -> !inReach(s, 10.5, 35) || s.gap() < 3.5 ? 0 : 1.6 * (s.read().ranged() || s.read().healing() ? 1.5 : 1))
                .build());
        set.add(MoveDef.move(20, REBUKE_AIR, 50).lock(16).track(10, 8, 1.5f).cooldown(140)
                .flags(Flag.OFFENSIVE, Flag.AIR_ONLY).armour(16, 27).aim(MoveDef.Aim.TARGET_BODY)
                .window(23, 27, new Volume.Cone(REBUKE_LENGTH + 2, REBUKE_HALF, 3.2, .8), Hit.celestial(REBUKE_DAMAGE).knockback(.8), 8)
                .clip(REBUKE_AIR)
                .fit(s -> s.airborne() && s.sight() && within(s.distance(), 3, 11) ? 1.6 : 0)
                .build());
        set.add(MoveDef.move(21, AERIAL_DASH, 44).lock(14).track(12, 10, 3).cooldown(160)
                .flags(Flag.OFFENSIVE, Flag.AIR_ONLY).armour(14, 27).aim(MoveDef.Aim.TARGET_BODY)
                .motion(new RootMotion.Dash(17, 27, DASH_SPEED, 2, DASH_MAX))
                .window(17, 27, new Volume.Body(DASH_HALF_WIDTH), Hit.physical(DASH_DAMAGE).knockback(1.2), 6)
                .then(17, 28, CRASH, Link.Context::crashed)
                .clip(0, "aerial_dash", false).clip(28, "aerial_recovery", false)
                .fit(s -> s.airborne() && s.sight() && s.corridor() && within(s.distance(), 6, 20) ? 1.6 : 0)
                .build());

        // --- Unanswered Verdict: four sentences, each with its own answer, and the price he pays for them ---

        set.add(MoveDef.move(22, VERDICT, 20).phase(3).cooldown(700)
                .flags(Flag.OFFENSIVE, Flag.UNBREAKABLE).ends(EndMode.AIR)
                .motion(new RootMotion.Rise(0, 15, VERDICT_RISE))
                .then(20, 20, VERDICT_COLUMNS, always())
                .clip(VERDICT)
                .fit(s -> s.sky() && s.sight() && s.distance() <= 20 ? 2.6 : 0)
                .build());
        set.add(MoveDef.move(23, VERDICT_COLUMNS, 72).marks(0, 14, 28)
                .flags(Flag.OFFENSIVE, Flag.UNBREAKABLE).ends(EndMode.AIR)
                .window(COLUMN_FALL, COLUMN_FALL + 1, new Volume.Disc(0, COLUMN_RADIUS, 8), Hit.celestial(COLUMN).group(1), 0)
                .window(14 + COLUMN_FALL, 15 + COLUMN_FALL, new Volume.Disc(1, COLUMN_RADIUS, 8), Hit.celestial(COLUMN).group(2), 14)
                .window(28 + COLUMN_FALL, 29 + COLUMN_FALL, new Volume.Disc(2, COLUMN_RADIUS, 8), Hit.celestial(COLUMN).group(3), 28)
                .then(72, 72, VERDICT_DASH, always())
                .clip(VERDICT_COLUMNS)
                .build());
        set.add(MoveDef.move(24, VERDICT_DASH, 30).lock(10).track(12)
                .flags(Flag.OFFENSIVE, Flag.UNBREAKABLE).aim(MoveDef.Aim.TARGET_BODY).ends(EndMode.GROUND)
                .motion(new RootMotion.Dash(14, 27, 1.6, 1.5, 24))
                .window(14, 27, new Volume.Body(DASH_HALF_WIDTH), Hit.physical(DASH_DAMAGE).knockback(1.0), 0)
                .then(10, 30, EXHAUSTED, c -> c.aborted() || c.crashed())
                .then(15, 30, VERDICT_WINGS, c -> c.arrived() && c.situation().gap() <= REPRISAL_RADIUS - 1)
                .then(15, 30, VERDICT_REBUKE, Link.Context::arrived)
                .then(30, 30, VERDICT_REBUKE, always())
                .clip(VERDICT_DASH)
                .build());
        set.add(MoveDef.move(25, VERDICT_WINGS, 35).lock(12).track(6)
                .flags(Flag.OFFENSIVE, Flag.UNBREAKABLE)
                .window(13, 18, new Volume.Arc(180, 180 - REPRISAL_BLIND_HALF, REPRISAL_RADIUS, 3.5), Hit.physical(WINGS).knockback(1.4))
                .then(35, 35, VERDICT_WRATH, always())
                .clip(REPRISAL)
                .build());
        set.add(MoveDef.move(26, VERDICT_REBUKE, 35).lock(12).track(10, 6, 1.5f)
                .flags(Flag.OFFENSIVE, Flag.UNBREAKABLE).aim(MoveDef.Aim.TARGET_BODY)
                .window(19, 23, new Volume.Cone(REBUKE_LENGTH, REBUKE_HALF, 3.2, .8), Hit.celestial(REBUKE_DAMAGE).knockback(.8), 4)
                .then(35, 35, VERDICT_WRATH, always())
                .clip("verdict_rebuke")
                .build());
        set.add(MoveDef.move(27, VERDICT_WRATH, 60).lock(30).track(12)
                .flags(Flag.OFFENSIVE, Flag.UNBREAKABLE).ends(EndMode.GROUND)
                .trail(12, MARK_TRAIL)
                .motion(new RootMotion.Rise(0, 11, WRATH_RISE))
                .motion(new RootMotion.Dive(31, 45))
                .window(46, 47, new Volume.Disc(1, WRATH_CORE_RADIUS, 3), Hit.celestial(WRATH_CORE).heavyBlow().knockback(.6).group(1), 12)
                .window(46, 55, new Volume.Ring(1, WRATH_CORE_RADIUS, .5, WRATH_WAVE_RADIUS, WAVE_THICKNESS, WAVE_HEIGHT),
                        Hit.celestial(WAVE).knockback(.5).group(1), 30)
                .then(30, 30, EXHAUSTED, Link.Context::aborted)
                .then(60, 60, EXHAUSTED, always())
                .clip(0, "heavens_wrath_rise", false).clip(12, "heavens_wrath_hover", true)
                .clip(30, "heavens_wrath_dive", false).clip(46, "heavens_wrath_land", false)
                .build());
        set.add(MoveDef.move(28, EXHAUSTED, 60).flags(Flag.EXPOSED).ends(EndMode.GROUND).clip(EXHAUSTED).build());

        // --- getting about ---

        set.add(MoveDef.move(29, EVADE, 22).lock(12).track(12).cooldown(90)
                .flags(Flag.GROUND_ONLY, Flag.SIDED)
                .motion(RootMotion.Step.aside(3, 12, 4))
                .link(12, 16, ONSLAUGHT_1, c -> c.situation().gap() <= 5 && c.situation().ahead(70))
                .link(12, 16, REBUKE, c -> c.situation().phase() >= 2 && c.situation().sight() && within(c.situation().gap(), 4, 10.5))
                .clip("evade_{side}")
                .fit(s -> !s.airborne() && s.read().ranged() && s.gap() >= 5 && (s.leftFree() || s.rightFree()) ? 2.8 : 0)
                .build());
        set.add(MoveDef.move(30, WING_HOP, 24).lock(14).track(10).cooldown(110)
                .flags(Flag.GROUND_ONLY)
                .motion(RootMotion.Step.back(4, 14, 6))
                // The room he makes is room for light: more often than not he lands already conjuring.
                .link(14, 18, VOLLEY, c -> c.situation().sight() && c.situation().gap() >= 4 && c.roll() < .45)
                .link(14, 18, DASH, c -> c.situation().phase() >= 2 && c.situation().sight() && c.situation().corridor() && within(c.situation().gap(), 5, 20)
                        && c.roll() < .7)
                .link(14, 18, BEAM, c -> c.situation().phase() >= 2 && c.situation().sight() && c.situation().gap() >= 5 && c.roll() < .85)
                .link(14, 18, ORBS, c -> c.situation().sight() && c.situation().gap() >= 4)
                .clip(WING_HOP)
                .fit(s -> s.airborne() || !s.backFree() ? 0 : s.gap() <= 1.2 && (s.crowd() >= 2 || s.read().blocking()) ? 1.3
                        : s.gap() <= 3.5 && s.ahead(60) ? .45 + .15 * (s.phase() - 1) : 0)
                .build());
        set.add(MoveDef.move(31, TAKEOFF, 16).flags(Flag.GROUND_ONLY).ends(EndMode.AIR)
                .motion(new RootMotion.Rise(2, 13, 3)).clip(TAKEOFF).build());
        set.add(MoveDef.move(32, LANDING, 14).ends(EndMode.GROUND).clip(LANDING).build());

        // --- states ---

        set.add(MoveDef.move(33, PHASE_2, 40).ends(EndMode.GROUND).clip(PHASE_2).build());
        set.add(MoveDef.move(34, PHASE_3, 40).ends(EndMode.GROUND).clip(PHASE_3).build());
        set.add(MoveDef.move(35, STAGGER, 50).flags(Flag.EXPOSED, Flag.UNBREAKABLE).ends(EndMode.GROUND).clip(STAGGER).build());
        set.add(MoveDef.move(36, MANIFESTATION, 100).flags(Flag.UNBREAKABLE).clip(MANIFESTATION).build());
        return set;
    }

    /** The second fist: the same blow from the other hand, {@code delay} ticks later for the one that waits to be dodged early. */
    private static MoveDef onslaughtTwo(int id, String name, int delay, int phase) {
        int lock = 8 + delay;
        return MoveDef.move(id, name, 34 + delay).lock(lock).track(12, 4 + delay, 4).phase(phase)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY).armour(lock, 13 + delay)
                .motion(RootMotion.Step.forward(7 + delay, 11 + delay, 1.2, 1.6))
                .window(11 + delay, 13 + delay, new Volume.Sweep(leftHook(10 + delay), .9), Hit.physical(FIST).knockback(.2))
                .link(17 + delay, 22 + delay, WRATH, c -> c.situation().phase() >= 2 && c.situation().sky()
                        && (c.situation().read().airborne() || c.situation().heightDiff() > 3))
                .link(17 + delay, 22 + delay, DASH, c -> c.situation().phase() >= 2 && c.situation().sight() && c.situation().corridor()
                        && within(c.situation().gap(), 6, 14))
                .link(17 + delay, 22 + delay, HAMMER, c -> c.situation().gap() <= 5 && c.situation().ahead(40))
                .link(17 + delay, 22 + delay, BACKHAND, c -> c.situation().gap() <= BACKHAND_RADIUS - .8 && !c.situation().ahead(40))
                .clip(name)
                .build();
    }

    private static MoveDef.Builder breaker(int id, String name, int shift) {
        int lock = 20 + shift, strike = 24 + shift;
        return MoveDef.move(id, name, 66 + shift).lock(lock).track(8, 10 + shift, 2)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY, Flag.SIDED).armour(lock, strike + 2)
                .aimForward(BREAKER_REACH)
                .window(strike, strike + 2, new Volume.Sweep(overhead(strike - 1, .7, BREAKER_REACH), 1.2),
                        Hit.physical(BREAKER_DAMAGE).heavyBlow().knockback(.5).group(1))
                .window(strike + 2, strike + 17, new Volume.Ring(1, 1.2, .52, BREAKER_WAVE_RADIUS, WAVE_THICKNESS, WAVE_HEIGHT),
                        Hit.celestial(WAVE).knockback(.4).group(1), lock)
                .clip("judgment_breaker_{s}");
    }

    /**
     * A charge: {@code lock} freezes the line, the body travels it on {@code from}..{@code to}, and what follows depends
     * on how it ended - against a wall, through its target, or past it. {@code pivot} is the turn into another charge,
     * open from {@code pivotPhase}.
     */
    private static MoveDef.Builder dash(int id, String name, int lock, int from, int to, String startClip, String pivot, int pivotPhase) {
        MoveDef.Builder dash = MoveDef.move(id, name, to + 1).lock(lock).track(12, Math.max(1, lock - 4), 3)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY).armour(lock, to).aim(MoveDef.Aim.TARGET_BODY)
                .motion(new RootMotion.Dash(from, to, DASH_SPEED, DASH_OVERSHOOT, DASH_MAX))
                .window(from, to, new Volume.Body(DASH_HALF_WIDTH), Hit.physical(DASH_DAMAGE).knockback(1.2), Math.max(0, lock - 8))
                .then(lock, to + 1, DASH_MISS, Link.Context::aborted)
                .then(from, to + 1, CRASH, Link.Context::crashed)
                .then(from + 1, to + 1, DASH_HIT, c -> c.arrived() && c.hit());
        if (pivot != null) {
            dash.then(from + 1, to + 1, pivot, c -> c.arrived() && !c.hit() && c.situation().phase() >= pivotPhase && c.situation().sight()
                    && within(c.situation().distance(), 8, 22) && Math.abs(c.situation().bearing()) <= 120);
        }
        return dash.then(to + 1, to + 1, DASH_MISS, always())
                .clip(0, startClip, false).clip(from, "execution_dash_loop", true);
    }

    private static MoveDef pivot(int id, String name, String next) {
        return MoveDef.move(id, name, 12).lock(12).track(14).flags(Flag.GROUND_ONLY)
                .then(12, 12, next, always()).clip(PIVOT_1).build();
    }

    /**
     * The wings sweep everything but a wedge straight ahead: the one place to stand is in front of his fists. The reach
     * is the wing's own (its tips pass 4.2 blocks out at a player's height) and the gust that follows them.
     */
    private static MoveDef.Builder reprisal(int id, String name, int lock, int end) {
        return MoveDef.move(id, name, end).lock(lock).track(3)
                .flags(Flag.OFFENSIVE, Flag.GROUND_ONLY).armour(lock, lock + 6)
                .window(lock + 1, lock + 6, new Volume.Arc(180, 180 - REPRISAL_BLIND_HALF, REPRISAL_RADIUS, 3.5), Hit.physical(WINGS).knockback(1.4))
                .clip(name);
    }
}
