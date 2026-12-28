package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.IceGrowth;
import dev.zsskayr.merlins_inferno.entity.wyvern.IceGrowthMaker;
import dev.zsskayr.merlins_inferno.entity.wyvern.IceSpike;
import org.junit.jupiter.api.Test;

/** The spikes as cubes with the game's own pictures on them. */
class IceCarvingTest {
    private static int faces(IceCarving all, java.util.function.ToIntFunction<IceCarving.Piece> of) { return all.pieces.stream().mapToInt(of).sum(); }
    private static void whole(IceCarving.Mesh mesh) {
        for (int q = 0; q < mesh.faces; q++) {
            float[] p = mesh.points;
            int i = q * 12, a = IceCarving.AXIS[mesh.way[q]], s = IceCarving.SIGN[mesh.way[q]];
            double[] u = new double[3], v = new double[3];
            for (int k = 0; k < 3; k++) {
                u[k] = p[i + 3 + k] - p[i + k];
                v[k] = p[i + 9 + k] - p[i + k];
            }
            double[] n = {u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]};
            // round as seen from without, flat on its axis
            assertTrue(n[a] * s > 0);
            assertEquals(0, Math.abs(n[(a + 1) % 3]) + Math.abs(n[(a + 2) % 3]), 1e-9);
            for (int k = 0; k < 3; k++) {
                double low = Double.MAX_VALUE, high = -Double.MAX_VALUE;
                for (int c = 0; c < 4; c++) {
                    low = Math.min(low, p[i + c * 3 + k]);
                    high = Math.max(high, p[i + c * 3 + k]);
                }
                if (k != a) assertTrue(high <= Math.floor(low) + 1, "it runs on over the edge of its block");
            }
            for (int c = 0; c < 8; c++) assertTrue(mesh.uvs[q * 8 + c] >= 0 && mesh.uvs[q * 8 + c] <= 1);
            // as large on the picture as in the world, and the right way up
            for (int c = 0; c < 4; c++) if (a != 1) assertEquals(0, (p[i + c * 3 + 1] + mesh.uvs[q * 8 + c * 2 + 1]) % 1, 1e-5);
        }
    }

    private static IceCarving.Around about(IceGrowth.Solid what) {
        return new IceCarving.Around() {
            @Override public boolean firm(int x, int y, int z) { return what.at(x + .5, y + .5, z + .5); }
            @Override public boolean hides(int x, int y, int z) { return firm(x, y, z); }
        };
    }
    private static IceCarving carved(IceGrowth ice, IceGrowth.Solid what) {
        IceCarving all = new IceCarving(ice, about(what));
        all.grow(() -> 1);
        all.end(1);
        return all;
    }
    /** The faces that are drawn when so much of it is out. */
    private static int drawn(IceCarving all, double grown) {
        int n = 0;
        for (IceCarving.Piece piece : all.pieces) {
            double up = piece.spike.grown(grown);
            if (up > 0) n += piece.at(IceCarving.Piece.stage(up)).faces;
        }
        return n;
    }

    @Test void theyAreThoseOfThePreviewAndNoHeavier() {
        Object[][] of = {{"ground", IceGrowthMaker.flat(7, 1), IceGrowthMaker.FLAT, 3766, 4801}, {"wall", IceGrowthMaker.wall(7), IceGrowthMaker.WALL, 4397, 6101}, {"tree", IceGrowthMaker.tree(7), IceGrowthMaker.TREE, 3260, 5187},
                {"an Ancient's", IceGrowthMaker.flat(7, 3.2), IceGrowthMaker.FLAT, 9244, 12844}};
        for (Object[] one : of) {
            IceCarving all = carved((IceGrowth) one[1], (IceGrowth.Solid) one[2]);
            int stood = faces(all, piece -> piece.stood.faces), lumps = faces(all, piece -> piece.lumps.stream().mapToInt(l -> l.mesh().faces).sum()), most = 0;
            for (IceCarving.Piece piece : all.pieces) {
                whole(piece.stood);
                piece.lumps.forEach(l -> whole(l.mesh()));
                for (int k = 1; k <= IceCarving.STAGES; k += 5) whole(piece.at(k));
            }
            IceCarving again = carved((IceGrowth) one[1], (IceGrowth.Solid) one[2]);
            for (int k = 1; k <= 24; k++) most = Math.max(most, drawn(again, k / 24.0));
            System.out.println(one[0] + ": " + stood + " faces standing, at most " + most + " while it rises, " + lumps + " in lumps");
            assertEquals((int) one[3], stood, (int) one[3] * .06, one[0] + "");
            assertEquals((int) one[4], most, (int) one[4] * .06, one[0] + "");
        }
        assertTrue(faces(carved(IceGrowthMaker.cage(11), IceGrowthMaker.FLAT), one -> one.stood.faces) < 700);
    }
    @Test void nothingOfItIsInTheRock() {
        for (int seed = 0; seed < 5; seed++) for (IceCarving.Piece piece : carved(IceGrowthMaker.wall(seed), IceGrowthMaker.WALL).pieces)
            for (int q = 0; q < piece.stood.faces * 4; q++) assertTrue(piece.stood.points[q * 3 + 1] >= 0 && piece.stood.points[q * 3 + 2] >= 0);
    }
    @Test void onlyAPointOfItIsOutAtFirst() {
        IceCarving all = carved(IceGrowthMaker.flat(7, 1), IceGrowthMaker.FLAT);
        IceCarving.Piece great = all.pieces.getFirst();
        double high = -9, up = .03;
        IceCarving.Mesh mesh = great.at(IceCarving.Piece.stage(up));
        for (int q = 0; q < mesh.faces * 4; q++) high = Math.max(high, mesh.points[q * 3 + 1] + great.spike.down(up)[1]);
        assertTrue(high < 1.2, "" + high);
        assertTrue(mesh.faces < great.at(IceCarving.STAGES).faces / 3);
    }
    /** What is let go of stays as large as it is, and only what is needed for that is made. */
    @Test void letGoOfItStopsAndComesDownFromThere() {
        IceCarving all = new IceCarving(IceGrowthMaker.flat(7, 1), about(IceGrowthMaker.FLAT));
        assertTrue(all.lacks(.4, false));
        all.grow(() -> .4);
        assertFalse(all.lacks(.4, false));
        assertTrue(all.lacks(.4, true));
        all.end(.4);
        assertFalse(all.lacks(.4, true));
        assertTrue(drawn(all, .4) > 0);
        assertNull(all.pieces.getFirst().stood);
        // and goes on from there when the breath is back
        assertTrue(all.lacks(1, false));
        all.grow(() -> 1);
        all.end(1);
        assertFalse(all.lacks(1, true));
        assertTrue(drawn(all, 1) > drawn(new IceCarvingTest().small(), .4));
    }
    private IceCarving small() {
        IceCarving all = new IceCarving(IceGrowthMaker.flat(7, 1), about(IceGrowthMaker.FLAT));
        all.grow(() -> .4);
        return all;
    }
    @Test void allOfItComesDownInTime() {
        for (double size : new double[]{.45, 1, 3.2}) {
            double lasts = 2.2 + 1.6 * Math.sqrt(Math.max(1, size));
            for (IceCarving.Piece piece : carved(IceGrowthMaker.flat(3, size), IceGrowthMaker.FLAT).pieces) for (IceCarving.Lump lump : piece.lumps) {
                assertEquals(0, lump.fallen(0));
                assertEquals(-1, lump.fallen(lasts - piece.spike.gone), size + "");
            }
        }
    }
    @Test void itsCracksAreTheGames() {
        for (IceSpike spike : IceGrowthMaker.flat(5, 1).roots()) {
            assertEquals(-1, BorealSpikesRenderer.stage(spike, 0));
            assertEquals(6, BorealSpikesRenderer.stage(spike, 1));
        }
    }
    @Test void itIsNotDarkenedAtThePoint() {
        assertEquals(-1, IceCarving.colour(0));
        assertEquals(0xFF6BB8CC, IceCarving.colour(1));
    }
    /** All of it is ready before it is needed: an Ancient's takes 2.3 s to grow. */
    @Test void itIsWorkedOutQuickly() {
        for (int i = 0; i < 6; i++) carved(IceGrowthMaker.flat(i, 1), IceGrowthMaker.FLAT);
        for (double size : new double[]{1, 3.2}) {
            IceGrowth ice = IceGrowthMaker.flat(7, size);
            long t = System.nanoTime();
            IceCarving all = new IceCarving(ice, IceCarving.NOTHING);
            long first = System.nanoTime();
            all.grow(() -> 1);
            long grown = System.nanoTime();
            all.end(1);
            System.out.println("size " + size + ": carved in " + (first - t) / 1e6 + " ms, all stages in " + (grown - first) / 1e6 + " ms, the end in " + (System.nanoTime() - grown) / 1e6 + " ms");
        }
    }
}
