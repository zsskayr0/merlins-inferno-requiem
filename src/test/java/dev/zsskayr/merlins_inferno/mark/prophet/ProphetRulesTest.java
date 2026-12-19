package dev.zsskayr.merlins_inferno.mark.prophet;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The Mark of the Prophet's rules (Fervor, Echo, Silence, Smite), without the game. */
class ProphetRulesTest {
    static final ProphetSettings S = ProphetSettings.DEFAULTS;
    static final UUID FOE = UUID.nameUUIDFromBytes("foe".getBytes());
    static final UUID FOE_2 = UUID.nameUUIDFromBytes("foe2".getBytes());
    static final UUID ALICE = UUID.nameUUIDFromBytes("alice".getBytes());
    static final UUID BOB = UUID.nameUUIDFromBytes("bob".getBytes());

    // --- Fervor ---

    @Test
    void contactClimbsToTheRelicsCeilingAndNoFurther() {
        Fervor f = new Fervor(0, 0, 0L);
        for (long t = 0; t <= 20 * 400; t += 20) {
            f.tickOutOfCombat(t, Fervor.Relic.RAW, S);
        }
        assertEquals(2, f.level(), "Raw in the off hand sustains II");
        Fervor refined = new Fervor(0, 0, 0L);
        for (long t = 0; t <= 20 * 400; t += 20) {
            refined.tickOutOfCombat(t, Fervor.Relic.REFINED, S);
        }
        assertEquals(3, refined.level(), "Refined sustains III, never IV out of combat");
    }

    @Test
    void contactTakesItsTime() {
        Fervor f = new Fervor(0, 0, 0L);
        f.tickOutOfCombat(1000, Fervor.Relic.INVENTORY, S);
        f.tickOutOfCombat(1000 + 399, Fervor.Relic.INVENTORY, S);
        assertEquals(0, f.level());
        f.tickOutOfCombat(1000 + 400, Fervor.Relic.INVENTORY, S);
        assertEquals(1, f.level());
    }

    @Test
    void aboveTheCeilingItDecaysSlowly() {
        Fervor f = new Fervor(5, 0, 0L);
        f.tickOutOfCombat(100, Fervor.Relic.REFINED, S);
        f.tickOutOfCombat(100 + 1199, Fervor.Relic.REFINED, S);
        assertEquals(5, f.level());
        f.tickOutOfCombat(100 + 1200, Fervor.Relic.REFINED, S);
        assertEquals(4, f.level());
        f.tickOutOfCombat(100 + 2400, Fervor.Relic.REFINED, S);
        assertEquals(3, f.level());
        f.tickOutOfCombat(100 + 9999, Fervor.Relic.REFINED, S);
        assertEquals(3, f.level(), "decay stops at the ceiling");
    }

    @Test
    void embersMakeLevelsUpToTheTop() {
        Fervor f = new Fervor(3, 0, 0L);
        f.addEmbers(2, S);
        f.addEmbers(2, S);
        assertEquals(4, f.level());
        assertEquals(0, f.embers());
        f.addEmbers(100, S);
        assertEquals(5, f.level());
        assertTrue(f.embers() < S.embersPerLevel(), "no hoard of embers at the top");
    }

    @Test
    void spendingNeedsEnough() {
        Fervor f = new Fervor(0, 3, 0L);
        assertFalse(f.spend(1));
        f.add(2, S);
        assertTrue(f.spend(1));
        assertEquals(1, f.level());
        f.quench();
        assertEquals(0, f.level());
        assertEquals(0, f.embers());
    }

    // --- Echo and consecration ---

    @Test
    void echoRemembersOnlyTheWindowAndOnlyItsBearer() {
        EchoLedger ledger = new EchoLedger();
        ledger.record(FOE, ALICE, 0, 10);
        ledger.record(FOE, ALICE, 50, 5);
        ledger.record(FOE, BOB, 50, 7);
        assertEquals(15, ledger.echo(FOE, ALICE, 60, S), 1e-9);
        assertEquals(5, ledger.echo(FOE, ALICE, 81, S), 1e-9, "the first hit left the window");
        assertEquals(7, ledger.echo(FOE, BOB, 81, S), 1e-9);
    }

