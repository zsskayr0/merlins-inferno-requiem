package dev.zsskayr.merlins_inferno.client;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RiverBedModelTest {
    /** Seen from outside, the block to the right shows the next column of the drawing and the block below the next row. */
    @Test
    void theDrawingRunsOnFromBlockToBlock() {
        for (Direction face : Direction.Plane.HORIZONTAL) {
            Direction right = face.getCounterClockWise();
            for (int at = 0; at < 64; at++) {
                int x = at & 7, z = at >> 3;
                assertEquals(RiverBedModel.column(face, x, z) + 1 & 7,
                        RiverBedModel.column(face, x + right.getStepX() & 7, z + right.getStepZ() & 7), face.toString());
                assertEquals(RiverBedModel.row(face, x, z) + 1 & 7, RiverBedModel.row(face, x - 1 & 7, z));
            }
        }
        assertEquals(3, RiverBedModel.column(Direction.UP, 3, 5));
        assertEquals(5, RiverBedModel.row(Direction.UP, 1, 5));
    }
}
