package dev.zsskayr.merlins_inferno.entity.hyde;

import static dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Activity.*;
import static dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals.Ground.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Hunger, healing and prey choice, without a world. */
class HydeVitalsTest {
    private static int healed(HydeVitals v, HydeVitals.Activity a, HydeVitals.Ground g, float max, int ticks) {
        int total = 0;
        float health = max / 4;
        for (int i = 0; i < ticks; i++) {
            int now = v.tick(a, g, health + total, max, 1);
            total += now;
        }
        return total;
    }

    @Test void healingIsSlowAndTheBestFluidCountsOnce() {
        assertEquals(10, healed(new HydeVitals(), IDLE, NORMAL, 130, 3000), "1 HP / 15 s");
        assertEquals(20, healed(new HydeVitals(), IDLE, LAVA, 130, 3000), "1 HP / 7.5 s");
        assertEquals(30, healed(new HydeVitals(), IDLE, SOUL_LAVA, 130, 3000), "1 HP / 5 s");
        assertEquals(1 / 15.0, HydeVitals.perSecond(NORMAL, 130), 1e-9);
        assertEquals(1 / 5.0, HydeVitals.perSecond(SOUL_LAVA, 130), 1e-9);
    }

    @Test void healingFollowsTheRealMaximumSoEveryBodyTakesAsLong() {
        // A cub with half the health heals half as many points in the same time: the same share of its bar.
        assertEquals(5, healed(new HydeVitals(), IDLE, NORMAL, 65, 3000));
        assertEquals(12, healed(new HydeVitals(), IDLE, NORMAL, 156, 3000)); // a bigger body, same time to fill
        // Full from a quarter, the slowest case: 32.5 min in the open, 10.8 on Soul Lava. Never instant.
        double minutes = 130 * .75 / HydeVitals.perSecond(SOUL_LAVA, 130) / 60;
        assertTrue(minutes > 8, "soul lava minutes " + minutes);
    }

    @Test void anyFightPutsHealingBackTwentySeconds() {
        var v = new HydeVitals();
        v.combat();
        assertFalse(v.calm());
        assertEquals(0, healed(v, IDLE, SOUL_LAVA, 130, HydeVitals.REGEN_DELAY - 1), "nothing before 20 s, lava or not");
        assertEquals(1, healed(v, IDLE, NORMAL, 130, 1 + 300));
        // Fighting and charging hold it back on their own, even on Soul Lava.
        var busy = new HydeVitals();
        assertEquals(0, healed(busy, COMBAT, SOUL_LAVA, 130, 2000));
        assertEquals(0, healed(busy, CHARGE, SOUL_LAVA, 130, 2000));
        assertEquals(0, busy.calmTicks());
    }

    @Test void hungerNeverStopsHealing() {
        var starving = new HydeVitals();
        starving.hunger(0);
        var fed = new HydeVitals();
        fed.hunger(100);
        assertEquals(healed(fed, IDLE, NORMAL, 130, 3000), healed(starving, IDLE, NORMAL, 130, 3000));
        assertEquals(0, starving.hunger());
        assertEquals(HydeVitals.Condition.VERY_HUNGRY, starving.condition());
    }

    @Test void nothingHealsAtFullHealth() {
        var v = new HydeVitals();
        for (int i = 0; i < 1000; i++) assertEquals(0, v.tick(IDLE, SOUL_LAVA, 130, 130, 1));
    }

    private static double burnt(HydeVitals.Activity a, double size, int ticks) {
        var v = new HydeVitals();
        v.hunger(100);
        for (int i = 0; i < ticks; i++) v.tick(a, NORMAL, 130, 130, size);
        return 100 - v.hunger();
    }

    @Test void hungerBurnsSlowlyByActivity() {
        assertEquals(1, burnt(WALK, 1, 1200), 1e-9, "a point a minute walking");
        assertEquals(.25, burnt(REST, 1, 1200), 1e-9);
        assertEquals(.5, burnt(IDLE, 1, 1200), 1e-9);
        assertEquals(1.5, burnt(SPRINT, 1, 1200), 1e-9);
        assertEquals(1.5, burnt(CLIMB, 1, 1200), 1e-9);
        assertEquals(1, burnt(GLIDE, 1, 1200), 1e-9);
        assertEquals(2, burnt(COMBAT, 1, 1200), 1e-9);
        assertEquals(3, burnt(CHARGE, 1, 1200), 1e-9);
        assertEquals(.5, burnt(WALK, .3, 1200), 1e-9, "a cub eats half, never less");
        // Full to empty: 100 minutes walking, over five hours resting; an hour of sprinting still leaves a third.
        assertEquals(100, burnt(WALK, 1, 120_000), 1e-6);
        assertTrue(100 - burnt(SPRINT, 1, 72_000) > 9);
    }

    @Test void feedingStopsAtFullAndThresholdsAreHysteretic() {
        var v = new HydeVitals();
        v.hunger(95);
        assertEquals(5, v.feed(20), 1e-9);
        assertTrue(v.full());
        v.hunger(39.9);
        assertTrue(v.hungry() && !v.sated());
        v.hunger(55);
        assertFalse(v.hungry() || v.sated(), "between 40 and 70 it neither starts nor stops a hunt");
        v.hunger(70);
        assertTrue(v.sated());
        assertEquals(HydeVitals.Condition.SATIATED, HydeVitals.Condition.of(80));
        assertEquals(HydeVitals.Condition.SATISFIED, HydeVitals.Condition.of(50));
        assertEquals(HydeVitals.Condition.HUNGRY, HydeVitals.Condition.of(25));
        assertEquals(HydeVitals.Condition.VERY_HUNGRY, HydeVitals.Condition.of(24.9));
    }

