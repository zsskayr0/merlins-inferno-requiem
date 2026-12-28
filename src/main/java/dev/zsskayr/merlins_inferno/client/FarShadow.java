package dev.zsskayr.merlins_inferno.client;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.io.InputStreamReader;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * A shader pack draws every creature once more for its shadow. Far from the eye only the faces that make the outline of that shadow are drawn: which
 * those are was worked out for each body beforehand, by merlins_inferno_docs/docs/mount_shadows/v01/source/pick_all.py. The creature itself keeps them all.
 */
public final class FarShadow {
    /** How much of a shadow is drawn: all of it, from {@value #FINE_FROM} blocks away on the fine one, from {@value #SIMPLE_FROM} the simple one. */
    public static final int WHOLE = 0, FINE = 1, SIMPLE = 2;
    static final double FINE_FROM = 24, SIMPLE_FROM = 48;

    private static final class Iris {
        /** Whether Iris is drawing shadows, or null without it. */
        private static final MethodHandle SHADOWS = find();
        private static MethodHandle find() {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
                return lookup.findVirtual(api, "isRenderingShadowPass", MethodType.methodType(boolean.class)).bindTo(iris);
            } catch (ClassNotFoundException e) {
                return null;
            } catch (Throwable e) {
                LogUtils.getLogger().warn("Cannot ask Iris whether it draws shadows: they are drawn whole", e);
                return null;
            }
        }
    }
    private record Faces(int faces, int simple, int fine, int[] order) {}
    private record Lists(int faces, int[] simple, int[] fine) {}
    private static final Map<String, Optional<Lists>> ALL = new ConcurrentHashMap<>();
    private FarShadow() {}

    /** Whether a shader pack's shadows are what is being drawn. */
    public static boolean drawing() {
        if (Iris.SHADOWS == null) return false;
        try {
            return (boolean) Iris.SHADOWS.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }
    /** How much is to be drawn of this creature now: {@link #WHOLE} whenever it is not its shadow that is drawn. */
    public static int of(Entity creature, float partial) {
        if (!drawing()) return WHOLE;
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return at(eye.distanceToSqr(creature.getPosition(partial)));
    }
    static int at(double squared) { return squared < FINE_FROM * FINE_FROM ? WHOLE : squared < SIMPLE_FROM * SIMPLE_FROM ? FINE : SIMPLE; }

    /** The faces to draw of a body that has so many, in their own order; null for all of them, as of a body that is not the one they were chosen for. */
    public static int[] faces(String body, int count, int much) {
        if (much == WHOLE) return null;
        Lists lists = ALL.computeIfAbsent(body, FarShadow::read).orElse(null);
        return lists == null || lists.faces != count ? null : much == FINE ? lists.fine : lists.simple;
    }
    private static Optional<Lists> read(String body) {
        try (var in = FarShadow.class.getResourceAsStream("/assets/merlins_inferno/shadows/" + body + ".json")) {
            if (in == null) return Optional.empty();
            Faces f = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Faces.class);
            return Optional.of(new Lists(f.faces, first(f.order, f.simple), first(f.order, f.fine)));
        } catch (java.io.IOException | RuntimeException e) {
            LogUtils.getLogger().error("The far shadow of the {} cannot be read: it is drawn whole", body, e);
            return Optional.empty();
        }
    }
    private static int[] first(int[] order, int many) {
        int[] out = Arrays.copyOf(order, many);
        Arrays.sort(out);
        return out;
    }
}
