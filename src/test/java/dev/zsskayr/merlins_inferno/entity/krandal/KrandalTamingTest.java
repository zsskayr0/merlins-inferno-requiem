package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalTaming.Event;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalTaming.Phase;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalTaming.Refusal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The three rounds of fight and food, and everything that must not shortcut them. */
class KrandalTamingTest {
    private static final float MAX = (float) MAX_HEALTH;
    private static final UUID ANA = UUID.randomUUID(), BRUNO = UUID.randomUUID();

    /** A Krandal as the entity keeps it: health, and the rules told of every blow. */
    private static final class Duel {
        final KrandalTaming taming = new KrandalTaming();
        float health = MAX;
        final List<Event> events = new ArrayList<>();
        final EnumSet<Phase> phases = EnumSet.noneOf(Phase.class);

        /** One blow, as KrandalEntity#actuallyHurt applies it. Returns what it took. */
        float hit(UUID player, float amount) {
            if (taming.phase().shielded()) return 0;
            taming.struck(player, amount);
            float taken = taming.temper(health, MAX, amount);
            health -= taken;
            Event e = taming.wounded(health, MAX);
            if (e != Event.NOTHING) events.add(e);
            return taken;
        }

        void beatDown(UUID player) {
            int blows = 0;
            while (!taming.yielding() && health > 0 && blows++ < 200) hit(player, 20);
        }

        Event run(int ticks, boolean near) {
            Event last = Event.NOTHING;
            for (int i = 0; i < ticks; i++) {
                phases.add(taming.phase());
                Event e = taming.tick(near);
                phases.add(taming.phase());
                if (e == Event.NOTHING) continue;
                events.add(e);
                last = e;
                if (e == Event.FED && taming.phase() == Phase.RECOVER) health = MAX * KrandalTaming.recovery(taming.rounds() + 1);
            }
            return last;
        }

        void untilWaiting() { run(KrandalClip.SUBMIT_ENTER.ticks, true); }
    }

    @Test void threeRoundsWithTheSameChallengerTameIt() {
        Duel d = new Duel();
        for (int round = 1; round <= TAMING_CYCLES; round++) {
            d.beatDown(ANA);
            assertTrue(d.taming.yielding(), "round " + round);
            assertTrue(d.health > 0 && d.health <= KrandalTaming.threshold(MAX));
            assertEquals(ANA, d.taming.challenger());
            d.untilWaiting();
            assertTrue(d.taming.waiting());
            assertNull(d.taming.offer(ANA, true, 4));
            Event end = d.run(400, true);
            if (round < TAMING_CYCLES) {
                assertEquals(Event.RESUMED, end);
                assertEquals(round, d.taming.rounds());
                assertFalse(d.taming.yielding());
                assertTrue(d.taming.duelling());
                // Part of its strength back, less the second time.
                assertEquals(MAX * RECOVER_TO[round - 1], d.health, .01);
            } else assertEquals(Event.TAMED, end);
        }
        assertEquals(ANA, d.taming.challenger());
        assertEquals(List.of(Event.YIELDED, Event.FED, Event.RECOVERED, Event.RESUMED, Event.YIELDED, Event.FED, Event.RECOVERED,
                Event.RESUMED, Event.YIELDED, Event.FED, Event.TAMED), d.events);
        // Every submission clip had its turn.
        assertEquals(EnumSet.allOf(Phase.class), d.phases);
        assertTrue(RECOVER_TO[1] < RECOVER_TO[0] && RECOVER_TO[1] > SUBMIT_AT);
    }

    @Test void theBlowThatBringsItDownNeverKillsItAndNothingHurtsItWhileItYields() {
        Duel d = new Duel();
        d.hit(ANA, MAX * .75F);
        // Far more than it has left.
        d.hit(ANA, 10_000);
        assertEquals(KrandalTaming.floor(MAX), d.health, .001);
        assertTrue(d.taming.yielding());
        // Residual damage, pending blows, somebody else's arrow: none of it lands or breaks the sequence.
        for (Phase p : new Phase[]{Phase.ENTER, Phase.WAIT}) {
            assertEquals(p, d.taming.phase());
            assertEquals(0, d.hit(BRUNO, 500));
            assertEquals(0, d.hit(null, 500));
            assertEquals(0, d.hit(ANA, 500));
            d.untilWaiting();
        }
        assertNull(d.taming.offer(ANA, true, 2));
        assertEquals(0, d.hit(BRUNO, 500));
        assertEquals(Event.RESUMED, d.run(400, true));
        assertEquals(1, d.taming.rounds());
        // Blows thrown while it yielded are not counted towards the next round.
        assertNull(d.taming.victor());
    }

    @Test void onlyTheChallengerMayFeedItAndOnlyWithFoodFromCloseBy() {
        Duel d = new Duel();
        assertEquals(Refusal.NOT_YIELDING, d.taming.offer(ANA, true, 2));
        d.beatDown(ANA);
        assertEquals(Refusal.NOT_YIELDING, d.taming.offer(ANA, true, 2)); // still going down
        d.untilWaiting();
        assertEquals(Refusal.NOT_CHALLENGER, d.taming.offer(BRUNO, true, 2));
        assertEquals(Refusal.NOT_FOOD, d.taming.offer(ANA, false, 2));
        assertEquals(Refusal.TOO_FAR, d.taming.offer(ANA, true, FEED_RANGE + 1));
        assertTrue(d.taming.waiting());
        assertNull(d.taming.offer(ANA, true, 2));
        // One meal a round.
        assertEquals(Refusal.NOT_YIELDING, d.taming.offer(ANA, true, 2));
    }

