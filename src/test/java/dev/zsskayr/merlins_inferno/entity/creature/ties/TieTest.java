package dev.zsskayr.merlins_inferno.entity.creature.ties;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TieTest {
    @BeforeAll static void begins() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of()); // the loader with no mods: nothing of the game is run
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    private static final long DAY = Tie.DAY, MINUTE = 1200;
    private static final Temperament PLAIN = Temperament.chosen(35, 50, 50, 50, 50), WARM = Temperament.chosen(20, 40, 85, 50, 50),
            LONER = Temperament.chosen(40, 50, 10, 50, 50), FIERCE = Temperament.chosen(90, 70, 40, 30, 30);

    /** Days until they are friends when they are always together. */
    private static double befriend(Temperament a, Temperament b, double apart) {
        Tie tie = Tie.met(Tie.days(a, b), apart);
        for (int m = 1; m < 1000; m++) {
            tie.live(Tie.days(a, b), 1, true, m * MINUTE);
            if (tie.friends()) return m * MINUTE / (double) DAY;
        }
        return 1000;
    }

    @Test void friendshipTakesFiveToEightDaysAndLongerBetweenKinds() {
        assertEquals(5, befriend(WARM, WARM, 0), .1);
        assertEquals(8, befriend(LONER, LONER, 0), .1);
        double plain = befriend(PLAIN, PLAIN, 0);
        assertTrue(plain > 6 && plain < 7, "" + plain);
        assertEquals(plain + 2, befriend(PLAIN, PLAIN, 2), .1);
        assertEquals(Tie.Word.WARY, Tie.met(6, 2).word());
        assertEquals(Tie.Word.STRANGERS, Tie.met(6, 0).word());
        assertEquals(Tie.Word.FRIENDS, Tie.kin().word());
    }
    @Test void fightingSideBySideShortensItButOnlySoMuchADay() {
        Tie tie = Tie.met(5, 0);
        for (int i = 0; i < 50; i++) tie.sides(5, 10);
        assertEquals(.1, tie.closeness(), 1e-6);
        tie.sides(5, DAY + 10);
        assertEquals(.12, tie.closeness(), 1e-6);
    }
    @Test void twoThatWantToRuleOneHouseGetToBeRivalsAndNoWorse() {
        Tie tie = Tie.met(6, 0);
        int strained = 0, rivals = 0;
        for (int m = 1; m <= 40 * 20; m++) {
            tie.live(6, 1, false, m * MINUTE);
            tie.strains(Tie.Cause.HOUSE, Tie.HOUSE, m * MINUTE);
            if (strained == 0 && tie.word() == Tie.Word.STRAINED) strained = m;
            if (rivals == 0 && tie.word() == Tie.Word.RIVALS) rivals = m;
            assertNotEquals(Tie.Word.FEUDING, tie.word());
        }
        assertTrue(strained > 20 && rivals > strained + 20, "a day of it at least before each: " + strained + ", " + rivals);
        assertEquals(Tie.Cause.HOUSE, tie.cause());
    }
    @Test void theWorstTakesDaysAndThereIsAWayBack() {
        Tie tie = Tie.met(6, 0);
        int m = 0;
        while (tie.word() != Tie.Word.FEUDING && m++ < 2000) {
            tie.live(6, 1, false, m * MINUTE);
            for (int i = 0; i < 3; i++) tie.strains(Tie.Cause.FOOD, 4, m * MINUTE);
        }
        assertTrue(m >= 5 * 20 && m < 9 * 20, "" + m);
        assertFalse(tie.friends());
        long now = m * MINUTE;
        assertFalse(tie.brawledToday(now));
        tie.fought(now);
        assertTrue(tie.brawledToday(now));
        assertFalse(tie.brawledToday(now + DAY));
        // apart for some days, and then together in peace
        now += 8 * DAY;
        tie.live(6, 1, true, now);
        assertTrue(tie.friction() < Tie.RIVALS, "" + tie.friction());
        for (int i = 1; i < 400 && !tie.friends(); i++) tie.live(6, 1.5, true, now + i * MINUTE);
        assertEquals(Tie.Word.FRIENDS, tie.word(), "not before they are done being at odds");
        assertNull(tie.cause());
        assertTrue(tie.news() && !tie.news());
        tie.put(0, 30);
        assertEquals(Tie.Word.STRAINED, tie.word());
        tie.put(0, -30);
        assertTrue(tie.word() == Tie.Word.FRIENDS && !tie.news(), "a squabble does not make them friends anew");
    }
    @Test void friendsLetHalfOfItGoAndStayFriendsWhileOnlyAtOdds() {
        Tie tie = Tie.kin();
        tie.strains(Tie.Cause.FOOD, 10, 0);
        assertEquals(5, tie.friction(), 1e-9);
        tie.put(0, 25);
        assertEquals(Tie.Word.STRAINED, tie.word());
        assertTrue(tie.friends());
        tie.put(0, 30);
        assertEquals(Tie.Word.RIVALS, tie.word());
        assertFalse(tie.friends());
    }
    @Test void theTimeTheirLandLayStillCountsAsIfTheyHadBeenLookedAt() {
        Tie seen = Tie.met(6, 0), still = Tie.met(6, 0);
        seen.live(6, 1, true, 0);
        still.live(6, 1, true, 0);
        for (int m = 1; m <= 3 * 20; m++) seen.live(6, 1, true, m * MINUTE);
        assertFalse(still.passes(6, false, true, 3, 3 * DAY));
        still.live(6, 1, true, 3 * DAY);
        assertEquals(seen.closeness(), still.closeness(), 1e-6);
        assertTrue(still.passes(6, false, true, 3, 12 * DAY), "friends, and then a couple");
        assertTrue(still.mates());
        Tie fierce = Tie.met(6, 0);
        fierce.live(6, 1, false, 0);
        assertFalse(fierce.passes(6, true, true, 3, 40 * DAY));
        assertEquals(Tie.Word.RIVALS, fierce.word(), "two that want one house get on each other's nerves there as well");
        Tie ages = Tie.met(6, 0);
        ages.live(6, 1, true, 0);
        ages.passes(6, false, false, 3, 100_000 * DAY);
        assertEquals(1, ages.closeness(), 1e-9);
    }
    @Test void onlyThoseThatStayedWhereTheyWereHaveHadThatTime() {
        Life stayed = new Life(), roamed = new Life();
        for (int m = 0; m <= 10; m++) stayed.looks(m * MINUTE);
        long last = 10 * MINUTE, now = 5 * DAY;
        assertTrue(stayed.stayed(last, now), "not looked at yet since its land woke");
        stayed.looks(now);
        assertTrue(stayed.stayed(last, now));
        assertFalse(stayed.stayed(last, now + DAY), "it has been about for a day since");
        for (int m = 0; m <= 60; m++) roamed.looks(m * MINUTE);
        assertFalse(roamed.stayed(last, now), "it was about without the other");
        roamed.looks(now);
        assertFalse(roamed.stayed(last, now));
        assertTrue(Life.load(stayed.save()).stayed(last, now));
    }
    @Test void whatItsOwnerPlayedIsNoTimeOfTheWorld() {
        Tie tie = Tie.met(6, 0);
        tie.live(6, 1, true, 50 * MINUTE);
        var old = tie.save();
        old.putLong("Last", old.getLong("Seen"));
        old.remove("Seen");
        Tie read = Tie.load(old);
        assertEquals(-1, read.last());
        assertEquals(tie.closeness(), read.closeness(), 1e-9);
    }
    @Test void whoWasAwayIsToldOnceAndOnlyTheLastOfIt() {
        UUID away = new UUID(0, 9);
        Ties ties = new Ties();
        for (int i = 0; i < 15; i++) ties.misses(away, net.minecraft.network.chat.Component.translatable(Life.Event.COUPLE.key(), "Hades", "" + i));
        Ties read = Ties.load(ties.save(new CompoundTag(), net.minecraft.core.RegistryAccess.EMPTY), net.minecraft.core.RegistryAccess.EMPTY);
        var told = read.missed(away);
        assertEquals(12, told.size());
        assertEquals(net.minecraft.network.chat.Component.translatable(Life.Event.COUPLE.key(), "Hades", "14"), told.getLast());
        assertTrue(read.missed(away).isEmpty());
    }
    @Test void eachMournsByItsNature() {
        assertEquals(Mourning.Kind.QUIET, Mourning.of(PLAIN, true));
        assertEquals(Mourning.Kind.HEAVY, Mourning.of(WARM, true));
        assertEquals(Mourning.Kind.ALONE, Mourning.of(LONER, true));
        assertEquals(Mourning.Kind.VENGEFUL, Mourning.of(FIERCE, true));
        assertEquals(Mourning.Kind.QUIET, Mourning.of(FIERCE, false), "with nobody to blame there is nothing to avenge");
        assertEquals(Mourning.Kind.HEAVY, Mourning.of(Temperament.chosen(20, 80, 95, 50, 50), true), "the one it is furthest into");
    }
    private static Mourning mourning(Temperament nature) {
        Mourning one = new Mourning("Mytra", GlobalPos.of(Level.NETHER, new BlockPos(1, 2, 3)), "minecraft:ghast", 100);
        one.told(nature);
        return one;
    }
    @Test void griefLastsItsDaysAndKindnessShortensIt() {
        Mourning heavy = mourning(WARM), quiet = mourning(PLAIN), fierce = mourning(FIERCE);
        assertTrue(heavy.stays(100) && !heavy.stays(100 + DAY));
        assertTrue(!heavy.over(100 + 4 * DAY) && heavy.over(100 + 5 * DAY));
        assertTrue(!quiet.over(100 + 2 * DAY) && quiet.over(100 + 3 * DAY) && !quiet.stays(100));
        assertTrue(fierce.avenges(100 + 2 * DAY) && !fierce.avenges(100 + 3 * DAY) && !quiet.avenges(100));
        for (int i = 0; i < 10; i++) quiet.comfort(.25, 200); // no more than one day's worth in a day
        assertTrue(!quiet.over(100 + DAY) && quiet.over(100 + 2 * DAY));
        Mourning read = Mourning.load(heavy.save());
        assertEquals("Mytra", read.name);
        assertEquals(Mourning.Kind.HEAVY, read.kind());
        assertEquals(heavy.place, read.place);
    }
    @Test void itFeelsLeftOutOnlyWhileAnotherHasItsOwnersTime() {
        assertTrue(Life.aside(0, 3 * DAY, 50, 3 * DAY));
        assertFalse(Life.aside(0, 2 * DAY, 50, 2 * DAY + 10), "not before three days");
        assertFalse(Life.aside(0, DAY, 50, 5 * DAY), "nobody had it");
        assertFalse(Life.aside(0, 3 * DAY, 20, 3 * DAY), "a loner does not mind");
        assertFalse(Life.aside(-1, 3 * DAY, 50, 3 * DAY));
    }
    @Test void itsLastDaysAreAFewLinesEachToldOnceADay() {
        Life life = new Life();
        UUID other = new UUID(0, 5);
        assertTrue(life.tell(Life.Event.FOUGHT, other, "Mytra", 4));
        assertFalse(life.tell(Life.Event.FOUGHT, other, "Mytra", 4));
        assertTrue(life.tell(Life.Event.FOUGHT, new UUID(0, 6), "Scarlet", 4));
        for (int d = 5; d < 20; d++) life.tell(Life.Event.TOOK_FOOD, other, "Mytra", d);
        assertEquals(Life.MOST, life.lines().size());
        assertEquals(19, life.lines().getFirst().day());
    }
    @Test void aNestMakesSiblingsAndAllOfItIsSaved() {
        Ties ties = new Ties();
        UUID a = new UUID(0, 1), b = new UUID(0, 2), c = new UUID(0, 3), d = new UUID(0, 4);
        assertTrue(ties.hatched(a, GlobalPos.of(Level.OVERWORLD, new BlockPos(0, 64, 0)), 0).isEmpty());
        assertEquals(java.util.List.of(a), ties.hatched(b, GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, 1)), 600));
        assertTrue(ties.hatched(c, GlobalPos.of(Level.OVERWORLD, new BlockPos(9, 64, 0)), 600).isEmpty());
        assertTrue(ties.hatched(d, GlobalPos.of(Level.NETHER, new BlockPos(1, 64, 0)), 600).isEmpty());
        ties.put(a, c, Tie.met(6, 1)).strains(Tie.Cause.FOOD, 4, 50);
        ties.life(a).mourning = mourning(WARM);
        ties.life(a).tell(Life.Event.SIBLINGS, b, "Hades", 2);
        Ties read = Ties.load(ties.save(new CompoundTag(), net.minecraft.core.RegistryAccess.EMPTY), net.minecraft.core.RegistryAccess.EMPTY);
        assertTrue(read.between(b, a).friends());
        assertEquals(4, read.between(c, a).friction(), 1e-9);
        assertEquals(Tie.Word.WARY, read.between(a, c).word());
        assertEquals("Mytra", read.life(a).mourning.name);
        assertEquals(new Life.Line(Life.Event.SIBLINGS, b, "Hades", 2), read.life(a).lines().getFirst());
        read.forget(a);
        assertNull(read.between(a, b));
    }
    @Test void everythingThereIsToTellHasItsWordsWithBothNames() throws Exception {
        for (String lang : new String[]{"en_us", "pt_br"}) {
            var words = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/merlins_inferno/lang/" + lang + ".json"))).getAsJsonObject();
            for (Life.Event event : Life.Event.values()) {
                String said = words.get(event.key()).getAsString();
                assertEquals(event == Life.Event.FAVOURITE ? 1 : 2, said.split("%s", -1).length - 1, lang + " " + event);
            }
        }
    }

    @Test
    void whomItMetIsNotPushedOut() {
        Life life = new Life();
        java.util.UUID other = java.util.UUID.randomUUID();
        assertTrue(life.tell(Life.Event.MET, other, "Mytra", 3));
        for (int day = 4; day < 30; day++) life.tell(Life.Event.PLAYED, other, "Mytra", day);
        for (Life one : new Life[]{life, Life.load(life.save())}) {
            assertEquals(Life.MOST + 1, one.lines().size());
            assertEquals(new Life.Line(Life.Event.MET, other, "Mytra", 3), one.lines().getLast());
        }
        var hades = net.minecraft.network.chat.Component.literal("Hades");
        String[] keys = {"met", "met_yesterday", "met_ago"};
        for (int i = 0; i < 3; i++) assertTrue(Company.met(hades, "Mytra", i).getContents().toString().contains("ties." + keys[i] + "'"), Company.met(hades, "Mytra", i).toString());
    }
}
