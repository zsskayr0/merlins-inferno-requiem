package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Objects;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.textures.UnitTextureAtlasSprite;
import org.junit.jupiter.api.Test;

/** The mark of a wyvern's breath: which pieces are drawn, and that every face is seen from its front. */
class BreathMarkTest {
    private static final BlockPos HERE = new BlockPos(-7, 64, 12);
    private static int corners(int piece) { return piece % 1024 / 36; }

    @Test void itsEdgeRunsAcrossBlocks() {
        assertEquals(List.of(0), BreathMarkModel.look(0, Direction.UP, HERE, false, at -> 0).stream().map(p -> p / 1024).toList(), "nothing under a whole one");
        // fresh here and older to the east: the older shows where the fresh crumbles
        assertEquals(List.of(1, 0), BreathMarkModel.look(0, Direction.UP, HERE, false, at -> at.getX() > HERE.getX() ? 1 : 0).stream().map(p -> p / 1024).toList(), "the oldest first");
        for (int piece : BreathMarkModel.look(0, Direction.UP, HERE, false, at -> 0)) assertEquals(15, corners(piece), "whole in the middle");
        // nothing to the east: its two corners there are out of it
        var edge = BreathMarkModel.look(2, Direction.UP, HERE, false, at -> at.getX() > HERE.getX() ? BreathMarkModel.NONE : 2);
        assertEquals(List.of(0b0101), edge.stream().map(BreathMarkTest::corners).toList());
        // up against a wall it goes on to the wall
        assertEquals(15, corners(BreathMarkModel.look(2, Direction.UP, HERE, false, at -> at.getX() > HERE.getX() ? BreathMarkModel.SOLID : 2).getFirst()));
        assertEquals(List.of(0), BreathMarkModel.look(1, Direction.UP, HERE, false, at -> BreathMarkModel.NONE).stream().map(BreathMarkTest::corners).toList(), "all alone, a splotch");
        assertEquals(List.of(), BreathMarkModel.look(1, Direction.UP, HERE, true, at -> 1), "molten stone glows by itself");
        assertEquals(1, BreathMarkModel.look(0, Direction.UP, HERE, true, at -> 0).size());
    }
    @Test void theCracksRunOn() {
        for (Direction facing : Direction.values()) {
            int here = BreathMarkModel.look(2, facing, HERE, false, at -> 2).getFirst() % 9;
            int right = BreathMarkModel.look(2, facing, HERE.offset(BreathMarkModel.right(facing)), false, at -> 2).getFirst() % 9;
            int down = BreathMarkModel.look(2, facing, HERE.offset(BreathMarkModel.down(facing)), false, at -> 2).getFirst() % 9;
            assertEquals((here % 3 + 1) % 3, right % 3, facing + "");
            assertEquals((here / 3 + 1) % 3, down / 3, facing + "");
        }
    }
    @Test void everyFaceIsSeenFromItsFront() {
        for (Direction facing : Direction.values()) for (int stage = 0; stage < 3; stage++) {
            BakedQuad quad = BreathMarkModel.quad(facing.ordinal() * 3 * 1024 + stage * 1024 + 575, UnitTextureAtlasSprite.INSTANCE, true);
            float[][] p = new float[4][3];
            for (int i = 0; i < 4; i++) for (int k = 0; k < 3; k++) p[i][k] = Float.intBitsToFloat(quad.getVertices()[i * 8 + k]);
            float[] a = {p[1][0] - p[0][0], p[1][1] - p[0][1], p[1][2] - p[0][2]}, b = {p[2][0] - p[1][0], p[2][1] - p[1][1], p[2][2] - p[1][2]};
            assertEquals(facing.getStepX(), a[1] * b[2] - a[2] * b[1], 1e-5);
            assertEquals(facing.getStepY(), a[2] * b[0] - a[0] * b[2], 1e-5);
            assertEquals(facing.getStepZ(), a[0] * b[1] - a[1] * b[0], 1e-5);
            // it lies just off the block behind it, the hottest on top
            double off = (p[0][0] - .5) * facing.getStepX() + (p[0][1] - .5) * facing.getStepY() + (p[0][2] - .5) * facing.getStepZ() + .5;
            assertEquals((3 - stage) / 160.0, off, 1e-5);
            for (int i = 0; i < 4; i++) assertTrue(Float.intBitsToFloat(quad.getVertices()[i * 8 + 4]) <= 1.0001F && Float.intBitsToFloat(quad.getVertices()[i * 8 + 5]) <= 1.0001F);
        }
    }
    @Test void leavesAreCharredWhereTheFlameWas() {
        // a tree to the west of x = 0, burnt all over its east side
        float[] middle = StruckLeavesModel.corners(BlockPos.ZERO, 1, at -> at.getX() == 0 ? 1 : -1);
        for (float dark : middle) assertTrue(dark > .9F, "burnt through and through: " + dark);
        // and only its upper half
        float[] edge = StruckLeavesModel.corners(BlockPos.ZERO, 1, at -> at.getX() != 0 ? -1 : at.getY() >= 0 ? 1 : 0);
        for (int c = 0; c < 8; c++) assertTrue((c & 2) != 0 ? edge[c] > .9F : edge[c] < .5F, c + ": " + edge[c]);
        // told apart by its corners: x, then y, then z
        assertTrue(StruckLeavesModel.struck(edge, .5F, 1, .5F) > .9F);
        assertTrue(StruckLeavesModel.struck(edge, .5F, 0, .5F) < .5F);
        // the blacker the more fire came there, whatever the leaves were
        for (float living : new float[]{.2F, .37F, .61F, 1}) for (int d = 1; d < 4; d++)
            assertTrue(StruckLeavesModel.colour(StruckLeavesModel.HEAT[d], living, .1F) < StruckLeavesModel.colour(StruckLeavesModel.HEAT[d - 1], living, .1F));
        // the quad keeps its place and its alpha
        BakedQuad leaf = BreathMarkModel.quad(Direction.EAST.ordinal() * 3 * 1024, UnitTextureAtlasSprite.INSTANCE, true), black = StruckLeavesModel.struck(leaf, false, middle, 0x5F9B37, StruckLeavesModel.left(144, 144, 144, StruckLeavesModel.COAL));
        for (int i = 0; i < 32; i++) if (i % 8 != 3) assertEquals(leaf.getVertices()[i], black.getVertices()[i]);
        for (int i = 3; i < 32; i += 8) assertTrue(black.getVertices()[i] >>> 24 == 255 && (black.getVertices()[i] & 0xFF) < 90);
        assertEquals(-1, black.getTintIndex(), "no biome turns it green again");
        // spared, it has just the colour that the biome gives it
        int spared = StruckLeavesModel.struck(leaf, false, new float[8], 0x5F9B37, StruckLeavesModel.left(144, 144, 144, StruckLeavesModel.COAL)).getVertices()[3];
        assertEquals(0x5F9B37, (spared & 0xFF) << 16 | spared & 0xFF00 | spared >> 16 & 0xFF);
        // green, pink or white, leaves come to the same coal
        for (float[] was : new float[][]{{144, 144, 144}, {229, 172, 201}, {255, 255, 255}, {90, 114, 44}}) for (int c = 0; c < 3; c++) assertEquals(StruckLeavesModel.COAL[c], was[c] * StruckLeavesModel.left(was[0], was[1], was[2], StruckLeavesModel.COAL)[c], .01F);
    }
    @Test void frozenLeavesArePaleUnderTheirRime() throws Exception {
        BakedQuad leaf = BreathMarkModel.quad(Direction.EAST.ordinal() * 3 * 1024, UnitTextureAtlasSprite.INSTANCE, true);
        float[] all = {1, 1, 1, 1, 1, 1, 1, 1}, left = StruckLeavesModel.left(144, 144, 144, StruckLeavesModel.COLD);
        int pale = StruckLeavesModel.struck(leaf, true, all, 0x5F9B37, left).getVertices()[3];
        assertTrue((pale & 0xFF) > 0x5F && (pale >> 16 & 0xFF) > (pale & 0xFF), "paler than they were, and bluish: " + Integer.toHexString(pale));
        BakedQuad rime = StruckLeavesModel.rimed(leaf, UnitTextureAtlasSprite.INSTANCE);
        for (int i = 0; i < 32; i++) if (i % 8 != 3) assertEquals(leaf.getVertices()[i], rime.getVertices()[i], "in the very same place");
        // less of it when it goes, and none on wet leaves
        assertEquals(3, StruckLeavesModel.rime(dev.zsskayr.merlins_inferno.block.BreathMarkBlock.Stage.FRESH, 3));
        assertEquals(2, StruckLeavesModel.rime(dev.zsskayr.merlins_inferno.block.BreathMarkBlock.Stage.FADING, 3));
        assertEquals(-1, StruckLeavesModel.rime(dev.zsskayr.merlins_inferno.block.BreathMarkBlock.Stage.LAST, 3));
        int before = 0;
        for (int i = 0; i < 4; i++) {
            var sheet = ImageIO.read(Objects.requireNonNull(getClass().getResource("/assets/merlins_inferno/textures/block/boreal_frost/leaves_" + i + ".png")));
            int seen = 0;
            for (int k = 0; k < 256; k++) if (sheet.getRGB(k % 16, k / 16) >>> 24 != 0) seen++;
            assertTrue(seen > before && seen < 256, i + ": " + seen);
            before = seen;
        }
    }
    @Test void theSheetsHoldEveryPiece() throws Exception {
        for (String name : List.of("solar_scorch/hot", "solar_scorch/ember", "solar_scorch/ash", "boreal_frost/ice", "boreal_frost/rime", "boreal_frost/wet")) {
            var sheet = ImageIO.read(Objects.requireNonNull(getClass().getResource("/assets/merlins_inferno/textures/block/" + name + ".png")));
            assertEquals(BreathMarkModel.GRID * 16, sheet.getWidth());
            boolean still = name.endsWith("ash") || name.endsWith("wet"); // the others move, in frames one under the other
            assertEquals(BreathMarkModel.GRID * 16 * (still ? 1 : 16), sheet.getHeight());
            assertEquals(still, getClass().getResource("/assets/merlins_inferno/textures/block/" + name + ".png.mcmeta") == null);
            for (int piece = 0; piece < 576; piece++) {
                int seen = 0;
                for (int i = 0; i < 256; i++) if (sheet.getRGB(piece % 24 * 16 + i % 16, piece / 24 * 16 + i / 16) >>> 24 != 0) seen++;
                assertTrue(corners(piece) == 15 ? seen > 235 : seen > 10 && seen < 250, name + " " + piece + ": " + seen);
            }
        }
    }
}
