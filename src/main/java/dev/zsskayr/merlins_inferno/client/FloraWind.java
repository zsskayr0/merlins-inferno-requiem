package dev.zsskayr.merlins_inferno.client;

import java.lang.reflect.Method;
import java.util.Map;

import net.minecraft.world.level.block.Blocks;
import org.lwjgl.system.MemoryUtil;

/**
 * Tells shader packs which corners of the wild flora their wind may move, so that petals stay on their stems. A pack moves the
 * corners at the top of a face's texture, wherever the face is; here each corner says it for itself, by an alpha just short of full
 * that the models carry (see {@code to_mod.py}): it moves, it is a root, or it stands still in any case.
 */
public final class FloraWind {
    public static final int MOVES = 254, ROOT = 253, STILL = 252;
    /** How far the middle of the texture is put from the corner, in 1/32768 of the atlas: enough to outlast rounding. */
    private static final int ASIDE = 4;
    private static final int TEXTURE = 12;

    /** On the Iris class that writes the corners, once the mixin is in. */
    public interface Writer {}

    private static Object settings;
    private static Method stateIds;
    private static boolean lost;

    private FloraWind() {}

    public static boolean ready() {
        try {
            return Writer.class.isAssignableFrom(Class.forName("net.irisshaders.iris.vertices.sodium.terrain.XHFPTerrainVertex"));
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    public static boolean marks(int alpha) {
        return alpha >= STILL && alpha <= MOVES;
    }

    /** Corrects the four corners just written, which end at the address given. Offsets of 0 are attributes the pack does not read. */
    public static void apply(long end, int stride, int midOffset, int blockOffset, int[] marks) {
        for (int mark : marks) if (!marks(mark)) return; // some other block's own see-through corner
        for (int i = 0; i < 4; i++) {
            long corner = end - (long) (4 - i) * stride;
            if (midOffset != 0) {
                int v = MemoryUtil.memGetInt(corner + TEXTURE) >>> 16 & 32767;
                int mid = MemoryUtil.memGetInt(corner + midOffset);
                MemoryUtil.memPutInt(corner + midOffset, withMiddle(mid, v, marks[i] == MOVES));
            }
            if (blockOffset != 0 && marks[i] == STILL) {
                int still = stillId();
                if (still >= 0) MemoryUtil.memPutInt(corner + blockOffset, still + 1 << 1 | MemoryUtil.memGetInt(corner + blockOffset) & 1);
            }
        }
    }

    /** The packed middle of the texture with its height put just below the corner, which makes it a top one, or just above. */
    public static int withMiddle(int mid, int v, boolean top) {
        return mid & 0xFFFF | Math.clamp(top ? v + ASIDE : v - ASIDE, 0, 32767) << 16;
    }

    /** The pack's number for sugar cane, which no pack moves; -1 if it has none. */
    private static int stillId() {
        if (lost) return -1;
        try {
            if (stateIds == null) {
                Class<?> type = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings");
                settings = type.getField("INSTANCE").get(null);
                stateIds = type.getMethod("getBlockStateIds");
            }
            return stateIds.invoke(settings) instanceof Map<?, ?> ids
                    && ids.get(Blocks.SUGAR_CANE.defaultBlockState()) instanceof Integer id ? id : -1;
        } catch (ReflectiveOperationException e) {
            lost = true;
            return -1;
        }
    }
}
