package dev.zsskayr.merlins_inferno.entity.creature.ties;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import java.util.List;
import java.util.UUID;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class BreedingTest {
    private static final Temperament WARM = Temperament.chosen(20, 40, 85, 50, 50), LONER = Temperament.chosen(40, 50, 10, 50, 50);

    private static double couple(Tie tie, Temperament a, Temperament b) {
        for (int m = 1; m < 1000; m++) {
            tie.live(6, 1, true, m * 1200L);
            if (tie.courts(1 / Tie.MINUTES, Tie.courtship(a, b))) return m / Tie.MINUTES;
        }
        return 1000;
    }
    private static Tie friends() {
        Tie tie = Tie.met(6, 0);
        tie.put(1, 0);
        return tie;
    }
    @Test void aCoupleTakesDaysOfFriendship() {
        assertEquals(2, couple(friends(), WARM, WARM), .1);
        assertEquals(4, couple(friends(), LONER, LONER), .1);
        assertEquals(4, couple(Tie.kin(), WARM, WARM), .1, "twice as long for two of one family");
        Tie strangers = Tie.met(6, 0);
        assertFalse(strangers.courts(100, 2), "friends first");
        assertEquals(8, couple(strangers, WARM, WARM), .2);
    }
    @Test void itIsTheOnceAndEndsWithTheFriendship() {
        Tie tie = friends();
        assertTrue(tie.courts(5, 4) && tie.mates());
        assertFalse(tie.courts(5, 4), "no news");
        assertTrue(Tie.load(tie.save()).mates());
        tie.put(0, 30);
        assertTrue(tie.mates(), "a squabble is not the end of it");
        tie.put(0, 30);
        assertTrue(tie.word().rivals() && !tie.mates());
        tie.put(1, -60);
        assertTrue(!tie.mates() && !tie.courts(1, 4), "from the beginning again");
        assertTrue(Tie.load(Tie.kin().save()).friends());
        assertEquals(4, couple(Tie.load(Tie.kin().save()), WARM, WARM), .1, "still family once read back");
    }
    @Test void mostHaveOneAndSomeMore() {
        RandomSource random = RandomSource.create(2);
        var wyvern = new Breeding.Term(1, 1, 2, .2);
        var krandal = new Breeding.Term(1, 1, 3, .35);
        int two = 0;
        int[] of = new int[4];
        for (int i = 0; i < 10000; i++) {
            if (Breeding.litter(wyvern, random) == 2) two++;
            of[Breeding.litter(krandal, random)]++;
        }
        assertEquals(.2, two / 10000.0, .02);
        assertEquals(.65, of[1] / 10000.0, .02);
        assertEquals(.1225, of[3] / 10000.0, .02);
    }
    @Test void whatIsOnItsWayIsSaved() {
        Life life = new Life();
        UUID mother = new UUID(1, 1), father = new UUID(2, 2);
        life.due = 500;
        life.rests = 900;
        life.mother = mother;
        life.father = father;
        life.litter = List.of(new Unborn("solstice.jet.bone.wine.bone.jet.ember_eyes", "bold;robust", true, mother, father));
        Life read = Life.load(life.save());
        assertEquals(life.litter, read.litter);
        assertEquals(500, read.due);
        assertEquals(900, read.rests);
        assertEquals(mother, read.mother);
        assertEquals(father, read.father);
        Life plain = Life.load(new Life().save());
        assertTrue(plain.due == -1 && plain.litter.isEmpty() && plain.mother == null);
        var old = new Life().save();
        old.remove("Due");
        assertEquals(-1, Life.load(old).due);
    }
}
