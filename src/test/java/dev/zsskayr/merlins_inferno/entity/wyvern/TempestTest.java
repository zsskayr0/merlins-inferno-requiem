package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernModel;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightBody;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Gestures;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What the Tempest does that no other of its kind does, against what was settled for it. */
class TempestTest {
    private static Reader open(String name) {
        return new InputStreamReader(Objects.requireNonNull(TempestTest.class.getResourceAsStream("/assets/merlins_inferno/wyvern/" + name + ".json"), name), StandardCharsets.UTF_8);
    }
    private static FlightSim flying(FlightSpecies kind) {
        FlightSim sim = new FlightSim(kind, () -> .5);
        sim.guided = true;
        sim.p = Vec.of(0, 400, 0);
        sim.v = Vec.of(0, 0, -30);
        return sim;
    }
    private static FlightInput level(boolean fast) { return new FlightInput(0, 0, true, false, fast, false, 0, 0); }
    private static void fly(FlightSim sim, FlightInput in, double seconds) { for (int i = 0; i < seconds * 60; i++) sim.step(in, 1 / 60.0); }

    @Test void cruisesAndBreaksTheBarrierWithItsWingsAlone() {
        FlightSim sim = flying(FlightSpecies.TEMPEST);
        fly(sim, level(false), 25);
        assertEquals(65, sim.speed, 4);
        assertFalse(sim.supersonic);
        double breath = sim.stamina;
        fly(sim, level(true), 15);
        System.out.println("fast " + sim.speed + " for " + (breath - sim.stamina) + " of breath in 15 s");
        assertEquals(92, sim.speed, 5);
        assertTrue(sim.supersonic);
        assertTrue(sim.stamina > 0);
        FlightSim other = flying(FlightSpecies.SOLSTICE);
        fly(other, level(true), 30);
        assertFalse(other.supersonic);
    }
    @Test void itsBreathThrowsItOn() {
        FlightSim sim = flying(FlightSpecies.TEMPEST);
        fly(sim, level(true), 25);
        assertTrue(sim.bolt(), "past the barrier too");
        double most = 0;
        for (int i = 0; i < 240; i++) {
            sim.step(level(true), 1 / 60.0);
            most = Math.max(most, sim.speed);
        }
        System.out.println("thrown to " + most);
        assertEquals(135, most, 10);
    }
    @Test void itsChargeThrowsItFurther() {
        for (int storm = 0; storm < 3; storm++) for (boolean slow : new boolean[]{true, false}) {
            FlightSim sim = flying(FlightSpecies.TEMPEST);
            sim.storm = storm;
            fly(sim, level(true), 25);
            if (slow) {
                for (int i = 0; i < 600 && sim.speed > FlightSpecies.TEMPEST.ready() + .5; i++) sim.step(level(false), 1 / 60.0);
            }
            assertTrue(sim.bolt());
            double top = 0, last = sim.speed, z = sim.p[2], jerk = 0;
            for (int i = 0; i < 360; i++) {
                sim.step(level(true), 1 / 60.0);
                top = Math.max(top, sim.speed);
                jerk = Math.max(jerk, last - sim.speed);
                last = sim.speed;
            }
            System.out.printf("thrown %s from %s to %.1f m/s, %.0f km/h, %.0f m in 6 s, slows by %.0f m/s2 at most%n", new String[]{"in fair weather", "in the rain", "in thunder"}[storm], slow ? "78" : "92", top, top * 3.6, Math.abs(sim.p[2] - z), jerk * 60);
            assertEquals(new double[]{475, 500, 527}[storm], top * 3.6, 4);
            fly(sim, level(true), 20);
            System.out.println("and 20 s later " + sim.speed);
            assertEquals(92, sim.speed, 6, "and then it is as fast as before");
        }
    }
    /** Half a turn at full speed, held as the pilot holds it: seconds, and the blocks it takes to the side. */
    private static double[] comesRound(FlightSpecies kind, boolean fast) {
        FlightSim sim = new FlightSim(kind, () -> .5);
        for (int i = 0; i < 800; i++) {
            sim.stamina = sim.capacity;
            sim.step(new FlightInput(0, 0, true, false, fast, false, 0, 0), .05);
        }
        double from = sim.p[0], wide = 0, time = 0;
        for (; time < 8 && sim.v[2] < Math.cos(Math.toRadians(10)) * sim.speed; time += .05) {
            sim.awake = 1;
            sim.stamina = sim.capacity;
            sim.step(new FlightInput(Math.toRadians(175), 0, true, false, fast, false, 0, 0), .05);
            wide = Math.max(wide, Math.abs(sim.p[0] - from));
        }
        return new double[]{time, wide};
    }

