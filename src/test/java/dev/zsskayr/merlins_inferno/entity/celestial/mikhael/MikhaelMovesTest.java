package dev.zsskayr.merlins_inferno.entity.celestial.mikhael;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeSet;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.entity.combat.kernel.Contacts;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Director;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Frame;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Hit;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.HitLedger;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Link;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef.Flag;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveSet;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Pressure;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.RootMotion;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Situation;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.TargetRead;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Volume;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Window;

import static dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelMoves.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Mikha'el's moves as data, held to what the fight promises: every blow warns, every blow has an answer a player can
 * carry out with a vanilla body, no blow or chain kills from full health through Circle II armour, every chain ends,
 * and the choices follow the situation.
 */
class MikhaelMovesTest {
    /** Vanilla: blocks a tick, and how long a person takes to start moving once they see something. */
    static final double SPRINT = .28, WALK = .216;
    static final int REACTION = 5;
    static final double PLAYER_HALF = .3, BODY_HALF = MikhaelTuning.WIDTH / 2.0;
    /** Circle II armour at the cap, and a full-health player. */
    static final double ARMOUR = 30, TOUGHNESS = 20, PLAYER_HEALTH = 20;

    static final MoveSet SET = MikhaelMoves.SET;

    static AABB body(Vec3 feet) {
        return new AABB(feet.x - PLAYER_HALF, feet.y, feet.z - PLAYER_HALF, feet.x + PLAYER_HALF, feet.y + 1.8, feet.z + PLAYER_HALF);
    }

    /** A point at {@code distance} from the origin, {@code bearing} degrees to the right of south. */
    static Vec3 around(double distance, double bearing) {
        return new Frame(Vec3.ZERO, (float) bearing).ahead(distance);
    }

    static Situation situation(double gap, double bearing, int phase, boolean airborne, TargetRead.View read) {
        return new Situation(gap + BODY_HALF + PLAYER_HALF, gap, bearing, 0, true, true, true, true, true, true, true, airborne, 1, phase, read);
    }

    static Situation situation(double gap, double bearing, int phase) {
        return situation(gap, bearing, phase, false, TargetRead.View.NONE);
    }

    /** Vanilla armour, then the share of it his blows leave standing. */
    static double afterArmour(double raw, Hit.Kind kind) {
        double effective = Math.clamp(ARMOUR - raw / (2 + TOUGHNESS / 4), ARMOUR * .2, 20);
        double kept = kind == Hit.Kind.CELESTIAL ? MikhaelTuning.ARMOUR_KEPT_CELESTIAL : MikhaelTuning.ARMOUR_KEPT_PHYSICAL;
        return raw * (1 - effective / 25 * kept);
    }

    // --- the table itself ---

    @Test
    void theTableIsSound() {
        assertEquals(List.of(), SET.validate());
    }

    @Test
    void idsAreStableOnTheWire() {
        String[] names = {ONSLAUGHT_1, ONSLAUGHT_2, ONSLAUGHT_2_DELAYED, HAMMER, BACKHAND, BREAKER, BREAKER_2, DASH, DASH_2, DASH_3,
                DASH_HIT, DASH_MISS, PIVOT_1, PIVOT_2, CRASH, REPRISAL, REPRISAL_FAST, WRATH, REBUKE, REBUKE_AIR, AERIAL_DASH,
                VERDICT, VERDICT_COLUMNS, VERDICT_DASH, VERDICT_WINGS, VERDICT_REBUKE, VERDICT_WRATH, EXHAUSTED,
                EVADE, WING_HOP, TAKEOFF, LANDING, PHASE_2, PHASE_3, STAGGER, MANIFESTATION, VOLLEY, VOLLEY_AIR, ORBS, BEAM};
        assertEquals(names.length, SET.all().size(), "A new move takes a new id at the end of this list");
        for (int i = 0; i < names.length; i++) assertEquals(names[i], SET.byId(i + 1).name, "id " + (i + 1));
    }

    @Test
    void everyBlowIsCommittedBeforeItHurtsAndRecoversAfter() {
        for (MoveDef move : SET.all()) {
            if (move.firstActive() < 0) continue;
            for (Window window : move.windows) {
                assertTrue(window.from() > move.lock || move.lock == 0, move.name + " hurts on the very tick it locks");
            }
            assertTrue(move.armoured(move.firstActive()) || move.is(Flag.UNBREAKABLE), move.name + " can be staggered mid-swing");
            boolean continues = move.links.stream().anyMatch(Link::structural);
            if (!continues) {
                assertTrue(move.end - move.lastActive() >= 14, move.name + " leaves no window after it: " + (move.end - move.lastActive()));
            }
        }
    }

