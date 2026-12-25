package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernModel;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir;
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
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What the Verdant does that no other of its kind does, against what was settled for it. */
class VerdantTest {
    private static final double H = 1 / 60.0;
    private static Reader open(String path) {
        return new InputStreamReader(Objects.requireNonNull(VerdantTest.class.getResourceAsStream("/assets/merlins_inferno/" + path + ".json"), path), StandardCharsets.UTF_8);
    }
    private static FlightSim flying(double speed) {
        FlightSim sim = new FlightSim(FlightSpecies.VERDANT, () -> .5);
        sim.guided = true;
        sim.p = Vec.of(0, 600, 0);
        sim.v = Vec.of(0, 0, -speed);
        return sim;
    }
    private static FlightInput level(boolean fast) { return new FlightInput(0, 0, true, false, fast, false, 0, 0); }
    private static void fly(FlightSim sim, FlightInput in, double seconds) { for (int i = 0; i < seconds * 60; i++) sim.step(in, H); }

    @Test void itFliesAsFastAsSettled() {
        FlightSim sim = flying(20);
        fly(sim, level(false), 20);
        assertEquals(58, sim.speed, 4);
        fly(sim, level(true), 12);
        System.out.printf("driven %.1f m/s with %.0f of %.0f stamina%n", sim.speed, sim.stamina, sim.capacity);
        assertEquals(82, sim.speed, 5);
        assertTrue(sim.bolt(), "its breath throws it on");
        double most = 0;
        for (int i = 0; i < 180; i++) {
            sim.step(level(true), H);
            most = Math.max(most, sim.speed);
        }
        System.out.printf("thrown on to %.1f m/s%n", most);
        assertEquals(114, most, 6);
    }
    /** It turns away from a blow by going out of sight. */
    @Test void itNeitherChargesNorThrowsItselfAside() {
        assertFalse(WyvernSpecies.VERDANT.charges() || FlightSpecies.VERDANT.swings() || FlightSpecies.VERDANT.steady());
        for (WyvernSpecies kind : WyvernSpecies.values()) assertEquals(kind == WyvernSpecies.VERDANT, kind.vanishes());
        assertEquals(40 * 20, WyvernTuning.VEIL_LASTS);
        assertEquals(12 * 20, WyvernTuning.VEIL_RESTS);
    }
    @Test void itsThornsLeaveATailThatSwings() {
        WyvernLibrary library = WyvernSpecies.VERDANT.library;
        assertFalse(library.pool("air_thorns").isEmpty() || library.pool("thorns").isEmpty());
        for (String name : library.pool("air_thorns")) assertTrue(library.gesture(name).seconds() * 20 > WyvernTuning.THORNS_LOOSE + 4, name);
        for (String name : library.pool("thorns")) assertTrue(library.clip(name).seconds() * 20 > WyvernTuning.THORNS_LOOSE + 4, name);
        for (String name : library.pool("air_vanish")) assertTrue(library.gesture(name).seconds() * 20 > WyvernTuning.VEIL_DRAWS, name);
    }