    @Test void savesHungerSwitchAndClock() {
        var v = new HydeVitals();
        v.hunger(33.5);
        v.allowHunting(true);
        v.combat();
        for (int i = 0; i < 50; i++) v.tick(IDLE, NORMAL, 50, 130, 1);
        var copy = new HydeVitals();
        copy.load(v.save());
        assertEquals(v.hunger(), copy.hunger(), 1e-9);
        assertTrue(copy.allowHunting());
        assertEquals(50, copy.calmTicks());
        // A save from before vitals keeps what the new instance had.
        var fresh = new HydeVitals();
        fresh.hunger(61);
        fresh.load(new net.minecraft.nbt.CompoundTag());
        assertEquals(61, fresh.hunger(), 1e-9);
        assertFalse(fresh.allowHunting());
        assertTrue(fresh.calm());
    }

    // ---- prey choice

    private static double score(double worth, double distance, boolean dangerous, Personality p) {
        return HydeForaging.score(worth, distance, dangerous, p, 1, false);
    }

    @Test void nearGameBeatsAFarFavourite() {
        double pigNear = score(HydeForaging.FAVOURED, 4, false, Personality.CALM);
        double pigFar = score(HydeForaging.FAVOURED, 16, false, Personality.CALM);
        double cowNear = score(HydeForaging.ORDINARY, 4, false, Personality.CALM);
        double chickenAtFeet = score(HydeForaging.MINOR, 1, false, Personality.CALM);
        assertTrue(pigNear > pigFar && pigNear > cowNear);
        assertTrue(cowNear > pigFar, "a cow right there before a pig far off");
        assertTrue(chickenAtFeet > score(HydeForaging.FAVOURED, 30, false, Personality.CALM));
    }

    @Test void hoglinsAreWeighedByTemperamentAndCondition() {
        double[] byPersonality = new double[5];
        Personality[] order = {Personality.BOLD, Personality.AGGRESSIVE, Personality.CURIOUS, Personality.CALM, Personality.CAUTIOUS};
        for (int i = 0; i < 5; i++) byPersonality[i] = score(HydeForaging.FAVOURED, 8, true, order[i]);
        for (int i = 1; i < 5; i++) assertTrue(byPersonality[i - 1] > byPersonality[i], order[i].id());
        // A cautious one takes the cow at the same distance; a bold one the hoglin.
        assertTrue(score(HydeForaging.ORDINARY, 8, false, Personality.CAUTIOUS) > byPersonality[4]);
        assertTrue(byPersonality[0] > score(HydeForaging.ORDINARY, 8, false, Personality.BOLD));
        // Hurt or barely grown, even a bold one leaves the hoglin.
        assertTrue(HydeForaging.score(HydeForaging.FAVOURED, 8, true, Personality.BOLD, .3, false)
                < score(HydeForaging.ORDINARY, 8, false, Personality.BOLD));
        assertTrue(HydeForaging.score(HydeForaging.FAVOURED, 8, true, Personality.BOLD, 1, true) < byPersonality[0]);
    }

    // ---- data

    private static JsonObject resource(String path) throws Exception {
        Path file = Path.of("src/main/resources", path);
        try (var reader = new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @Test void dietIsRawPorkFirstAndNeverAboveFull() throws Exception {
        var values = resource("data/merlins_inferno/data_maps/item/hyde_food.json").getAsJsonObject("values");
        int pork = values.getAsJsonObject("minecraft:porkchop").get("hunger").getAsInt();
        assertEquals(20, pork);
        assertEquals(15, values.getAsJsonObject("minecraft:beef").get("hunger").getAsInt());
        assertEquals(10, values.getAsJsonObject("minecraft:chicken").get("hunger").getAsInt());
        assertEquals(25, values.getAsJsonObject("minecraft:cooked_porkchop").get("hunger").getAsInt());
        for (var raw : new String[] {"minecraft:beef", "minecraft:mutton", "minecraft:chicken", "minecraft:rabbit"})
            assertTrue(values.getAsJsonObject(raw).get("hunger").getAsInt() < pork, raw);
        for (var entry : values.entrySet()) {
            int hunger = entry.getValue().getAsJsonObject().get("hunger").getAsInt();
            assertTrue(hunger > 0 && hunger <= HydeVitals.MAX_HUNGER, entry.getKey());
        }
        assertFalse(values.has("minecraft:bread") || values.has("minecraft:apple"), "not every food is Hyde food");
    }

    @Test void preyTiersAreInTheTags() throws Exception {
        var prey = resource("data/merlins_inferno/tags/entity_type/hyde_prey.json").getAsJsonArray("values").toString();
        var favoured = resource("data/merlins_inferno/tags/entity_type/hyde_prey_favoured.json").getAsJsonArray("values").toString();
        var minor = resource("data/merlins_inferno/tags/entity_type/hyde_prey_minor.json").getAsJsonArray("values").toString();
        for (String id : new String[] {"pig", "hoglin", "cow", "sheep", "chicken", "rabbit"}) assertTrue(prey.contains("minecraft:" + id), id);
        assertTrue(favoured.contains("minecraft:pig") && favoured.contains("minecraft:hoglin"));
        assertTrue(minor.contains("minecraft:chicken") && minor.contains("minecraft:rabbit"));
        for (String forbidden : new String[] {"villager", "player", "wolf", "horse"}) assertFalse(prey.contains("minecraft:" + forbidden), forbidden);
    }
}
