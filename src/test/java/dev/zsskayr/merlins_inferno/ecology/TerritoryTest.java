package dev.zsskayr.merlins_inferno.ecology;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TerritoryTest {
    static final ResourceLocation HYDE = ResourceLocation.fromNamespaceAndPath("merlins_inferno", "hyde");
    static final ResourceLocation WYVERN = ResourceLocation.fromNamespaceAndPath("merlins_inferno", "fire_wyvern");

    static Territory den(BlockPos anchor, long now) {
        return new Territory(UUID.nameUUIDFromBytes(("t" + anchor.asLong()).getBytes()), HYDE, anchor, 20, "rock_shelter", "solitary_adult", now);
    }

    @Test
    void vacancyClockStartsWhenTheLastResidentLeaves() {
        var t = den(new BlockPos(0, 64, 0), 100);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertTrue(t.join(a, "mother", BlockPos.ZERO, 200));
        assertTrue(t.join(b, "cub", BlockPos.ZERO, 200));
        assertEquals(Territory.State.OCCUPIED, t.state());
        t.leave(a, 1000);
        assertEquals(Territory.State.OCCUPIED, t.state(), "one member is still home");
        t.leave(b, 5000);
        assertEquals(Territory.State.VACANT, t.state());
        assertEquals(5000, t.vacantSince());
        assertFalse(t.readyForSettlers(5000 + 71999, 72000), "never refilled before the cooldown");
        assertTrue(t.readyForSettlers(5000 + 72000, 72000));
    }

    @Test
    void anUnloadedResidentStillHoldsItsPlace() {
        var t = den(new BlockPos(0, 64, 0), 0);
        UUID a = UUID.randomUUID();
        t.join(a, "adult", BlockPos.ZERO, 10);
        t.seen(a, new BlockPos(5, 64, 5), 400, false);
        assertEquals(Territory.State.OCCUPIED, t.state());
        assertFalse(t.readyForSettlers(10_000_000, 0), "absence is not death");
    }

    @Test
    void abandonedGroundIsNeverResettled() {
        var t = den(new BlockPos(0, 64, 0), 0);
        t.abandon(50);
        assertFalse(t.join(UUID.randomUUID(), "adult", BlockPos.ZERO, 60));
        assertFalse(t.readyForSettlers(1_000_000, 0));
        t.forceVacant(70);
        assertTrue(t.join(UUID.randomUUID(), "adult", BlockPos.ZERO, 80), "debug override reopens it");
    }

    @Test
    void obstructionCountsOnlyConsecutiveFailures() {
        var t = den(BlockPos.ZERO, 0);
        assertEquals(1, t.obstruct(true));
        assertEquals(2, t.obstruct(true));
        assertEquals(0, t.obstruct(false));
    }

    @Test
    void containsUsesTheRadiusAndAMargin() {
        var t = den(new BlockPos(100, 64, 100), 0);
        assertTrue(t.contains(new BlockPos(119, 64, 100), 0));
        assertFalse(t.contains(new BlockPos(121, 64, 100), 0));
        assertTrue(t.contains(new BlockPos(121, 64, 100), 2));
        assertFalse(t.contains(new BlockPos(100, 100, 100), 0), "far above is not the same ground");
    }

    @Test
    void saveRoundTripsEverythingButTheLoadedHint() {
        var t = den(new BlockPos(-37, 71, 912), 5);
        UUID a = UUID.randomUUID();
        t.join(a, "mate", new BlockPos(-30, 71, 910), 42);
        t.resident(a).strikes = 2;
        t.nextBirth(9999);
        t.disturb(3);
        t.obstruct(true);
        var copy = Territory.load(t.save());
        assertNotNull(copy);
        assertEquals(t.id(), copy.id());
        assertEquals(t.anchor(), copy.anchor());
        assertEquals("rock_shelter", copy.site());
        assertEquals(Territory.State.OCCUPIED, copy.state());
        assertEquals(9999, copy.nextBirth());
        assertEquals(3, copy.disturbance());
        assertEquals(1, copy.obstructed());
        var r = copy.resident(a);
        assertEquals("mate", r.role);
        assertEquals(42, r.lastSeen);
        assertEquals(2, r.strikes);
        assertFalse(r.loaded, "nothing is loaded when a save is read");
    }

    @Test
    void unreadableRecordsAreDropped() {
        assertNull(Territory.load(new CompoundTag()));
        var tag = den(BlockPos.ZERO, 0).save();
        tag.putString("Species", "not a valid id!");
        assertNull(Territory.load(tag));
    }

    @Test
    void inconsistentStateIsRepairedOnLoad() {
        var t = den(BlockPos.ZERO, 0);
        var tag = t.save();
        tag.putString("State", "OCCUPIED");
        assertEquals(Territory.State.VACANT, Territory.load(tag).state(), "occupied with nobody listed is vacant");
    }
}