    /** How far the hood is open flying straight on like that, and after it the feet's turn. */
    private static double[] settled(double speed, double hover, double cup, double tuck) {
        FlightBody body = new FlightBody();
        FlightState s = new FlightState();
        s.v = Vec.of(0, 0, -speed);
        s.hover = hover;
        s.cup = cup;
        s.tuck = tuck;
        var air = FlightAir.under(0, 0);
        double open = 0, leg = 0;
        for (int i = 0; i < 900; i++) {
            body.step(H, FlightBody.Moment.of(s, air, FlightSpecies.VERDANT), FlightSpecies.VERDANT, air);
            if (i < 300) continue;
            open += body.pose().vane / 600;
            leg += body.pose().leg[0] / 600;
        }
        return new double[]{open, leg};
    }
    @Test void itsHoodIsShutAtSpeedAndOpensToHangAndToBrake() {
        double cruise = settled(58, 0, 0, 0)[0], hangs = settled(1, 1, 0, 0)[0], brakes = settled(40, 0, 1, 0)[0];
        double[] dive = settled(90, 0, 0, 1);
        System.out.printf("the hood: %.2f in cruise, %.2f hanging, %.2f braking, %.2f in a dive%n", cruise, hangs, brakes, dive[0]);
        assertTrue(cruise < .2 && dive[0] < .06, "slim");
        assertTrue(hangs > cruise + .15 && brakes > .7);
        assertTrue(dive[1] > settled(90, 0, 0, 0)[1] + 12, "feet in line with the tail");
    }
    /** Open it is far wider than its neck, wherever its head has got to. */
    @Test void theHoodOpensRoundItsHead() {
        WyvernModel model = new WyvernModel(open("wyvern/verdant_male"));
        FlightBody body = new FlightBody();
        var pose = body.pose();
        double shut, wide;
        pose.vane = 0;
        shut = across(model, model.place(model.pose(pose)));
        pose.vane = 1;
        wide = across(model, model.place(model.pose(pose)));
        System.out.printf("the hood is %.1f blocks across shut and %.1f open%n", shut, wide);
        assertTrue(wide > 2.2 * shut && wide < 4);
        for (String clip : new String[]{"idle", "breath", "vanish", "thorns_left"}) for (double t : new double[]{0, .3, .6}) {
            double across = across(model, model.place(model.clip(clip, t)));
            assertTrue(across > shut * .7 && across < wide * 1.2, clip + " " + t + " " + across);
        }
    }
    private static double across(WyvernModel model, double[][] m) {
        double least = 1e9, most = -1e9;
        for (int q = 0; q < model.owner.length; q++) {
            if (!model.names[model.owner[q]].startsWith("petal")) continue;
            for (int i = q * 12; i < q * 12 + 12; i += 3) {
                double x = WyvernModel.at(m[model.owner[q]], model.points[i], model.points[i + 1], model.points[i + 2])[0];
                least = Math.min(least, x);
                most = Math.max(most, x);
            }
        }
        return (most - least) / 16 * WyvernSpecies.VERDANT.size(false);
    }

    @Test void everyAnswerExistsInBothBodies() {
        WyvernModel male = new WyvernModel(open("wyvern/verdant_male")), female = new WyvernModel(open("wyvern/verdant_female"));
        WyvernLibrary library = WyvernSpecies.VERDANT.library;
        new Gestures(new Gson().fromJson(open("wyvern/verdant_gestures"), JsonObject.class), library);
        for (int i = 0; i < library.clips(); i++) {
            String name = library.clip(i).name();
            assertTrue(male.has(name) && female.has(name), name);
        }
        for (String pool : WyvernSpecies.TEMPEST.library.pools()) if (!Set.of("air_strike", "charge_hit").contains(pool)) assertTrue(library.pools().contains(pool), pool);
        for (String pool : library.pools()) for (String name : library.pool(pool)) {
            if (pool.startsWith("air")) library.gesture(name);
            else library.clip(name);
        }
        for (String breath : library.pool("air_breath")) assertTrue(library.gesture(breath).held(), breath);
        library.gesture(WyvernTuning.BOLT);
        for (String face : new String[]{"tame", "wild", "calm", "anger", "closed"}) male.expression(face);
        for (String bone : WyvernModel.HOLDS) assertTrue(male.bone(bone) >= 0 && female.bone(bone) >= 0);
        for (WyvernModel body : List.of(male, female)) for (String bone : new String[]{"tail_8", "tail_10", "tail_12", "tail_14", "jaw", "chest"}) assertTrue(body.bone(bone) >= 0, bone);
    }
    @Test void itIsToldForTwoSecondsThatItCanVanishAgain() {
        for (int t = 0; t < 12 * 20; t++) assertEquals(-1, WyvernVeil.rested(t), "nothing while it rests");
        int lit = 0;
        for (int t = 12 * 20; t < 2000; t++) if (WyvernVeil.rested(t) == 1) lit++;
        assertEquals(2 * 20, lit);
        assertTrue(WyvernVeil.rested(12 * 20) > 0 && WyvernVeil.rested(12 * 20) < 1);
        assertEquals(-1, WyvernVeil.rested(12 * 20 + WyvernVeil.COMES + WyvernVeil.TOLD));
    }
}
