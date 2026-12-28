package dev.zsskayr.merlins_inferno.client.wyvern;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VineStrandTest {
    private record Corner(int ring, Vector3f at, float u, float v, Vector3f normal) {}

    private static List<Corner> strand(Vec3 hand, Vec3 hold) {
        List<Corner> out = new ArrayList<>();
        VineStrand.build(hand, hold, (ring, at, u, v, normal) -> out.add(new Corner(ring, new Vector3f(at), u, v, new Vector3f(normal))));
        return out;
    }

    /** At any length and slope, straight up included, a texel along the vine is as long as one on a block. */
    @Test
    void theLeavesAreNeverStretched() {
        for (Vec3 hold : List.of(new Vec3(0, 9, 0), new Vec3(6, 5, 2), new Vec3(-20, 24, 3), new Vec3(1, .5, 0), new Vec3(5, -1, 0))) {
            List<Corner> all = strand(Vec3.ZERO, hold);
            assertEquals(VineStrand.pieces(hold.length()) * 6 * 4, all.size());
            for (int i = 0; i < all.size(); i += 4) {
                Vector3f from = middle(all.get(i), all.get(i + 3)), to = middle(all.get(i + 1), all.get(i + 2));
                assertEquals(from.distance(to), (all.get(i + 1).v - all.get(i).v) * VineStrand.REPEAT, i / 4 % 6 < 2 ? .001 : .02, hold.toString()); // the outside of a bend is longer than its middle, by a third of a texel at most
                float wide = all.get(i).at.distance(all.get(i + 3).at) * 16;
                assertEquals(wide, (all.get(i + 3).u - all.get(i).u) * VineStrand.SHEET, .01);
                assertTrue(all.get(i).at.isFinite() && Math.abs(all.get(i).normal.length() - 1) < .01);
            }
            assertEquals(0, all.getLast().ring - (VineStrand.pieces(hold.length()) - 1));
        }
    }

    /** Drawing it in takes from the end in the hand: at the hold the leaves stay. */
    @Test
    void itIsMeasuredFromTheHold() {
        for (double far : new double[]{4, 7.3, 15}) {
            List<Corner> all = strand(Vec3.ZERO, new Vec3(far, far, 0));
            assertEquals(0, all.get(all.size() - 2).v);
            assertTrue(all.getFirst().v < 0);
        }
    }

    /** Passing right under the hold must not make the leaves jump round. */
    @Test
    void itDoesNotSpinUnderItsHold() {
        Vector3f before = null;
        for (double x = -.5; x <= .5; x += .05) {
            Vector3f edge = new Vector3f(strand(new Vec3(x, 0, .01), new Vec3(0, 8, 0)).getFirst().at).sub((float) x, 0, .01F);
            if (before != null) assertTrue(before.distance(edge) < .1);
            before = edge;
        }
    }

    @Test
    void theSheetIsAsWideAndLongAsItIsRead() throws Exception {
        var sheet = ImageIO.read(Path.of("src/main/resources/assets/merlins_inferno/textures/entity/verdant_vine_strand.png").toFile());
        assertEquals(VineStrand.SHEET, sheet.getWidth());
        assertEquals(VineStrand.REPEAT * 16, sheet.getHeight());
    }

    private static Vector3f middle(Corner a, Corner b) {
        return new Vector3f(a.at).add(b.at).mul(.5F);
    }
}
