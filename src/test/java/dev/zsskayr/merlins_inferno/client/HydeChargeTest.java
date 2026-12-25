package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Once a charge is over nothing red runs on without its Hyde. */
class HydeChargeTest {
    private static final Vec3 AHEAD = new Vec3(0, 0, 1);

    @Test void whatCameOffItStopsWithIt() {
        assertEquals(new Vec3(.1, .05, 0), HydeCharge.held(new Vec3(.1, .05, 3), AHEAD, 0));
        assertEquals(new Vec3(.1, .05, .5), HydeCharge.held(new Vec3(.1, .05, 3), AHEAD, .5));
        assertEquals(0, HydeCharge.held(new Vec3(0, 0, 3), AHEAD, -1).z, 1e-9, "a Hyde thrown back does not drag it along");
    }
    @Test void whatIsSlowerThanItOrFallsBehindIsLeftAlone() {
        var slow = new Vec3(.2, .1, .4);
        assertSame(slow, HydeCharge.held(slow, AHEAD, 2));
        var behind = new Vec3(0, 0, -.5);
        assertSame(behind, HydeCharge.held(behind, AHEAD, 0));
    }

    /** The line of an eye that goes at so many blocks a second and turns by so many degrees a tick, after a second of it at that many frames. */
    private static List<HydeCharge.Gaze> line(double speed, double turn, int frames) {
        var glint = new ArrayDeque<HydeCharge.Glint>();
        Vec3 at = Vec3.ZERO;
        double time = 0;
        for (int i = 0; i < frames; i++) {
            time += 20.0 / frames;
            Vec3 go = Vec3.directionFromRotation(0, (float) (turn * time));
            at = at.add(go.scale(speed / frames));
            HydeCharge.glance(glint, new HydeCharge.Glint(at, new Vec3(-go.z, 0, go.x), time));
        }
        return HydeCharge.gaze(glint, time, 1);
    }
    private static double length(List<HydeCharge.Gaze> line) {
        double all = 0;
        for (int i = 1; i < line.size(); i++) all += line.get(i).at().distanceTo(line.get(i - 1).at());
        return all;
    }

    @Test void itsEyesLeaveNoLineWhereItStandsOrWalks() {
        assertTrue(line(0, 0, 60).isEmpty());
        assertTrue(line(4, 0, 60).isEmpty());
    }
    @Test void theLineIsAsLongAsItIsFast() {
        double slow = length(line(20, 0, 60)), fast = length(line(55, 0, 60));
        assertEquals(55 / 20.0, fast / slow, .02);
        assertEquals(4, fast, .3);
    }
    @Test void theLineIsTheSameAtEveryFrameRate() {
        for (int frames : new int[]{30, 144, 400}) assertEquals(length(line(55, 0, 60)), length(line(55, 0, frames)), .05, frames + " frames a second");
    }
    @Test void theLineBendsWithTheTurn() {
        var straight = line(55, 0, 144);
        var bent = line(55, 9, 144);
        assertEquals(0, off(straight), 1e-6);
        assertTrue(off(bent) > .05, "off by " + off(bent));
    }
    /** How far the middle of it lies beside the way from its one end to the other. */
    private static double off(List<HydeCharge.Gaze> line) {
        Vec3 a = line.getFirst().at(), b = line.getLast().at(), way = b.subtract(a).normalize(), to = line.get(line.size() / 2).at().subtract(a);
        return to.subtract(way.scale(to.dot(way))).length();
    }
    @Test void itsSkullBurnsLowerWhileItStands() {
        assertEquals(.68, HydeCharge.skull(0), 1e-9);
        assertEquals(1, HydeCharge.skull(14), 1e-9);
        assertEquals(1, HydeCharge.skull(55), 1e-9);
    }
}
