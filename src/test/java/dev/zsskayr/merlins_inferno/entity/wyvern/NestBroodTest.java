package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.NestBrood.Place;
import dev.zsskayr.merlins_inferno.entity.wyvern.NestBrood.Role;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestPlan;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class NestBroodTest {
    private static Place her(int bed) { return new Place(Role.HER, bed); }
    private static Place his(int bed) { return new Place(Role.HIS, bed); }

    @Test void whatOneIsIsReadAgain() {
        for (Role role : Role.values()) assertEquals(new Place(role, 4), Place.read(new Place(role, 4).written()));
        for (String bad : List.of("", "her", "her:", ":2", "uncle:2", "her:x")) assertNull(Place.read(bad), bad);
    }
    @Test void aGrownOneJoinsWhoWasLeftAloneBeforeItTakesAnEmptyBed() {
        Set<Place> free = Set.of(her(0), his(0), her(2));
        assertEquals(her(2), NestBrood.takes(true, 3, free::contains, one -> false));
        assertEquals(her(0), NestBrood.takes(true, 3, free::contains, one -> one.equals(his(2))), "not with its own kin");
        assertEquals(his(0), NestBrood.takes(false, 3, free::contains, one -> false));
        assertNull(NestBrood.takes(true, 3, Set.of(his(0), his(1))::contains, one -> false), "there is no place for it");
        assertNull(NestBrood.takes(true, 3, Set.of(her(1))::contains, one -> true));
    }
    @Test void aNestIsNeverCrowded() {
        for (int beds = 1; beds < 12; beds++) assertTrue(NestBrood.most(beds) >= 1 && NestBrood.most(beds) <= 3);
        assertEquals(1, NestBrood.most(1));
    }
    @Test void theYoungLieInTheBedAndOffTheEggs() {
        for (double yaw = -3; yaw < 3; yaw += .5) {
            double s = Math.sin(yaw), c = Math.cos(yaw);
            var home = new NestPlan.Home(new double[]{100, 70, -40}, 6, yaw, new double[]{100 + c * 2.4, 70, -40 - s * 2.4}, new double[]{100 - c * 2.4, 70, -40 + s * 2.4}, List.of());
            List<double[]> eggs = List.of(new double[]{99.5 - s * 3, 70, -40.5 - c * 3}, new double[]{98, 70, -42});
            double[] first = NestBrood.spot(home, eggs, 0);
            for (int i = 0; i < 3; i++) {
                double[] at = NestBrood.spot(home, eggs, i);
                assertTrue(Math.hypot(at[0] - 100, at[2] + 40) < 5, "in the bed");
                for (double[] egg : eggs) assertTrue(Math.hypot(egg[0] + .5 - at[0], egg[2] + .5 - at[2]) > .9, "off the eggs");
            }
            assertNotNull(first);
        }
    }
    @Test void onlySoManyWander() {
        var all = new Wanderers();
        for (int i = 0; i < 9; i++) {
            CompoundTag one = new CompoundTag();
            one.putInt("Which", i);
            all.keeps("boreal", i % 2 == 0, one);
        }
        assertEquals(6, all.size());
        var read = Wanderers.load(all.save(new CompoundTag(), null), null);
        assertNull(read.takes("verdant", true, one -> true));
        assertEquals(4, read.takes("boreal", true, one -> true).getInt("Which"), "the first of them are forgotten");
        assertEquals(8, read.takes("boreal", true, one -> one.getInt("Which") > 6).getInt("Which"));
        assertEquals(4, read.size());
    }
    @Test void kinIsKnown() {
        UUID mother = new UUID(1, 1), father = new UUID(1, 2), one = new UUID(2, 1), other = new UUID(2, 2);
        var ties = new dev.zsskayr.merlins_inferno.entity.creature.ties.Ties();
        assertFalse(ties.life(one).kin(ties.life(other), one, other));
        ties.life(one).descends(mother, father);
        assertTrue(ties.life(one).kin(ties.life(mother), one, mother) && ties.life(father).kin(ties.life(one), father, one));
        assertFalse(ties.life(one).kin(ties.life(other), one, other));
        ties.life(other).descends(null, father);
        assertTrue(ties.life(one).kin(ties.life(other), one, other));
    }
}
