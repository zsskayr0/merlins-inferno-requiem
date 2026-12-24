package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge.Stage;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Role;
import java.util.function.LongToDoubleFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class HydeAgeTest {
    private static final long DAY = HydeAge.DAY;

    @Test
    void maturityIsTwentyFiveDaysOfSimulation() {
        assertEquals(600_000, HydeAge.ADULT_AGE, "25 days of 24 000 ticks");
        assertEquals(600_000 / 20 / 60.0, 500, 1e-9, "8 h 20 min at 20 TPS");
        assertEquals(Stage.ADULT, Stage.of(HydeAge.ADULT_AGE));
        assertEquals(Stage.YOUNG_ADULT, Stage.of(HydeAge.ADULT_AGE - 1));
    }

    @Test
    void stagesFollowTheDays() {
        assertEquals(Stage.BABY, Stage.of(0));
        assertEquals(Stage.BABY, Stage.of(3 * DAY - 1));
        assertEquals(Stage.CHILD, Stage.of(3 * DAY));
        assertEquals(Stage.CHILD, Stage.of(8 * DAY - 1));
        assertEquals(Stage.TEEN, Stage.of(8 * DAY));
        assertEquals(Stage.TEEN, Stage.of(15 * DAY - 1));
        assertEquals(Stage.YOUNG_ADULT, Stage.of(15 * DAY));
        assertEquals(Stage.ADULT, Stage.of(59 * DAY));
        assertEquals(Stage.SENIOR, Stage.of(60 * DAY));
        assertEquals(Stage.SENIOR, Stage.of(HydeAge.MAX_AGE));
    }

    @Test
    void scaleHitsTheReferenceTable() {
        double[][] table = {{0, .25}, {3, .38}, {8, .55}, {15, .78}, {25, 1}, {60, 1.08}, {90, 1.20}};
        for (double[] row : table) assertEquals(row[1], HydeAge.scale((long)(row[0] * DAY)), 1e-9, "day " + row[0]);
        assertEquals(1.20, HydeAge.scale(200 * DAY), 1e-9, "capped after 90 days");
        assertEquals(1.0, HydeAge.scale(HydeAge.ADULT_AGE), 0, "the approved model is exactly the 25-day adult");
    }

    @Test
    void theFemaleFallsALittleBehindAndStaysSo() {
        assertEquals(HydeAge.scale(DAY), HydeAge.scale(DAY, true), 1e-9, "newborn they are alike");
        assertEquals(.90, HydeAge.scale(HydeAge.ADULT_AGE, true), 1e-9);
        assertEquals(1, HydeAge.scale(HydeAge.ADULT_AGE, false), 0);
        assertMonotoneAndSmooth(t -> HydeAge.scale(t, true), .0035, "her scale");
    }

    @Test
    void healthAndStaminaHitTheirStageValues() {
        double[] days = {0, 3, 8, 15, 25, 60};
        double[] health = {.20, .35, .60, .85, 1, 1.25};
        double[] stamina = {.25, .50, .80, 1.10, 1, .80};
        for (int i = 0; i < days.length; i++) {
            assertEquals(health[i], HydeAge.health((long)(days[i] * DAY)), 1e-9);
            assertEquals(stamina[i], HydeAge.stamina((long)(days[i] * DAY)), 1e-9);
        }
        // Young adults are the energetic peak; seniors keep less breath than a 25-day adult but are not crippled.
        assertTrue(HydeAge.stamina(18 * DAY) > HydeAge.stamina(30 * DAY));
        assertTrue(HydeAge.stamina(90 * DAY) >= .8 - 1e-9);
        assertEquals(1.25, HydeAge.health(500 * DAY), 1e-9);
    }

    @Test
    void sizeOnlyEverGrowsAndNeverJumps() {
        assertMonotoneAndSmooth(HydeAge::scale, 0.0035, "scale");
        assertMonotoneAndSmooth(HydeAge::health, 0.01, "health");
        assertMonotoneAndSmooth(HydeAge::bite, 0.01, "bite");
        assertMonotoneAndSmooth(HydeAge::steadiness, 0.01, "steadiness");
        assertMonotoneAndSmooth(HydeAge::pace, 0.01, "pace");
        assertMonotoneAndSmooth(HydeAge::bound, 0.01, "bound");
    }

    /** Sampled every in-game hour: never smaller than the hour before, never more than {@code maxStep} at once. */
    private static void assertMonotoneAndSmooth(LongToDoubleFunction curve, double maxStep, String name) {
        double previous = curve.applyAsDouble(0);
        for (long t = 1000; t <= 120 * DAY; t += 1000) {
            double v = curve.applyAsDouble(t);
            assertTrue(v >= previous - 1e-12, name + " shrank at tick " + t);
            assertTrue(v - previous <= maxStep, name + " jumped " + (v - previous) + " at tick " + t);
            previous = v;
        }
    }

    @Test
    void staminaChangesGraduallyAcrossBoundaries() {
        for (Stage s : Stage.values()) {
            if (s.fromDay == 0) continue;
            long at = s.fromTicks();
            assertEquals(HydeAge.stamina(at - 1), HydeAge.stamina(at), 1e-5, "no jump entering " + s);
            assertEquals(HydeAge.health(at - 1), HydeAge.health(at), 1e-5, "no jump entering " + s);
            assertEquals(HydeAge.scale(at - 1), HydeAge.scale(at), 1e-5, "no jump entering " + s);
        }
    }

    @Test
    void growthSlowsAfterMaturityAndSettles() {
        double childPerDay = HydeAge.scale(2 * DAY) - HydeAge.scale(1 * DAY);
        double adultPerDay = HydeAge.scale(31 * DAY) - HydeAge.scale(30 * DAY);
        assertTrue(childPerDay > 3 * adultPerDay, "childhood is the fast part");
        assertEquals(0, HydeAge.scale(90 * DAY) - HydeAge.scale(89 * DAY), .002, "it settles before the cap, no kink");
    }

    @Test
    void abilitiesComeWithAge() {
        assertFalse(HydeAge.rideable(8 * DAY - 1));
        assertTrue(HydeAge.rideable(8 * DAY), "a Teen carries a rider");
        assertFalse(HydeAge.armorable(15 * DAY - 1), "no armor on a Teen");
        assertTrue(HydeAge.armorable(15 * DAY), "armor from Young Adult");
        assertFalse(HydeAge.tameable(0), "a baby stays with its mother");
        assertTrue(HydeAge.tameable(3 * DAY));
        assertTrue(HydeAge.tameable(15 * DAY - 1));
        assertFalse(HydeAge.tameable(15 * DAY), "a young adult is grown");
        assertFalse(HydeAge.fights(DAY));
        assertFalse(HydeAge.climbs(DAY));
        assertFalse(HydeAge.glides(5 * DAY));
        assertTrue(HydeAge.glides(8 * DAY) && HydeAge.charges(8 * DAY), "everything a rider needs comes with the saddle");
        for (Stage s : Stage.values()) if (HydeAge.rideable(s.fromTicks())) {
            assertTrue(HydeAge.glides(s.fromTicks()) && HydeAge.charges(s.fromTicks()) && HydeAge.climbs(s.fromTicks()), s.id());
        }
    }

    @Test
    void seniorsAreNotSlowed() {
        assertEquals(1, HydeAge.pace(30 * DAY), 1e-9);
        assertEquals(1, HydeAge.pace(100 * DAY), 1e-9);
        assertEquals(1, HydeAge.bound(100 * DAY), 1e-9);
        assertEquals(1, HydeAge.step(100 * DAY), 1e-9, "no more than an adult's block, no less");
        assertTrue(HydeAge.step(0) >= .6);
    }

    @Test
    void wildAgesMatchTheirPlaceInTheGroup() {
        var random = RandomSource.create(11);
        int seniors = 0;
        for (int i = 0; i < 4000; i++) {
            long cub = HydeAge.wild(Role.CUB, random);
            assertTrue(cub >= 0 && cub < 8 * DAY, "cubs are babies or children");
            Stage juvenile = Stage.of(HydeAge.wild(Role.JUVENILE, random));
            assertTrue(juvenile == Stage.CHILD || juvenile == Stage.TEEN, "a lone youngster is a child or teen");
            long pack = HydeAge.wild(Role.ADULT, random);
            assertFalse(HydeAge.young(pack), "a grown offspring is grown");
            long parent = HydeAge.wild(Role.MATE, random);
            assertTrue(parent >= HydeAge.ADULT_AGE, "parents are adults");
            if (Stage.of(parent) == Stage.SENIOR) seniors++;
            assertFalse(HydeAge.young(HydeAge.wild(Role.WANDERER, random)));
        }
        assertTrue(seniors > 300 && seniors < 900, "old residents occur, not commonly: " + seniors);
    }

    @Test
    void migrationKeepsGrownHydesExactlyAsTheyWere() {
        assertEquals(HydeAge.ADULT_AGE, HydeAge.migrate(0, 3600, Role.WANDERER));
        assertEquals(HydeAge.ADULT_AGE, HydeAge.migrate(0, 3600, Role.MOTHER));
        assertTrue(HydeAge.young(HydeAge.migrate(1800, 3600, Role.JUVENILE)), "the young stay young");
        assertEquals(Stage.TEEN, Stage.of(HydeAge.migrate(3600, 3600, Role.JUVENILE)), "never turned into a baby");
        assertEquals(Stage.TEEN, Stage.of(HydeAge.migrate(1, 3600, Role.WANDERER)));
        assertEquals(Stage.CHILD, Stage.of(HydeAge.migrate(100, 3600, Role.CUB)));
    }

    @Test
    void savedAgesAreKeptAndMigrationIsIdempotent() {
        var growth = new HydeGrowth();
        var legacy = new CompoundTag();
        legacy.putInt("HydeYouth", 0);
        growth.load(legacy, Role.WANDERER);
        assertEquals(HydeAge.ADULT_AGE, growth.age());
        var saved = new CompoundTag();
        growth.set(73 * DAY + 123);
        growth.save(saved);
        var again = new HydeGrowth();
        again.load(saved, Role.CUB);
        assertEquals(73 * DAY + 123, again.age(), "a saved age wins over anything it could be guessed from");
        // A long-lived world: well past an int of ticks.
        growth.set(5000 * DAY);
        growth.save(saved);
        again.load(saved, Role.WANDERER);
        assertEquals(5000 * DAY, again.age());
    }

    @Test
    void tickingCrossesStagesOnce() {
        var growth = new HydeGrowth();
        growth.set(8 * DAY - 2);
        assertNull(growth.tick());
        assertEquals(Stage.TEEN, growth.tick());
        assertNull(growth.tick());
    }

    @Test
    void stageProgressRunsZeroToOne() {
        assertEquals(0, HydeAge.stageProgress(8 * DAY), 1e-9);
        assertEquals(.5, HydeAge.stageProgress(20 * DAY), 1e-9);
        assertEquals(1, HydeAge.stageProgress(70 * DAY), 1e-9);
        assertEquals(1, HydeAge.growthProgress(90 * DAY), 1e-9);
    }

    @Test
    void ridingBoundIsLowerForATeen() {
        var growth = new HydeGrowth();
        var full = HydeLocomotion.Jump.LONG;
        growth.set(HydeAge.ADULT_AGE);
        assertSame(full, growth.bound(full), "an adult jumps exactly as before");
        growth.set(8 * DAY);
        var teen = growth.bound(full);
        assertTrue(teen.launch() < full.launch());
        assertEquals(full.gravity(), teen.gravity(), 0, "same arc shape, only lower");
        assertEquals(full.charge(), teen.charge(), 0, "a full bound still opens the glide");
        assertSame(HydeLocomotion.Jump.NONE, growth.bound(HydeLocomotion.Jump.NONE));
    }
}
