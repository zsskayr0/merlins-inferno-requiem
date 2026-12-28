package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A Verdant Vine stretched from a hand to its hold: a twisted cord of four sides, and leaves on two planes that cross in it. One
 * sheet repeats every four blocks. It is measured from the hold, so that the leaves stay where they are while the vine is drawn in.
 */
public final class VineStrand {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/verdant_vine_strand.png");
    /** Blocks to a repeat, and the texels of the sheet across: two planes of leaves, then two sides of the cord. */
    static final float REPEAT = 4, SHEET = 40, PLANE = 18, SIDE = 2;
    private static final float LEAVES = PLANE / 32, CORD = 1 / 16F, SAG = .25F;
    private static final int[][] CORNERS = {{1, -1}, {1, 1}, {-1, 1}, {-1, -1}};

    /** Takes the corners four by four; {@code ring} counts from the hand. */
    interface Pen {
        void corner(int ring, Vector3f at, float u, float v, Vector3f normal);
    }

    private VineStrand() {}

    /** Both ends in the world; the pose is that of the level, whose origin is the camera. */
    public static void draw(BlockAndTintGetter level, PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, Vec3 hand, Vec3 hold) {
        int rings = pieces(hand.distanceTo(hold)) + 1;
        int[] light = new int[rings];
        for (int i = 0; i < rings; i++) {
            // the last one would be inside the block that holds it
            light[i] = i > 0 && i == rings - 1 ? light[i - 1] : LevelRenderer.getLightColor(level, BlockPos.containing(hand.lerp(hold, i / (rings - 1.0))));
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        build(hand.subtract(camera), hold.subtract(camera), (ring, at, u, v, normal) -> out.addVertex(pose, at.x, at.y, at.z).setColor(-1)
                .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light[ring]).setNormal(pose, normal.x, normal.y, normal.z));
    }

    static int pieces(double length) {
        return Mth.clamp(Mth.ceil(length * 2), 4, 64);
    }

    static void build(Vec3 hand, Vec3 hold, Pen pen) {
        double length = hand.distanceTo(hold), sag = Math.min(SAG, length / 20);
        int n = pieces(length);
        Vector3f[] at = new Vector3f[n + 1], a = new Vector3f[n + 1], b = new Vector3f[n + 1];
        for (int i = 0; i <= n; i++) at[i] = hand.lerp(hold, i / (double) n).subtract(0, Math.sin(Math.PI * i / n) * sag, 0).toVector3f();
        float[] v = new float[n + 1];
        for (int i = n - 1; i >= 0; i--) v[i] = v[i + 1] - at[i].distance(at[i + 1]) / REPEAT;
        for (int i = 0; i <= n; i++) {
            Vector3f way = new Vector3f(at[Math.min(n, i + 1)]).sub(at[Math.max(0, i - 1)]);
            // turned from upright by the shortest way, so that it does not spin when the swing passes under its hold
            Quaternionf turn = way.lengthSquared() < 1e-8F ? new Quaternionf() : new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way.normalize());
            a[i] = turn.transform(new Vector3f(1, 0, 0));
            b[i] = turn.transform(new Vector3f(0, 0, 1));
        }
        Vector3f up = new Vector3f(0, 1, 0);
        for (int i = 0; i < n; i++) {
            int j = i + 1;
            for (int plane = 0; plane < 2; plane++) {
                Vector3f[] across = plane == 0 ? a : b;
                float u0 = plane * PLANE / SHEET, u1 = (plane + 1) * PLANE / SHEET;
                pen.corner(i, off(at[i], across[i], -LEAVES), u0, v[i], up);
                pen.corner(j, off(at[j], across[j], -LEAVES), u0, v[j], up);
                pen.corner(j, off(at[j], across[j], LEAVES), u1, v[j], up);
                pen.corner(i, off(at[i], across[i], LEAVES), u1, v[i], up);
            }
            for (int side = 0; side < 4; side++) {
                int[] c = CORNERS[side], d = CORNERS[(side + 1) % 4];
                float u0 = (2 * PLANE + side % 2 * SIDE) / SHEET, u1 = u0 + SIDE / SHEET;
                Vector3f normal = new Vector3f(a[i]).mul((c[0] + d[0]) / 2F).add(new Vector3f(b[i]).mul((c[1] + d[1]) / 2F));
                pen.corner(i, edge(at[i], a[i], b[i], c), u0, v[i], normal);
                pen.corner(j, edge(at[j], a[j], b[j], c), u0, v[j], normal);
                pen.corner(j, edge(at[j], a[j], b[j], d), u1, v[j], normal);
                pen.corner(i, edge(at[i], a[i], b[i], d), u1, v[i], normal);
            }
        }
    }

    private static Vector3f off(Vector3f at, Vector3f across, float by) {
        return new Vector3f(across).mul(by).add(at);
    }

    private static Vector3f edge(Vector3f at, Vector3f a, Vector3f b, int[] corner) {
        return new Vector3f(a).mul(corner[0] * CORD).add(new Vector3f(b).mul(corner[1] * CORD)).add(at);
    }
}