    @Test
    void aSmiteSpendsTheSharedEchoAndEndsEveryConsecration() {
        EchoLedger ledger = new EchoLedger();
        ledger.record(FOE, ALICE, 0, 10);
        ledger.record(FOE, BOB, 0, 7);
        assertEquals(17, ledger.sharedEcho(FOE, 1, S), 1e-9, "the Prophets' Echoes add up");
        assertEquals(EchoLedger.Raise.FRESH, ledger.raise(FOE, ALICE, 0, false, S));
        assertEquals(EchoLedger.Raise.FRESH, ledger.raise(FOE, BOB, 0, true, S), "Bob's first is fresh for Bob");
        ledger.detonated(FOE);
        assertEquals(0, ledger.sharedEcho(FOE, 1, S), 1e-9, "spent, everyone's");
        assertEquals(EchoLedger.Raise.FRESH, ledger.raise(FOE, ALICE, 2, true, S), "a detonated foe gives embers again");
        assertEquals(EchoLedger.Raise.FRESH, ledger.raise(FOE, BOB, 2, true, S));
    }

    @Test
    void raisesAreRateLimitedAndALapseRenewsNoEmbers() {
        EchoLedger ledger = new EchoLedger();
        assertEquals(EchoLedger.Raise.FRESH, ledger.raise(FOE, ALICE, 0, false, S));
        assertEquals(EchoLedger.Raise.TOO_SOON, ledger.raise(FOE, ALICE, 10, true, S));
        assertEquals(EchoLedger.Raise.DEEPER, ledger.raise(FOE, ALICE, 20, true, S));
        assertEquals(EchoLedger.Raise.RENEWED, ledger.raise(FOE, ALICE, 40, false, S), "cured by milk: no embers");
        assertEquals(EchoLedger.Raise.RENEWED, ledger.raise(FOE, ALICE, 40 + 121, true, S), "lapsed: no embers");
        assertEquals(EchoLedger.Raise.FRESH, ledger.raise(FOE_2, ALICE, 200, false, S), "another foe still gives them");
    }

    @Test
    void aCagedFoeGivesEmbersOnlyOncePerRenewal() {
        EchoLedger ledger = new EchoLedger();
        int fresh = 0;
        // Hit, let it lapse, hit again, for ten minutes.
        for (long t = 0; t < 12_000; t += S.consecrationTicks() + 1) {
            ledger.prune(t, S);
            if (ledger.raise(FOE, ALICE, t, false, S) == EchoLedger.Raise.FRESH) {
                fresh++;
            }
        }
        assertEquals(2, fresh, "one per emberRenewTicks, the pruning notwithstanding");
    }

    @Test
    void aProphetWithNoStakeCannotDetonateAFoeOthersHold() {
        EchoLedger ledger = new EchoLedger();
        assertTrue(ledger.mayDetonate(FOE, ALICE, 0, S), "Sanctified by a blade or a geode: anyone's");
        ledger.record(FOE, BOB, 0, 30);
        ledger.raise(FOE, BOB, 0, false, S);
        assertFalse(ledger.mayDetonate(FOE, ALICE, 10, S), "Bob's work");
        assertTrue(ledger.mayDetonate(FOE, BOB, 10, S));
        ledger.record(FOE, ALICE, 20, 1);
        assertTrue(ledger.mayDetonate(FOE, ALICE, 30, S), "one blow is a stake");
        assertTrue(ledger.mayDetonate(FOE, ALICE, 400, S), "Bob's stake lapsed");
    }

    @Test
    void prunedLedgerForgetsTheStale() {
        EchoLedger ledger = new EchoLedger();
        ledger.record(FOE, ALICE, 0, 3);
        ledger.raise(FOE, ALICE, 0, false, S);
        ledger.prune(10_000, S);
        assertTrue(ledger.isEmpty());
    }

    // --- Silence ---

    @Test
    void silenceGrowsWithRepetitionUpToItsMax() {
        Silence s = new Silence(0, Silence.NEVER, 0);
        assertEquals(6000, s.transgress(0, S));
        assertEquals(12000, s.transgress(1000, S));
        assertEquals(18000, s.transgress(2000, S));
        assertEquals(24000, s.transgress(3000, S));
        assertEquals(24000, s.transgress(4000, S), "capped");
        assertEquals(6000, new Silence(0, 0, 5).transgress(72001, S), "the streak lapses");
    }

    @Test
    void silenceCountsDownAndNeverBelowZero() {
        Silence s = new Silence(0, Silence.NEVER, 0);
        s.transgress(0, S);
        s.tickDown(5990);
        assertTrue(s.active());
        s.tickDown(20);
        assertFalse(s.active());
        assertEquals(0, s.remainingTicks());
    }

    @Test
    void aLighterTransgressionNeverShortensALongerSilence() {
        Silence s = new Silence(20000, 0, 3);
        s.transgress(80000, S);
        assertEquals(20000, s.remainingTicks());
    }

