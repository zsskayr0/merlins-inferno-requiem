package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure;
import dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure.Layout;
import dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure.Shape;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;

/**
 * A Hell Forge as the book draws it, laid out by the same rules {@link HellForgeStructure} checks a built one against:
 * every position of the box is shell, the Core, the Controller or open, and the catalysts an expanded forge may hold
 * stand where they are allowed, as many of each as its width allows. Positions are relative to the Core; the front
 * (where the Controller is) faces +z.
 */
public final class ForgeModel {
    public enum Part { SHELL, CORE, CONTROLLER, SPEED, YIELD }

    private ForgeModel() {}

    /** The shape a forge of this width is built in: the closed cube, or a tower this tall with or without its roof. */
    public static Shape shape(Layout layout, int height, boolean roof) {
        if (!layout.tower()) return new Shape(1, -1, 1, true);
        int r = layout.radius();
        int h = Math.clamp(height, 2 * r + 1, HellForgeStructure.MAX_HEIGHT);
        return new Shape(r, 0, h - 1, roof);
    }

    /** Every solid position of the forge, bottom layer first. */
    public static Map<BlockPos, Part> build(Layout layout, Shape shape, boolean catalysts) {
        Map<BlockPos, Part> parts = new LinkedHashMap<>();
        int r = shape.radius();
        BlockPos controller = new BlockPos(0, 0, r);
        for (int y = shape.yMin(); y <= shape.yMax(); y++)
            for (int z = -r; z <= r; z++)
                for (int x = -r; x <= r; x++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    int axes = shape.axes(x, y, z);
                    if (x == 0 && y == 0 && z == 0) parts.put(pos, Part.CORE);
                    else if (pos.equals(controller)) parts.put(pos, Part.CONTROLLER);
                    else if (axes == 0) continue;
                    else if (!shape.roof() && y == shape.yMax() && axes == 1) continue;
                    else parts.put(pos, Part.SHELL);
                }
        if (catalysts && layout.tower()) {
            // As many of each kind as the width allows, along the inside of the side walls in the layer above the floor.
            int cap = r - 1;
            for (int i = 0; i < cap; i++) {
                int z = -(r - 1) + 2 * i;
                if (z > r - 1) z = r - 1 - (z - (r - 1));
                parts.put(new BlockPos(-(r - 1), shape.yMin() + 1, z), Part.SPEED);
                parts.put(new BlockPos(r - 1, shape.yMin() + 1, z), Part.YIELD);
            }
        }
        return parts;
    }

    /** How many of a part the forge takes. */
    public static int count(Map<BlockPos, Part> parts, Part part) {
        int n = 0;
        for (Part p : parts.values()) if (p == part) n++;
        return n;
    }

    /** The layers a forge has, bottom first: their y relative to the Core. */
    public static int[] layers(Shape shape) {
        int[] out = new int[shape.height()];
        for (int i = 0; i < out.length; i++) out[i] = shape.yMin() + i;
        return out;
    }
}
