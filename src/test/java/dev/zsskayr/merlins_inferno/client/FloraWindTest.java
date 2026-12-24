package dev.zsskayr.merlins_inferno.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FloraWindTest {
    private static final Path MODELS = Path.of("src/main/resources/assets/merlins_inferno/models/block/wild_flora");
    private static final int STRIDE = 40, MID = 20, BLOCK = 24;

    /** A corner is a top one to a pack when its texture height is less than the middle's. */
    @Test
    void eachCornerSaysForItselfWhetherItMoves() {
        int[] heights = {900, 1000, 1000, 900}, marks = {FloraWind.ROOT, FloraWind.MOVES, FloraWind.MOVES, FloraWind.ROOT};
        long at = MemoryUtil.nmemCalloc(5, STRIDE);
        try {
            for (int i = 0; i < 4; i++) {
                MemoryUtil.memPutInt(at + i * STRIDE + 12, 77 | (heights[i] | (i & 1) << 15) << 16);
                MemoryUtil.memPutInt(at + i * STRIDE + MID, 55 | 950 << 16);
                MemoryUtil.memPutInt(at + i * STRIDE + BLOCK, 123);
            }
            FloraWind.apply(at + 4 * STRIDE, STRIDE, MID, BLOCK, marks);
            for (int i = 0; i < 4; i++) {
                int mid = MemoryUtil.memGetInt(at + i * STRIDE + MID);
                assertEquals(marks[i] == FloraWind.MOVES, heights[i] < mid >>> 16, "corner " + i);
                assertEquals(55, mid & 0xFFFF);
                assertEquals(123, MemoryUtil.memGetInt(at + i * STRIDE + BLOCK));
            }
            for (int i = 0; i < STRIDE; i += 4) assertEquals(0, MemoryUtil.memGetInt(at + 4 * STRIDE + i), "past the end");
            int before = MemoryUtil.memGetInt(at + MID);
            FloraWind.apply(at + 4 * STRIDE, STRIDE, MID, BLOCK, new int[] {254, 254, 255, 254});
            assertEquals(before, MemoryUtil.memGetInt(at + MID), "other blocks are left alone");
        } finally {
            MemoryUtil.nmemFree(at);
        }
    }

    @Test
    void theModelsMarkTheirCorners() throws IOException {
        List<Path> files;
        try (var walk = Files.walk(MODELS)) {
            files = walk.filter(p -> p.toString().endsWith(".obj")).toList();
        }
        assertEquals(21, files.size());
        for (Path file : files) {
            boolean shrub = file.toString().contains("wild_shrub"), upper = file.toString().endsWith("_upper.obj");
            List<Integer> marks = new ArrayList<>();
            List<Float> heights = new ArrayList<>();
            int moving = 0;
            for (String line : Files.readAllLines(file)) {
                String[] part = line.split(" ");
                if (part[0].equals("v")) heights.add(Float.parseFloat(part[2]) + (upper ? 1 : 0));
                if (part[0].equals("vc")) marks.add((int) (Float.parseFloat(part[4]) * 255));
                if (!part[0].equals("f")) continue;
                for (int i = 0; i < 4; i++) {
                    String[] corner = part[i + 1].split("/");
                    int mark = marks.get(Integer.parseInt(corner[3]) - 1);
                    assertTrue(FloraWind.marks(mark), file + " " + mark);
                    boolean moves = mark == FloraWind.MOVES;
                    if (moves) moving++;
                    if (shrub) {
                        assertTrue(moves || mark == FloraWind.STILL, file.toString());
                        // These two give the face its material in the packs: both still, or the leaf would be lit as two halves.
                        if (i % 2 == 0) assertFalse(moves, file + ": " + line);
                    } else {
                        assertEquals(heights.get(Integer.parseInt(corner[0]) - 1) > 1 / 16F + 1e-4F, moves, file + ": " + line);
                    }
                }
            }
            assertTrue(moving > 0, file.toString());
        }
    }
}