    // --- Smite ---

    @Test
    void smiteDamageFollowsEchoAndLevel() {
        assertEquals(4 * 0.40, SmiteMath.baseDamage(0, 1, 1, S), 1e-9, "floor");
        assertEquals(30 * 0.70, SmiteMath.baseDamage(30, 3, 1, S), 1e-9);
        assertEquals(120 * 0.70, SmiteMath.baseDamage(500, 3, 1, S), 1e-9, "cap, Circle 1");
        assertEquals(240 * 0.70, SmiteMath.baseDamage(500, 3, 2, S), 1e-9, "cap, Circle 2");
        assertEquals(360 * 0.70, SmiteMath.baseDamage(500, 3, 3, S), 1e-9, "cap, Circle 3");
        assertEquals(3, SmiteMath.countedLevel(4, S), "external V counts as III");
        assertEquals(30 * 0.70 * 1.5, SmiteMath.forTarget(SmiteMath.baseDamage(30, 3, 1, S), true, S), 1e-9);
        assertEquals(30 * 0.70 * 0.5 * 1.5, SmiteMath.leap(SmiteMath.baseDamage(30, 3, 1, S), true, S), 1e-9);
    }

    @Test
    void piercingAndLeapingReadTheFervorBeforePaying() {
        assertFalse(SmiteMath.pierces(3, S));
        assertTrue(SmiteMath.pierces(4, S));
        assertFalse(SmiteMath.leaps(4, false, S));
        assertTrue(SmiteMath.leaps(5, false, S));
        assertTrue(SmiteMath.leaps(1, true, S), "a demon always draws the leap");
    }

    // --- Feuds (Silence of El) ---

    static final UUID CULTIST_A = UUID.nameUUIDFromBytes("a".getBytes());
    static final UUID CULTIST_B = UUID.nameUUIDFromBytes("b".getBytes());

    @Test
    void strikingFirstAndKillingTheRetaliatorTransgresses() {
        Feuds f = new Feuds();
        f.act(CULTIST_A, ALICE, Feuds.Side.BEARER, 0, S);
        f.act(CULTIST_A, ALICE, Feuds.Side.FOLLOWER, 20, S); // it answers
        f.act(CULTIST_A, ALICE, Feuds.Side.FOLLOWER, 300, S);
        assertTrue(f.transgresses(CULTIST_A, ALICE, 320, true, S), "baiting a retaliation is no defence");
    }

    @Test
    void waitingOutTheMemoryWhileItStillFightsDoesNotHelp() {
        Feuds f = new Feuds();
        f.act(CULTIST_A, ALICE, Feuds.Side.BEARER, 0, S);
        for (long t = 100; t <= 6000; t += 100) {
            f.act(CULTIST_A, ALICE, Feuds.Side.FOLLOWER, t, S); // a long fight: the feud never lapses
        }
        assertTrue(f.transgresses(CULTIST_A, ALICE, 6000, true, S));
    }

    @Test
    void killingTheOneWhoStruckFirstIsDefence() {
        Feuds f = new Feuds();
        f.act(CULTIST_A, ALICE, Feuds.Side.FOLLOWER, 0, S);
        f.act(CULTIST_A, ALICE, Feuds.Side.BEARER, 10, S);
        assertFalse(f.transgresses(CULTIST_A, ALICE, 30, true, S));
        assertFalse(f.isAggressor(ALICE, 30), "defending does not make an aggressor");
    }

    @Test
    void brethrenAnsweringTheBearersAggressionCountAsProvoked() {
        Feuds f = new Feuds();
        f.act(CULTIST_A, ALICE, Feuds.Side.BEARER, 0, S);
        f.act(CULTIST_B, ALICE, Feuds.Side.FOLLOWER, 40, S); // called to arms by A
        assertTrue(f.transgresses(CULTIST_B, ALICE, 60, true, S));
        assertFalse(f.transgresses(CULTIST_B, BOB, 60, true, S), "another Prophet is not answerable for Alice");
    }

    @Test
    void brethrenOfAnAggressorWhoStartedItStillDefendLegitimately() {
        Feuds f = new Feuds();
        f.act(CULTIST_A, ALICE, Feuds.Side.FOLLOWER, 0, S);
        f.act(CULTIST_B, ALICE, Feuds.Side.FOLLOWER, 40, S);
        assertFalse(f.transgresses(CULTIST_B, ALICE, 60, true, S));
    }

