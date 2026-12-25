package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.TemperWord;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Manners;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class WyvernTemperTest {
    private static Individuality born(Personality p, RandomSource random) { return new Individuality(p, List.of(CreatureTraits.ROBUST), Temperament.born(p, random)); }

    /** Born under a name it goes by that name, near enough to its fellows to be known for one, and no two are the same. */
    @Test void bornItGoesByItsName() {
        RandomSource random = RandomSource.create(5);
        for (Personality p : Personality.values()) {
            double least = 1e9, most = 0, tends = 0;
            for (int i = 0; i < 2000; i++) {
                Individuality one = born(p, random);
                assertSame(p, one.with(one.temperament()).personality());
                for (Scale s : Scale.values()) assertTrue(one.temperament().now(s) >= 0 && one.temperament().now(s) <= 100);
                int reach = WyvernHome.reach(WyvernHome.USUAL, one);
                assertTrue(reach >= 100 && reach <= 500 && reach % 10 == 0);
                least = Math.min(least, reach);
                most = Math.max(most, reach);
                Manners m = Manners.of(one);
                assertEquals(p.name(), m.name());
                for (double likely : new double[]{m.tends, m.shows, m.leads, m.spins, m.triumph, m.alarm}) assertTrue(likely >= 0 && likely <= 1);
                tends += m.tends / 2000;
                for (WyvernSpecies kind : WyvernSpecies.values()) {
                    WyvernPost post = WyvernPost.of(kind, one);
                    assertEquals(1, Math.hypot(post.out(), post.back()), 1e-9);
                }
            }
            System.out.printf(Locale.ROOT, "%-10s goes %.0f to %.0f m from home (the fixed one %d m), looks after its owner %.2f (%.2f)%n", p, least, most, WyvernHome.reach(WyvernHome.USUAL, p), tends, Manners.of(p).tends);
            assertEquals(Manners.of(p).tends, tends, .15);
        }
    }
    /** One that stands exactly on a mark has that personality's own numbers. */
    @Test void onTheMarkNothingChanges() {
        for (Personality p : Personality.values()) {
            Individuality plain = new Individuality(p, List.of());
            assertEquals(WyvernPost.of(WyvernSpecies.BOREAL, p), WyvernPost.of(WyvernSpecies.BOREAL, plain));
            CompoundTag tag = plain.save();
            CompoundTag its = new CompoundTag();
            its.putIntArray("Birth", switch (p) {
                case BOLD -> new int[]{55, 90, 50, 55, 60}; case CALM -> new int[]{15, 55, 65, 30, 35}; case AGGRESSIVE -> new int[]{90, 70, 30, 35, 35};
                case CAUTIOUS -> new int[]{25, 15, 60, 30, 15}; case CURIOUS -> new int[]{35, 50, 50, 90, 75};
            });
            tag.put(Temperament.TAG, its);
            Individuality marked = Individuality.load(tag, "solstice");
            assertEquals(WyvernHome.reach(4, p), WyvernHome.reach(4, marked), 5);
            assertEquals(Manners.of(p).tends, Manners.of(marked).tends, 1e-6);
            assertEquals(Manners.of(p).spins, Manners.of(marked).spins, 1e-6);
        }
    }
    /** However much of one thing it lives through, never more than thirty points; and left alone it is itself again. */
    @Test void lifeHasItsLimit() {
        Individuality one = born(Personality.CALM, RandomSource.create(2));
        Temperament t = one.temperament();
        for (int i = 0; i < 1000; i++) t = t.felt(Scale.AGGRESSION, .4).felt(Scale.COURAGE, -5);
        assertTrue(t.now(Scale.AGGRESSION) - t.birth(Scale.AGGRESSION) > 25 && t.now(Scale.AGGRESSION) - t.birth(Scale.AGGRESSION) <= 30);
        assertTrue(t.now(Scale.COURAGE) >= t.birth(Scale.COURAGE) - 30);
        double after = t.felt(Scale.COURAGE, 5).now(Scale.COURAGE);
        assertEquals(t.now(Scale.COURAGE) + 5, after, 1e-6, "the way back is not made harder");
        double gone = t.now(Scale.AGGRESSION) - t.birth(Scale.AGGRESSION);
        Temperament later = t;
        for (int i = 0; i < 180; i++) later = later.settled(1);
        assertEquals(gone / 2, later.now(Scale.AGGRESSION) - later.birth(Scale.AGGRESSION), .01);
        for (int i = 0; i < 6000; i++) later = later.settled(1);
        for (Scale s : Scale.values()) assertEquals(later.birth(s), later.now(s), .02);
    }
    /** Hours of different lives: what each makes of the same animal. */
    @Test void livesTell() {
        for (String life : new String[]{"war", "travel", "left"}) {
            Individuality one = born(Personality.CALM, RandomSource.create(11));
            String was = one.temperament().toString();
            for (int m = 1; m <= 600; m++) {
                Temperament t = one.temperament().settled(1);
                switch (life) {
                    case "war" -> { if (m % 2 == 0) t = t.felt(Scale.COURAGE, .5).felt(Scale.AGGRESSION, .4); }
                    case "travel" -> { t = t.felt(Scale.CURIOSITY, .25).felt(Scale.COMPANIONSHIP, .2).felt(Scale.PLAY, .03); if (m % 5 == 0) t = t.felt(Scale.CURIOSITY, .8).felt(Scale.PLAY, .6).felt(Scale.COMPANIONSHIP, .4); }
                    default -> t = t.felt(Scale.COMPANIONSHIP, -.1);
                }
                one = one.with(t);
                if (m == 120 || m == 600) System.out.printf(Locale.ROOT, "%s, %d h: %s, %s (from %s), goes %d m%n", life, m / 60, one.personality(), t, was, WyvernHome.reach(4, one));
            }
            Temperament t = one.temperament();
            Scale told = switch (life) { case "war" -> Scale.COURAGE; case "travel" -> Scale.CURIOSITY; default -> Scale.COMPANIONSHIP; };
            assertTrue(Math.abs(t.now(told) - t.birth(told)) > 8, life);
        }
    }
    /** Ten hours of one kind of life make some of them go by another name, and most keep theirs. */
    @Test void someChangeTheirName() {
        double[][] lives = {{.2, .25, 0, 0, 0}, {0, 0, .28, .41, .15}, {0, 0, -.1, 0, 0}};
        int changed = 0, all = 0;
        for (Personality p : Personality.values()) for (int l = 0; l < lives.length; l++) {
            RandomSource random = RandomSource.create(20 + l);
            var names = new java.util.TreeMap<Personality, Integer>();
            for (int i = 0; i < 200; i++) {
                Individuality one = born(p, random);
                for (int m = 0; m < 600; m++) {
                    Temperament t = one.temperament().settled(1);
                    for (Scale s : Scale.values()) t = t.felt(s, lives[l][s.ordinal()]);
                    one = one.with(t);
                }
                names.merge(one.personality(), 1, Integer::sum);
                all++;
                if (one.personality() != p) changed++;
            }
            System.out.println(p + " after a life of " + new String[]{"war", "travel", "being left"}[l] + ": " + names);
        }
        assertTrue(changed > all * .05 && changed < all * .5, changed + " of " + all);
    }
    /** The name does not come and go at the border between two. */
    @Test void theNameHolds() {
        Individuality one = born(Personality.CALM, RandomSource.create(3));
        RandomSource random = RandomSource.create(9);
        int changes = 0;
        for (int i = 0; i < 20000; i++) {
            Individuality next = one.with(one.temperament().felt(Scale.values()[random.nextInt(5)], random.nextDouble() * 1.6 - .8).settled(1));
            if (next.personality() != one.personality()) changes++;
            one = next;
        }
        System.out.println("names changed in 333 h of ups and downs: " + changes);
        assertTrue(changes < 60, "" + changes);
    }
    /** Saved whole, told in whole points, and one from before the scales is read as it was. */
    @Test void savedAndTold() {
        Individuality one = born(Personality.BOLD, RandomSource.create(4));
        one = one.with(one.temperament().felt(Scale.PLAY, 3.3));
        assertEquals(one, Individuality.load(one.save(), "solstice"));
        Individuality told = Individuality.decode(one.encode(), "solstice");
        for (Scale s : Scale.values()) assertEquals(one.temperament().now(s), told.temperament().now(s), .51);
        assertEquals(one.encode(), told.encode());
        Individuality old = Individuality.decode("bold;robust", "solstice");
        assertNull(old.temperament());
        assertEquals(List.of(CreatureTraits.ROBUST), old.traits());
        assertNull(Individuality.decode("bold;robust;1,2,x", "solstice").temperament());
        assertNull(one.with(Personality.CALM).temperament(), "a new one is drawn for it");
        assertSame(one.temperament(), one.with(List.of(CreatureTraits.ATHLETIC)).temperament());
    }

    // ---- the three words that only the scales can tell

    private static Individuality of(int aggression, int courage, int companionship, int curiosity, int play) {
        Temperament t = Temperament.chosen(aggression, courage, companionship, curiosity, play);
        return new Individuality(t.word(Personality.CALM), List.of(), t);
    }
    @Test void wordsBeginAtTheirBounds() {
        assertSame(TemperWord.PLAYFUL, of(40, 50, 50, 78, 78).shown());
        assertNotSame(TemperWord.PLAYFUL, of(40, 50, 50, 60, 77).shown());
        assertNotSame(TemperWord.PLAYFUL, of(40, 50, 50, 79, 78).shown(), "one still more curious is curious");
        assertSame(TemperWord.PROTECTIVE, of(40, 62, 62, 50, 40).shown());
        assertNotSame(TemperWord.PROTECTIVE, of(40, 61, 62, 50, 40).shown());
        assertNotSame(TemperWord.PROTECTIVE, of(40, 62, 61, 50, 40).shown());
        assertSame(TemperWord.INDEPENDENT, of(84, 60, 32, 40, 40).shown());
        assertNotSame(TemperWord.INDEPENDENT, of(85, 60, 32, 40, 40).shown(), "all fury is aggressive");
        assertNotSame(TemperWord.INDEPENDENT, of(40, 60, 33, 40, 40).shown());
        assertSame(TemperWord.PLAYFUL, of(40, 70, 70, 50, 80).shown(), "playful comes first");
        for (String id : new String[]{"protective", "independent", "playful"}) {
            assertNull(CreatureTraits.byId(id), "a word is no trait");
            assertNull(Personality.fromId(id), "nor a personality");
        }
    }
    /** A word is kept until five points past its bounds, and then it is gone. */
    @Test void wordsHoldForFivePoints() {
        Individuality playful = of(40, 50, 50, 30, 78), kind = of(40, 62, 62, 50, 40), lone = of(40, 60, 32, 40, 40);
        assertSame(TemperWord.PLAYFUL, playful.with(Temperament.chosen(40, 50, 50, 30, 73)).shown());
        assertNotSame(TemperWord.PLAYFUL, playful.with(Temperament.chosen(40, 50, 50, 30, 72)).shown());
        assertSame(TemperWord.PROTECTIVE, kind.with(Temperament.chosen(40, 57, 57, 50, 40)).shown());
        assertNotSame(TemperWord.PROTECTIVE, kind.with(Temperament.chosen(40, 57, 56, 50, 40)).shown());
        assertSame(TemperWord.INDEPENDENT, lone.with(Temperament.chosen(40, 60, 37, 40, 40)).shown());
        assertNotSame(TemperWord.INDEPENDENT, lone.with(Temperament.chosen(40, 60, 38, 40, 40)).shown());
        // up and down about the bound it says one and the same
        Individuality one = playful;
        for (int i = 0; i < 200; i++) assertSame(TemperWord.PLAYFUL, (one = one.with(Temperament.chosen(40, 50, 50, 30, 74 + i % 8))).shown());
    }
    /** How many of each kind go by which word when they are met. */
    @Test void howOftenEachWordIsMet() throws Exception {
        for (WyvernSpecies kind : WyvernSpecies.values()) {
            int[] weights = new int[5];
            try (var in = getClass().getResourceAsStream("/data/merlins_inferno/creature_individuality/" + kind.id() + ".json")) {
                var all = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject().getAsJsonObject("personality_weights");
                for (Personality p : Personality.values()) weights[p.ordinal()] = all.get(p.id()).getAsInt();
            }
            RandomSource random = RandomSource.create(77);
            int total = java.util.Arrays.stream(weights).sum(), many = 60000;
            var met = new java.util.EnumMap<TemperWord, Integer>(TemperWord.class);
            for (int i = 0; i < many; i++) {
                int at = random.nextInt(total), p = 0;
                while ((at -= weights[p]) >= 0) p++;
                met.merge(born(Personality.values()[p], random).shown(), 1, Integer::sum);
            }
            StringBuilder said = new StringBuilder(kind.id()).append(':');
            met.forEach((w, n) -> said.append(String.format(Locale.ROOT, " %s %.1f%%", w.id(), 100.0 * n / many)));
            System.out.println(said);
            for (TemperWord w : new TemperWord[]{TemperWord.PROTECTIVE, TemperWord.INDEPENDENT, TemperWord.PLAYFUL}) {
                double share = 100.0 * met.getOrDefault(w, 0) / many;
                assertTrue(share > 2 && share < 10, kind + " " + w + " " + share);
            }
        }
    }
    /** One scale set in the editor: that one alone, from birth on, and the word read off the scales as they stand. */
    @Test void aSingleScaleIsSet() {
        Individuality one = of(40, 70, 58, 50, 40).with(Temperament.chosen(40, 70, 58, 50, 40).felt(Scale.COURAGE, 6).felt(Scale.PLAY, -4));
        Individuality next = one.set(Scale.COMPANIONSHIP, 62);
        assertSame(TemperWord.PROTECTIVE, next.shown());
        for (Scale s : Scale.values()) if (s != Scale.COMPANIONSHIP) {
            assertEquals(one.temperament().birth(s), next.temperament().birth(s));
            assertEquals(one.temperament().now(s), next.temperament().now(s), 1e-9);
        }
        assertEquals(62, next.temperament().birth(Scale.COMPANIONSHIP));
        assertEquals(62, next.temperament().settled(6000).now(Scale.COMPANIONSHIP), 1e-9, "time does not undo it");
        assertNotSame(TemperWord.PROTECTIVE, next.set(Scale.COMPANIONSHIP, 61).shown(), "by hand there is no slack");
        assertEquals(next, Individuality.load(next.save(), "solstice"));
        assertEquals(next.shown(), Individuality.decode(next.encode(), "solstice").shown());
        assertEquals(100, one.set(Scale.PLAY, 140).temperament().birth(Scale.PLAY));
    }
    /** One saved before there were such words keeps all it was, and only its word is read anew. */
    @Test void anOldSaveKeepsItsScales() {
        Individuality one = of(40, 66, 66, 50, 40).with(List.of(CreatureTraits.ROBUST));
        CompoundTag tag = one.save();
        tag.remove("Shown");
        Individuality read = Individuality.load(tag, "solstice");
        assertEquals(one.temperament(), read.temperament());
        assertEquals(one.traits(), read.traits());
        assertSame(one.personality(), read.personality());
        assertSame(TemperWord.PROTECTIVE, read.shown());
    }
    /** Its owner is told when all is quiet, not twice in a while, and not of what they were too far off to see. */
    @Test void whenItsOwnerIsTold() {
        assertSame(WyvernManners.Tells.NOTHING, WyvernManners.tells(true, false, 0, true), "it is back to what it was");
        assertSame(WyvernManners.Tells.WAITS, WyvernManners.tells(false, true, 0, true), "a fight");
        assertSame(WyvernManners.Tells.WAITS, WyvernManners.tells(false, false, 1, true), "told not long ago");
        assertSame(WyvernManners.Tells.NOW, WyvernManners.tells(false, false, 0, true));
        assertSame(WyvernManners.Tells.NOTHING, WyvernManners.tells(false, false, 0, false), "too far off, and nothing later");
    }
}
