package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.mixin.BufferBuilderAccessor;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * Writes faces into a buffer. With Sodium they are laid down in memory and handed over many at a time, and where Iris wants more of each
 * corner than the game does, that is written along with it; without them, or for a buffer that knows nothing of that, corner by corner.
 */
final class FacePen {
    /** How many faces are handed over at once: few enough to stay in the nearest memory. */
    static final int MOST = 96;

    /** What the other mods let in, or null without them. */
    private static final class Mods {
        private static final MethodHandle OF, PUSH, ENTITY, BLOCK, ITEM;
        static {
            MethodHandle of = null, push = null, entity = null, block = null, item = null;
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            try {
                Class<?> writer = Class.forName("net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter");
                push = lookup.findVirtual(writer, "push", MethodType.methodType(void.class, MemoryStack.class, long.class, int.class, VertexFormat.class))
                        .asType(MethodType.methodType(void.class, Object.class, MemoryStack.class, long.class, int.class, VertexFormat.class));
                of = lookup.findStatic(writer, "tryOf", MethodType.methodType(writer, VertexConsumer.class)).asType(MethodType.methodType(Object.class, VertexConsumer.class));
            } catch (ClassNotFoundException e) {
                // it is not there
            } catch (Throwable e) {
                LogUtils.getLogger().warn("Cannot hand faces over to Sodium: they are written one corner at a time", e);
            }
            try {
                Class<?> captured = Class.forName("net.irisshaders.iris.uniforms.CapturedRenderingState");
                Object now = lookup.findStaticGetter(captured, "INSTANCE", captured).invoke();
                MethodType number = MethodType.methodType(int.class);
                block = lookup.findVirtual(captured, "getCurrentRenderedBlockEntity", number).bindTo(now);
                item = lookup.findVirtual(captured, "getCurrentRenderedItem", number).bindTo(now);
                entity = lookup.findVirtual(captured, "getCurrentRenderedEntity", number).bindTo(now);
            } catch (ClassNotFoundException e) {
                // nor is that
            } catch (Throwable e) {
                LogUtils.getLogger().warn("Cannot write what Iris wants of a face: it is left to work that out", e);
            }
            OF = of;
            PUSH = push;
            ENTITY = entity;
            BLOCK = block;
            ITEM = item;
        }
    }
    /** Where in a corner Iris has what it adds: which creature it is, the middle of its face on the texture, and the way the texture runs. */
    record Layout(VertexFormat format, int size, int entity, int middle, int tangent) {
        static final Layout GAME = new Layout(DefaultVertexFormat.NEW_ENTITY, DefaultVertexFormat.NEW_ENTITY.getVertexSize(), -1, -1, -1);
        private static final List<String> NAMES = List.of("Position", "Color", "UV0", "UV1", "UV2", "Normal", "iris_Entity", "mc_midTexCoord", "at_tangent");
        /** That of a format when it is the game's with just that added; otherwise the game's own, which whoever takes it turns into theirs. */
        static Layout of(VertexFormat format) {
            if (!format.getElementAttributeNames().equals(NAMES)) return GAME;
            List<VertexFormatElement> all = format.getElements(), ours = DefaultVertexFormat.NEW_ENTITY.getElements();
            for (int i = 0; i < 6; i++) if (all.get(i) != ours.get(i) || format.getOffset(all.get(i)) != DefaultVertexFormat.NEW_ENTITY.getOffset(ours.get(i))) return GAME;
            if (all.get(6).byteSize() != 6 || all.get(7).byteSize() != 8 || all.get(7).type() != VertexFormatElement.Type.FLOAT || all.get(8).byteSize() != 4) return GAME;
            return new Layout(format, format.getVertexSize(), format.getOffset(all.get(6)), format.getOffset(all.get(7)), format.getOffset(all.get(8)));
        }
    }

    private VertexConsumer buffer;
    private Object writer;
    private Layout layout = Layout.GAME, known = Layout.GAME;
    private long memory, room;
    private int faces;
    private short entity, block, item;

