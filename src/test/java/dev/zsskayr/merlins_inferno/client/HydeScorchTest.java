package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import javax.imageio.ImageIO;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What burning paws leave behind them: one trail, from where they are, that goes from hot to ash and is gone again. */
class HydeScorchTest {
    private static final Vec3 GO = new Vec3(0, 0, 1), RIGHT = new Vec3(-1, 0, 0);
    private record Piece(int stage, int piece, double x, double y, double z, float much) {}

    private static HydeScorch.Ground flat(double top) {
        return new HydeScorch.Ground() {
            @Override public double top(double x, double near, double z) { return top; }
            @Override public int light(double x, double y, double z) { return 0; }
        };
    }
    private static List<Piece> seen(HydeScorch scorch, double now, HydeScorch.Ground ground) {
        List<Piece> all = new ArrayList<>();
        scorch.pieces(now, ground, 0, 0, 96, (stage, piece, x, y, z, much, light) -> all.add(new Piece(stage, piece, x, y, z, much)));
        return all;
    }
    /** A paw half a block to the right, that was on the ground for so many blocks. */
    private static HydeScorch paw(double side, double from, double to) {
        var scorch = new HydeScorch();
        scorch.tread(new Vec3(-side, 64, from), new Vec3(-side, 64, to), GO, RIGHT, side, 1, 0);
        return scorch;
    }

    @Test void aPawBurnsWhatItIsOnAndInwardsToTheMiddle() {
        var scorch = paw(.5, 10, 11);
        for (int z = 20; z <= 22; z++) {
            assertTrue(scorch.lit(-1, z), "under the paw");
            assertTrue(scorch.lit(0, z), "in the middle");
            assertFalse(scorch.lit(1, z), "nothing on the other side of it");
            assertFalse(scorch.lit(-3, z), "nothing far beside it");
        }
        assertFalse(scorch.lit(0, 26));
        assertFalse(scorch.lit(0, 16));
    }
    @Test void bothSidesMeetInOneTrail() {
        var scorch = paw(.5, 0, 4);
        scorch.tread(new Vec3(.5, 64, 0), new Vec3(.5, 64, 4), GO, RIGHT, -.5, 1, 0);
        for (int z = 0; z <= 8; z++) for (int x = -1; x <= 1; x++) assertTrue(scorch.lit(x, z), x + " " + z);
    }
    @Test void itHasNoGapsWhicheverWayItRuns() {
        for (int degrees = 0; degrees < 360; degrees += 15) {
            double a = Math.toRadians(degrees);
            Vec3 go = new Vec3(Math.sin(a), 0, Math.cos(a)), right = new Vec3(-go.z, 0, go.x);
            var scorch = new HydeScorch();
            for (double side : new double[]{.5, -.5}) scorch.tread(right.scale(side), go.scale(12).add(right.scale(side)), go, right, side, 1, 0);
            for (double k = 0; k <= 12; k += .1) {
                Vec3 at = go.scale(k);
                assertTrue(scorch.lit((int) Math.floor(at.x * 2 + .5), (int) Math.floor(at.z * 2 + .5)), degrees + " degrees, " + k + " blocks");
            }
        }
    }
    @Test void itsBellyJoinsWhatItsFeetLeftToWhereItsHandsComeDown() {
        var scorch = new HydeScorch();
        scorch.join(new Vec3(0, 64, 0), new Vec3(0, 64, 4), RIGHT, 0);
        for (int z = 0; z < 8; z++) assertTrue(scorch.lit(0, z), "" + z);
    }

    @Test void itIsHotThenEmberThenAshAndGoneAfterSomeFifteenSeconds() {
        var scorch = paw(.5, 0, 4);
        assertTrue(seen(scorch, 1, flat(64)).stream().allMatch(p -> p.stage == HydeScorch.HOT));
        assertTrue(seen(scorch, 100, flat(64)).stream().allMatch(p -> p.stage == HydeScorch.EMBER));
        var old = seen(scorch, 235, flat(64));
        assertTrue(!old.isEmpty() && old.stream().allMatch(p -> p.stage == HydeScorch.ASH));
        assertFalse(scorch.isEmpty());
        assertTrue(seen(scorch, HydeScorch.LASTS * 1.13, flat(64)).isEmpty());
        assertTrue(scorch.isEmpty());
    }
    @Test void everyPieceIsToldOnceAStageAndIsOnTheSheet() {
        var scorch = paw(.5, 0, 6);
        for (double now : new double[]{0, 45, 60, 180, 250}) {
            Set<String> told = new HashSet<>();
            for (Piece p : seen(scorch, now, flat(64))) {
                assertTrue(told.add(p.stage + " " + p.x + " " + p.z));
                assertTrue(p.piece >= 36 * HydeScorch.WAYS && p.piece < HydeScorch.GRID * HydeScorch.GRID, "" + p.piece);
                assertTrue(p.much > 0 && p.much <= 1);
            }
        }
    }
    @Test void itLiesOnTheGroundAndNeverOverAHoleOrOnAWall() {
        assertTrue(seen(paw(.5, 0, 2), 1, flat(63.5)).stream().allMatch(p -> p.y == 63.5));
        assertTrue(seen(paw(.5, 0, 2), 1, flat(62)).isEmpty());
        assertTrue(seen(paw(.5, 0, 2), 1, flat(65)).isEmpty());
        assertTrue(seen(paw(.5, 0, 2), 1, flat(Double.NaN)).isEmpty());
    }
    @Test void aFrameSeesWhatWasLitSinceTheTickAndOnlyThat() {
        var scorch = paw(.5, 0, 2);
        seen(scorch, 0, flat(64));
        List<Piece> all = new ArrayList<>();
        HydeScorch.Pieces out = (stage, piece, x, y, z, much, light) -> all.add(new Piece(stage, piece, x, y, z, much));
        scorch.fresh(.5, flat(64), out);
        assertTrue(all.isEmpty());
        scorch.light(0, 64, 20, .5);
        scorch.fresh(.5, flat(64), out);
        assertEquals(4, all.size(), "the four pieces that meet there");
        scorch.fresh(.6, flat(64), out);
        assertEquals(4, all.size());
    }

    @Test void aFlameStandsUpAtOnceAndIsGoneInTheEnd() {
        assertEquals(0, HydeTrail.height(0), 1e-9);
        assertEquals(1, HydeTrail.height(.1), 1e-9);
        assertTrue(HydeTrail.height(.7) < .6);
        assertEquals(0, HydeTrail.height(1), 1e-9);
    }
    @Test void theSheetHoldsThreeStagesOfFourFrames() throws Exception {
        var sheet = ImageIO.read(HydeScorchTest.class.getResourceAsStream("/assets/merlins_inferno/textures/entity/hyde/charge/ground.png"));
        assertEquals(1536, sheet.getWidth());
        assertEquals(1152, sheet.getHeight());
        // a whole piece of each stage has no hole, and the splashes lie beside the ash
        int whole = 15 * HydeScorch.WAYS * 36, x = whole % HydeScorch.GRID * 8, y = whole / HydeScorch.GRID * 8, red = 0;
        for (int stage = 0; stage < 3; stage++) for (int i = 0; i < 64; i++) assertTrue(sheet.getRGB(x + i % 8, stage * 384 + y + i / 8) >>> 24 > 0, "stage " + stage);
        for (int i = 0; i < 64 * 16; i++) if (sheet.getRGB(384 + i % 64, 768 + i / 64) >>> 24 > 0) red++;
        assertTrue(red > 100);
    }
}
