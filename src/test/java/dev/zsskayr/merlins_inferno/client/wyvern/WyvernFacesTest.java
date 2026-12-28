package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/** Shader packs light a face by the order its corners are drawn in, so that order has to look out of the body. */
class WyvernFacesTest {
    @Test void everyBodyIsDrawnRightSideOut() throws Exception {
        for (String name : new String[]{"solstice_male", "solstice_female", "tempest_male", "tempest_female", "boreal_male", "boreal_female", "verdant_male", "verdant_female"}) {
            WyvernModel model;
            try (var in = new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/assets/merlins_inferno/wyvern/" + name + ".json"), name), StandardCharsets.UTF_8)) {
                model = new WyvernModel(in);
            }
            for (boolean mirrored : new boolean[]{false, true}) {
                float[] d = model.points.clone(), n = new float[model.owner.length * 3];
                // well before the eye, and in a mirror for the pages of the interface
                for (int i = 0; i < d.length; i += 3) {
                    if (mirrored) d[i] = -d[i];
                    d[i + 2] -= 2000;
                }
                boolean[] turned = new boolean[model.owner.length];
                WyvernRenderer.face(model, null, turned.length, d, n, turned, mirrored, false);
                double body = 0;
                for (int q = 0; q < turned.length; q++) {
                    double[][] c = new double[4][];
                    for (int at = 0; at < 4; at++) {
                        int i = q * 12 + (turned[q] ? 3 - at : at) * 3;
                        c[at] = new double[]{d[i], d[i + 1], d[i + 2] + 2000};
                    }
                    double ax = c[2][0] - c[0][0], ay = c[2][1] - c[0][1], az = c[2][2] - c[0][2], bx = c[3][0] - c[1][0], by = c[3][1] - c[1][1], bz = c[3][2] - c[1][2];
                    double x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx;
                    assertTrue(x * n[q * 3] + y * n[q * 3 + 1] + z * n[q * 3 + 2] > 0, name + ": the order and the normal of face " + q + " agree");
                    if (model.thin[q]) assertTrue(x * d[q * 12] + y * d[q * 12 + 1] + z * d[q * 12 + 2] < 0, name + ": skin " + q + " looks at the eye");
                    else body += (x * (c[0][0] + c[2][0]) + y * (c[0][1] + c[2][1]) + z * (c[0][2] + c[2][2])) / 12;
                }
                assertTrue(body > 10000, name + (mirrored ? " mirrored" : "") + " is inside out: " + body);
            }
        }
    }
}
