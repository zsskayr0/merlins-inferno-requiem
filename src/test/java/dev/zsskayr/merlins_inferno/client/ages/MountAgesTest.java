package dev.zsskayr.merlins_inferno.client.ages;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The bodies of the Hyde and the Krandal by age, held to what the approved pages' own engine makes of them (to_mod.py writes that). */
class MountAgesTest {
    private static AgeRig rig(AgeForm form) { return AgeRig.read(form.name().toLowerCase(java.util.Locale.ROOT)); }
    private static JsonObject golden(AgeForm form) throws Exception {
        try (var in = MountAgesTest.class.getResourceAsStream("/ages/" + form.name().toLowerCase(java.util.Locale.ROOT) + "_ages.json")) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    private static double[] doubles(JsonArray a) { return a.asList().stream().mapToDouble(e -> e.getAsDouble()).toArray(); }

    @ParameterizedTest @EnumSource(AgeForm.class) void everyAgeHasTheBodyThatWasApproved(AgeForm form) throws Exception {
        AgeRig rig = rig(form);
        for (var e : golden(form).getAsJsonArray("bodies")) {
            JsonObject o = e.getAsJsonObject();
            AgeBody body = new AgeBody(rig, form, o.get("day").getAsDouble(), o.get("female").getAsBoolean());
            String what = form + " at " + body.day;
            o.getAsJsonObject("stage").entrySet().forEach(s -> assertEquals(s.getValue().getAsDouble(), body.stage.get(s.getKey()), 1e-9, what + " " + s.getKey()));
            assertEquals(o.get("ratio").getAsDouble(), body.ratio, 1e-4, what);
            assertEquals(o.get("leg").getAsDouble(), body.leg, 1e-4, what);
            for (int i = 0; i < rig.count; i++) assertArrayEquals(doubles(o.getAsJsonArray("piv").get(i).getAsJsonArray()), body.pivot[i], .01, what + " " + rig.names[i]);
            double[] points = doubles(o.getAsJsonArray("points"));
            for (int i = 0, k = 0; i < body.points.length / 3; i += 97, k += 3)
                assertArrayEquals(Arrays.copyOfRange(points, k, k + 3), Arrays.copyOfRange(body.points, i * 3, i * 3 + 3), .02, what + " corner " + i);
        }
    }

    @ParameterizedTest @EnumSource(AgeForm.class) void everyPoseIsSetDownAsItWasApproved(AgeForm form) throws Exception {
        AgeRig rig = rig(form);
        for (var e : golden(form).getAsJsonArray("poses")) {
            JsonObject o = e.getAsJsonObject();
            AgeBody body = new AgeBody(rig, form, o.get("day").getAsDouble(), o.get("female").getAsBoolean());
            double[][] pose = o.getAsJsonArray("in").asList().stream().map(p -> doubles(p.getAsJsonArray())).toArray(double[][]::new);
            double[][] m = AgeStand.of(body, pose, o.get("air").getAsDouble()).placed();
            for (int i = 0; i < rig.count; i++) {
                if (o.getAsJsonArray("out").get(i).isJsonNull() || rig.names[i].startsWith("ear")) continue;
                double[] want = doubles(o.getAsJsonArray("out").get(i).getAsJsonArray());
                String what = form + " " + body.day + " " + o.get("clip") + " " + rig.names[i];
                assertArrayEquals(Arrays.copyOf(want, 3), Turn.at(m[i], body.pivot[i]), .06, what);
                assertArrayEquals(Arrays.copyOfRange(want, 3, 12), Turn.turnOf(m[i]), .012, what);
            }
        }
    }
}
