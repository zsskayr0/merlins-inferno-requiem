package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What the Boreal does that no other of its kind does, against what was settled for it. */
class BorealTest {
    private static final double H = 1 / 60.0;
    private static Reader open(String path) {
        return new InputStreamReader(Objects.requireNonNull(BorealTest.class.getResourceAsStream("/assets/merlins_inferno/" + path + ".json"), path), StandardCharsets.UTF_8);
    }
    private static JsonObject json(String path) { return new Gson().fromJson(open(path), JsonObject.class); }
    private static FlightSim flying(double speed) {
        FlightSim sim = new FlightSim(FlightSpecies.BOREAL, () -> .5);
        sim.guided = true;
        sim.p = Vec.of(0, 600, 0);
        sim.v = Vec.of(0, 0, -speed);
        return sim;
    }
    private static FlightInput level(boolean fast) { return new FlightInput(0, 0, true, false, fast, false, 0, 0); }
    private static void fly(FlightSim sim, FlightInput in, double seconds) { for (int i = 0; i < seconds * 60; i++) sim.step(in, H); }

    @Test void gathersWaySlowlyAndNeverStopsGathering() {
        FlightSim sim = flying(10);
        fly(sim, level(false), 25);
        System.out.printf("cruise %.1f m/s%n", sim.speed);
        assertEquals(45, sim.speed, 4);
        fly(sim, level(true), 8);
        double soon = sim.speed;
        assertEquals(65, soon, 6);
        assertFalse(sim.supersonic);
        int seconds = 8;
        for (; !sim.supersonic && seconds < 90; seconds++) fly(sim, level(true), 1);
        System.out.printf("driven: %.1f m/s after 8 s, the barrier after %d s at %.1f m/s%n", soon, seconds, sim.speed);
        assertTrue(sim.supersonic && seconds > 20, "by its wings alone, in its own time");
        fly(sim, level(true), 40);
        System.out.printf("at last %.1f m/s with %.0f of %.0f stamina%n", sim.speed, sim.stamina, sim.capacity);
        assertEquals(100, sim.speed, 5);
        assertTrue(sim.stamina > 0);
        fly(sim, new FlightInput(0, 0, false, true, false, false, 0, 0), 4);
        assertTrue(sim.speed < 65, "braking loses it: " + sim.speed);
    }
    @Test void itsBreathThrowsItNowhere() {
        FlightSim sim = flying(60);
        fly(sim, level(true), 5);
        double before = sim.stamina;
        assertFalse(sim.bolt());
        assertEquals(before, sim.stamina);
        assertFalse(WyvernSpecies.BOREAL.charges());
        assertTrue(WyvernSpecies.SOLSTICE.charges() && WyvernSpecies.TEMPEST.charges());
    }
    @Test void noWeatherMovesIt() {
        FlightSim calm = flying(45), gale = flying(45);
        gale.wind = new FlightAir(3, 1, 1);
        calm.wind = new FlightAir(0, 0, 0);
        fly(calm, level(false), 10);
        fly(gale, level(false), 10);
        assertEquals(0, apart(calm.p, gale.p), 1);
        assertTrue(calm.k.steady() && !FlightSpecies.SOLSTICE.steady() && !FlightSpecies.TEMPEST.steady());
    }

    /** The sound of it filling its chest is .7 s long and ends just as the breath leaves it, before the part that goes round. */
    @Test void itsChestFillsForAsLongAsItIsHeard() {
        assertEquals(.7, WyvernSpecies.BOREAL.draws());
        for (WyvernSpecies other : new WyvernSpecies[]{WyvernSpecies.SOLSTICE, WyvernSpecies.TEMPEST}) assertEquals(WyvernTuning.DRAWING, other.draws());
        for (WyvernSpecies kind : WyvernSpecies.values()) for (String breath : kind.library.pool("air_breath")) {
            double from = kind.library.gesture(breath).from();
            assertTrue(from >= kind.draws() && from < kind.draws() + .1, kind + " " + breath);
        }
        assertTrue(WyvernSpecies.BOREAL.library.clip("breath_start").seconds() > WyvernSpecies.BOREAL.draws());
        assertTrue(WyvernSpecies.BOREAL.draws() * 20 < WyvernTuning.SPINES_WAIT);
    }

