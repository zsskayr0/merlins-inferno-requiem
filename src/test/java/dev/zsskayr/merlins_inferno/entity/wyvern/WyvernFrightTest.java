package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WyvernFrightTest {
    @Test void itIsAfraidForTenSecondsAndForAsLongAsTheOtherIsClose() {
        int far = WyvernFright.LASTS, ticks = 0;
        while (far > 0) {
            far = WyvernFright.left(far, true, 30);
            ticks++;
        }
        assertEquals(200, ticks);
        int close = WyvernFright.LASTS;
        for (int i = 0; i < 2000; i++) close = WyvernFright.left(close, true, 3);
        assertEquals(WyvernFright.CLOSE_BY, close);
        assertEquals(WyvernFright.SOON_OVER, WyvernFright.left(WyvernFright.LASTS, false, 0), "the one it fears is dead");
    }
    @Test void itKeepsItsOwnerBetweenThem() {
        Vec3 to = WyvernFright.behind(new Vec3(10, 64, 0), new Vec3(4, 70, 0), 3);
        assertEquals(13, to.x, 1e-9);
        assertEquals(64, to.y);
        assertEquals(0, to.z, 1e-9);
    }
    @Test void itRunsStraightFromItUnlessThatWayIsShut() {
        assertEquals(1, WyvernFright.way(1, yaw -> true));
        // a wall across: all within a quarter turn to one side is shut
        double way = WyvernFright.way(1, yaw -> Vec.wrap(yaw - 1) < -.7);
        assertEquals(0, way, 1e-9);
        assertEquals(1, WyvernFright.way(1, yaw -> false), "cornered");
    }
    @Test void onlyTheYoungRun() {
        for (var stage : WyvernAge.Stage.values()) assertEquals(stage.ordinal() < WyvernAge.Stage.YOUNG_ADULT.ordinal(), !WyvernAge.fights(stage.fromDay), stage.name());
    }
    @Test void everyKindHasTheClipsOfAFall() {
        for (var kind : WyvernSpecies.values()) {
            for (String clip : new String[]{"death_fall", "exhausted_collapse", "exhausted_down", "exhausted_extreme", "exhausted_ease", "exhausted_recover", "death_last"}) assertNotNull(kind.library.clip(clip), kind + " " + clip);
            assertTrue(kind.library.clip("exhausted_down").loop() && kind.library.clip("exhausted_extreme").loop());
        }
    }
}