    @Test
    void anUnprovokedKillWithNoFeudTransgressesUnlessHunted() {
        Feuds f = new Feuds();
        assertTrue(f.transgresses(CULTIST_A, ALICE, 0, false, S));
        assertFalse(f.transgresses(CULTIST_A, ALICE, 0, true, S), "it was hunting the bearer");
        f.markAggressor(ALICE, 0, S);
        assertTrue(f.transgresses(CULTIST_B, ALICE, 100, true, S), "hunting an aggressor is their right");
        assertFalse(f.isAggressor(ALICE, 100 + S.feudMemoryTicks()), "and it passes");
    }

    @Test
    void aLapsedFeudIsForgottenAndPruned() {
        Feuds f = new Feuds();
        f.act(CULTIST_A, ALICE, Feuds.Side.BEARER, 0, S);
        long later = S.feudMemoryTicks() + 1;
        f.act(CULTIST_A, ALICE, Feuds.Side.FOLLOWER, later + 100, S); // a new feud, long after
        assertFalse(f.transgresses(CULTIST_A, ALICE, later + 120, true, S));
        f.prune(later * 10, S);
        assertTrue(f.isEmpty());
    }

    // --- Aegis ---

    @Test
    void theAegisHalvesAHeavyBlowForOneFervor() {
        // 30% of 20 HP at Fervor 3.
        assertTrue(Aegis.shields(6.0F, 20.0F, 3, false, 100, 0, S));
        assertEquals(3.0F, Aegis.reduce(6.0F, S), 1e-6);
        assertFalse(Aegis.shields(5.0F, 20.0F, 3, false, 100, 0, S), "25% exactly is not more than 25%");
        assertFalse(Aegis.shields(6.0F, 20.0F, 0, false, 100, 0, S), "no Fervor to pay");
        assertFalse(Aegis.shields(6.0F, 20.0F, 3, false, 100, 105, S), "blows landing together: one Aegis");
    }

    @Test
    void theAegisFailsInSilenceAndNeverSavesFromDeath() {
        assertFalse(Aegis.shields(6.0F, 20.0F, 3, true, 100, 0, S), "El is silent");
        // 50 damage on 20 HP: halved, it still kills - the Aegis does not stop at 1 HP.
        assertTrue(Aegis.shields(50.0F, 20.0F, 1, false, 0, 0, S));
        assertTrue(Aegis.reduce(50.0F, S) >= 20.0F);
    }

    // --- Rebuke ---

    @Test
    void theRebukeHoldsPerLevelSendsTheUnholyFleeingAndOnlyInterruptsBosses() {
        assertEquals(Rebuke.Response.HOLD, Rebuke.response(false, false, false));
        assertEquals(Rebuke.Response.FLEE, Rebuke.response(false, true, true));
        assertEquals(Rebuke.Response.HOLD, Rebuke.response(false, true, false), "an undead that cannot walk away is held");
        assertEquals(Rebuke.Response.INTERRUPT, Rebuke.response(true, true, true), "a boss is only interrupted");
        assertEquals(60, Rebuke.ticks(Rebuke.Response.HOLD, 3, S));
        assertEquals(20, Rebuke.ticks(Rebuke.Response.FLEE, 1, S));
        assertEquals(8, Rebuke.ticks(Rebuke.Response.INTERRUPT, 3, S));
    }

    @Test
    void aRebukeEndsTheConsecrationButSpendsNoEcho() {
        EchoLedger ledger = new EchoLedger();
        ledger.record(FOE, ALICE, 0, 12);
        assertEquals(EchoLedger.Raise.FRESH, ledger.raise(FOE, ALICE, 0, false, S));
        ledger.rebuked(FOE);
        assertEquals(12, ledger.sharedEcho(FOE, 1, S), 1e-9, "no light fell");
        assertEquals(EchoLedger.Raise.FRESH, ledger.raise(FOE, ALICE, 30, true, S), "its consecration is over");
    }

    @Test
    void rebukingTheUnprovokedTransgressesRebukingTheAttackerDoesNot() {
        Feuds f = new Feuds();
        f.act(CULTIST_A, ALICE, Feuds.Side.BEARER, 0, S); // the Rebuke, unprovoked
        assertTrue(f.transgresses(CULTIST_A, ALICE, 0, false, S));
        Feuds g = new Feuds();
        g.act(CULTIST_B, ALICE, Feuds.Side.FOLLOWER, 0, S); // it struck first
        g.act(CULTIST_B, ALICE, Feuds.Side.BEARER, 10, S); // the Rebuke
        assertFalse(g.transgresses(CULTIST_B, ALICE, 10, true, S));
    }
}
