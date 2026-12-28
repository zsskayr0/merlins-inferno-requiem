package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Experience;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Manner;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class CreatureBondTest {
    private static final long DAY = CreatureBond.DAY;
    private static CreatureBond begun() {
        var bond = new CreatureBond();
        bond.begin(new UUID(1, 2));
        return bond;
    }
    private static void day(CreatureBond bond, long day, Experience... all) {
        for (Experience one : all) for (int i = 0; i < 40; i++) bond.live(one, 1, null, day * DAY + i);
    }
    /** Days of good care until a stage. */
    private static double hours(Friendship stage) {
        var bond = begun();
        long day = 0;
        while (bond.friendship().ordinal() < stage.ordinal()) day(bond, day++, Experience.EXPLORE, Experience.CARE, Experience.TRAIN, Experience.DEFEND);
        return day / 3.;
    }

    @Test void growsAtThePaceThatWasAgreed() {
        assertEquals(2, hours(Friendship.FRIENDS), .4);
        assertEquals(12, hours(Friendship.BONDED), 1.5);
    }
    @Test void oneThingAloneIsSoonEnoughForADay() {
        var bond = begun();
        day(bond, 0, Experience.CARE);
        double after = bond.points();
        assertEquals(2, after, 1e-9);
        assertEquals(0, bond.live(Experience.CARE, 1, null, 100));
        day(bond, 0, Experience.EXPLORE, Experience.TRAIN, Experience.DEFEND, Experience.PLAY);
        assertEquals(5, bond.points(), 1e-9, "nor is there more than so much of all of it");
        day(bond, 1, Experience.CARE);
        assertEquals(7, bond.points(), 1e-9);
    }
    @Test void companionsBondSooner() {
        var random = RandomSource.create(4);
        double calm = 0, wild = 0;
        for (int i = 0; i < 20; i++) {
            var a = begun();
            var b = begun();
            a.live(Experience.CARE, 1, Temperament.born(Personality.CALM, random), 0);
            b.live(Experience.CARE, 1, Temperament.born(Personality.AGGRESSIVE, random), 0);
            calm += a.points();
            wild += b.points();
        }
        assertTrue(calm > wild * 1.1);
    }
    @Test void neglectCoolsItButCostsNoStageAndIsForgivenAtOnce() {
        var bond = begun();
        bond.set(Friendship.LOYAL);
        bond.add(12);
        bond.attend(0);
        double full = bond.progress(0);
        assertEquals(full, bond.progress(10 * DAY), 1e-9);
        assertEquals(full - 3 / 30., bond.progress(13 * DAY), 1e-9);
        assertEquals(full - 10 / 30., bond.progress(500 * DAY), 1e-9);
        assertEquals(Friendship.LOYAL, bond.friendship());
        bond.attend(500 * DAY);
        assertEquals(full, bond.progress(500 * DAY), 1e-9);
    }
    @Test void wrongsCostItAStageOnlySlowly() {
        var bond = begun();
        bond.set(Friendship.LOYAL);
        assertEquals(4, bond.harm(4, 0));
        assertEquals(Friendship.LOYAL, bond.friendship(), "a little under is still held");
        assertEquals(6, bond.harm(50, 1), "and no more than so much a day");
        assertEquals(Friendship.FRIENDS, bond.friendship());
        assertEquals(0, bond.harm(5, 2));
        assertEquals(10, bond.harm(50, DAY));
        assertEquals(40, bond.points(), 1e-9);
    }
    @Test void itsMannerIsWhatTheyDidMostAndComesRoundSlowly() {
        var bond = begun();
        for (int d = 0; d < 10; d++) day(bond, d, Experience.TRAIN, Experience.DEFEND);
        assertNull(bond.manner(), "not before they are close");
        bond.set(Friendship.LOYAL);
        assertEquals(Manner.BATTLE, bond.manner());
        day(bond, 10, Experience.CARE);
        assertEquals(Manner.BATTLE, bond.manner());
        for (int d = 11; d < 30; d++) day(bond, d, Experience.CARE);
        assertEquals(Manner.FAMILY, bond.manner());
    }
    @Test void allOfItSurvivesASave() {
        var bond = begun();
        bond.set(Friendship.LOYAL);
        for (int d = 0; d < 6; d++) day(bond, d, Experience.EXPLORE);
        bond.harm(3, 5 * DAY + 50);
        var read = new CreatureBond();
        read.load(bond.save());
        assertEquals(bond.save(), read.save());
        assertEquals(Manner.ROAD, read.manner());
        assertEquals(0, read.live(Experience.EXPLORE, 1, null, 5 * DAY + 60));
        assertTrue(read.belongsTo(new UUID(1, 2)));
        assertFalse(read.belongsTo(new UUID(3, 2)));
    }
    @Test void whoWasTamedBeforeTheScaleKeepsTheirStage() {
        for (Friendship f : Friendship.values()) {
            var tag = new CompoundTag();
            tag.putInt("Version", 2);
            tag.putUUID("Owner", new UUID(1, 2));
            tag.putString("Friendship", f.name());
            tag.putInt("Experiences", 5);
            var bond = new CreatureBond();
            bond.load(tag);
            assertEquals(f, bond.friendship());
            assertTrue(bond.points() >= f.from);
            bond.live(Experience.CARE, .01, null, 0);
            assertEquals(f, bond.friendship());
        }
    }
    @Test void theirTimeCountedAnewIsNoNeglect() {
        var bond = begun();
        bond.set(Friendship.FRIENDS);
        bond.add(5);
        bond.attend(900 * DAY);
        bond.starts(3);
        assertEquals(.1667, bond.progress(5), .001);
        assertTrue(bond.live(Experience.CARE, 1, null, 6) > 0);
    }
    @Test void withoutAnOwnerThereIsNone() {
        var bond = new CreatureBond();
        assertFalse(bond.advance());
        assertEquals(0, bond.live(Experience.CARE, 1, null, 0));
        assertEquals(0, bond.harm(1, 0));
        var tag = new CompoundTag();
        tag.putString("Friendship", "FUTURE_VALUE");
        bond.load(tag);
        assertNull(bond.owner());
        assertEquals(Friendship.UNEASY, bond.friendship());
        bond.begin(new UUID(5, 5));
        for (int i = 1; i < 5; i++) assertTrue(bond.advance());
        assertFalse(bond.advance());
        assertEquals(Friendship.BONDED, bond.friendship());
    }
}