    @Test void aCrowdOrAMobBringingItDownTamesNobody() {
        // Two players sharing the work: neither did enough of it.
        Duel shared = new Duel();
        int blows = 0;
        while (shared.health > 0 && blows++ < 200) {
            shared.hit(ANA, 10);
            shared.hit(BRUNO, 10);
        }
        assertFalse(shared.taming.yielding());
        assertTrue(shared.health <= 0);
        // A mob doing most of it, a player landing the last blow.
        Duel stolen = new Duel();
        stolen.hit(null, MAX * .7F);
        stolen.hit(ANA, MAX * .2F);
        assertFalse(stolen.taming.yielding());
        // A helper may chip in as long as the challenger does most of it.
        Duel helped = new Duel();
        helped.hit(BRUNO, MAX * .25F);
        helped.hit(ANA, MAX * .6F);
        assertTrue(helped.taming.yielding());
        assertEquals(ANA, helped.taming.challenger());
    }

    @Test void anotherPlayerCannotTakeOverARoundAlreadyWon() {
        Duel d = new Duel();
        d.beatDown(ANA);
        d.untilWaiting();
        d.taming.offer(ANA, true, 2);
        d.run(400, true);
        assertEquals(1, d.taming.rounds());
        // Bruno does the second round alone: Ana's round is gone, and what he earns is his own first one.
        d.beatDown(BRUNO);
        assertTrue(d.taming.yielding());
        assertEquals(BRUNO, d.taming.challenger());
        assertEquals(0, d.taming.rounds());
        d.untilWaiting();
        assertEquals(Refusal.NOT_CHALLENGER, d.taming.offer(ANA, true, 2));
        assertNull(d.taming.offer(BRUNO, true, 2));
        assertEquals(Event.RESUMED, d.run(400, true));
        assertEquals(1, d.taming.rounds());
        // And a last blow alone steals nothing: Ana wears it down again, Bruno only finishes it.
        Duel stolen = new Duel();
        stolen.beatDown(ANA);
        stolen.untilWaiting();
        stolen.taming.offer(ANA, true, 2);
        stolen.run(400, true);
        while (stolen.health > KrandalTaming.threshold(MAX) + 25) stolen.hit(ANA, 20);
        stolen.hit(BRUNO, 30);
        stolen.hit(BRUNO, 5);
        assertFalse(stolen.taming.yielding() && BRUNO.equals(stolen.taming.challenger()));
    }

    @Test void leavingDyingOrStallingLosesEveryRound() {
        // Not fed in time.
        Duel slow = new Duel();
        slow.beatDown(ANA);
        slow.untilWaiting();
        assertEquals(Event.ABANDONED, slow.run(SUBMIT_WINDOW + 100, true));
        assertFalse(slow.taming.duelling());
        // Walks away while it waits.
        Duel gone = new Duel();
        gone.beatDown(ANA);
        gone.untilWaiting();
        assertEquals(Event.ABANDONED, gone.run(100, false));
        // Wins a round, then leaves it alone.
        Duel idle = new Duel();
        idle.beatDown(ANA);
        idle.untilWaiting();
        idle.taming.offer(ANA, true, 2);
        idle.run(400, true);
        assertEquals(1, idle.taming.rounds());
        assertEquals(Event.ABANDONED, idle.run(DUEL_MEMORY + 10, true));
        assertEquals(0, idle.taming.rounds());
        // Keeping at it keeps the duel alive.
        Duel busy = new Duel();
        busy.beatDown(ANA);
        busy.untilWaiting();
        busy.taming.offer(ANA, true, 2);
        busy.run(400, true);
        for (int i = 0; i < 4; i++) {
            busy.hit(ANA, 1);
            assertEquals(Event.NOTHING, busy.run(DUEL_MEMORY - 10, true));
        }
        assertEquals(1, busy.taming.rounds());
    }

    @Test void theDuelSurvivesSavingWithoutGivingAnythingAway() {
        Duel d = new Duel();
        d.beatDown(ANA);
        d.untilWaiting();
        KrandalTaming waiting = new KrandalTaming();
        waiting.load(d.taming.save());
        assertTrue(waiting.waiting());
        assertEquals(ANA, waiting.challenger());
        assertEquals(Refusal.NOT_CHALLENGER, waiting.offer(BRUNO, true, 2));
        d.taming.offer(ANA, true, 2);
        d.run(400, true);
        KrandalTaming between = new KrandalTaming();
        between.load(d.taming.save());
        assertEquals(1, between.rounds());
        assertFalse(between.yielding());
        assertEquals(ANA, between.challenger());
        // A wild one saves nothing.
        KrandalTaming wild = new KrandalTaming();
        wild.load(new KrandalTaming().save());
        assertFalse(wild.duelling());
    }
}
