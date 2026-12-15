package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Experience;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Intent;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Motion;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HydeGameplayTest {
    private static final Intent PRESS = new Intent(1, 0, 0, true, false, false, true, true);
    private static final Motion CRUISE = new Motion(0, 0, .7, 0, HydeMovementState.SPRINT, false, 0);

    private static double curve(boolean drift, float yaw, double grip) {
        var m = CRUISE;
        double advance = 0;
        for (int t = 0; t < 35; t++) {
            var next = HydeLocomotion.step(m, new Intent(1, 0, yaw, true, drift, false, false, false), true, grip, 1);
            // Ordinary steering can regain speed under throttle. Only a skid must dissipate it.
            double limit = drift ? Math.hypot(m.x(), m.z()) : HydeLocomotion.SPRINT_SPEED;
            assertTrue(Math.hypot(next.x(), next.z()) <= limit + 1e-7);
            advance += next.z();
            if (next.z() < .0001) {
                assertTrue(Math.abs(next.x()) > .5);
                return advance;
            }
            m = next;
        }
        throw new AssertionError("Never finished the turn");
    }

    @Test void driftSavesSpaceInEitherDirectionWithoutBoostOrStalling() {
        for (double grip : new double[]{.5, .75, 1, 1.1}) {
            double drift = curve(true, 90, grip);
            assertTrue(drift < curve(false, 90, grip) * .85);
            assertEquals(drift, curve(true, -90, grip), 1e-6);
        }
    }

    @Test void holdingDriftStraightDoesNotFakeARightTurn() {
        var m = HydeLocomotion.step(CRUISE, new Intent(1, 0, 0, true, true, false, false, false), true, 1, 1);
        assertEquals(HydeMovementState.RUN, m.state());
    }

    @Test void burstCoalescesShortActionsAndUsesLastDirection() {
        var b = new HydeInputBuffer();
        b.offer(Intent.idle(0), 0, 5);
        b.offer(PRESS, 32, 5);
        b.offer(Intent.idle(45), 0, 5);
        var sample = b.poll(6, 0, true, false);
        assertEquals(Jump.SHORT, sample.launch());
        assertTrue(sample.intent().jump() && sample.intent().toggleGlide() && sample.bite());
        assertEquals(45, sample.intent().yaw());
        assertFalse(b.poll(6, 0, true, false).intent().jump());
    }

    @Test void releaseGivesAHeightForHowLongItWasHeldAndNeverAutoRepeats() {
        float previous = -1;
        for (int ticks : new int[]{1, 4, 8, 12, 16, 20}) {
            var b = new HydeInputBuffer();
            for (int t = 0; t < ticks; t++) {
                b.offer(PRESS, 24, t);
                assertEquals(Jump.NONE, b.poll(t, 0, true, false).launch());
            }
            b.offer(Intent.idle(0), 0, ticks);
            var launch = b.poll(ticks, 0, true, false).launch();
            assertEquals(Jump.forTicks(ticks), launch);
            assertTrue(launch.charge() > previous);
            previous = launch.charge();
            assertEquals(Jump.NONE, b.poll(ticks + 1, 0, true, false).launch());
        }
    }

    @Test void leavingGroundOrOpeningMenuOrLosingPacketsCancelsPreparation() {
        for (int mode = 0; mode < 3; mode++) {
            var b = new HydeInputBuffer();
            b.offer(PRESS, 24, 0);
            b.poll(0, 0, true, false);
            if (mode == 0) b.poll(HydeInputBuffer.COYOTE_TICKS + 1, 0, false, false); // past the grace a ledge gives
            if (mode == 1) b.offer(Intent.idle(0), HydeInputBuffer.CANCEL, 1);
            int time = mode == 2 ? 13 : mode == 0 ? HydeInputBuffer.COYOTE_TICKS + 2 : 2;
            b.offer(Intent.idle(0), 0, time);
            assertEquals(Jump.NONE, b.poll(time, 0, true, false).launch());
        }
    }

    @Test void freeLookLocksTheMountHeadingWhileStationaryOrWhileButtonHeld() {
        var b = new HydeInputBuffer();
        b.offer(Intent.idle(120), 0, 0);
        assertEquals(35, b.poll(0, 35, true, true).intent().yaw());
        var run = new Intent(1, 0, 150, true, false, false, false, false);
        b.offer(run, HydeInputBuffer.FREE_LOOK, 1);
        var locked = b.poll(1, 35, true, false).intent();
        assertEquals(35, locked.yaw());
        assertTrue(locked.sprint() && locked.forward() == 1);
        b.offer(run, 0, 2);
        assertEquals(150, b.poll(2, 35, true, false).intent().yaw());
    }

    @Test void staleInputBrakesWithoutManufacturingAnotherPress() {
        var b = new HydeInputBuffer();
        b.offer(PRESS, 64, 1);
        assertTrue(b.poll(1, 0, true, false).charge());
        assertTrue(b.poll(12, 0, true, false).intent().brake());
        b.offer(PRESS, 64, 14);
        assertFalse(b.poll(14, 0, true, false).charge());
        b.clear();
        b.offer(PRESS, 64, 14);
        assertTrue(b.poll(14, 0, true, false).charge());
    }

    @Test void bogusFlagsNonFiniteAndFloodCannotQueueFutureActions() {
        var b = new HydeInputBuffer();
        b.offer(PRESS, 512, 0);
        b.offer(Intent.idle(Float.NaN), 0, 0);
        assertFalse(b.fresh(0));
        for (int i = 0; i < 8; i++) b.offer(Intent.idle(0), 0, 0);
        for (int i = 0; i < 1000; i++) b.offer(PRESS, 64, 0);
        assertFalse(b.poll(1, 0, true, false).charge());
        assertFalse(b.poll(2, 0, true, false).intent().jump());
    }

    @Test void recoveryWorksAtATrotAndCannotBeSkippedByReloading() {
        var effort = new HydeEffort();
        for (int t = 0; t < HydeEffort.CAPACITY / 2 - 100; t++) effort.tick(true, .7, true, false, false);
        assertFalse(effort.tired());
        for (int i = 0; i < 110; i++) effort.tick(true, .7, true, false, false);
        var loaded = new HydeEffort();
        loaded.load(effort.save());
        assertTrue(loaded.tired());
        assertFalse(loaded.spend(loaded.tuning().jumpCost()));
        for (int t = 0; t < 100; t++) loaded.tick(false, .2, false, false, false);
        assertEquals(0, loaded.reserve());
        for (int t = 0; t < 60; t++) loaded.tick(true, .23, false, false, false);
        assertTrue(loaded.tired() && loaded.reserve() > 0);
        for (int t = 0; t < 15; t++) loaded.tick(true, .23, false, false, false);
        assertTrue(loaded.spend(loaded.chargeCost()));
    }

    @Test void legacyAndCorruptEffortDataStayBounded() {
        var energy = new HydeEffort();
        var tag = new CompoundTag();
        energy.load(tag);
        assertEquals(HydeEffort.CAPACITY, energy.reserve());
        tag.putInt("Reserve", -100);
        tag.putInt("Fatigue", Integer.MAX_VALUE);
        energy.load(tag);
        assertTrue(energy.tired() && energy.reserve() == 0);
        for (int i = 0; i < HydeEffort.CAPACITY / 10 + 50; i++) energy.tick(true, 0, false, false, false);
        assertFalse(energy.tired());
        assertEquals(HydeEffort.CAPACITY, energy.reserve());
    }

    @Test void everyTraitKeepsEveryEffortAffordableAndRoundTrips() {
        for (var trait : dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits.all()) {
            var tuning = new HydeTuning(dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet.of(java.util.List.of(trait)));
            var energy = new HydeEffort();
            energy.initialize(tuning);
            var restored = new HydeEffort();
            restored.initialize(tuning);
            restored.load(energy.save());
            assertEquals(energy.reserve(), restored.reserve());
            assertTrue(restored.spend(tuning.jumpCost()));
            assertTrue(restored.spend(tuning.chargeCost()));
        }
    }

    @Test void hardLandingStillHasVisualWeightWithFallImmunity() {
        var m = new HydeMotion();
        for (int i = 0; i < 6; i++) m.tick(HydeMovementState.GLIDE, .2F, 0, -1.4, 0, true, 0);
        m.tick(HydeMovementState.LANDING, .2F, 0, 0, 0, true, 0);
        assertEquals("landing_heavy", m.clip());
    }

    @Test void chargeRequiresAlignedMomentumAndCannotResetByCancelling() {
        var attack = new HydeAttack();
        var effort = new HydeEffort();
        assertTrue(attack.startCharge(effort));
        int lit = effort.reserve();
        assertTrue(attack.startCharge(effort));
        assertEquals(lit, effort.reserve());
        effort.burn();
        assertEquals(lit - HydeEffort.CHARGE_BURN, effort.reserve());
        var next = HydeLocomotion.charge(CRUISE, 150, 1.1, 1);
        assertTrue(next.yaw() < 10 && next.z() > .7);
        assertTrue(HydeAttack.damage(20) < 20);
        attack.cancel();
        var data = new CompoundTag();
        attack.save(data);
        var loaded = new HydeAttack();
        loaded.load(data);
        assertFalse(loaded.startBite(effort));
        assertFalse(loaded.charging());
    }

    @Test void biteHasOneStrikeAfterWindup() {
        var attack = new HydeAttack();
        assertTrue(attack.startBite(new HydeEffort()));
        int hits = 0;
        for (int i = 0; i < 80; i++) if (attack.advance()) {
            assertTrue(i >= 4 && attack.biting());
            hits++;
        }
        assertEquals(1, hits);
    }

    @Test void challengesAreExclusiveAndTimeLimitedForAllTemperaments() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        for (var temper : dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality.values()) {
            var resolve = new HydeResolve();
            assertFalse(resolve.begin(a, false, temper));
            assertTrue(resolve.begin(a, true, temper));
            assertFalse(resolve.begin(b, true, temper));
            assertFalse(resolve.evade(b));
            for (int i = 0; i < temper.tamingDodges; i++) assertTrue(resolve.evade(a));
            assertTrue(resolve.canAccept(a));
            assertFalse(resolve.canAccept(b));
            for (int i = 0; i < 161; i++) resolve.tick(true);
            assertFalse(resolve.canAccept(a));
            assertTrue(resolve.begin(b, true, temper));
            resolve.tick(false);
            assertFalse(resolve.active());
        }
    }

    @Test void careCannotReplaceVariedExperiencesAndProgressSurvivesReload() {
        var bond = new CreatureBond();
        bond.begin(UUID.randomUUID());
        for (int i = 0; i < 1000; i++) assertFalse(bond.share(Experience.CARE));
        var restored = new CreatureBond();
        restored.load(bond.save());
        assertTrue(restored.share(Experience.EXPLORE));
        for (int i = 0; i < 3; i++) {
            restored.share(Experience.TRAIN);
            restored.share(Experience.EXPLORE);
            if (i > 0) restored.share(Experience.DEFEND);
        }
        assertEquals(CreatureBond.Friendship.BONDED, restored.friendship());
        assertFalse(restored.share(Experience.CARE));
    }
}
