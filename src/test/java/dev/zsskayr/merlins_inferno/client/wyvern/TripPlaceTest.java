package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.SavedPlace;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class TripPlaceTest {
    @Test void everyNumberHasItsUnit() {
        assertEquals("410 m \u00b7 14 s", TripPlace.told(410, 14.3));
        assertEquals("999 m", TripPlace.distance(999.4));
        assertEquals("1.0 km", TripPlace.distance(999.6));
        assertEquals("3.5 km \u00b7 2 min", TripPlace.told(3480, 121.7));
        assertEquals("120 km", TripPlace.distance(120_000));
        assertEquals("59 s", TripPlace.time(59.4));
        assertEquals("1 min", TripPlace.time(59.6));
        assertEquals("1 h", TripPlace.time(3599));
        assertEquals("1 h 10 min", TripPlace.time(4200));
    }

    @Test void placesAreKeptCleanAndInOrder() {
        List<SavedPlace> all = List.of();
        all = SavedPlace.with(all, "Far", Level.OVERWORLD, new BlockPos(900, 70, 0));
        all = SavedPlace.with(all, "  Near\u00a7\n ", Level.OVERWORLD, new BlockPos(50, 70, 0));
        all = SavedPlace.with(all, "Loved", Level.OVERWORLD, new BlockPos(2000, 70, 0));
        all = SavedPlace.with(all, "Fort", Level.NETHER, BlockPos.ZERO);
        assertSame(all, SavedPlace.with(all, " \u00a7 ", Level.OVERWORLD, BlockPos.ZERO));
        assertEquals("Near", all.get(1).name());
        all = SavedPlace.favored(all, 3);
        var places = all.stream().map(TripPlace::of).toList();
        assertEquals(List.of("Loved", "Near", "Far"), TripPlace.sorted(places, Level.OVERWORLD, p -> true, 0, 0).stream().map(TripPlace::name).toList());
        assertEquals(List.of("Loved"), TripPlace.sorted(places, Level.OVERWORLD, TripPlace::favorite, 0, 0).stream().map(TripPlace::name).toList());
        assertEquals(1, TripPlace.sorted(places, Level.NETHER, p -> true, 0, 0).size());
        // a number is not handed out again while its place is on the list
        all = SavedPlace.with(SavedPlace.without(all, 2), "New", Level.OVERWORLD, BlockPos.ZERO);
        assertEquals(all.size(), all.stream().mapToInt(SavedPlace::id).distinct().count());
        for (int i = 0; i < 100; i++) all = SavedPlace.with(all, "p" + i, Level.OVERWORLD, BlockPos.ZERO);
        assertEquals(SavedPlace.MOST, all.size());
        assertEquals(SavedPlace.LONGEST, SavedPlace.clean("x".repeat(60)).length());
    }

    @Test void aMapsNamesAndColoursAreMadeToFitThePaper() {
        assertEquals("Home", TripPlace.plain(" \u00a7aHome\n"));
        assertEquals("Waypoint", TripPlace.plain("\u00a7r "));
        assertEquals("Waypoint", TripPlace.plain(null));
        assertEquals(SavedPlace.LONGEST, TripPlace.plain("x".repeat(60)).length());
        var white = new TripPlace("k", "W", TripPlace.inked(0xffffff), Level.OVERWORLD, 0, 0, false, 0, "");
        var black = new TripPlace("k", "B", TripPlace.inked(0), Level.OVERWORLD, 0, 0, false, 0, "");
        assertTrue(white.light());
        assertFalse(black.light());
        assertEquals(0xff, white.color() >>> 24);
    }
}
