package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.Fright;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEscape;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Fallen, saved, afraid and off with its owner: what of it needs no world. */
class HydeFallTest {
    private static List<String> play(HydeMotion motion, int ticks) {
        List<String> clips = new ArrayList<>();
        for (int i = 0; i < ticks; i++) {
            motion.tick(HydeMovementState.IDLE, 0, 0, 0, 0);
            if (clips.isEmpty() || !clips.getLast().equals(motion.clip())) clips.add(motion.clip());
        }
        return clips;
    }
    @Test void itFallsLiesAndGetsUpInTheTimeTheServerGivesIt() {
        var motion = new HydeMotion();
        play(motion, 5);
        motion.fallen(true);
        assertEquals(List.of("death", "sleep_side"), play(motion, 1200));
        assertFalse(motion.eyesShut() && motion.life().asleep(), "it is awake");
        motion.fallen(false);
        var up = play(motion, HydeMotion.RISES);
        assertEquals(List.of("side_rise", "lie_rise"), up.subList(0, 2));
        assertEquals(3, up.size(), "on its feet when the server lets it go: " + up);
        assertFalse(motion.clip().contains("rise"));
    }
    @Test void oneThatLayThereAlreadyDoesNotFallAgain() {
        var motion = new HydeMotion();
        motion.fallen(true);
        assertEquals(List.of("sleep_side"), play(motion, 100));
        motion.die();
        assertEquals(List.of("sleep_side"), play(motion, 60));
        assertEquals(0, motion.rate(), "its breath has stopped");
    }
    @Test void oneThatFallsAtARunFallsRunning() {
        var motion = new HydeMotion();
        for (int i = 0; i < 20; i++) motion.tick(HydeMovementState.RUN, .4F, 0, 0, 0);
        motion.fallen(true);
        assertEquals("death_run", motion.clip());
    }
    @Test void oneAsleepIsAwakeOnceItIsDown() {
        var motion = new HydeMotion();
        for (int i = 0; i < 4000 && !motion.life().asleep(); i++) motion.tick(HydeMovementState.LIE, 0, 0, 0, 0);
        assertTrue(motion.life().asleep());
        motion.fallen(true);
        assertFalse(motion.life().asleep());
    }
    @Test void onlyThoseTooSmallToCarryAnybodyHide() {
        for (var stage : HydeAge.Stage.values()) assertEquals(!HydeAge.rideable(stage.fromTicks()), HydeAge.hides(stage.fromTicks()), stage.name());
    }
    @Test void itKeepsItsOwnerBetweenThem() {
        Vec3 to = Fright.behind(new Vec3(10, 64, 0), new Vec3(4, 70, 0), 3);
        assertEquals(new Vec3(13, 64, 0), to);
        assertEquals(Fright.CLOSE_BY, Fright.left(Fright.CLOSE_BY, true, 3), "as long as that one is close");
        assertEquals(Fright.SOON_OVER, Fright.left(Fright.LASTS, false, 0), "that one is gone");
    }
    /** On open ground it has carried them far enough before its time and its breath are up, straight away from what hunts them. */
    @Test void itCarriesThemOffInTimeAndOnOneBreath() {
        double yaw = WyvernEscape.away(List.of(new double[]{0, -4}), Vec.fromGameYaw(180), way -> 1);
        var effort = new HydeEffort();
        var motion = new HydeLocomotion.Motion(0, 0, 0, 180, HydeMovementState.IDLE, false, 0);
        double x = 0, z = 0, back = 0;
        int ticks = 0;
        while (Math.hypot(x, z) < HydeEscape.AWAY && ticks < HydeEscape.CARRIES) {
            motion = HydeLocomotion.step(motion, HydeEscape.run(Vec.toGameYaw(yaw)), true, 1, 1, HydeLocomotion.Jump.NONE, HydeTuning.BASE_SPRINT, false, effort.tuning().handling());
            x += motion.x();
            z += motion.z();
            back = Math.min(back, z);
            effort.tick(true, Math.hypot(motion.x(), motion.z()), true, false);
            ticks++;
        }
        System.out.printf("%.0f m away in %.1f s, %d of %d breath left%n", Math.hypot(x, z), ticks / 20.0, effort.reserve() / 10, effort.capacity() / 10);
        assertTrue(ticks < HydeEscape.CARRIES, "it takes " + ticks);
        assertTrue(z > .8 * HydeEscape.AWAY, "away from it: " + z);
        assertTrue(back > -4, "not into it while it turns: " + back);
        assertTrue(effort.reserve() > effort.capacity() * (1 - HydeEscape.KEEPS), "it takes no more breath than it asks for");
    }
}