    @Test
    void whatHeIsOpenInIsNeverArmoured() {
        for (String name : List.of(CRASH, EXHAUSTED, DASH_MISS, PHASE_2, PHASE_3)) {
            MoveDef move = SET.get(name);
            for (int t = 0; t <= move.end; t++) assertFalse(move.armoured(t), name + " must be punishable at tick " + t);
        }
        assertTrue(SET.get(CRASH).is(Flag.EXPOSED) && SET.get(EXHAUSTED).is(Flag.EXPOSED));
        assertTrue(SET.get(STAGGER).is(Flag.UNBREAKABLE), "A stagger cannot be staggered into a loop");
        assertTrue(SET.get(EXHAUSTED).end >= 60 && SET.get(CRASH).end >= 40 && SET.get(STAGGER).end >= 50);
    }

    // --- chains ---

    @Test
    void everyChainEnds() {
        // Pressure cuts any chain at four blows whatever the graph allows. The graph itself may only come back to a move
        // through one with a real cooldown, so nothing can be looped inside a single chain either.
        for (MoveDef opener : SET.openers()) walk(opener, new java.util.ArrayList<>());
        for (String finisher : List.of(HAMMER, BACKHAND, WRATH, BREAKER_2)) {
            assertTrue(SET.get(finisher).links.stream().allMatch(Link::structural), finisher + " ends its chain");
        }
        assertEquals(4, Pressure.maxChain(3));
        // The longest chain he can throw, in ticks, is followed by a breather at least this long.
        assertTrue(Pressure.minBreather(1) >= 30 && Pressure.minBreather(2) >= 20 && Pressure.minBreather(3) >= 12);
    }

    private static void walk(MoveDef move, List<String> path) {
        int again = path.indexOf(move.name);
        if (again >= 0) {
            List<String> loop = path.subList(again, path.size());
            assertTrue(loop.stream().anyMatch(name -> SET.get(name).cooldown >= 100), "A loop with nothing to stop it: " + loop);
            return;
        }
        path.add(move.name);
        for (Link link : move.links) walk(SET.get(link.target()), path);
        path.remove(path.size() - 1);
    }

    @Test
    void theVerdictAlwaysEndsInExhaustion() {
        Set<String> ends = new TreeSet<>();
        ArrayDeque<MoveDef> open = new ArrayDeque<>(List.of(SET.get(VERDICT)));
        Set<String> seen = new HashSet<>();
        while (!open.isEmpty()) {
            MoveDef move = open.poll();
            if (!seen.add(move.name)) continue;
            List<Link> parts = move.links.stream().filter(Link::structural).toList();
            if (parts.isEmpty()) ends.add(move.name);
            for (Link part : parts) open.add(SET.get(part.target()));
            assertTrue(move.links.stream().allMatch(Link::structural), move.name + ": nothing is chained out of the signature");
        }
        assertEquals(Set.of(EXHAUSTED), ends, "Whatever happens in it, he pays for it");
        assertTrue(seen.containsAll(List.of(VERDICT_COLUMNS, VERDICT_DASH, VERDICT_WINGS, VERDICT_REBUKE, VERDICT_WRATH)));
        int longest = SET.longest(SET.get(VERDICT));
        assertTrue(longest >= 240 && longest <= 300, "The whole of it lasts " + longest + " ticks");
        assertEquals(3, SET.get(VERDICT).minPhase);
        assertEquals(700, SET.get(VERDICT).cooldown);
        // Each sentence may fail (a lost target, a blocked line) and goes straight to the price.
        for (String sentence : List.of(VERDICT_DASH, VERDICT_WRATH)) {
            assertTrue(SET.get(sentence).links.stream().anyMatch(link -> link.target().equals(EXHAUSTED)
                    && link.when().test(new Link.Context(null, false, false, false, true, 0, 0))), sentence + " has no way out when it cannot be carried out");
        }
    }