    @Test void comesRoundSoonerThanAVerdantButWider() {
        for (boolean fast : new boolean[]{false, true}) {
            double[] tempest = comesRound(FlightSpecies.TEMPEST, fast), verdant = comesRound(FlightSpecies.VERDANT, fast);
            assertTrue(tempest[0] < verdant[0], tempest[0] + " s against " + verdant[0]);
            assertTrue(tempest[1] > verdant[1] && tempest[1] < verdant[1] * 1.15, tempest[1] + " blocks against " + verdant[1]);
        }
    }

    @Test void divesPastItsFastest() {
        FlightSim sim = flying(FlightSpecies.TEMPEST);
        sim.p = Vec.of(0, 1500, 0);
        fly(sim, new FlightInput(0, -1.2, true, false, false, true, 0, 0), 9);
        System.out.println("dives at " + sim.speed);
        assertEquals(115, sim.speed, 9);
    }
    @Test void throwsItselfAsideAndGoesOn() {
        for (int dir : new int[]{-1, 1}) {
            FlightSim sim = flying(FlightSpecies.TEMPEST);
            fly(sim, level(false), 20);
            double x = sim.p[0], V = sim.speed;
            assertTrue(sim.dodge(dir));
            assertFalse(sim.dodge(dir), "not twice at once");
            int ticks = 0;
            for (; sim.dodging(); ticks++) sim.step(level(false), .05);
            System.out.println("aside " + (sim.p[0] - x) + " blocks in " + ticks + " ticks");
            assertEquals(8 * dir, sim.p[0] - x, 1.5);
            assertTrue(ticks <= 8);
            fly(sim, level(false), 1.6);
            assertEquals(V, sim.speed, 10);
            assertTrue(Math.abs(sim.axes()[0][1]) < .3, "it ends the right way up");
            assertTrue(sim.dodge(-dir));
        }
        assertFalse(flying(FlightSpecies.SOLSTICE).dodge(1));
    }
    @Test void aDodgeIsSeenByWhoeverFollows() {
        FlightSim sim = flying(FlightSpecies.TEMPEST), there = flying(FlightSpecies.TEMPEST);
        fly(sim, level(false), 5);
        assertTrue(sim.dodge(1));
        sim.step(level(false), .05);
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        sim.state().write(buf);
        FlightState told = FlightState.read(buf);
        assertTrue(told.has(FlightState.DODGE));
        there.follow(told);
        assertTrue(there.dodging());
    }

    @Test void itsWingsSwingBackAndOpenToCut() {
        WyvernModel model = new WyvernModel(open("tempest_male"));
        double cruise = span(model, 65, 0, false), fast = span(model, 92, 0, false), slow = span(model, 25, 0, false), dive = span(model, 110, 1, false), cut = span(model, 110, 1, true);
        System.out.println("span in blocks: slow " + slow + ", cruise " + cruise + ", fast " + fast + ", dive " + dive + ", cutting " + cut);
        assertTrue(slow > cruise + 1 && cruise > fast + .5 && fast > dive + 1 && cut > dive + 2, "each narrower than the last, and the cut wide again");
        assertTrue(cut / 2 >= 6.5, "as wide as it cuts");
    }
    private static double span(WyvernModel model, double speed, double tuck, boolean cutting) {
        FlightBody body = new FlightBody();
        body.cutting = cutting;
        FlightState s = new FlightState();
        s.v = Vec.of(0, 0, -speed);
        s.tuck = tuck;
        s.swept = Vec.smooth((FlightSpecies.TEMPEST.drawn(speed) - 19) / 33);
        var air = dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir.under(0, 0);
        for (int i = 0; i < 300; i++) body.step(1 / 60.0, FlightBody.Moment.of(s, air), FlightSpecies.TEMPEST, air);
        double[][] m = model.place(model.pose(body.pose()));
        double most = 0;
        for (int q = 0; q < model.owner.length; q++) for (int v = q * 12; v < q * 12 + 12; v += 3)
            most = Math.max(most, Math.abs(WyvernModel.at(m[model.owner[q]], model.points[v], model.points[v + 1], model.points[v + 2])[0]));
        return most * 2 / 16 * WyvernSpecies.TEMPEST.size(false);
    }

