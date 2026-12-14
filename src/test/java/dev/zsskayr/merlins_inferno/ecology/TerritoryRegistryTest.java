package dev.zsskayr.merlins_inferno.ecology;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static dev.zsskayr.merlins_inferno.ecology.TerritoryTest.HYDE;
import static dev.zsskayr.merlins_inferno.ecology.TerritoryTest.WYVERN;
import static dev.zsskayr.merlins_inferno.ecology.TerritoryTest.den;
import static org.junit.jupiter.api.Assertions.*;

class TerritoryRegistryTest {
    @Test
    void aDenIsRegisteredOnceWhateverTheId() {
        var registry = new TerritoryRegistry();
        var first = registry.register(den(new BlockPos(10, 64, 10), 0));
        var again = registry.register(new Territory(UUID.randomUUID(), HYDE, new BlockPos(10, 64, 10), 20, "cavern", "x", 5));
        assertSame(first, again, "same anchor, same territory");
        assertEquals(1, registry.size());
    }

    @Test
    void spatialQueriesCrossCellBorders() {
        var registry = new TerritoryRegistry();
        // 127 and 128 sit in different 128-block cells.
        var a = registry.register(den(new BlockPos(127, 64, 0), 0));
        var b = registry.register(den(new BlockPos(128, 64, 0), 0));
        var far = registry.register(den(new BlockPos(1000, 64, 1000), 0));
        var found = registry.near(new BlockPos(120, 64, 0), 30, t -> true);
        assertTrue(found.contains(a) && found.contains(b));
        assertFalse(found.contains(far));
        assertTrue(registry.near(new BlockPos(-5000, 64, -5000), 100, t -> true).isEmpty());
        // Negative coordinates index correctly too.
        var neg = registry.register(den(new BlockPos(-129, 64, -1), 0));
        assertTrue(registry.near(new BlockPos(-120, 64, 0), 20, t -> true).contains(neg));
    }

    @Test
    void atPicksTheContainingTerritoryOfTheSpecies() {
        var registry = new TerritoryRegistry();
        var hyde = registry.register(den(new BlockPos(0, 64, 0), 0));
        registry.register(new Territory(UUID.randomUUID(), WYVERN, new BlockPos(5, 64, 0), 30, "nest", "pair", 0));
        assertSame(hyde, registry.at(new BlockPos(10, 64, 0), HYDE, 0));
        assertNull(registry.at(new BlockPos(40, 64, 0), HYDE, 0));
        assertNotNull(registry.at(new BlockPos(30, 64, 0), WYVERN, 0), "species keep separate ground");
    }

    @Test
    void aCreatureLivesInOneTerritoryAtATime() {
        var registry = new TerritoryRegistry();
        var home = registry.register(den(new BlockPos(0, 64, 0), 0));
        var other = registry.register(den(new BlockPos(300, 64, 0), 0));
        UUID hyde = UUID.randomUUID();
        assertTrue(registry.join(home, hyde, "adult", BlockPos.ZERO, 10));
        assertTrue(registry.join(other, hyde, "adult", BlockPos.ZERO, 20));
        assertSame(other, registry.ofResident(hyde));
        assertEquals(Territory.State.VACANT, home.state());
        assertEquals(20, home.vacantSince());
        assertSame(other, registry.leave(hyde, 30));
        assertNull(registry.ofResident(hyde));
        assertNull(registry.leave(hyde, 40), "leaving twice is harmless");
    }

    @Test
    void saveAndLoadKeepIndexesAndResolveDoubleMembership() {
        var registry = new TerritoryRegistry();
        var a = registry.register(den(new BlockPos(0, 64, 0), 0));
        var b = registry.register(den(new BlockPos(500, 64, 0), 0));
        UUID shared = UUID.randomUUID(), solo = UUID.randomUUID();
        registry.join(a, shared, "adult", BlockPos.ZERO, 1);
        registry.join(b, solo, "adult", BlockPos.ZERO, 1);
        // Corrupt: the same animal listed in both (an old crash, a hand-edited file).
        b.join(shared, "adult", BlockPos.ZERO, 2);
        var tag = registry.save(new CompoundTag(), null);
        var copy = TerritoryRegistry.load(tag, null);
        assertEquals(2, copy.size());
        assertEquals(a.id(), copy.ofResident(shared).id(), "first record keeps it");
        assertNull(copy.find(b.id()).resident(shared));
        assertEquals(b.id(), copy.ofResident(solo).id());
        assertNotNull(copy.atAnchor(new BlockPos(500, 64, 0)));
        assertFalse(copy.near(new BlockPos(0, 64, 0), 10, t -> true).isEmpty());
    }

    @Test
    void removedTerritoriesLeaveNoIndexBehind() {
        var registry = new TerritoryRegistry();
        var t = registry.register(den(new BlockPos(0, 64, 0), 0));
        UUID hyde = UUID.randomUUID();
        registry.join(t, hyde, "adult", BlockPos.ZERO, 1);
        registry.remove(t);
        assertNull(registry.ofResident(hyde));
        assertNull(registry.atAnchor(new BlockPos(0, 64, 0)));
        assertTrue(registry.near(BlockPos.ZERO, 50, x -> true).isEmpty());
    }
}
