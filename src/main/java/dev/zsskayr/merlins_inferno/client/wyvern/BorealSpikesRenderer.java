package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.client.FarShadow;
import dev.zsskayr.merlins_inferno.entity.wyvern.BorealSpikes;
import dev.zsskayr.merlins_inferno.entity.wyvern.IceGrowth;
import dev.zsskayr.merlins_inferno.entity.wyvern.IceSpike;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws a Boreal's spikes out of the game's own snow, packed ice and blue ice, and its own cracks over them, so that whatever a texture pack
 * makes of those is what they are made of.
 */
public final class BorealSpikesRenderer extends EntityRenderer<BorealSpikes> {
    /** How many of the game's cracks they get, of its ten: with all of them there is no ice left to see. */
    private static final int CRACKS = 7;
    /** The eye may be this far, in blocks, from where the view begins. */
    private static final double BOBS = .3;

    private final Map<BorealSpikes, Work> carved = new WeakHashMap<>();
    private final FacePen pen = new FacePen();
    private final float[] corners = new float[12], uv = new float[8];
    private final float[][] normals = new float[6][3];
    private final TextureAtlasSprite[] sprites = new TextureAtlasSprite[IceCarving.MADE.length];

    public BorealSpikesRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(BorealSpikes ice) { return TextureAtlas.LOCATION_BLOCKS; }