    @Test
    void aChargeEndsByHowItWent() {
        for (String name : List.of(DASH, DASH_2, DASH_3)) {
            MoveDef dash = SET.get(name);
            Situation far = situation(12, 60, 3);
            assertEquals(CRASH, taken(dash, new Link.Context(far, false, true, false, false, 0, 0)), name + " into a wall");
            assertEquals(DASH_HIT, taken(dash, new Link.Context(far, true, false, true, false, 0, 0)), name + " through its target");
            assertEquals(DASH_MISS, taken(dash, new Link.Context(situation(12, 170, 3), false, false, true, false, 0, 0)), name + " past it, target behind");
            assertEquals(DASH_MISS, taken(dash, new Link.Context(far, false, false, false, true, 0, 0)), name + " never thrown");
        }
        Link.Context sidestepped = new Link.Context(situation(12, 60, 2), false, false, true, false, 0, 0);
        assertEquals(PIVOT_1, taken(SET.get(DASH), sidestepped), "From the second phase a miss turns into another charge");
        assertEquals(DASH_MISS, taken(SET.get(DASH), new Link.Context(situation(12, 60, 1), false, false, true, false, 0, 0)), "not in the first");
        assertEquals(DASH_MISS, taken(SET.get(DASH_2), sidestepped), "once in the second");
        assertEquals(PIVOT_2, taken(SET.get(DASH_2), new Link.Context(situation(12, 60, 3), false, false, true, false, 0, 0)), "twice in the third");
        assertEquals(DASH_MISS, taken(SET.get(DASH_3), new Link.Context(situation(12, 60, 3), false, false, true, false, 0, 0)), "and never a fourth charge");
        assertTrue(SET.get(CRASH).end > SET.get(DASH_MISS).end, "A wall costs him more than a miss");
    }

    /** The structural link a move takes on its last tick in {@code context}. */
    private static String taken(MoveDef move, Link.Context context) {
        for (Link link : move.links) {
            if (link.structural() && link.open(move.end) && link.when().test(context)) return link.target();
        }
        return null;
    }

    // --- every blow has an answer ---

    @Test
    void theFistsMissWhoeverIsBehindHimAndTheWingsMissWhoeverFacesHim() {
        Frame frame = new Frame(Vec3.ZERO, 0);
        AABB behind = body(around(2.2, 180)), front = body(around(3.2, 0));
        for (String name : List.of(ONSLAUGHT_1, ONSLAUGHT_2, ONSLAUGHT_2_DELAYED, HAMMER, BREAKER)) {
            MoveDef move = SET.get(name);
            boolean reachesFront = false;
            for (Window window : move.windows) {
                if (!(window.volume() instanceof Volume.Sweep sweep)) continue;
                for (int t = window.from(); t <= window.to(); t++) {
                    assertFalse(Contacts.sweep(frame, sweep, t - 1, t, behind), name + " reaches behind him");
                    reachesFront |= Contacts.sweep(frame, sweep, t - 1, t, front);
                }
            }
            assertTrue(reachesFront, name + " does not reach someone standing in front of him");
        }
        for (String name : List.of(REPRISAL, REPRISAL_FAST, VERDICT_WINGS)) {
            Volume.Arc wings = (Volume.Arc) SET.get(name).windows.get(0).volume();
            assertTrue(Contacts.arc(frame, wings, behind), name + " is the answer to whoever is behind him");
            assertTrue(Contacts.arc(frame, wings, body(around(4, 90))) && Contacts.arc(frame, wings, body(around(4, -90))));
            assertFalse(Contacts.arc(frame, wings, front), name + " leaves the front free");
            assertFalse(Contacts.arc(frame, wings, body(around(4, 20))));
        }
    }

    @Test
    void theHooksStrikeAStandingPlayerAcrossTheirWholeArc() {
        Frame frame = new Frame(Vec3.ZERO, 0);
        for (String name : List.of(ONSLAUGHT_1, ONSLAUGHT_2)) {
            Window window = SET.get(name).windows.get(0);
            Volume.Sweep sweep = (Volume.Sweep) window.volume();
            for (double bearing : new double[] {-25, 0, 25}) {
                boolean hit = false;
                for (int t = window.from(); t <= window.to(); t++) hit |= Contacts.sweep(frame, sweep, t - 1, t, body(around(3, bearing)));
                assertTrue(hit, name + " misses a player " + bearing + " degrees off at 3 blocks");
            }
        }
    }

