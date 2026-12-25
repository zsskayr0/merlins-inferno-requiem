package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class RootShapeTest {
    /** Width and height of a chicken, a zombie, a spider, a ghast and a silverfish. */
    private static final float[][] BODIES = {{.4F, .7F}, {.6F, 1.95F}, {1.4F, .9F}, {4, 4}, {.4F, .3F}};

    private static List<float[]> corners(RootShape shape, float grown) {
        List<float[]> all = new ArrayList<>();
        shape.draw(grown, (x, y, z, u, v, nx, ny, nz) -> all.add(new float[]{x, y, z, u, v, nx, ny, nz}));
        return all;
    }
    @Test void everyFaceLooksOutwards() {
        for (float[] body : BODIES) {
            var all = corners(new RootShape(body[0], body[1], 7), 1);
            assertEquals(0, all.size() % 4);
            for (int i = 0; i < all.size(); i += 4) {
                Vector3f a = at(all.get(i)), b = at(all.get(i + 1)), c = at(all.get(i + 2));
                Vector3f round = b.sub(a, new Vector3f()).cross(c.sub(a, new Vector3f())).normalize(), said = new Vector3f(all.get(i)[5], all.get(i)[6], all.get(i)[7]);
                assertTrue(round.dot(said) > .99F, "face " + i / 4 + " " + round + " " + said);
                for (int k = 0; k < 4; k++) assertTrue(all.get(i + k)[3] >= 0 && all.get(i + k)[3] <= 1 && all.get(i + k)[4] >= 0 && all.get(i + k)[4] <= 1);
            }
        }
    }
    private static Vector3f at(float[] c) { return new Vector3f(c[0], c[1], c[2]); }

    @Test void theyFitWhatTheyHold() {
        for (float[] body : BODIES) for (int seed = 0; seed < 20; seed++) {
            float top = 0, far = 0, low = 0;
            for (float[] c : corners(new RootShape(body[0], body[1], seed), 1)) {
                top = Math.max(top, c[1]);
                low = Math.min(low, c[1]);
                far = Math.max(far, (float) Math.hypot(c[0], c[2]));
            }
            assertTrue(top > body[1] * .5F && top < body[1] + .3F, body[1] + " high, up to " + top);
            assertTrue(far > body[0] / 2 && far < body[0] * .8F + 1.6F, body[0] + " wide, out to " + far);
            assertTrue(low < 0, "out of the ground");
        }
    }
    @Test void theyGrowFromTheGroundUp() {
        RootShape shape = new RootShape(.6F, 1.95F, 3);
        int before = 0;
        for (int i = 0; i <= 10; i++) {
            int now = corners(shape, i / 10F).size();
            assertTrue(now >= before);
            before = now;
        }
        assertEquals(0, corners(shape, 0).size());
        float top = 0;
        for (float[] c : corners(shape, .3F)) top = Math.max(top, c[1]);
        assertTrue(top < .9F, "a third grown, up to " + top);
        assertEquals(shape.pieces.size() * 24, before);
    }
}
