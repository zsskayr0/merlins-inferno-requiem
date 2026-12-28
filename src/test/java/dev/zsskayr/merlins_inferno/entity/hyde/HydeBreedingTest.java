package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeBreeding.Parent;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeKin;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HydeBreedingTest {
    private static final UUID OWNER = UUID.randomUUID();

    private static Parent hyde(Sex sex, UUID owner, boolean grown, UUID mother, UUID father) {
        return new Parent(UUID.randomUUID(), sex, owner, grown, mother, father);
    }

    @Test
    void aGrownMaleAndFemalePairWhosesoeverTheyAre() {
        Parent she = hyde(Sex.FEMALE, OWNER, true, null, null), he = hyde(Sex.MALE, OWNER, true, null, null);
        assertTrue(HydeBreeding.pair(she, he));
        assertTrue(HydeBreeding.pair(he, she));
        assertFalse(HydeBreeding.pair(she, she), "never with itself");
        assertFalse(HydeBreeding.pair(she, hyde(Sex.FEMALE, OWNER, true, null, null)), "same sex");
        assertFalse(HydeBreeding.pair(she, hyde(Sex.MALE, OWNER, false, null, null)), "a youngster");
        assertTrue(HydeBreeding.pair(she, hyde(Sex.MALE, UUID.randomUUID(), true, null, null)), "another owner's");
        assertFalse(HydeBreeding.pair(hyde(Sex.FEMALE, null, true, null, null), hyde(Sex.MALE, null, true, null, null)), "wild ones");
    }

    @Test
    void closeKinDoNotPair() {
        Parent mother = hyde(Sex.FEMALE, OWNER, true, null, null), father = hyde(Sex.MALE, OWNER, true, null, null);
        Parent son = hyde(Sex.MALE, OWNER, true, mother.id(), father.id());
        Parent daughter = hyde(Sex.FEMALE, OWNER, true, mother.id(), father.id());
        Parent halfSister = hyde(Sex.FEMALE, OWNER, true, UUID.randomUUID(), father.id());
        assertFalse(HydeBreeding.pair(mother, son), "mother and son");
        assertFalse(HydeBreeding.pair(daughter, father), "father and daughter");
        assertFalse(HydeBreeding.pair(daughter, son), "siblings");
        assertFalse(HydeBreeding.pair(halfSister, son), "half siblings");
        assertTrue(HydeBreeding.pair(daughter, hyde(Sex.MALE, OWNER, true, UUID.randomUUID(), UUID.randomUUID())), "an unrelated male");
        assertTrue(HydeBreeding.pair(mother, father), "unknown parents are not a shared parent");
    }

    @Test
    void aLitterOnTheWaySurvivesASave() {
        HydeKin kin = new HydeKin();
        UUID sire = UUID.randomUUID();
        kin.gestation(900);
        kin.litter(sire, "quartz");
        kin.recovery(96_000);
        HydeKin loaded = new HydeKin();
        loaded.load(kin.save());
        assertEquals(900, loaded.gestation());
        assertEquals(sire, loaded.sire());
        assertEquals("quartz", loaded.litterCoat());
        assertEquals(96_000, loaded.recovery());
        HydeKin plain = new HydeKin();
        plain.load(new HydeKin().save());
        assertNull(plain.sire());
        assertEquals("", plain.litterCoat());
        assertEquals(0, plain.recovery());
    }
}