    @Test
    void heavensWrathCanBeOutrunAndItsWaveJumped() {
        MoveDef wrath = SET.get(WRATH);
        Window core = wrath.windows.get(0), wave = wrath.windows.get(1);
        Volume.Disc disc = (Volume.Disc) core.volume();
        Volume.Ring ring = (Volume.Ring) wave.volume();
        assertTrue(core.hit().heavy(), "A shield does not answer it");
        assertTrue(core.tellFrom() >= 0 && core.from() - core.tellFrom() >= 20, "The mark is on the ground long before the impact");
        // The mark is slower than a sprint: whoever keeps running is never under it. Standing still, they are.
        assertTrue(wrath.trailSpeed < SPRINT && wrath.trailSpeed > WALK);
        // Worst case: dead centre when it locks, and only then starting to run.
        double run = (core.from() - wrath.lock - REACTION) * SPRINT;
        assertTrue(run >= disc.radius() + PLAYER_HALF, "From the lock a sprint clears the core: " + run);
        // The wave: someone who jumps as it arrives is over it for longer than it takes to pass under them.
        double passes = (ring.thickness() + 2 * PLAYER_HALF) / ring.speed();
        assertTrue(airborneTicks(ring.height()) >= passes + 2, "A jump clears the wave (" + airborneTicks(ring.height()) + " ticks up, " + passes + " to pass)");
        assertEquals(disc.radius(), ring.startRadius(), 1e-9, "The wave starts where the core ends");
        assertEquals(1, core.hit().group());
        assertEquals(core.hit().group(), wave.hit().group(), "Core and wave are one blow: nobody takes both");
        // The dive arrives exactly when the core opens, the clip's last frame (the handoff's off-by-one).
        RootMotion.Dive dive = (RootMotion.Dive) wrath.motions.get(1);
        assertEquals(core.from() - 1, dive.to());
        assertEquals("heavens_wrath_dive", wrath.clipAt(dive.from()).name());
        assertEquals(16, core.from() - wrath.clipAt(dive.from()).from(), "Impact at local tick 16 of the dive clip");
        assertEquals("heavens_wrath_land", wrath.clipAt(core.from()).name());
    }

    /** Ticks a vanilla jump keeps the feet above {@code height}. */
    static int airborneTicks(double height) {
        double y = 0, v = .42;
        int ticks = 0;
        for (int t = 0; t < 20; t++) {
            y += v;
            v = (v - .08) * .98;
            if (y > height) ticks++;
            if (y <= 0) break;
        }
        return ticks;
    }

    @Test
    void theBreakersWaveIsReadableAndJumpable() {
        for (String name : List.of(BREAKER, BREAKER_2)) {
            MoveDef move = SET.get(name);
            Window fist = move.windows.get(0), wave = move.windows.get(1);
            Volume.Ring ring = (Volume.Ring) wave.volume();
            assertTrue(fist.hit().heavy());
            assertFalse(wave.hit().heavy(), "The wave can be blocked");
            assertEquals(fist.hit().group(), wave.hit().group());
            assertEquals(fist.to(), wave.from(), "The wave leaves the ground as the fist reaches it");
            assertEquals(BREAKER_WAVE_RADIUS, ring.front(wave.to() - wave.from()), .3, "and is spent when its window closes");
            assertTrue(airborneTicks(ring.height()) >= (ring.thickness() + 2 * PLAYER_HALF) / ring.speed() + 2);
            // Out of the fist's reach entirely: two steps back from where it lands.
            assertTrue(wave.tellFrom() >= 0 && wave.tellFrom() <= move.lock);
        }
        assertTrue(SET.get(BREAKER).firstActive() >= MoveSet.MIN_HEAVY_TELL);
    }