    @Test void everyAnswerExistsInBothBodies() {
        WyvernModel male = new WyvernModel(open("tempest_male")), female = new WyvernModel(open("tempest_female"));
        WyvernLibrary library = WyvernSpecies.TEMPEST.library;
        new Gestures(new Gson().fromJson(open("tempest_gestures"), JsonObject.class), library);
        for (int i = 0; i < library.clips(); i++) {
            String name = library.clip(i).name();
            assertTrue(male.has(name) && female.has(name), name);
        }
        for (String pool : WyvernSpecies.SOLSTICE.library.pools()) assertTrue(library.pools().contains(pool), pool);
        for (String pool : library.pools()) for (String name : library.pool(pool)) {
            if (pool.startsWith("air")) library.gesture(name);
            else library.clip(name);
        }
        for (String fire : library.pool("air_breath")) assertTrue(library.gesture(fire).held(), fire);
        library.gesture(WyvernTuning.BOLT);
        assertEquals("land_tired", library.pick("land", .9, Set.of("spent")));
        for (String face : new String[]{"tame", "wild", "calm", "anger", "closed"}) male.expression(face);
        for (String bone : WyvernModel.HOLDS) assertTrue(male.bone(bone) >= 0 && female.bone(bone) >= 0);
    }
    @Test void theWeakestOfThemFellsACowAtOnce() {
        double least = dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat.ATTACK_DAMAGE.min;
        assertTrue(WyvernTuning.SHOT[0] * least > 10 && WyvernTuning.WIND_BEAT * WyvernTuning.GUST[0] * least > 10);
        for (float[] blow : new float[][]{WyvernTuning.SHOT, WyvernTuning.GUST}) assertTrue(blow[0] < blow[1] && blow[1] < blow[2]);
    }
    @Test void aGustIsAsWideAsItIsDrawn() {
        for (boolean flying : new boolean[]{false, true}) {
            var pulse = WindPulse.of(Vec3.ZERO, new Vec3(0, 0, 1), Vec3.ZERO, BreathShape.of(WyvernSpecies.TEMPEST.breath.reach(), flying));
            for (double far = 1; far <= pulse.reach(); far++) {
                assertEquals(pulse.wide(far), pulse.strikes(far), 1.1, "at " + far);
                assertTrue(pulse.meets(new Vec3(pulse.strikes(far) - .1, 0, far), 0));
                assertFalse(pulse.meets(new Vec3(pulse.strikes(far) + .1, 0, far), 0));
            }
        }
        var pulse = WindPulse.of(Vec3.ZERO, new Vec3(0, 0, 1), Vec3.ZERO, BreathShape.of(20, true));
        assertFalse(pulse.meets(new Vec3(0, 0, -3), .3), "nothing of it goes back; that is for what is all round it");
    }
    @Test void whatIsRoundItIsThrownOffIt() {
        Vec3 ahead = new Vec3(0, 0, 1);
        assertEquals(0, WyvernEntity.away(new Vec3(5, 70, 5), new Vec3(9, 64, 5), ahead).distanceTo(new Vec3(1, 0, 0)), 1e-9);
        assertEquals(-1, WyvernEntity.away(new Vec3(5, 70, 5), new Vec3(5, 64, 5), ahead).z, 1e-9);
    }
    @Test void aGustComesInWavesThatStrikeOnceAndAsHardAsBefore() {
        // twenty blocks a second for a second, which used to strike four times
        assertEquals(4, 20.0 / WindPulse.EVERY * WyvernTuning.WIND_BEAT, 1e-6);
        for (double speed : new double[]{0, 3.25, 6.65}) {
            var pulse = new WindPulse(Vec3.ZERO, new Vec3(0, 0, 1), new Vec3(0, 0, speed), 20, .2);
            assertEquals(0, pulse.ahead(0), 1e-9);
            assertEquals(20, pulse.ahead(WindPulse.LASTS), 1e-9);
            // whatever stands anywhere before it is met, wherever between two ticks the front goes over it
            for (double at = 0; at <= 20; at += .05) {
                boolean met = false;
                for (int t = 1; t <= WindPulse.LASTS; t++) met |= pulse.passes(at - speed * t, t);
                assertTrue(met, "missed at " + at + " going " + speed);
            }
            assertFalse(pulse.passes(19, 2), "not before it gets there");
        }
    }
}
