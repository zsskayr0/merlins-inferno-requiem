package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightTrack;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import io.netty.buffer.Unpooled;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** What a client makes of a flight it is told about in pieces, late and in bursts. */
class FlightTrackTest {
    private static FlightState sent(FlightState s) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        s.write(buf);
        FlightState back = FlightState.read(buf);
        assertEquals(0, buf.readableBytes());
        return back;
    }

    @Test
    void playsAFlightWithoutAStutter() {
        Random random = new Random(5);
        FlightSim sim = new FlightSim(FlightSpecies.SOLSTICE, random::nextDouble);
        sim.p = Vec.of(0, 300, 0);
        FlightTrack track = new FlightTrack();
        ArrayDeque<FlightState> wire = new ArrayDeque<>();
        List<FlightState> passed = new ArrayList<>();
        double[] was = null, step = null;
        int told = 0;
        for (int tick = 0; tick < 1200; tick++) {
            sim.step(new FlightInput(Math.sin(tick * .01) * 2, Math.sin(tick * .017) * .5, true, false, tick % 300 > 150, false, 0, 0), .05);
            sim.events.clear();
            FlightState s = sim.state();
            s.happened = tick % 7 == 0 ? 1 : 0;
            told += s.happened;
            wire.add(sent(s));
            // one packet in four waits for the next
            if (random.nextInt(4) > 0) while (!wire.isEmpty()) track.receive(wire.poll());
            track.tick(true, passed::add);
            FlightState now = track.now();
            if (now == null) continue;
            assertTrue(Math.abs(s.time - now.time) < .26, "never far behind");
            if (was != null) {
                double[] d = Vec.mad(now.p, was, -1);
                if (step != null && tick > 20) assertTrue(Vec.len(Vec.mad(d, step, -1)) < .06 * 20 * .05 * Math.max(20, sim.speed),
                        "an even pace at " + tick + ": " + Vec.len(d) + " after " + Vec.len(step));
                step = d;
            }
            was = now.p;
        }
        while (!wire.isEmpty()) track.receive(wire.poll());
        for (int i = 0; i < 8 && !track.played(); i++) track.tick(false, passed::add);
        assertTrue(track.played());
        assertEquals(told, passed.stream().mapToInt(s -> s.happened).sum(), "everything that happened is heard once");
        assertEquals(sim.p[0], track.now().p[0], 1e-9);
        assertEquals(sim.p[1], track.now().p[1], 1e-9);
        track.clear();
        assertFalse(track.ready());
    }

    @Test
    void aViewIsTheTurnItCameFrom() {
        Random random = new Random(3);
        for (int i = 0; i < 500; i++) {
            double[] q = Vec.qunit(new double[]{random.nextGaussian(), random.nextGaussian(), random.nextGaussian(), random.nextGaussian()});
            double[] v = Vec.view(q), back = Vec.ofView(v[0], v[1], v[2]);
            double same = Math.abs(q[0] * back[0] + q[1] * back[1] + q[2] * back[2] + q[3] * back[3]);
            assertEquals(1, same, 1e-9);
        }
        // the right wing down is a lean to the right
        assertEquals(.4, Vec.view(Vec.qaxis(Vec.of(0, 0, 1), -.4))[2], 1e-9);
        for (float yaw = -170; yaw < 180; yaw += 35) assertEquals(yaw, Vec.toGameYaw(Vec.fromGameYaw(yaw)), 1e-3);
    }
}
