package dev.zsskayr.merlins_inferno.entity.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.entity.combat.kernel.CombatClock;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Contacts;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Director;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Frame;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Hit;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.HitLedger;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef.Flag;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveSet;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Poise;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Pressure;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Retribution;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Situation;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.SocketTrack;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.TargetRead;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.ThreatTable;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Volume;

import static org.junit.jupiter.api.Assertions.*;

/** The combat engine's rules that need no world: geometry, time, poise, rhythm, memory and the checks on authored moves. */
class CombatKernelTest {
    static AABB body(double x, double y, double z) {
        return new AABB(x - .3, y, z - .3, x + .3, y + 1.8, z + .3);
    }

    static Situation situation(int phase, boolean airborne) {
        return new Situation(5, 4, 0, 0, true, true, true, true, true, true, true, airborne, 1, phase, TargetRead.View.NONE);
    }

    // --- geometry ---

    @Test
    void aFrameReadsRightAsPositive() {
        Frame south = new Frame(Vec3.ZERO, 0);
        assertEquals(1, south.forward().z, 1e-9);
        assertEquals(-1, south.right().x, 1e-9, "Facing south, the right hand is to the west");
        assertEquals(45, south.bearing(new Vec3(-3, 0, 3)), 1e-6);
        assertEquals(-45, south.bearing(new Vec3(3, 0, 3)), 1e-6);
        assertEquals(180, Math.abs(south.bearing(new Vec3(0, 0, -3))), 1e-6);
        Vec3 point = south.world(new Vec3(1, 2, 3));
        assertEquals(-1, point.x, 1e-9);
        assertEquals(2, point.y, 1e-9);
        assertEquals(3, point.z, 1e-9);
        assertEquals(70, Frame.yawOf(new Frame(Vec3.ZERO, 70).forward()), 1e-4);
        assertEquals(0, new Frame(new Vec3(4, 0, 4), 135).bearing(new Frame(new Vec3(4, 0, 4), 135).ahead(6)), 1e-6);
    }

