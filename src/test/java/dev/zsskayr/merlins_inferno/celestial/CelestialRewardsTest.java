package dev.zsskayr.merlins_inferno.celestial;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.celestial.CelestialRewards.Ground;

/** A fallen Celestial's rewards: only for valid defeats, always recoverable, never duplicated. */
class CelestialRewardsTest {
    static final UUID ALICE = UUID.nameUUIDFromBytes("alice".getBytes());
    static final UUID BOB = UUID.nameUUIDFromBytes("bob".getBytes());
    static final UUID CAROL = UUID.nameUUIDFromBytes("carol".getBytes());
    static final List<String> MIKHAEL_DROPS = List.of("halo_of_the_unanswered", "broken_trumpet", "celestial_key_fragment");

    // --- valid and invalid deaths ---

    @Test
    void onlyADeathAPlayerHadAHandInEarnsRewards() {
        assertTrue(CelestialRewards.earned(true, true, true), "the world's hunter, struck by a player");
        assertFalse(CelestialRewards.earned(false, true, true), "/kill, the void, lava alone: nothing");
        assertFalse(CelestialRewards.earned(true, true, false), "a stray hunter the pursuit no longer tracks: nothing");
        assertTrue(CelestialRewards.earned(true, false, false), "a spawn-egg angel a player fought");
        assertFalse(CelestialRewards.earned(false, false, false), "a spawn-egg angel nobody fought");
    }

    @Test
    void anInvalidDeathSendsTheEncounterBackToPendingWithoutProgress() {
        PursuitSettings s = PursuitSettings.DEFAULTS;
        CelestialPursuit p = new CelestialPursuit();
        p.addSins(ALICE, s.sinThreshold(), 0, s);
        for (int day = 1; day <= 3; day++) {
            p.evaluateDay(day, 0.999, 0, s);
        }
        p.evaluateDay(4, 0.0, 0, s);
        UUID mikhael = UUID.randomUUID();
        p.onDefeated(CelestialStage.GEVRIEL);
        p.evaluateDay(5, 0.0, 0, s);
        p.beginHunt(mikhael, ALICE, 100);
        double chance = p.currentChance(s);

        boolean valid = CelestialRewards.earned(false, true, p.isHunter(mikhael));
        assertFalse(valid);
        // what the handler does with an invalid death of the current hunter
        assertTrue(p.interruptHunt(200, s.retryCooldownTicks()));
        assertTrue(p.pending(), "the encounter is pending again");
        assertEquals(CelestialStage.MIKHAEL, p.stage(), "no progress");
        assertFalse(p.mikhaelDefeated());
        assertEquals(chance, p.currentChance(s), 1e-9, "and no reset of the chance");
    }

    // --- where the rewards may land ---

    /** A column from {@code minY} up, given as the blocks at each y; anything above is air. */
    static IntFunction<Ground> column(int minY, Ground... fromBottom) {
        Map<Integer, Ground> blocks = new HashMap<>();
        for (int i = 0; i < fromBottom.length; i++) {
            blocks.put(minY + i, fromBottom[i]);
        }
        return y -> blocks.getOrDefault(y, Ground.AIR);
    }

    @Test
    void lootLandsOnTheFirstSolidBlockBelow() {
        IntFunction<Ground> ground = column(60, Ground.SOLID); // floor at 60
        assertEquals(OptionalInt.of(61), CelestialRewards.landingY(ground, 61, -64), "died standing on it");
        assertEquals(OptionalInt.of(61), CelestialRewards.landingY(ground, 80, -64), "died in the air above it");
    }

    @Test
    void aSolidBlockAtTheFeetHoldsTheLoot() {
        IntFunction<Ground> snow = y -> y == 70 ? Ground.SOLID : Ground.AIR;
        assertEquals(OptionalInt.of(71), CelestialRewards.landingY(snow, 70, -64));
    }