    @Test
    void aChargeCanBeSidesteppedAtEveryRangeItIsThrownFrom() {
        for (String name : List.of(DASH, DASH_2, DASH_3)) {
            MoveDef move = SET.get(name);
            RootMotion.Dash dash = (RootMotion.Dash) move.motions.get(0);
            Volume.Body lane = (Volume.Body) move.windows.get(0).volume();
            double half = BODY_HALF + lane.inflate() + PLAYER_HALF;
            // Already moving sideways when the line freezes (it is on the ground from well before): out of the lane in time.
            for (double gap = 5; gap <= 20; gap += .5) {
                double arrives = dash.from() - move.lock + gap / dash.speed();
                assertTrue(arrives * SPRINT >= half, name + " cannot be sidestepped at gap " + gap);
            }
            assertEquals(move.lock, move.armourFrom);
            assertFalse(move.windows.get(0).hit().heavy(), "A shield answers a charge");
            assertTrue(dash.max() >= 19 && dash.speed() * 20 <= 36.5, "Up to 36 blocks a second, as proposed");
        }
        // From neutral he only throws it from 8 blocks, where even a walk is enough.
        MoveDef opener = SET.get(DASH);
        RootMotion.Dash dash = (RootMotion.Dash) opener.motions.get(0);
        double arrives = dash.from() - opener.lock + 8 / dash.speed();
        assertTrue(arrives * WALK >= BODY_HALF + DASH_HALF_WIDTH + PLAYER_HALF, "Walking clears it at opener range: " + arrives * WALK);
        assertEquals(0, opener.fit.applyAsDouble(situation(6, 0, 2)), "and never closer");
        assertTrue(opener.fit.applyAsDouble(situation(8, 0, 2)) > 0);
        assertTrue(opener.windows.get(0).tellFrom() <= opener.lock - 6, "The lane is shown before it freezes");
    }

    @Test
    void theRebukeIsOutpacedUpClose() {
        // He turns fast, then slowly, then not at all; someone circling at close range gains on the turn and is out of
        // the cone when it opens. Farther away that is not enough: there the answers are a shield, cover, or closing in.
        MoveDef rebuke = SET.get(REBUKE);
        Window window = rebuke.windows.get(0);
        Volume.Cone cone = (Volume.Cone) window.volume();
        assertFalse(window.hit().heavy(), "A shield answers the Rebuke");
        double distance = 3.5 + BODY_HALF + PLAYER_HALF;
        double perTick = Math.toDegrees(SPRINT / distance), angle = 0, yaw = 0;
        Vec3 aim = null;
        for (int t = 0; t <= window.from(); t++) {
            if (t < rebuke.lock) {
                double turn = t < rebuke.trackSlowFrom ? rebuke.trackFast : rebuke.trackSlow;
                yaw += Math.clamp(angle - yaw, -turn, turn);
            } else if (aim == null) {
                // As the engine locks it: along the facing he reached, at the target's depth and height.
                Frame frame = new Frame(Vec3.ZERO, (float) yaw);
                double along = Math.max(1, around(distance, angle).dot(frame.forward()));
                aim = frame.ahead(along).add(0, .9, 0);
            }
            angle += perTick;
        }
        Frame locked = new Frame(Vec3.ZERO, (float) yaw);
        Vec3 origin = locked.world(new Vec3(0, cone.originUp(), cone.originForward()));
        Vec3 direction = aim.subtract(origin).normalize();
        assertFalse(Contacts.cone(origin, direction, cone, body(around(distance, angle))), "Circling at its closest range leaves the cone");
        assertTrue(Contacts.cone(origin, direction, cone, body(around(distance, yaw))), "Standing still does not");
        assertTrue(Contacts.cone(origin, direction, cone, body(around(9, yaw))));
        assertEquals(0, rebuke.fit.applyAsDouble(situation(2, 0, 1)), "He does not throw it at someone at his feet");
    }

