package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Manners;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sight;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeManners.Lead;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HydeMannersTest {
    private static Sight.Kind favourite(Personality p) {
        ToDoubleFunction<Sight.Kind> fond = kind -> Manners.of(p).fond(kind) * HydeTaste.of(kind);
        return Arrays.stream(Sight.Kind.values()).max(Comparator.comparingDouble(fond)).orElseThrow();
    }
    /** Lava, dens, game and burning land are the four it likes to show, whatever its temper; and its temper still tells. */
    @Test void itShowsWhatAHydeLikes() {
        var likes = Set.of(Sight.Kind.LAVA, Sight.Kind.DEN, Sight.Kind.PREY, Sight.Kind.LAND);
        for (Sight.Kind kind : Sight.Kind.values()) for (Sight.Kind like : likes) if (!likes.contains(kind)) assertTrue(HydeTaste.of(like) > HydeTaste.of(kind), like + " " + kind);
        assertEquals(Sight.Kind.PREY, favourite(Personality.AGGRESSIVE));
        assertEquals(Sight.Kind.DEN, favourite(Personality.CURIOUS));
        assertTrue(likes.contains(favourite(Personality.CALM)) && likes.contains(favourite(Personality.BOLD)));
        for (Personality p : Personality.values()) if (p != Personality.CAUTIOUS)
            assertTrue(Manners.of(Personality.CAUTIOUS).fond(Sight.Kind.HOME) > Manners.of(p).fond(Sight.Kind.HOME));
    }
    @Test void itLeadsThemOnlyWhereTheyCanGo() {
        for (Sight.Kind kind : List.of(Sight.Kind.KIN, Sight.Kind.BEAST, Sight.Kind.PREY, Sight.Kind.SKY)) assertFalse(HydeManners.leadsTo(kind));
        for (Sight.Kind kind : List.of(Sight.Kind.LAVA, Sight.Kind.DEN, Sight.Kind.LAND, Sight.Kind.HOME)) assertTrue(HydeManners.leadsTo(kind));
        assertTrue(HydeManners.arrives(Sight.Kind.DEN) > HydeManners.arrives(Sight.Kind.LAVA), "it keeps off a den that may have somebody in");
    }
    @Test void itGoesAheadAndWaits() {
        assertEquals(Lead.GO, HydeManners.lead(Sight.Kind.LAVA, 40, 4, 44, 45, 0, 10));
        assertEquals(Lead.WAIT, HydeManners.lead(Sight.Kind.LAVA, 30, 14, 44, 45, 0, 100));
        assertEquals(Lead.THERE, HydeManners.lead(Sight.Kind.LAVA, 5, 14, 19, 45, 0, 300));
        assertEquals(Lead.OVER, HydeManners.lead(Sight.Kind.LAVA, 30, 14, 44, 45, HydeManners.WAITS + 1, 300), "nobody came");
        assertEquals(Lead.OVER, HydeManners.lead(Sight.Kind.LAVA, 30, 4, 60, 45, 0, 300), "they went the other way");
        assertEquals(Lead.OVER, HydeManners.lead(Sight.Kind.LAVA, 30, 4, 34, 45, 0, HydeManners.ERRAND + 1));
    }
    @Test void theyTookItUp() {
        assertTrue(HydeManners.heeded(60, 1.2, 50, .2));
        assertTrue(HydeManners.heeded(60, .1, 30, .1));
        assertFalse(HydeManners.heeded(60, 1.2, 70, .2), "farther off than before");
        assertFalse(HydeManners.heeded(60, 1.2, 55, 1.2));
    }
    /** Followed from anywhere, the ring is gone round the way it was meant to, and not cut across. */
    @Test void itRunsRoundThem() {
        for (int dir : new int[]{1, -1}) for (double start : new double[]{2, 5, 9}) {
            Vec3 at = new Vec3(start, 0, 0);
            double was = 0, round = 0;
            for (int i = 0; i < 400; i++) {
                Vec3 way = HydeManners.onward(Vec3.ZERO, Math.atan2(at.z, at.x), dir, 5).subtract(at);
                at = at.add(way.normalize().scale(Math.min(way.length(), .5)));
                double now = Math.atan2(at.z, at.x);
                round += Math.IEEEremainder(now - was, 2 * Math.PI);
                was = now;
                if (i > 40) assertTrue(at.length() > 3.8 && at.length() < 5.5, "at " + at.length());
            }
            assertTrue(round * dir > 4 * Math.PI, "went " + round);
        }
    }
    @Test void everyoneCanRoarAndPlayInTheirOwnWay() {
        for (Personality p : Personality.values()) for (HydeAge.Stage age : HydeAge.Stage.values()) for (String pool : List.of("roar_stand", "play_stand", "joy_stand"))
            assertFalse(HydeLibrary.weights(pool, Set.of(p.id(), age.id(), "tame", "friends", "near")).isEmpty(), pool + " " + p + " " + age);
        assertEquals(Set.of("roar"), HydeLibrary.weights("roar_stand", Set.of("bold", "adult")).keySet());
        assertFalse(HydeLibrary.weights("play_stand", Set.of("bold", "adult")).keySet().stream().anyMatch(c -> c.startsWith("baby")));
        for (var event : List.of(HydeLife.Event.ROAR, HydeLife.Event.PLAY, HydeLife.Event.JOY)) {
            var life = new HydeLife();
            life.persona(new HydeLife.Persona(3, Set.of("bold", "adult", "tame", "friends")));
            life.rest(HydeMovementState.SIT);
            for (int i = 0; i < 80; i++) life.rest(HydeMovementState.SIT);
            // told as it is getting up: it is done once it stands
            life.on(event);
            boolean done = false;
            for (int i = 0; i < 110 && !done; i++) done = HydeLibrary.weights(event.name().toLowerCase() + "_stand", life.tags()).containsKey(life.rest(HydeMovementState.IDLE));
            assertTrue(done, event.name());
        }
    }
    @Test void theLandItLikesIsWritten() throws Exception {
        try (var in = getClass().getResourceAsStream("/data/merlins_inferno/tags/worldgen/biome/delights/hyde.json")) {
            var values = com.google.gson.JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject().getAsJsonArray("values");
            assertTrue(values.toString().contains("minecraft:is_nether") && values.toString().contains("hyde_habitat"));
        }
    }
}