    /** Goes on into this buffer; {@link #lift} it when done. */
    FacePen on(VertexConsumer buffer) {
        this.buffer = buffer;
        writer = null;
        faces = 0;
        if (Mods.OF == null) return this;
        try {
            writer = (Object) Mods.OF.invokeExact(buffer);
            if (writer == null) return this;
            layout = Layout.GAME;
            if (Mods.ENTITY != null && buffer instanceof BufferBuilderAccessor builder) {
                VertexFormat format = builder.merlins_inferno$format();
                if (format != known.format) known = format == DefaultVertexFormat.NEW_ENTITY ? Layout.GAME : Layout.of(format);
                layout = known;
                if (layout.entity >= 0) {
                    entity = (short) (int) Mods.ENTITY.invokeExact();
                    block = (short) (int) Mods.BLOCK.invokeExact();
                    item = (short) (int) Mods.ITEM.invokeExact();
                }
            }
        } catch (Throwable e) {
            throw new IllegalStateException("Cannot write into " + buffer, e);
        }
        long wants = (long) layout.size * 4 * MOST;
        if (room < wants) {
            memory = MemoryUtil.nmemReallocChecked(memory, wants);
            room = wants;
        }
        return this;
    }
    /** The face whose corners begin at {@code i} and those on its texture at {@code k}, the other way round if {@code turned}, looking along n. */
    void face(float[] d, int i, float[] uv, int k, boolean turned, int colour, int overlay, int light, float nx, float ny, float nz) {
        face(d, i, uv, k, turned, colour, colour, colour, colour, overlay, light, nx, ny, nz);
    }
    /** The same with a colour for each corner, in the order the body has them. */
    void face(float[] d, int i, float[] uv, int k, boolean turned, int c0, int c1, int c2, int c3, int overlay, int light, float nx, float ny, float nz) {
        if (writer == null) {
            for (int at = 0; at < 4; at++) {
                int c = turned ? 3 - at : at, p = i + c * 3, t = k + c * 2;
                buffer.addVertex(d[p], d[p + 1], d[p + 2], c == 0 ? c0 : c == 1 ? c1 : c == 2 ? c2 : c3, uv[t], uv[t + 1], overlay, light, nx, ny, nz);
            }
            return;
        }
        if (faces == MOST) hand();
        lay(memory + (long) faces++ * 4 * layout.size, layout, entity, block, item, d, i, uv, k, turned, c0, c1, c2, c3, overlay, light, nx, ny, nz);
    }
    void lift() {
        if (faces > 0) hand();
        buffer = null;
        writer = null;
    }
    private void hand() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Mods.PUSH.invokeExact(writer, stack, memory, faces * 4, layout.format);
        } catch (Throwable e) {
            throw new IllegalStateException("Cannot hand faces over to " + buffer, e);
        }
        faces = 0;
    }

    /** One face, as the game itself writes it, and as Iris fills in what it adds. */
    static void lay(long to, Layout layout, short entity, short block, short item, float[] d, int i, float[] uv, int k, boolean turned, int c0, int c1, int c2, int c3,
            int overlay, int light, float nx, float ny, float nz) {
        int way = part(nx) | part(ny) << 8 | part(nz) << 16, size = layout.size;
        // from the last corner back to the first when it is turned
        int p = turned ? i + 9 : i, t = turned ? k + 6 : k, step = turned ? -3 : 3, over = turned ? -2 : 2;
        corner(to, d, p, uv, t, turned ? c3 : c0, overlay, light, way);
        corner(to + size, d, p + step, uv, t + over, turned ? c2 : c1, overlay, light, way);
        corner(to + 2L * size, d, p + 2 * step, uv, t + 2 * over, turned ? c1 : c2, overlay, light, way);
        corner(to + 3L * size, d, p + 3 * step, uv, t + 3 * over, turned ? c0 : c3, overlay, light, way);
        if (layout.entity < 0) return;
        float u = (uv[k] + uv[k + 2] + uv[k + 4] + uv[k + 6]) / 4, v = (uv[k + 1] + uv[k + 3] + uv[k + 5] + uv[k + 7]) / 4;
        int runs = tangent(d, p, step, uv, t, over, nx, ny, nz);
        for (int c = 0; c < 4; c++, to += size) {
            MemoryUtil.memPutShort(to + layout.entity, entity);
            MemoryUtil.memPutShort(to + layout.entity + 2, block);
            MemoryUtil.memPutShort(to + layout.entity + 4, item);
            MemoryUtil.memPutFloat(to + layout.middle, u);
            MemoryUtil.memPutFloat(to + layout.middle + 4, v);
            MemoryUtil.memPutInt(to + layout.tangent, runs);
        }
    }
    private static void corner(long at, float[] d, int p, float[] uv, int t, int colour, int overlay, int light, int way) {
        MemoryUtil.memPutFloat(at, d[p]);
        MemoryUtil.memPutFloat(at + 4, d[p + 1]);
        MemoryUtil.memPutFloat(at + 8, d[p + 2]);
        MemoryUtil.memPutInt(at + 12, colour & 0xFF00FF00 | (colour & 0xFF) << 16 | colour >> 16 & 0xFF);
        MemoryUtil.memPutFloat(at + 16, uv[t]);
        MemoryUtil.memPutFloat(at + 20, uv[t + 1]);
        MemoryUtil.memPutInt(at + 24, overlay);
        MemoryUtil.memPutInt(at + 28, light);
        MemoryUtil.memPutInt(at + 32, way);
    }
    /** The way u runs over the face, from its first three corners, and whether v runs to its right or its left. */
    private static int tangent(float[] d, int p, int step, float[] uv, int t, int over, float nx, float ny, float nz) {
        int q = p + step, r = q + step;
        float ax = d[q] - d[p], ay = d[q + 1] - d[p + 1], az = d[q + 2] - d[p + 2], bx = d[r] - d[p], by = d[r + 1] - d[p + 1], bz = d[r + 2] - d[p + 2];
        float au = uv[t + over] - uv[t], av = uv[t + over + 1] - uv[t + 1], bu = uv[t + 2 * over] - uv[t], bv = uv[t + 2 * over + 1] - uv[t + 1];
        float sign = au * bv - bu * av < 0 ? -1 : 1;
        float x = sign * (bv * ax - av * bx), y = sign * (bv * ay - av * by), z = sign * (bv * az - av * bz), l = x * x + y * y + z * z;
        if (l == 0) return -1;
        l = (float) (1 / Math.sqrt(l));
        x *= l;
        y *= l;
        z *= l;
        float side = sign * ((au * bx - bu * ax) * (y * nz - z * ny) + (au * by - bu * ay) * (z * nx - x * nz) + (au * bz - bu * az) * (x * ny - y * nx));
        return part(x) | part(y) << 8 | part(z) << 16 | (side < 0 ? 0x81 : 0x7F) << 24;
    }
    /** From -1 to 1 in a byte. */
    private static int part(float way) { return (int) (way > 1 ? 127 : way < -1 ? -127 : way * 127) & 0xFF; }
}