    @Test
    void theColumnsFallOneAtATimeWhereTheTargetStood() {
        MoveDef columns = SET.get(VERDICT_COLUMNS);
        assertEquals(3, columns.windows.size());
        Set<Integer> groups = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            Window window = columns.windows.get(i);
            Volume.Disc disc = (Volume.Disc) window.volume();
            assertEquals(i, disc.aim());
            assertEquals(columns.markTicks[i], window.tellFrom(), "A column is shown the tick it is marked");
            assertEquals(COLUMN_FALL, window.from() - window.tellFrom());
            assertTrue((COLUMN_FALL - REACTION) * WALK >= disc.radius() + PLAYER_HALF, "Walking leaves a column");
            groups.add(window.hit().group());
            if (i > 0) assertTrue(window.from() - columns.windows.get(i - 1).from() >= HitLedger.MIN_GAP);
        }
        assertEquals(3, groups.size());
    }

    // --- damage ---

    @Test
    void noBlowKillsFromFullHealthThroughCircleTwoArmour() {
        double worst = 0;
        for (MoveDef move : SET.all()) {
            for (Window window : move.windows) {
                double dealt = afterArmour(window.hit().damage(), window.hit().kind());
                assertTrue(dealt < PLAYER_HEALTH, move.name + " deals " + dealt + " through full armour");
                assertTrue(dealt * (1 - .64) <= 7, move.name + " deals " + dealt * .36 + " through Protection IV on every piece");
                worst = Math.max(worst, dealt);
            }
        }
        assertTrue(worst >= 15, "and his heaviest blow is still to be feared: " + worst);
        // Armour alone would have swallowed him: this is what the same blows do without the pierce.
        assertTrue(WRATH_CORE * .2 < 7 && BREAKER_DAMAGE * .2 < 6);
    }

    @Test
    void theLongestOnslaughtDoesNotKillEither() {
        double total = 0;
        float[] blows = {FIST, FIST, HAMMER_DAMAGE};
        for (int i = 0; i < blows.length; i++) total += afterArmour(blows[i] * HitLedger.scale(i), Hit.Kind.PHYSICAL);
        assertTrue(total < PLAYER_HEALTH, "Fist, fist, hammer through full armour: " + total);
        assertTrue(total > PLAYER_HEALTH * .6, "but nobody shrugs it off");
    }

    @Test
    void thePhasesAndTheClamp() {
        float max = (float) MikhaelTuning.MAX_HEALTH;
        assertEquals(1, MikhaelTuning.phase(max, max));
        assertEquals(1, MikhaelTuning.phase(586, max));
        assertEquals(2, MikhaelTuning.phase(585, max), "The Executor ends at 65%");
        assertEquals(2, MikhaelTuning.phase(271, max));
        assertEquals(3, MikhaelTuning.phase(270, max), "Celestial Wrath ends at 30%");
        assertEquals(585, MikhaelTuning.phaseFloor(900, max));
        assertEquals(585, MikhaelTuning.phaseFloor(600, max));
        assertEquals(270, MikhaelTuning.phaseFloor(585, max), "At the threshold the next one guards");
        assertEquals(0, MikhaelTuning.phaseFloor(270, max), "Nothing guards the last phase");
        // A blow of 5000 from full health stops at the first threshold, the next at the second, the third kills.
        float health = max;
        int blows = 0;
        while (health > 0) {
            float floor = MikhaelTuning.phaseFloor(health, max);
            health = Math.max(floor, health - 5000);
            blows++;
        }
        assertEquals(3, blows, "No blow crosses more than one phase");
    }

    // --- choices ---

    private static Set<String> chosen(Situation situation, int draws) {
        return chosen(situation, draws, null);
    }

    /** What he may open with in {@code stance}; with none, what the moves make of the moment by themselves. */
    private static Set<String> chosen(Situation situation, int draws, MikhaelPlan.Stance stance) {
        Set<String> names = new TreeSet<>();
        MikhaelPlan plan = stance == null ? null : MikhaelPlan.in(stance, situation.phase());
        for (int seed = 0; seed < draws; seed++) {
            MoveDef move = new Director().choose(SET, situation, 0, new SplittableRandom(seed), option -> plan == null ? 1 : plan.weight(option, situation, 0));
            names.add(move == null ? "-" : move.name);
        }
        return names;
    }

    @Test
    void heAnswersWhereTheTargetIs() {
        assertEquals(Set.of(ONSLAUGHT_1, BREAKER, VOLLEY), chosen(situation(3, 0, 1), 300, MikhaelPlan.Stance.PRESS),
                "Pressing, in front and close: fists, and now and then light at arm's length");
        Set<String> crowded = chosen(situation(3, 0, 1), 300, MikhaelPlan.Stance.RANGE);
        assertTrue(crowded.containsAll(Set.of(VOLLEY, ORBS)), "Standing off, whoever walks into him gets light in the face: " + crowded);
        assertTrue(chosen(situation(12, 0, 1), 400).containsAll(Set.of(VOLLEY, ORBS)), "With room between them he conjures, from the first phase on");
        assertFalse(chosen(situation(12, 0, 1), 400).contains(BEAM), "The ray is kept for the second phase");
        assertTrue(chosen(situation(9, 0, 2), 400).contains(BEAM));
        assertTrue(chosen(situation(8, 0, 2, true, TargetRead.View.NONE), 400).contains(VOLLEY_AIR), "and from the air");
        assertEquals(Set.of(REPRISAL), chosen(situation(2, 150, 1), 200), "At his back: wings");
        assertEquals(Set.of(REPRISAL), chosen(situation(2, -90, 2), 200), "At his flank: wings");
        TargetRead.View retreating = new TargetRead.View(true, false, false, false, false, false, 0, 0);
        assertEquals(Set.of(DASH, WRATH, VOLLEY), chosen(situation(12, 0, 1, false, retreating), 300),
                "Backing off at range: he closes the distance, or lets light close it");
        Set<String> middle = chosen(situation(7, 0, 2), 300);
        assertTrue(middle.contains(REBUKE) && !middle.contains(ONSLAUGHT_1) && !middle.contains(DASH), "Mid range: " + middle);
        TargetRead.View archer = new TargetRead.View(false, false, false, false, true, false, 0, 0);
        assertTrue(chosen(situation(9, 0, 2, false, archer), 300).contains(EVADE), "A drawn bow is sidestepped");
        assertFalse(chosen(situation(9, 0, 2), 300).contains(EVADE), "Nothing else is");
    }

    @Test
    void heUsesOnlyWhatHisPhaseAndHisFootingAllow() {
        for (int phase = 1; phase <= 2; phase++) {
            for (double gap : new double[] {1, 3, 7, 12, 18}) {
                assertFalse(chosen(situation(gap, 0, phase), 200).contains(VERDICT), "The Verdict belongs to the last phase");
            }
        }
        assertTrue(chosen(situation(10, 0, 3), 300).contains(VERDICT));
        Set<String> flying = new TreeSet<>();
        for (double gap : new double[] {2, 6, 10, 16}) flying.addAll(chosen(situation(gap, 0, 3, true, TargetRead.View.NONE), 200));
        flying.remove("-");
        for (String name : flying) assertFalse(SET.get(name).is(Flag.GROUND_ONLY), name + " thrown from the air");
        assertTrue(flying.contains(AERIAL_DASH) && flying.contains(REBUKE_AIR), "In the air he still fights: " + flying);
        for (double gap : new double[] {1, 3, 7, 12, 18}) {
            for (String name : chosen(situation(gap, 0, 3), 200)) {
                if (!name.equals("-")) assertFalse(SET.get(name).is(Flag.AIR_ONLY), name + " thrown from the ground");
            }
        }
    }

    @Test
    void withoutSightHeDoesNotSwingAtWalls() {
        Situation hidden = new Situation(9, 8, 0, 0, false, false, false, true, true, true, true, false, 1, 3, TargetRead.View.NONE);
        assertEquals(Set.of("-"), chosen(hidden, 200), "Behind cover, out of reach: he walks, he does not attack");
    }

    @Test
    void aRaisedShieldDrawsTheBreaker() {
        TargetRead.View guarding = new TargetRead.View(false, false, true, false, false, false, 0, 0);
        MoveDef breaker = SET.get(BREAKER);
        double plain = breaker.fit.applyAsDouble(situation(3, 0, 2));
        double guarded = breaker.fit.applyAsDouble(situation(3, 0, 2, false, guarding));
        assertTrue(guarded > plain * 1.5);
        assertTrue(guarded > SET.get(ONSLAUGHT_1).fit.applyAsDouble(situation(3, 0, 2, false, guarding)), "over the fists a shield would stop");
    }

    @Test
    void aFightDoesNotRepeatItself() {
        // Close, in front, third phase, for a long fight: no move opens more than half the exchanges.
        Director director = new Director();
        SplittableRandom random = new SplittableRandom(5);
        java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
        long now = 0;
        int openings = 0;
        double[] gaps = {2, 4, 7, 11, 15};
        for (int i = 0; i < 400; i++) {
            Situation situation = situation(gaps[i % gaps.length], i % 7 == 0 ? 120 : 0, 3);
            MoveDef move = director.choose(SET, situation, now, random);
            now += 90;
            if (move == null) continue;
            director.started(move, now);
            counts.merge(move.name, 1, Integer::sum);
            openings++;
        }
        assertTrue(counts.size() >= 6, "He shows his whole hand: " + counts);
        for (var entry : counts.entrySet()) assertTrue(entry.getValue() <= openings / 2, entry.getKey() + " dominates: " + counts);
    }
}