    /** Its two pairs go as one at speed and part in an X when it hangs in the air. */
    @Test void itsFourWingsOpenInAnX() {
        WyvernModel model = new WyvernModel(open("wyvern/boreal_male"));
        double cruise = parted(model, 45), still = parted(model, 1);
        System.out.printf("the hands of a side are %.1f blocks apart in cruise and %.1f hovering%n", cruise, still);
        assertTrue(still > cruise * 1.5);
    }
    private static double parted(WyvernModel model, double speed) {
        FlightBody body = new FlightBody();
        FlightState s = new FlightState();
        s.v = Vec.of(0, 0, -speed);
        s.hover = speed < 5 ? 1 : 0;
        var air = FlightAir.under(0, 0);
        double sum = 0;
        for (int i = 0; i < 900; i++) {
            body.step(H, FlightBody.Moment.of(s, air, FlightSpecies.BOREAL), FlightSpecies.BOREAL, air);
            if (i < 300) continue;
            double[][] m = model.place(model.pose(body.pose()));
            sum += apart(at(model, m, "top_hand_L"), at(model, m, "wing_hand_L")) / 600 / 16;
        }
        return sum * WyvernSpecies.BOREAL.size(false);
    }
    private static double apart(double[] a, double[] b) { return Vec.len(Vec.of(a[0] - b[0], a[1] - b[1], a[2] - b[2])); }
    private static double[] at(WyvernModel model, double[][] m, String bone) {
        int b = model.bone(bone);
        return WyvernModel.at(m[b], model.pivot[b][0], model.pivot[b][1], model.pivot[b][2]);
    }
    @Test void everyAnswerExistsInBothBodies() {
        WyvernModel male = new WyvernModel(open("wyvern/boreal_male")), female = new WyvernModel(open("wyvern/boreal_female"));
        WyvernLibrary library = WyvernSpecies.BOREAL.library;
        new Gestures(json("wyvern/boreal_gestures"), library);
        for (int i = 0; i < library.clips(); i++) {
            String name = library.clip(i).name();
            assertTrue(male.has(name) && female.has(name), name);
        }
        // all that the others answer to, but for what it never does: charge, and strike out of a dive
        for (String pool : WyvernSpecies.SOLSTICE.library.pools()) if (!Set.of("air_strike", "charge_hit").contains(pool)) assertTrue(library.pools().contains(pool), pool);
        for (String pool : library.pools()) for (String name : library.pool(pool)) {
            if (pool.startsWith("air")) library.gesture(name);
            else library.clip(name);
        }
        for (String breath : library.pool("air_breath")) assertTrue(library.gesture(breath).held(), breath);
        for (String face : new String[]{"tame", "wild", "calm", "anger", "closed"}) male.expression(face);
        for (String bone : WyvernModel.HOLDS) assertTrue(male.bone(bone) >= 0 && female.bone(bone) >= 0);
        for (WyvernModel body : List.of(male, female)) for (String bone : new String[]{"top_hand_L", "top_hand_R", "wing_hand_L", "wing_hand_R", "top_finger_1b_L", "top_finger_1b_R", "tail_10", "tail_14"}) assertTrue(body.jointed(bone), bone);
    }

    @Test void aWallIsAsHighAsSettledInItsMiddleAndBrokenAtTheTop() {
        int most = 0, least = 99, ends = 0;
        for (int x = -40; x < 40; x++) for (int z = -40; z < 40; z++) {
            int high = WyvernFrost.high(x, z, 0, 0);
            most = Math.max(most, high);
            least = Math.min(least, high);
            ends = Math.max(ends, WyvernFrost.high(x, z, WyvernFrost.WIDE + .5, 1));
        }
        assertEquals(WyvernFrost.HIGH, most);
        assertTrue(least >= WyvernFrost.HIGH - 2 && least < most, "" + least);
        assertTrue(ends < most, "" + ends);
    }
    @Test void itsIceHasALookForEveryStateOfIt() {
        List<String> wanted = new ArrayList<>();
        JsonObject variants = json("blockstates/boreal_ice").getAsJsonObject("variants");
        for (boolean clear : new boolean[]{false, true}) for (int cracks = 0; cracks < 4; cracks++) wanted.add("clear=" + clear + ",cracks=" + cracks);
        assertEquals(Set.copyOf(wanted), variants.keySet());
        for (var variant : variants.entrySet()) {
            var looks = variant.getValue().isJsonArray() ? variant.getValue().getAsJsonArray().asList() : List.<JsonElement>of(variant.getValue());
            for (JsonElement look : looks) assertNotNull(json("models/" + look.getAsJsonObject().get("model").getAsString().replace("merlins_inferno:", "")).get("textures"));
        }
    }
}
