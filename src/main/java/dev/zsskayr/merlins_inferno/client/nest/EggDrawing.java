package dev.zsskayr.merlins_inferno.client.nest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.client.nest.EggLife.Look;
import dev.zsskayr.merlins_inferno.client.nest.EggModel.Piece;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/** Puts an egg on the screen as its life has it: its scales, a colour laid over them, the light in them, and what is about it. */
final class EggDrawing {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int SKIN = 0, TINT = 1, GLOW = 2;

    private EggDrawing() {}

    static void draw(EggLife life, ResourceLocation skin, PoseStack pose, MultiBufferSource buffers, int light) {
        PoseStack.Pose at = pose.last();
        float[] placed = place(life);
        scales(life, placed, SKIN, buffers.getBuffer(life.opening() ? RenderType.entityCutoutNoCull(skin) : RenderType.entityCutout(skin)), at, light);
        scales(life, placed, TINT, buffers.getBuffer(RenderType.entityTranslucent(WHITE)), at, light);
        scales(life, placed, GLOW, buffers.getBuffer(RenderType.eyes(WHITE)), at, LightTexture.FULL_BRIGHT);
        bits(life.bits, false, buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), at, light);
        bits(life.bits, true, buffers.getBuffer(RenderType.eyes(WHITE)), at, LightTexture.FULL_BRIGHT);
    }

    /** Every corner and its normal where they are now, six numbers each. The same for each layer, or one would flicker through another. */
    static float[] place(EggLife life) {
        float[] mesh = life.model().mesh(), out = new float[mesh.length / 8 * 6];
        List<Piece> pieces = life.pieces();
        for (int i = 0; i < pieces.size(); i++) {
            Piece s = pieces.get(i);
            Look w = life.looks()[i];
            if (w.size < .002) continue;
            double[] o = life.placed(s, w, new double[3]), n = life.turned(w, new double[]{1, 0, 0}), u = life.turned(w, new double[]{0, 1, 0}), z = life.turned(w, new double[]{0, 0, 1});
            double k = w.size;
            for (int q : s.faces()) for (int c = q; c < q + 4; c++) for (int r = 0, v = c * 8, to = c * 6; r < 3; r++) {
                out[to + r] = (float) (o[r] + k * (n[r] * mesh[v] + u[r] * mesh[v + 1] + z[r] * mesh[v + 2]));
                out[to + 3 + r] = (float) (n[r] * mesh[v + 5] + u[r] * mesh[v + 6] + z[r] * mesh[v + 7]);
            }
        }
        return out;
    }
    private static void scales(EggLife life, float[] placed, int layer, VertexConsumer to, PoseStack.Pose at, int light) {
        float[] mesh = life.model().mesh();
        for (int i = 0; i < life.looks().length; i++) {
            Look w = life.looks()[i];
            double[] c = layer == TINT ? w.tint : w.glow;
            if (w.size < .002 || layer != SKIN && (c == null || (layer == TINT ? c[3] : c[0] + c[1] + c[2]) < .012)) continue;
            int colour = layer == SKIN ? -1 : FastColor.ARGB32.color(layer == TINT ? part(c[3]) : 255, part(c[0]), part(c[1]), part(c[2]));
            for (int q : life.pieces().get(i).faces()) for (int k = q; k < q + 4; k++) {
                int p = k * 6;
                to.addVertex(at, placed[p], placed[p + 1], placed[p + 2]).setColor(colour).setUv(layer == SKIN ? mesh[k * 8 + 3] : .5F, layer == SKIN ? mesh[k * 8 + 4] : .5F)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, placed[p + 3], placed[p + 4], placed[p + 5]);
            }
        }
    }
    private static void bits(Bits bits, boolean mere, VertexConsumer to, PoseStack.Pose at, int light) {
        float[] a = bits.all;
        for (int f = 0; f < bits.length; f += Bits.SIZE) {
            int kind = (int) a[f + 27];
            if (kind == Bits.LIGHT != mere) continue;
            boolean solid = kind == Bits.SOLID;
            for (int i = f; i < f + 24; i += 6) to.addVertex(at, a[i], a[i + 1], a[i + 2]).setColor(a[i + 3], a[i + 4], a[i + 5], 1).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(solid ? light : LightTexture.FULL_BRIGHT).setNormal(at, solid ? a[f + 24] : 0, solid ? a[f + 25] : 1, solid ? a[f + 26] : 0);
        }
    }
    private static int part(double v) { return (int) Math.round(255 * Math.clamp(v, 0, 1)); }
}
