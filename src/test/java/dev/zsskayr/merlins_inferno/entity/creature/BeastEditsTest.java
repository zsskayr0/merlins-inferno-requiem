package dev.zsskayr.merlins_inferno.entity.creature;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeEffort;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEffort;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalTaming;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What the Beast Editor reaches into the creatures for. */
class BeastEditsTest {
    @Test void friendshipGoesUpAndDown() {
        var bond = new CreatureBond();
        bond.set(Friendship.BONDED);
        assertEquals(Friendship.UNEASY, bond.friendship(), "a wild one has no bond to set");
        bond.begin(new UUID(1, 2));
        bond.set(Friendship.BONDED);
        assertEquals(Friendship.BONDED, bond.friendship());
        bond.set(Friendship.TOLERANT);
        bond.live(CreatureBond.Experience.CARE, 1, null, 0);
        double points = bond.points();
        bond.set(Friendship.TOLERANT);
        assertEquals(points, bond.points(), "setting what it already is costs it nothing");
    }
    @Test void breathIsFilledAndEmptied() {
        var hyde = new HydeEffort();
        hyde.fill(0);
        assertTrue(hyde.tired());
        hyde.fill(99999);
        assertEquals(hyde.capacity(), hyde.reserve());
        assertFalse(hyde.tired());
        var krandal = new KrandalEffort();
        krandal.fill(0);
        assertTrue(krandal.tired());
        krandal.fill(krandal.capacity());
        assertEquals(1, krandal.share());
        assertFalse(krandal.tired());
    }
    @Test void roundsAreWonByOnePlayer() {
        var taming = new KrandalTaming();
        var player = new UUID(3, 4);
        taming.won(player, 9);
        assertEquals(KrandalTuning.TAMING_CYCLES - 1, taming.rounds());
        assertEquals(player, taming.challenger());
        assertTrue(taming.duelling());
        taming.won(player, 0);
        assertFalse(taming.duelling());
        assertNull(taming.challenger());
    }
}
