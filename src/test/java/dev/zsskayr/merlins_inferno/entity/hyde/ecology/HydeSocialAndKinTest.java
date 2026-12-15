package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Role;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex;
import java.util.EnumMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HydeSocialAndKinTest {
    @Test
    void groupMakeupFollowsTheWeights() {
        var random = RandomSource.create(7);
        var counts = new EnumMap<HydeSocial, Integer>(HydeSocial.class);
        int n = 40_000;
        for (int i = 0; i < n; i++) counts.merge(HydeSocial.roll(new int[] {50, 22, 20, 8}, random), 1, Integer::sum);
        assertEquals(.50, counts.get(HydeSocial.SOLITARY_ADULT) / (double) n, .015);
        assertEquals(.22, counts.get(HydeSocial.SOLITARY_JUVENILE) / (double) n, .015);
        assertEquals(.20, counts.get(HydeSocial.MOTHER_AND_OFFSPRING) / (double) n, .015);
        assertEquals(.08, counts.get(HydeSocial.BREEDING_PAIR) / (double) n, .01);
        assertNull(counts.get(HydeSocial.FAMILY), "a configuration without weight is never rolled");
    }

    @Test
    void brokenWeightsFallBackToSolitude() {
        var random = RandomSource.create(1);
        assertEquals(HydeSocial.SOLITARY_ADULT, HydeSocial.roll(new int[] {0, 0, 0, 0}, random));
        assertEquals(HydeSocial.SOLITARY_ADULT, HydeSocial.roll(new int[] {-5, -1}, random));
        assertEquals(HydeSocial.BREEDING_PAIR, HydeSocial.roll(new int[] {0, -3, 0, 4}, random));
    }

    @Test
    void membersMatchTheConfiguration() {
        var random = RandomSource.create(3);
        int twins = 0;
        for (int i = 0; i < 2000; i++) {
            var family = HydeSocial.MOTHER_AND_OFFSPRING.members(random, .35F);
            assertEquals(Role.MOTHER, family.get(0).role());
            assertEquals(Sex.FEMALE, family.get(0).sex());
            assertTrue(family.size() == 2 || family.size() == 3);
            assertTrue(family.stream().skip(1).allMatch(HydeSocial.Member::young));
            if (family.size() == 3) twins++;
        }
        assertEquals(.35, twins / 2000.0, .04);
        var pair = HydeSocial.BREEDING_PAIR.members(random, 1);
        assertEquals(2, pair.size());
        assertNotEquals(pair.get(0).sex(), pair.get(1).sex(), "a breeding pair is one female and one male");
        var family = HydeSocial.FAMILY.members(random, 1);
        assertEquals(4, family.size(), "a pair and twins");
        assertEquals(2, family.stream().filter(m -> m.role() == Role.MATE).count());
        assertTrue(family.stream().skip(2).allMatch(HydeSocial.Member::young));
        assertEquals(3, HydeSocial.FAMILY.members(random, 0).size(), "a pair and one cub");
        var pack = HydeSocial.PACK.members(random, 1);
        assertEquals(4, pack.size(), "a pack is the pair, a grown offspring and one cub");
        assertEquals(1, pack.stream().filter(m -> m.role() == Role.ADULT).count());
        assertEquals(1, pack.stream().filter(HydeSocial.Member::young).count());
        assertTrue(HydeSocial.SOLITARY_JUVENILE.members(random, 1).get(0).young());
        assertFalse(HydeSocial.SOLITARY_ADULT.members(random, 1).get(0).young());
    }

    @Test
    void idsRoundTrip() {
        for (HydeSocial s : HydeSocial.values()) assertEquals(s, HydeSocial.of(s.id()));
        for (Role r : Role.values()) assertEquals(r, Role.of(r.id()));
        assertEquals(Role.WANDERER, Role.of("nonsense"));
        assertEquals(HydeSocial.SOLITARY_ADULT, HydeSocial.of("nonsense"));
    }

    @Test
    void kinSurvivesASaveAndKeepsLineageWhenItLeavesHome() {
        UUID self = UUID.randomUUID(), mum = UUID.randomUUID(), dad = UUID.randomUUID(), home = UUID.randomUUID();
        var kin = new HydeKin();
        kin.sex(Sex.MALE);
        kin.parents(mum, dad);
        kin.settle(home, Role.CUB, new BlockPos(4, 70, -9), 20, "cavern", "family");
        kin.registered(true);
        kin.grow();
        kin.gestation(-4);
        kin.satedUntil(1234);

        var copy = new HydeKin();
        copy.load(kin.save());
        assertEquals(Sex.MALE, copy.sex(self));
        assertEquals(mum, copy.mother());
        assertEquals(dad, copy.father());
        assertEquals(home, copy.territory());
        assertEquals(Role.CUB, copy.role());
        assertEquals(new BlockPos(4, 70, -9), copy.anchor());
        assertEquals("cavern", copy.site());
        assertEquals("family", copy.social());
        assertTrue(copy.registered());
        assertEquals(1, copy.growth());
        assertEquals(0, copy.gestation(), "never negative");
        assertEquals(1234, copy.satedUntil());

        copy.unsettle();
        assertFalse(copy.resident());
        assertEquals(Role.JUVENILE, copy.role(), "a youngster that leaves is still young");
        assertEquals(mum, copy.mother(), "lineage outlives the home");
        var again = new HydeKin();
        again.load(copy.save());
        assertNull(again.territory());
        assertFalse(again.registered());
    }

    @Test
    void anAdultLeavingBecomesAWanderer() {
        var kin = new HydeKin();
        kin.settle(UUID.randomUUID(), Role.MOTHER, BlockPos.ZERO, 20, "rock_shelter", "mother_and_offspring");
        kin.unsettle();
        assertEquals(Role.WANDERER, kin.role());
    }

    @Test
    void oldSavesGetAStableSex() {
        UUID self = UUID.randomUUID();
        var a = new HydeKin();
        a.load(new CompoundTag());
        var b = new HydeKin();
        b.load(new CompoundTag());
        assertEquals(a.sex(self), b.sex(self));
        assertEquals(Role.WANDERER, a.role());
        assertFalse(a.resident());
    }

    @Test
    void aSingleResidentWaitsForTheOtherSex() {
        UUID mother = UUID.randomUUID(), widower = UUID.randomUUID(), gone = UUID.randomUUID();
        var lone = HydeSocial.opening(java.util.List.of(new HydeSocial.Adult(mother, Sex.FEMALE, null, true)));
        assertEquals(new HydeSocial.Opening(mother, Sex.MALE), lone, "a mother alone waits for a male");
        var widowed = HydeSocial.opening(java.util.List.of(new HydeSocial.Adult(widower, Sex.MALE, gone, true)));
        assertEquals(Sex.FEMALE, widowed.wanted(), "a mate that died or left no longer counts");
        assertNull(HydeSocial.opening(java.util.List.of()), "an empty den is for settlers, not for a mate");
    }

    @Test
    void aPairOrAMixedHouseholdTakesNoMate() {
        UUID f = UUID.randomUUID(), m = UUID.randomUUID(), son = UUID.randomUUID(), daughter = UUID.randomUUID();
        assertNull(HydeSocial.opening(java.util.List.of(new HydeSocial.Adult(f, Sex.FEMALE, m, true),
                new HydeSocial.Adult(m, Sex.MALE, f, true), new HydeSocial.Adult(son, Sex.MALE, null, false))),
                "a pack with its pair is complete");
        assertNull(HydeSocial.opening(java.util.List.of(new HydeSocial.Adult(f, Sex.FEMALE, m, true),
                new HydeSocial.Adult(son, Sex.MALE, null, false))), "a widow and her grown son are never paired, nor joined");
        var withDaughter = HydeSocial.opening(java.util.List.of(new HydeSocial.Adult(daughter, Sex.FEMALE, null, false),
                new HydeSocial.Adult(f, Sex.FEMALE, null, true)));
        assertEquals(new HydeSocial.Opening(f, Sex.MALE), withDaughter, "the parent of the place is paired before her young");
    }
}