    @Test
    void aSocketMovesInStraightLinesAndHoldsAtItsEnds() {
        SocketTrack track = SocketTrack.of(10, 0, 1, 0, 12, 2, 1, 4);
        assertEquals(new Vec3(1, 1, 2), track.at(11));
        assertEquals(new Vec3(0, 1, 0), track.at(3));
        assertEquals(new Vec3(2, 1, 4), track.at(40));
        assertEquals(new Vec3(-2, 1, 4), track.mirrored().at(12));
        assertEquals(Math.hypot(2, 4), track.reach(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> SocketTrack.of(5, 0, 0, 0, 5, 1, 1, 1));
    }

    @Test
    void aSweptLimbTouchesOnlyWhatItPassesThrough() {
        Vec3 a = new Vec3(0, 1, 0), b = new Vec3(0, 1, 3);
        assertTrue(Contacts.capsule(a, b, .5, body(.7, 0, 1.5)));
        assertFalse(Contacts.capsule(a, b, .5, body(.9, 0, 1.5)));
        assertFalse(Contacts.capsule(a, b, .5, body(0, 0, 4.2)));
        assertFalse(Contacts.capsule(a, b, .5, body(0, 3, 1.5)), "Someone standing well above the swing is clear of it");
    }

    @Test
    void anArcLeavesItsBlindWedgeAlone() {
        Frame frame = new Frame(Vec3.ZERO, 0);
        Volume.Arc wings = new Volume.Arc(180, 150, 5.5, 3.5);
        assertFalse(Contacts.arc(frame, wings, body(0, 0, 3)), "Straight ahead is safe");
        assertFalse(Contacts.arc(frame, wings, body(-1.2, 0, 3)), "and so is 22 degrees off it");
        assertTrue(Contacts.arc(frame, wings, body(-2.5, 0, 2.5)), "45 degrees to the right is not");
        assertTrue(Contacts.arc(frame, wings, body(3, 0, 0)));
        assertTrue(Contacts.arc(frame, wings, body(0, 0, -3)));
        assertFalse(Contacts.arc(frame, wings, body(0, 0, -7)), "Out of reach");
        assertFalse(Contacts.arc(frame, wings, body(0, 5, -3)), "Overhead");
        Volume.Arc backhand = new Volume.Arc(90, 85, 4.6, 3);
        assertTrue(Contacts.arc(frame, backhand, body(-3, 0, 0)), "A sided arc strikes its own side");
        assertFalse(Contacts.arc(frame, backhand, body(3, 0, 0)), "and not the other");
    }

    @Test
    void aWavePassesAndCanBeJumped() {
        Volume.Ring ring = new Volume.Ring(1, 1.2, .52, 9, 1, .75);
        Vec3 centre = Vec3.ZERO;
        int touching = 0, first = -1;
        for (int k = 0; k <= 15; k++) {
            if (Contacts.ring(centre, ring, ring.front(k - 1), ring.front(k), body(5, 0, 0))) {
                touching++;
                if (first < 0) first = k;
            }
            assertFalse(Contacts.ring(centre, ring, ring.front(k - 1), ring.front(k), body(5, .8, 0)), "Feet above the wave are spared");
            assertFalse(Contacts.ring(centre, ring, ring.front(k - 1), ring.front(k), body(10.5, 0, 0)), "It stops at its radius");
        }
        assertTrue(first >= 6, "The wave takes its time to arrive (" + first + ")");
        assertTrue(touching >= 1 && touching <= 5, "and passes: it is at one spot for " + touching + " ticks");
        assertEquals(9, ring.front(40), 1e-9);
    }

    @Test
    void discsAndConesAreWhatTheyLookLike() {
        Volume.Disc disc = new Volume.Disc(1, 2.5, 3);
        assertTrue(Contacts.disc(Vec3.ZERO, disc, body(2.7, 0, 0)));
        assertFalse(Contacts.disc(Vec3.ZERO, disc, body(3.2, 0, 0)));
        assertFalse(Contacts.disc(Vec3.ZERO, disc, body(0, 4, 0)));
        Volume.Cone cone = new Volume.Cone(11, 30, 3.2, .8);
        Vec3 origin = new Vec3(0, 3.2, .8);
        Vec3 direction = new Vec3(0, .9, 6).subtract(origin).normalize();
        assertTrue(Contacts.cone(origin, direction, cone, body(0, 0, 6)));
        assertTrue(Contacts.cone(origin, direction, cone, body(2, 0, 6)));
        assertFalse(Contacts.cone(origin, direction, cone, body(5, 0, 6)));
        assertFalse(Contacts.cone(origin, direction, cone, body(0, 0, -3)), "Nothing behind the hand");
        assertFalse(Contacts.cone(origin, direction, cone, body(0, 0, 14)), "Nothing past its length");
    }

    @Test
    void aRayIsAsWideAsItLooksAndNoLongerThanItIs() {
        // The ray's shape, as the brain resolves it: a capsule from the hand along the aim.
        Volume.Beam ray = new Volume.Beam(24, 1.2, 3.2, .8);
        Vec3 from = new Vec3(0, ray.originUp(), ray.originForward());
        Vec3 direction = new Vec3(0, .9, 10).subtract(from).normalize(), tip = from.add(direction.scale(ray.length()));
        assertTrue(Contacts.capsule(from, tip, ray.radius(), body(0, 0, 10)));
        assertTrue(Contacts.capsule(from, tip, ray.radius(), body(1.3, 0, 10)), "Its edge still catches a shoulder");
        assertFalse(Contacts.capsule(from, tip, ray.radius(), body(2, 0, 10)), "Two blocks aside is out of it");
        assertFalse(Contacts.capsule(from, tip, ray.radius(), body(0, 0, -3)), "Nothing behind the hand");
        assertFalse(Contacts.capsule(from, tip, ray.radius(), body(0, 0, 30)), "Nothing past its length");
        // A sprint from its middle clears it between the lock and the light: 7 ticks at 5.6 blocks a second.
        assertTrue(5.6 * 7 / 20 > ray.radius() + .3);
    }

    // --- time ---

    @Test
    void heldTimeDoesNotCount() {
        CombatClock clock = new CombatClock();
        clock.start(100);
        assertEquals(5, clock.elapsed(105));
        clock.hold();
        clock.hold();
        clock.hold();
        assertEquals(5, clock.elapsed(108), "Three held ticks later the move is where it was");
        assertEquals(6, clock.elapsed(109));
        assertEquals(6, CombatClock.elapsed(109, clock.start(), clock.held()), "Both sides compute the same tick");
        assertEquals(0, CombatClock.elapsed(90, 100, 0));
    }

    // --- poise ---

    @Test
    void poiseBreaksGrowsAndComesBack() {
        Poise poise = new Poise();
        assertEquals(11, Poise.blow(20), 1e-9);
        assertEquals(Poise.MAX_BLOW, Poise.blow(1000), 1e-9, "One huge blow is not a stagger by itself");
        int blows = 0;
        while (!poise.strike(Poise.blow(20), blows, false)) blows++;
        assertEquals(9, blows, "The tenth blow of 20 breaks 100 poise");
        poise.broke();
        assertEquals(120, poise.capacity(), 1e-9);
        assertEquals(120, poise.value(), 1e-9);
        for (int i = 0; i < 10; i++) poise.broke();
        assertEquals(Poise.CEILING, poise.capacity(), 1e-9, "Staggers get harder, up to a ceiling");

        Poise resting = new Poise();
        resting.strike(50, 0, false);
        resting.tick(30);
        assertEquals(50, resting.value(), 1e-9, "Nothing returns while he is being pressed");
        for (long now = Poise.REST_TICKS; now < Poise.REST_TICKS + 250; now++) resting.tick(now);
        assertEquals(100, resting.value(), 1e-6);
    }

    @Test
    void aBreakBehindArmourWaits() {
        Poise poise = new Poise();
        assertFalse(poise.strike(500, 0, true), "Armoured frames cannot be interrupted");
        assertTrue(poise.claimBanked(), "but the break was earned");
        assertFalse(poise.claimBanked(), "once");
    }

    // --- rhythm ---

    @Test
    void chainsAreBoundedAndFollowedByABreather() {
        assertEquals(2, Pressure.maxChain(1));
        assertEquals(3, Pressure.maxChain(2));
        assertEquals(4, Pressure.maxChain(3));
        Pressure pressure = new Pressure();
        pressure.opened();
        assertTrue(pressure.mayLink(1));
        pressure.linked(true);
        assertEquals(1, pressure.chain(), "A structural link is the same blow");
        pressure.linked(false);
        assertFalse(pressure.mayLink(1));
        assertTrue(pressure.mayLink(2));
        SplittableRandom random = new SplittableRandom(7);
        int[][] bounds = {{30, 45}, {20, 32}, {12, 24}};
        for (int phase = 1; phase <= 3; phase++) {
            for (int i = 0; i < 500; i++) {
                int rest = Pressure.breather(phase, random);
                assertTrue(rest >= bounds[phase - 1][0] && rest <= bounds[phase - 1][1]);
            }
            assertEquals(bounds[phase - 1][0], Pressure.minBreather(phase));
        }
        pressure.rest(100, 30);
        assertEquals(0, pressure.chain());
        assertFalse(pressure.canDecide(129));
        assertTrue(pressure.canDecide(130));
        pressure.hurry(100, 5);
        assertTrue(pressure.canDecide(105));
    }

    @Test
    void retributionCountsOnlyBlowsTradedOutsideARecovery() {
        Retribution retribution = new Retribution();
        retribution.struck(0, true);
        retribution.struck(5, true);
        retribution.struck(10, true);
        assertFalse(retribution.owed(12), "A recovery is the window he left open");
        retribution.struck(20, false);
        retribution.struck(30, false);
        assertFalse(retribution.owed(31));
        retribution.struck(40, false);
        assertTrue(retribution.owed(41));
        assertFalse(retribution.owed(20 + Retribution.SPAN + 1), "Old blows are forgotten");
        retribution.answered();
        assertFalse(retribution.owed(41));
    }

    @Test
    void nobodyIsStruckTwiceByOneSwingOrInsideTheirImmunity() {
        HitLedger ledger = new HitLedger();
        UUID victim = UUID.randomUUID(), other = UUID.randomUUID();
        ledger.begin(false);
        assertTrue(ledger.mayStrike(victim, 1, 100));
        assertEquals(1f, ledger.worth(victim));
        ledger.strike(victim, 1, 100, true);
        assertFalse(ledger.mayStrike(victim, 1, 120), "Same group, same move");
        assertFalse(ledger.mayStrike(victim, 2, 100 + HitLedger.MIN_GAP - 1), "Another group, but too soon");
        assertTrue(ledger.mayStrike(victim, 2, 100 + HitLedger.MIN_GAP));
        assertTrue(ledger.mayStrike(other, 1, 100), "Someone else is their own matter");
        assertEquals(.85f, ledger.worth(victim));
        ledger.begin(true);
        assertTrue(ledger.mayStrike(victim, 1, 110), "A new move of the chain may strike again");
        ledger.strike(victim, 1, 110, true);
        assertEquals(.7f, ledger.worth(victim));
        ledger.begin(true);
        ledger.strike(victim, 1, 120, true);
        assertEquals(.6f, ledger.worth(victim));
        ledger.begin(true);
        ledger.strike(victim, 1, 130, true);
        assertEquals(.6f, ledger.worth(victim), "It does not fall further");
        ledger.begin(false);
        assertEquals(1f, ledger.worth(victim), "A new chain starts whole");
        ledger.strike(victim, 1, 200, false);
        assertFalse(ledger.mayStrike(victim, 1, 230), "A blocked blow still used its swing");
        assertEquals(1f, ledger.worth(victim), "but did not count as a hit");
    }

    @Test
    void threatNeedsAClearLeadToChangeTarget() {
        ThreatTable threat = new ThreatTable();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        threat.add(a, 10);
        threat.add(b, 12);
        assertEquals(a, threat.pick(a, id -> true), "A little more is not enough to turn him");
        threat.add(b, 2);
        assertEquals(b, threat.pick(a, id -> true));
        assertEquals(a, threat.pick(a, id -> !id.equals(b)), "Someone he may not strike is never chosen");
        assertEquals(b, threat.pick(null, id -> true));
        for (int i = 0; i < 2000; i++) threat.tick();
        assertNull(threat.pick(null, id -> true), "Threat fades");
    }

    @Test
    void theTargetIsReadFromWhatItDoes() {
        TargetRead read = new TargetRead();
        for (int i = 0; i < 40; i++) read.feed(4 + i * .2, 0, false, false, false, false, true, true);
        assertTrue(read.view().retreating());
        assertFalse(read.view().circling());
        read.reset();
        for (int i = 0; i < 40; i++) read.feed(5, i * 3, i >= 28, false, false, false, true, true);
        assertFalse(read.view().retreating());
        assertTrue(read.view().circling());
        assertTrue(read.view().blocking(), "A shield held for half a second is a guard");
        read.feed(5, 0, false, false, false, false, false, false);
        assertFalse(read.view().blocking());
        assertEquals(1, read.view().hiddenTicks());
        assertEquals(1, read.view().unreachableTicks());
        read.reset();
        assertFalse(read.view().circling());
    }

    // --- choosing ---

    static MoveDef opener(int id, String name, double fit, int cooldown, int phase, Flag... flags) {
        return MoveDef.move(id, name, 40).lock(14).cooldown(cooldown).phase(phase).flags(Flag.OFFENSIVE).flags(flags)
                .window(18, 20, new Volume.Body(.5), Hit.physical(5)).clip(name).fit(s -> fit).build();
    }

    static MoveSet openers() {
        return new MoveSet().add(opener(1, "a", 2, 40, 1)).add(opener(2, "b", 1, 0, 1)).add(opener(3, "c", 5, 0, 3))
                .add(opener(4, "sky", 9, 0, 1, Flag.AIR_ONLY)).add(opener(5, "floor", .1, 0, 1, Flag.GROUND_ONLY));
    }

    @Test
    void theDirectorRespectsPhaseCooldownAndWhereTheBodyIs() {
        MoveSet set = openers();
        assertEquals(List.of(), set.validate());
        Director director = new Director();
        SplittableRandom random = new SplittableRandom(11);
        for (int i = 0; i < 300; i++) {
            MoveDef chosen = director.choose(set, situation(1, false), 0, random);
            assertNotNull(chosen);
            assertNotEquals("c", chosen.name, "A later phase's move is never chosen early");
            assertNotEquals("sky", chosen.name, "Nor an aerial one from the ground");
        }
        for (int i = 0; i < 300; i++) assertNotEquals("floor", director.choose(set, situation(1, true), 0, random).name);
        director.started(set.get("a"), 0);
        for (int i = 0; i < 300; i++) assertNotEquals("a", director.choose(set, situation(2, false), 39, random).name, "Cooldowns hold");
        assertTrue(director.ready(set.get("a"), 40));
        boolean third = false;
        for (int i = 0; i < 300 && !third; i++) third = director.choose(set, situation(3, false), 0, random).name.equals("c");
        assertTrue(third, "In its phase the strongest fit is taken");
    }

    @Test
    void theDirectorRemembersWhatItUsed() {
        MoveSet set = openers();
        Director director = new Director();
        MoveDef a = set.get("a"), b = set.get("b");
        Situation second = situation(2, false);
        assertEquals(2, director.score(a, second, 1000, set), 1e-9);
        assertEquals(2 * Director.UNSEEN, director.score(a, situation(1, false), 1000, set), 1e-9, "The first phase shows what it has");
        director.started(a, 0);
        assertEquals(2 * Director.REPEAT, director.score(a, second, 1000, set), 1e-9, "The move just used is the least likely next");
        assertEquals(2 * Director.REPEAT, director.score(a, situation(1, false), 1000, set), 1e-9, "and it has been shown now");
        director.started(b, 0);
        assertEquals(2 * Director.RECENT, director.score(a, second, 1000, set), 1e-9);
        director.started(b, 0);
        director.started(b, 0);
        assertEquals(2, director.score(a, second, 1000, set), 1e-9, "Three moves later it is fresh again");
        assertEquals(List.of("b", "b", "b", "a"), director.memory());
    }

    @Test
    void theSameSeedMakesTheSameFight() {
        List<String> first = new ArrayList<>(), again = new ArrayList<>();
        for (List<String> out : List.of(first, again)) {
            MoveSet set = openers();
            Director director = new Director();
            SplittableRandom random = new SplittableRandom(2026);
            long now = 0;
            for (int i = 0; i < 60; i++) {
                MoveDef chosen = director.choose(set, situation(1 + i / 20, false), now, random);
                director.started(chosen, now);
                out.add(chosen.name);
                now += 50;
            }
        }
        assertEquals(first, again);
        assertTrue(first.stream().distinct().count() >= 3, "and it is not one move over and over: " + first);
    }

    @Test
    void whenNothingFitsNothingIsForced() {
        MoveSet set = new MoveSet().add(MoveDef.move(1, "never", 30).lock(14).flags(Flag.OFFENSIVE)
                .window(16, 17, new Volume.Body(.5), Hit.physical(1)).clip("never").fit(s -> 0).build());
        assertNull(new Director().choose(set, situation(1, false), 0, new SplittableRandom(1)));
    }

    // --- the checks on authored moves ---

    @Test
    void badlyAuthoredMovesAreCaught() {
        MoveSet early = new MoveSet().add(MoveDef.move(1, "early", 30).lock(10)
                .window(8, 9, new Volume.Body(.5), Hit.physical(1)).clip("early").build());
        assertTrue(early.validate().stream().anyMatch(p -> p.contains("before the lock")), early.validate().toString());

        MoveSet lost = new MoveSet().add(MoveDef.move(1, "lost", 30).clip("lost").link(10, 12, "nowhere", c -> true).build());
        assertTrue(lost.validate().stream().anyMatch(p -> p.contains("unknown nowhere")));

        MoveSet sudden = new MoveSet().add(MoveDef.move(1, "sudden", 30).lock(4).flags(Flag.OFFENSIVE)
                .window(5, 6, new Volume.Body(.5), Hit.physical(1)).clip("sudden").fit(s -> 1).build());
        assertTrue(sudden.validate().stream().anyMatch(p -> p.contains("hurts 5 ticks")), "An opener must warn");

        MoveSet heavy = new MoveSet().add(MoveDef.move(1, "heavy", 40).lock(12).flags(Flag.OFFENSIVE)
                .window(14, 15, new Volume.Body(.5), Hit.physical(1).heavyBlow()).clip("heavy").fit(s -> 1).build());
        assertTrue(heavy.validate().stream().anyMatch(p -> p.contains("hurts 14 ticks")), "A heavy opener must warn longer");

        MoveSet loop = new MoveSet()
                .add(MoveDef.move(1, "one", 10).clip("one").then(10, 10, "two", c -> true).build())
                .add(MoveDef.move(2, "two", 10).clip("two").then(10, 10, "one", c -> true).build());
        assertTrue(loop.validate().stream().anyMatch(p -> p.contains("cycle")));

        MoveSet silent = new MoveSet().add(MoveDef.move(1, "silent", 10).build());
        assertTrue(silent.validate().stream().anyMatch(p -> p.contains("no clip")));

        assertThrows(IllegalArgumentException.class, () -> new MoveSet().add(MoveDef.move(1, "x", 5).clip("x").build())
                .add(MoveDef.move(1, "y", 5).clip("y").build()), "Ids are never shared");
    }

    @Test
    void aBlowInPartsIsMeasuredAsOne() {
        MoveSet set = new MoveSet()
                .add(MoveDef.move(1, "rise", 20).flags(Flag.OFFENSIVE).clip("rise").then(20, 20, "fall", c -> true).fit(s -> 1).build())
                .add(MoveDef.move(2, "fall", 30).lock(4).window(6, 7, new Volume.Body(.5), Hit.physical(1)).clip("fall").build());
        assertEquals(List.of(), set.validate());
        assertEquals(50, set.longest(set.get("rise")));
        assertEquals(26, set.firstThreat(set.get("rise"), new java.util.HashSet<>()), "Its warning is the whole of what comes before the blow");
        MoveDef fall = set.get("fall");
        assertEquals("fall", fall.clipAt(3).name());
        assertEquals("evade_left", new MoveDef.Clip(0, "evade_{side}", false).resolved(-1));
        assertEquals("judgment_breaker_r", new MoveDef.Clip(0, "judgment_breaker_{s}", false).resolved(1));
    }
}
