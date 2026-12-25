package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sign;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.GeoBone;

class HydeSignsTest {
    private static HydeSigns.Pose after(Sign sign, double to, double down, double free, int side, double seconds) {
        var signs = new HydeSigns();
        for (int i = 1; i * .05 <= seconds + 1e-9; i++) signs.tick(.05, sign, sign.at(i * .05), to, down, free, side);
        return signs.pose();
    }
    private static double[] numbers(HydeSigns.Pose p) {
        return new double[]{p.chest(), p.neck(), p.head(), p.neckPitch(), p.headPitch(), p.neckRoll(), p.headRoll(), p.jaw(), p.ears()};
    }

    /** What the approved preview's own signs.js makes of the same. */
    @Test void itMovesAsItDidInThePreview() {
        double[][] preview = {
                {11.8985, 26.7266, 31.3748, -6.0000, -6.0000, 1.7189, 4.0107, 0.0000, 9.0000},
                {-6.2988, -38.0000, -46.0000, 16.2162, 16.2162, 0.0000, 0.0000, 6.8755, 11.0000},
                {0.0000, 8.5970, 10.0921, -0.1264, -0.1264, 0.0000, 0.0000, 1.7961, 4.9838},
                {-13.9983, -38.0000, -46.0000, -5.4324, -5.4324, -2.7502, -6.4171, 0.0000, -4.0000},
                {-2.5497, -5.7271, -6.7232, -16.7189, -16.7189, -7.2193, -16.8449, 0.0000, 5.0000},
                {-0.2518, -1.3980, -1.6412, -12.0321, -12.0321, 0.0000, 0.0000, 41.2529, -16.0000}};
        HydeSigns.Pose[] mod = {after(Sign.LOOK, 70, -12, 1, 1, 1), after(Sign.SHOW, -120, 20, .45, 1, .95), after(Sign.LEAD, 30, 5, 0, 1, 1.1),
                after(Sign.RIDER, 0, 0, 1, -1, 1), after(Sign.ASK, -15, -30, 1, 1, 1), after(Sign.ROAR, 0, 0, .45, 1, 1.2)};
        for (int i = 0; i < mod.length; i++) assertArrayEquals(preview[i], numbers(mod[i]), .001, Sign.of(i).name());
    }

    @Test void onceItHasSaidItNothingOfItIsLeft() {
        for (Sign sign : Sign.values()) for (double n : numbers(after(sign, 90, 10, 1, 1, sign.seconds + 1.5))) assertEquals(0, n, .05, sign.name());
    }

    @Test void itDoesNotSwingRoundForSomethingRightBehindIt() {
        var signs = new HydeSigns();
        double before = 0;
        for (int i = 1; i < 36; i++) {
            signs.tick(.05, Sign.LOOK, Sign.LOOK.at(i * .05), i % 2 == 0 ? 178 : -178, 0, 1, 1);
            double head = signs.pose().head();
            if (i > 6) assertTrue(head * before > 0, "it changed sides");
            before = head;
        }
    }

    @Test void itsChestTurnsOnlyOverPlantedPaws() {
        assertEquals(1, HydeSigns.free(HydeMovementState.IDLE, 0, false));
        assertEquals(1, HydeSigns.free(HydeMovementState.SIT, 0, false));
        assertTrue(HydeSigns.free(HydeMovementState.IDLE, 0, true) < 1);
        double walks = HydeSigns.free(HydeMovementState.WALK, .15, false);
        assertTrue(walks > 0 && walks < 1);
        for (var state : new HydeMovementState[]{HydeMovementState.RUN, HydeMovementState.SPRINT, HydeMovementState.GLIDE, HydeMovementState.LIE})
            assertEquals(0, HydeSigns.free(state, .8, false), state.name());
    }

    private static Map<String, GeoBone> rig() throws Exception {
        Map<String, GeoBone> bones = new HashMap<>();
        try (var in = new InputStreamReader(HydeSignsTest.class.getResourceAsStream("/assets/merlins_inferno/geo/hyde.geo.json"))) {
            for (var e : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
                var b = e.getAsJsonObject();
                var pivot = b.getAsJsonArray("pivot");
                GeoBone bone = new GeoBone(b.has("parent") ? bones.get(b.get("parent").getAsString()) : null, b.get("name").getAsString(), false, 0D, false, false);
                bone.updatePivot(-pivot.get(0).getAsFloat(), pivot.get(1).getAsFloat(), pivot.get(2).getAsFloat());
                bones.put(bone.getName(), bone);
            }
        }
        return bones;
    }

    /** In sixteenths of a block. Left to follow the chest, a front paw would go more than three. */
    @Test void itsPawsStayWhereTheyAre() throws Exception {
        for (double degrees : new double[]{HydeSigns.CHEST, -HydeSigns.CHEST}) {
            var was = rig();
            var now = rig();
            HydeSigns.chest(now::get, degrees);
            for (String paw : new String[]{"hand_L", "hand_R", "foot_L", "foot_R"}) {
                Vector3f a = HydeLegs.joint(was.get(paw)), b = HydeLegs.joint(now.get(paw));
                assertTrue(a.distance(b) < 1.2F, paw + " slides " + a.distance(b));
            }
            // positive turns to its right, which is +X
            assertTrue(HydeLegs.joint(now.get("neck")).x * degrees > 0);
        }
    }

    @Test void aBoneItHasNotGotIsNoTrouble() { HydeSigns.lay(after(Sign.LOOK, 70, 0, 1, 1, 1), name -> null); }
}
