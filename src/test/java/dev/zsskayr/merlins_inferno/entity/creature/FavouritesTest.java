package dev.zsskayr.merlins_inferno.entity.creature;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class FavouritesTest {
    private static final UUID ME = new UUID(0, 1), HADES = new UUID(0, 2), MYTRA = new UUID(0, 3);
    private static final long DAY = CreatureBond.DAY;

    @Test void itIsTheOneLivedMostWithOfLate() {
        var all = new Favourites();
        assertFalse(all.live(ME, HADES, 3, 0));
        assertNull(all.of(ME));
        assertTrue(all.live(ME, HADES, 2, 1));
        assertEquals(HADES, all.of(ME));
        assertFalse(all.live(ME, MYTRA, 5.5, 2), "one that is only just ahead does not take its place");
        assertEquals(HADES, all.of(ME));
        assertTrue(all.live(ME, MYTRA, 3, 3));
        assertFalse(all.live(ME, MYTRA, 1, 4), "told once");
        // days with the first one alone bring it back
        for (int d = 1; d < 8; d++) all.live(ME, HADES, 3, d * DAY);
        assertEquals(HADES, all.of(ME));
        assertNull(all.of(MYTRA));
    }
    @Test void theDeadAreLetGoAndTheRestIsSaved() {
        var all = new Favourites();
        all.live(ME, HADES, 6, 0);
        all.live(ME, MYTRA, 2, 0);
        var read = Favourites.load(all.save(new CompoundTag(), null), null);
        assertEquals(HADES, read.of(ME));
        read.forget(HADES);
        assertNull(read.of(ME));
        assertTrue(read.live(ME, MYTRA, 2.5, 10));
    }
}