    @Override public void render(BorealSpikes ice, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (ice.ice() == null) return;
        Work work = carved.computeIfAbsent(ice, one -> new Work(one.ice(), new IceAround(one.level(), one.blockPosition(), one.getBoundingBoxForCulling())));
        work.on(ice.grows(), ice.ended());
        IceCarving all = work.all;
        if (all == null) return;
        var atlas = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
        for (int i = 0; i < sprites.length; i++) sprites[i] = atlas.apply(ResourceLocation.withDefaultNamespace("block/" + IceCarving.MADE[i]));
        Matrix4f view = pose.last().pose();
        Vector3f v = new Vector3f();
        for (int f = 0; f < 6; f++) {
            int a = IceCarving.AXIS[f], s = IceCarving.SIGN[f];
            pose.last().transformNormal(a == 0 ? s : 0, a == 1 ? s : 0, a == 2 ? s : 0, v);
            normals[f][0] = v.x;
            normals[f][1] = v.y;
            normals[f][2] = v.z;
        }
        boolean shadow = FarShadow.drawing();
        // the eye, from where they stand; the light of a shader's shadow looks from elsewhere, and is given all of them
        Vec3 eye = shadow ? null : entityRenderDispatcher.camera.getPosition().subtract(ice.position());
        double grown = ice.grown(partial), falling = ice.falling(partial), cracked = shadow ? 0 : ice.cracked(partial);
        pen.on(buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)));
        for (IceCarving.Piece piece : all.pieces) shown(piece, grown, falling, (mesh, x, y, z) -> lay(mesh, x, y, z, eye, view, lit(ice, piece.spike, grown)));
        pen.lift();
        if (cracked <= 0) return;
        for (IceCarving.Piece piece : all.pieces) {
            int stage = stage(piece.spike, cracked);
            if (stage < 0) continue;
            VertexConsumer cracks = buffers.getBuffer(ModelBakery.DESTROY_TYPES.get(stage));
            shown(piece, grown, falling, (mesh, x, y, z) -> crack(mesh, x, y, z, eye, view, cracks));
        }
    }
    /** Which of the game's cracks this one has, or -1: each comes to them a little before or after the others. */
    static int stage(IceSpike spike, double cracked) {
        double own = new IceGrowth.Random(spike.seed + 5).next();
        return (int) Math.floor(Math.clamp(cracked * 1.25 - own * .25, 0, 1) * CRACKS) - 1;
    }

    /** One of them being worked out, aside: a part at a time, as it turns out how far it grows. */
    private static final class Work {
        private final IceGrowth ice;
        private final IceCarving.Around around;
        private volatile IceCarving all;
        private volatile double grows;
        private CompletableFuture<Void> going;
        Work(IceGrowth ice, IceCarving.Around around) {
            this.ice = ice;
            this.around = around;
        }
        void on(double grows, boolean ended) {
            this.grows = grows;
            if (going != null && (!going.isDone() || going.isCompletedExceptionally()) || all != null && !all.lacks(grows, ended)) return;
            going = CompletableFuture.runAsync(() -> {
                if (all == null) all = new IceCarving(ice, around);
                all.grow(() -> this.grows);
                if (ended) all.end(grows);
            }, Util.backgroundExecutor());
        }
    }

    private interface Drawn { void at(IceCarving.Mesh mesh, double x, double y, double z); }
    /** What there is of one of them at this moment, and how far from its place. */
    private static void shown(IceCarving.Piece piece, double grown, double falling, Drawn to) {
        IceSpike spike = piece.spike;
        double up = spike.grown(grown), fall = falling - spike.gone;
        if (up <= 0) return;
        double[] off = spike.down(up);
        if (fall > 0 && piece.lumps != null) {
            for (IceCarving.Lump lump : piece.lumps) {
                double down = lump.fallen(fall), t = Math.max(0, fall - lump.waits());
                if (down >= 0) to.at(lump.mesh(), off[0] + lump.goX() * t, off[1] - down, off[2] + lump.goZ() * t);
            }
            return;
        }
        // one that comes down alone shows what the others covered of it
        IceCarving.Mesh mesh = grown >= 1 && falling < 0 && piece.stood != null ? piece.stood : piece.at(IceCarving.Piece.stage(up));
        if (mesh != null) to.at(mesh, off[0], off[1], off[2]);
    }
    /** The light at the middle of what of it is out. */
    private static int lit(BorealSpikes ice, IceSpike spike, double grown) {
        double up = spike.grown(grown);
        double[] middle = spike.along(1 - up * .6), off = spike.down(up);
        return LevelRenderer.getLightColor(ice.level(), BlockPos.containing(ice.getX() + spike.at[0] + middle[0] + off[0] + spike.out[0], ice.getY() + spike.at[1] + middle[1] + off[1] + spike.out[1],
                ice.getZ() + spike.at[2] + middle[2] + off[2] + spike.out[2]));
    }
    /** Whether a face looks towards the eye. */
    private static boolean seen(IceCarving.Mesh mesh, int q, double x, double y, double z, Vec3 eye) {
        if (eye == null) return true;
        int f = mesh.way[q], a = IceCarving.AXIS[f];
        double from = a == 0 ? eye.x - x : a == 1 ? eye.y - y : eye.z - z;
        return (from - mesh.points[q * 12 + a]) * IceCarving.SIGN[f] > -BOBS;
    }
    private void lay(IceCarving.Mesh mesh, double x, double y, double z, Vec3 eye, Matrix4f view, int light) {
        for (int q = 0; q < mesh.faces; q++) {
            if (!seen(mesh, q, x, y, z, eye)) continue;
            place(mesh, q, (float) x, (float) y, (float) z, view);
            TextureAtlasSprite sprite = sprites[mesh.made[q]];
            for (int c = 0; c < 8; c += 2) {
                uv[c] = sprite.getU(mesh.uvs[q * 8 + c]);
                uv[c + 1] = sprite.getV(mesh.uvs[q * 8 + c + 1]);
            }
            float[] n = normals[mesh.way[q]];
            pen.face(corners, 0, uv, 0, false, mesh.colour[q], OverlayTexture.NO_OVERLAY, light, n[0], n[1], n[2]);
        }
    }
    private void crack(IceCarving.Mesh mesh, double x, double y, double z, Vec3 eye, Matrix4f view, VertexConsumer to) {
        for (int q = 0; q < mesh.faces; q++) {
            if (!seen(mesh, q, x, y, z, eye)) continue;
            place(mesh, q, (float) x, (float) y, (float) z, view);
            float[] n = normals[mesh.way[q]];
            for (int c = 0; c < 4; c++)
                to.addVertex(corners[c * 3], corners[c * 3 + 1], corners[c * 3 + 2], -1, mesh.uvs[q * 8 + c * 2], mesh.uvs[q * 8 + c * 2 + 1], OverlayTexture.NO_OVERLAY, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, n[0], n[1], n[2]);
        }
    }
    private void place(IceCarving.Mesh mesh, int q, float x, float y, float z, Matrix4f m) {
        float[] p = mesh.points;
        for (int i = 0; i < 12; i += 3) {
            float a = p[q * 12 + i] + x, b = p[q * 12 + i + 1] + y, c = p[q * 12 + i + 2] + z;
            corners[i] = m.m00() * a + m.m10() * b + m.m20() * c + m.m30();
            corners[i + 1] = m.m01() * a + m.m11() * b + m.m21() * c + m.m31();
            corners[i + 2] = m.m02() * a + m.m12() * b + m.m22() * c + m.m32();
        }
    }
}
