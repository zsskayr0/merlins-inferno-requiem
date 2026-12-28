package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.awt.image.BufferedImage;
import java.util.Objects;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** What is left out of a wyvern's drawing is what nobody can see. */
class WyvernSeenTest {
    private static String name(WyvernSpecies kind, boolean female) { return kind.id() + (female ? "_female" : "_male"); }

    @Test void onlyFacesThatLookAwayAreLeftOut() {
        Random random = new Random(3);
        for (WyvernSpecies kind : WyvernSpecies.values()) for (boolean female : new boolean[]{false, true}) for (double days : new double[]{9, WyvernAge.ADULT, 1200}) {
            WyvernModel model = ((WyvernBody) WyvernBodies.body(kind, female, days)).body;
            String name = name(kind, female);
            int faces = model.owner.length;
            WyvernSeen.Lists lists = WyvernSeen.of(name, faces);
            assertNotNull(lists, name + " has lists for the faces it has now: run lists.py again");
            boolean[] here = new boolean[faces];
            int[] kept = new int[faces];
            double[][] m = model.place(stride(model));
            double all = 0;
            for (int view = 0; view < 12; view++) {
                double yaw = random.nextDouble() * 6.28, c = Math.cos(yaw), s = Math.sin(yaw), up = random.nextDouble() * 30 - 15, off = 10 + random.nextDouble() * 40;
                float[][] placed = new float[m.length][12];
                for (int b = 0; b < m.length; b++) for (int k = 0; k < 4; k++) {
                    double x = m[b][k] / 16, y = m[b][4 + k] / 16, z = m[b][8 + k] / 16;
                    placed[b][k] = (float) (c * x + s * z);
                    placed[b][4 + k] = (float) (y + (k == 3 ? up : 0));
                    placed[b][8 + k] = (float) (c * z - s * x - (k == 3 ? off : 0));
                }
                int many = WyvernSeen.choose(model, lists, false, placed, 1, here, kept);
                all += (double) many / faces;
                float[] d = new float[faces * 12], n = new float[faces * 3];
                for (int i = 0; i < d.length; i += 3) for (int r = 0; r < 3; r++) {
                    float[] o = placed[model.owner[i / 12]];
                    d[i + r] = o[r * 4] * model.points[i] + o[r * 4 + 1] * model.points[i + 1] + o[r * 4 + 2] * model.points[i + 2] + o[r * 4 + 3];
                }
                WyvernRenderer.face(model, null, faces, d, n, new boolean[faces], false, false);
                for (int q = 0; q < faces; q++) if (!here[q]) {
                    assertFalse(model.thin[q] || lists.both()[q], name + ": face " + q + " is seen from both sides");
                    assertTrue(n[q * 3] * d[q * 12] + n[q * 3 + 1] * d[q * 12 + 1] + n[q * 3 + 2] * d[q * 12 + 2] > 0, name + ": face " + q + " looks at the eye and is not drawn");
                }
                int far = WyvernSeen.choose(model, lists, true, placed, 1, here, kept);
                assertTrue(far < many, name);
                for (int k = 1; k < far; k++) assertTrue(kept[k - 1] < kept[k]);
                for (int q = 0; q < faces; q++) if (model.thin[q]) assertTrue(here[q], name + " keeps its skin far away");
            }
            assertTrue(all / 12 < .62, name + " draws " + all / 12);
        }
        assertNull(WyvernSeen.of("boreal_male", 7), "a body that is not the one they were chosen for is drawn whole");
    }
    private static double[][] stride(WyvernModel model) { return model.fit(model.adult.clip("walk", .4), 1); }

    @Test void whatShinesIsAllThere() throws Exception {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (boolean female : new boolean[]{false, true}) {
            BufferedImage image;
            try (var in = Objects.requireNonNull(getClass().getResourceAsStream("/assets/merlins_inferno/textures/entity/" + kind.id() + (female ? "/female" : "/male") + "_map.png"))) { image = ImageIO.read(in); }
            int[][] map = new int[image.getHeight()][image.getWidth()];
            for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) map[y][x] = image.getRGB(x, y);
            WyvernModel model = ((WyvernBody) WyvernBodies.body(kind, female, WyvernAge.ADULT)).body;
            int[][] glow = WyvernPaint.glow(map, dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat.of(kind));
            int[] lit = WyvernPaint.lit(glow, model.uvs);
            assertTrue(lit.length > 0 && lit.length < 60, name(kind, female) + " shines on " + lit.length + " faces");
            // every texel in the middle of any other face is clear
            var on = java.util.Arrays.stream(lit).boxed().collect(java.util.stream.Collectors.toSet());
            for (int q = 0; q < model.owner.length; q++) if (!on.contains(q)) for (int a = 1; a < 8; a++) for (int b = 1; b < 8; b++) {
                double u = 0, v = 0;
                for (int k = 0; k < 4; k++) {
                    double w = (k == 1 || k == 2 ? a / 8.0 : 1 - a / 8.0) * (k > 1 ? b / 8.0 : 1 - b / 8.0);
                    u += w * model.uvs[q * 8 + k * 2];
                    v += w * model.uvs[q * 8 + k * 2 + 1];
                }
                assertEquals(0, glow[(int) (v * glow.length)][(int) (u * glow[0].length)] >>> 24, name(kind, female) + ": face " + q);
            }
        }
    }

    @Test void allOfItLiesInTheBoxThatIsLookedFor() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (boolean female : new boolean[]{false, true}) {
            WyvernModel m = ((WyvernBody) WyvernBodies.body(kind, female, WyvernAge.ADULT)).body;
            double core = dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.CORE_UP, most = 0;
            for (String clip : new String[]{"walk", "hatch_flap"}) for (double t = 0; t < 2; t += .1) {
                double[][] b = m.place(m.fit(m.clip(clip, t), 1));
                for (int i = 0; i < m.points.length; i += 3) {
                    double[] o = b[m.owner[i / 12]];
                    double x = o[0] * m.points[i] + o[1] * m.points[i + 1] + o[2] * m.points[i + 2] + o[3], y = o[4] * m.points[i] + o[5] * m.points[i + 1] + o[6] * m.points[i + 2] + o[7] - core * 16,
                            z = o[8] * m.points[i] + o[9] * m.points[i + 1] + o[10] * m.points[i + 2] + o[11];
                    most = Math.max(most, Math.sqrt(x * x + y * y + z * z) / 16);
                }
            }
            double box = dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.reachAround(kind.body.length());
            assertTrue(most + core < box + 2.2, name(kind, female) + " reaches " + most + " blocks, whichever way it lies, and is looked for in " + box);
        }
    }
}
