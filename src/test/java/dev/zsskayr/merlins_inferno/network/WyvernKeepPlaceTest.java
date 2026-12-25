package dev.zsskayr.merlins_inferno.network;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.SavedPlace;
import java.util.List;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class WyvernKeepPlaceTest {
    @Test void aPlaceToldOfIsKeptAsAFavorite() {
        var out = WyvernTripPayload.kept(List.of(), WyvernTripPayload.keep(Level.OVERWORLD, 7216, -5984, "Circe House"), l -> true);
        assertEquals(1, out.size());
        SavedPlace place = out.getFirst();
        assertEquals("Circe House", place.name());
        assertEquals(Level.OVERWORLD, place.dimension());
        assertEquals(7216, place.pos().getX());
        assertEquals(-5984, place.pos().getZ());
        assertTrue(place.favorite());
    }
    @Test void onlyPlacesOfThisWorld() {
        assertTrue(WyvernTripPayload.kept(List.of(), WyvernTripPayload.keep(Level.NETHER, 1, 1, "A"), l -> false).isEmpty());
        assertTrue(WyvernTripPayload.kept(List.of(), WyvernTripPayload.keep(Level.OVERWORLD, Integer.MIN_VALUE, 1, "A"), l -> true).isEmpty());
        for (String name : List.of("", "A", "not:a:key A", "minecraft:overworld ")) assertTrue(WyvernTripPayload.kept(List.of(), new WyvernTripPayload(WyvernTripPayload.KEEP, 1, 1, name), l -> true).isEmpty(), name);
    }
}