    @Test
    void theVoidIsNeverASafePlace() {
        IntFunction<Ground> nothing = y -> Ground.AIR;
        assertTrue(CelestialRewards.landingY(nothing, 0, -64).isEmpty(), "an End void: nothing below");
        assertTrue(CelestialRewards.landingY(nothing, -60, -64).isEmpty(), "falls out of the world");
    }

    @Test
    void fluidsAreNotSafe() {
        IntFunction<Ground> lavaLake = y -> y == 30 ? Ground.FLUID : y < 30 ? Ground.SOLID : Ground.AIR;
        assertTrue(CelestialRewards.landingY(lavaLake, 40, -64).isEmpty());
        IntFunction<Ground> diedInLava = y -> y <= 40 ? Ground.FLUID : Ground.AIR;
        assertTrue(CelestialRewards.landingY(diedInLava, 40, -64).isEmpty());
    }

    @Test
    void groundTooFarBelowIsOutOfReach() {
        IntFunction<Ground> deepPit = y -> y <= 0 ? Ground.SOLID : Ground.AIR;
        assertEquals(OptionalInt.of(1), CelestialRewards.landingY(deepPit, 1 + CelestialRewards.MAX_FALL - 1, -64));
        assertTrue(CelestialRewards.landingY(deepPit, 1 + CelestialRewards.MAX_FALL + 5, -64).isEmpty());
    }

    // --- custody ---

    @Test
    void custodyHandsTheParcelOverOnceAndWhole() {
        RewardEscrow<String> escrow = new RewardEscrow<>();
        assertTrue(escrow.deposit(MIKHAEL_DROPS, Set.of(ALICE, BOB)));
        assertFalse(escrow.canClaim(CAROL));
        assertTrue(escrow.claim(CAROL).isEmpty(), "someone who never fought it gets nothing");
        assertEquals(MIKHAEL_DROPS, escrow.claim(BOB).orElseThrow(), "the trumpet and the key fragment are never lost");
        assertTrue(escrow.claim(ALICE).isEmpty(), "the other fighter cannot claim it again: no duplicates");
        assertTrue(escrow.claim(BOB).isEmpty());
        assertTrue(escrow.isEmpty());
    }

    @Test
    void custodyRefusesEmptyOrUnclaimableParcels() {
        RewardEscrow<String> escrow = new RewardEscrow<>();
        assertFalse(escrow.deposit(List.of(), Set.of(ALICE)));
        assertFalse(escrow.deposit(MIKHAEL_DROPS, Set.of()));
        assertTrue(escrow.isEmpty());
    }

    @Test
    void parcelsAreHandedInTheOrderTheyFell() {
        RewardEscrow<String> escrow = new RewardEscrow<>();
        escrow.deposit(List.of("halo_of_the_messenger"), Set.of(ALICE));
        escrow.deposit(MIKHAEL_DROPS, Set.of(ALICE));
        assertEquals(List.of("halo_of_the_messenger"), escrow.claim(ALICE).orElseThrow());
        List<String> second = escrow.claim(ALICE).orElseThrow();
        escrow.restore(second, Set.of(ALICE)); // could not take it after all
        assertEquals(1, escrow.size());
        assertEquals(MIKHAEL_DROPS, escrow.claim(ALICE).orElseThrow());
    }

    @Test
    void custodySurvivesARestart() {
        RewardEscrow<String> escrow = new RewardEscrow<>();
        escrow.deposit(MIKHAEL_DROPS, Set.of(ALICE, BOB));
        Codec<RewardEscrow<String>> codec = RewardEscrow.codec(Codec.STRING);
        RewardEscrow<String> loaded = codec.parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, escrow).getOrThrow()).getOrThrow();
        assertEquals(1, loaded.size());
        assertTrue(loaded.canClaim(ALICE));
        assertEquals(MIKHAEL_DROPS, loaded.claim(BOB).orElseThrow());
        assertTrue(loaded.claim(ALICE).isEmpty());
    }
}
