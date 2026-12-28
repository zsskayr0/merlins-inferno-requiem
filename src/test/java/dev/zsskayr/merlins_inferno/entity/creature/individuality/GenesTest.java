package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class GenesTest {
    private static final CreatureStat[] OURS = {CreatureStat.MAX_HEALTH, CreatureStat.MAX_STAMINA, CreatureStat.ATTACK_DAMAGE, CreatureStat.SPRINT_SPEED};
    private static final String BEST = "+".repeat(32) + "000000", WORST = "-".repeat(32) + "++++++", CARRIER = "0".repeat(32) + "+0+0+0";

    @Test void theyComeToSoMuchAndNoMore() {
        Genes best = Genes.decode(BEST), worst = Genes.decode(WORST);
        assertEquals(1.15, best.factor(CreatureStat.MAX_HEALTH), 1e-9);
        assertEquals(1.15, best.factor(CreatureStat.MAX_STAMINA), 1e-9);
        assertEquals(1.15, best.factor(CreatureStat.ATTACK_DAMAGE), 1e-9);
        assertEquals(1.06, best.factor(CreatureStat.SPRINT_SPEED), 1e-9);
        assertEquals(1, best.factor(CreatureStat.GRIP), 1e-9);
        assertEquals(.8, worst.factor(CreatureStat.MAX_HEALTH), 1e-9, "the least, and a flaw");
        assertTrue(worst.has(Genes.Flaw.SPARSE));
    }
    @Test void aFlawOnlyShowsFromBothSides() {
        Genes carrier = Genes.decode(CARRIER), sound = Genes.decode("0".repeat(38));
        for (Genes.Flaw flaw : Genes.Flaw.values()) assertFalse(carrier.has(flaw));
        RandomSource random = RandomSource.create(5);
        int ill = 0, never = 0;
        for (int i = 0; i < 4000; i++) {
            if (Genes.young(carrier, carrier, random).has(Genes.Flaw.FRAIL)) ill++;
            if (Genes.young(carrier, sound, random).has(Genes.Flaw.FRAIL)) never++;
        }
        assertEquals(.25, ill / 4000.0, .03);
        assertTrue(never < 20, "but for what changes by itself: " + never);
    }
    @Test void whoeverWasThereBeforeStaysWhatItWas() {
        for (int i = 0; i < 500; i++) {
            UUID id = new UUID(i * 7919L, i * 104729L);
            Genes own = Genes.settled(id);
            for (CreatureStat stat : OURS) assertEquals(1, own.factor(stat), 1e-9);
            for (Genes.Flaw flaw : Genes.Flaw.values()) assertFalse(own.has(flaw));
            assertEquals(own, Genes.settled(id));
        }
        assertEquals(1, new Individuality(Personality.CALM, List.of()).stats().multiplier(CreatureStat.MAX_HEALTH), 0);
    }
    @Test void theWildOnesDifferALittle() {
        RandomSource random = RandomSource.create(9);
        double sum = 0, far = 0;
        for (int i = 0; i < 5000; i++) {
            double f = Genes.wild(random).factor(CreatureStat.ATTACK_DAMAGE) - 1;
            sum += f;
            far += f * f;
        }
        assertEquals(0, sum / 5000, .003);
        assertEquals(.0375, Math.sqrt(far / 5000), .003);
    }
    /** Of each litter of eight the best two go on: some ten generations to the top, and none out of nothing. */
    @Test void breedingFromTheBestGoesSomewhere() {
        RandomSource random = RandomSource.create(3);
        java.util.ArrayList<Genes> kept = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) kept.add(Genes.wild(random));
        double[] was = new double[11];
        for (int g = 0; g <= 10; g++) {
            java.util.Comparator<Genes> strong = java.util.Comparator.comparingDouble(x -> -x.factor(CreatureStat.ATTACK_DAMAGE));
            kept.sort(strong);
            was[g] = kept.getFirst().factor(CreatureStat.ATTACK_DAMAGE);
            java.util.ArrayList<Genes> next = new java.util.ArrayList<>();
            for (int i = 0; i < 32; i++) next.add(Genes.young(kept.get(i % 4), kept.get(4 + i % 4 >= kept.size() ? i % 2 : 4 + i % 4), random));
            next.sort(strong);
            kept = new java.util.ArrayList<>(next.subList(0, 8));
        }
        assertTrue(was[1] < 1.13, "not at once: " + was[1]);
        assertTrue(was[10] > was[0] + .03 && was[10] <= 1.15 + 1e-9, was[0] + " " + was[10]);
    }
    @Test void theyAreSavedAndToldAndOutliveEveryChange() {
        RandomSource random = RandomSource.create(1);
        Genes genes = Genes.wild(random);
        Individuality one = new Individuality(Personality.BOLD, List.of(CreatureTraits.ROBUST)).with(genes);
        assertEquals(genes, Individuality.load(one.save(), CreatureTraits.HYDE).genes());
        assertEquals(one, Individuality.decode(one.encode(), CreatureTraits.HYDE), "without scales");
        Individuality whole = one.with(Temperament.born(Personality.BOLD, random));
        assertEquals(whole, Individuality.decode(whole.encode(), CreatureTraits.HYDE));
        assertEquals(genes, whole.with(Personality.CALM).genes());
        assertEquals(genes, whole.with(List.of(CreatureTraits.FRAIL)).genes());
        assertEquals(genes, whole.set(Temperament.Scale.PLAY, 90).genes());
        assertEquals(one.stats().multiplier(CreatureStat.MAX_HEALTH), new Individuality(Personality.BOLD, one.traits()).stats().multiplier(CreatureStat.MAX_HEALTH) * genes.factor(CreatureStat.MAX_HEALTH), 1e-9);
        assertNull(Individuality.decode("bold;robust", CreatureTraits.HYDE).genes());
        assertNull(Genes.decode("x".repeat(38)));
        assertNull(Genes.decode("0".repeat(37) + "-"), "half a flaw");
    }

    @Test void theYoungTakeAfterBoth() {
        RandomSource random = RandomSource.create(11);
        var weights = IndividualityWeights.DEFAULT;
        Temperament fierce = Temperament.chosen(90, 80, 40, 40, 40), meek = Temperament.chosen(20, 40, 80, 40, 40);
        var a = new Heredity.Parent(new Individuality(Personality.AGGRESSIVE, List.of(CreatureTraits.ROBUST), fierce), new UUID(1, 2));
        var b = new Heredity.Parent(new Individuality(Personality.CALM, List.of(CreatureTraits.TIRELESS), meek), new UUID(3, 4));
        double fury = 0;
        int robust = 0, n = 3000;
        for (int i = 0; i < n; i++) {
            Individuality young = Heredity.young(a, b, CreatureTraits.HYDE, weights, random);
            fury += young.temperament().birth(Temperament.Scale.AGGRESSION);
            if (young.has(CreatureTraits.ROBUST)) robust++;
            assertTrue(young.traits().size() >= CreatureTraits.MIN && young.traits().size() <= CreatureTraits.MAX);
            assertEquals(young, young.validated(CreatureTraits.HYDE));
            assertNotNull(young.genes());
            assertEquals(0, young.temperament().now(Temperament.Scale.PLAY) - young.temperament().birth(Temperament.Scale.PLAY), "no life behind it yet");
        }
        assertEquals(55, fury / n, 1.5);
        assertTrue(robust > n * .33 && robust < n * .45, "" + robust);
    }
}
