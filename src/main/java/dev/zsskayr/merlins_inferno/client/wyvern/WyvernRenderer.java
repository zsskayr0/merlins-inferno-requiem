package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.client.FarShadow;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Draws a wyvern from the bones its animator worked out: its own mesh, because no keyframe can stretch a wing's skin. */
public final class WyvernRenderer extends EntityRenderer<WyvernEntity> {
    private float[] drawn = new float[0], normals = new float[0];
    private boolean[] turned = new boolean[0];
    /** Each bone in the view, by columns. */
    private float[][] placed = new float[0][];
    private float[] worn = new float[0];
    private boolean mirrored;
    /** The faces that are drawn, the first {@link #many} of these; null for all. */
    private int[] kept;
    private int many;
    /** By face, whether it is one of those, when only what the eye sees is drawn. */
    private boolean[] here = new boolean[0];
    private int[] chosen = new int[0];
    private boolean picked;
    private final FacePen pen = new FacePen();
    /** The colour of each corner of the face at hand. */
    private final int[] tint = new int[4];
    /** Out of the view but this near, in blocks, its wings are still heard and still stir the ground. */
    private static final double HEARD = 96;

    public WyvernRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 1.8F;
    }
    @Override public ResourceLocation getTextureLocation(WyvernEntity mob) { return WyvernPaint.body(mob.coat(), mob.female(), mob.ageDays()); }
    /** The coordinates that go with its texture. */
    private static float[] skin(WyvernEntity mob, WyvernModel model) { return WyvernPaint.aged(mob.ageDays()) ? model.halves() : model.uvs; }

    @Override protected float getShadowRadius(WyvernEntity mob) { return super.getShadowRadius(mob) * mob.getScale() * (1 - mob.gone(1)); }
    @Override public boolean shouldRender(WyvernEntity mob, net.minecraft.client.renderer.culling.Frustum view, double x, double y, double z) {
        if (WyvernUnseen.hidden(mob)) return false;
        boolean seen = super.shouldRender(mob, view, x, y, z);
        if (!seen && mob.distanceToSqr(x, y, z) < HEARD * HEARD) WyvernAnimator.unseen(mob);
        return seen;
    }
    @Override public void render(WyvernEntity mob, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        WyvernAnimator animator = WyvernAnimator.of(mob, partial);
        WyvernModel model = animator.model();
        var player = Minecraft.getInstance().player;
        kept = null;
        picked = false;
        many = model.owner.length;
        if (mob.gone(partial) > 0) {
            float shown = WyvernUnseen.shown(mob, partial);
            boolean pencilled = WyvernUnseen.pencilled(mob);
            if (shown < .02F && !pencilled) return;
            put(animator, pose, mob.getScale() / 16);
            place(model, pose);
            if (pencilled) WyvernUnseen.pencil(getTextureLocation(mob), drawn, skin(mob, model), model.owner.length * 4);
            if (shown < .02F) return;
            int thin = FastColor.ARGB32.color(Math.round(255 * shown), 0xFFFFFF);
            draw(model, skin(mob, model), buffers.getBuffer(RenderType.itemEntityTranslucentCull(getTextureLocation(mob))), thin, light, OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(mob.hurtTime > 0)));
            gear(animator.worn(), buffers, RenderType.itemEntityTranslucentCull(gear(mob)), thin, light);
            return;
        }
        boolean seen = mob.veiled() || !mob.isInvisible(), ghost = !seen && player != null && !mob.isInvisibleTo(player);
        if (seen || ghost) {
            String body = mob.kind().id() + (mob.female() ? "_female" : "_male");
            Matrix4f lens = RenderSystem.getProjectionMatrix();
            boolean shadow = false, flat = lens.m33() == 1 || FarShadow.drawing(); // a page, which has all of it, or the shadow of a shader pack
            if (seen && flat) {
                kept = FarShadow.faces(body, model.owner.length, FarShadow.of(mob, partial));
                shadow = kept != null;
                if (shadow) many = kept.length;
            }
            put(animator, pose, mob.getScale() / 16);
            double off = pose.last().pose().getTranslation(new Vector3f()).length();
            WyvernSeen.Lists lists = seen && !flat && off > WyvernSeen.NEAR * mob.getScale() ? WyvernSeen.of(body, model.owner.length) : null;
            if (lists != null) {
                double pixels = lens.m11() * Minecraft.getInstance().getWindow().getHeight() / 2;
                if (here.length < model.owner.length) {
                    here = new boolean[model.owner.length];
                    chosen = new int[model.owner.length];
                }
                many = WyvernSeen.choose(model, lists, pixels < WyvernSeen.FAR * off, placed, mob.getScale(), here, chosen);
                kept = chosen;
                picked = true;
            }
            place(model, pose);
            int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(mob.hurtTime > 0));
            RenderType type = seen ? RenderType.entityCutoutNoCull(getTextureLocation(mob)) : RenderType.itemEntityTranslucentCull(getTextureLocation(mob));
            draw(model, skin(mob, model), buffers.getBuffer(type), seen ? -1 : 0x26FFFFFF, light, overlay);
            gear(animator.worn(), buffers, seen ? RenderType.entityCutoutNoCull(gear(mob)) : RenderType.itemEntityTranslucentCull(gear(mob)), seen ? -1 : 0x26FFFFFF, light);
            // what shines on it lies on its skin, and adds nothing to a shadow
            if (shadow) holds(mob, animator, pose, buffers, light);
            else if (seen) {
                shine(model, model.uvs, buffers, WyvernPaint.glow(mob.coat(), mob.female()), WyvernPaint.shining(mob.coat(), mob.female(), model), animator.glow());
                if (mob.kind().breath.ice()) aurora(model, buffers, mob, partial, animator);
                if (mob.kind().breath.wind()) {
                    charge(model, buffers, mob, partial, animator);
                    if (mob.storm() > 0 && RenderSystem.getProjectionMatrix().m33() != 1) spark(model, buffers.getBuffer(RenderType.lightning()), mob, partial, animator);
                }
                holds(mob, animator, pose, buffers, light);
            }
        }
        super.render(mob, yaw, partial, pose, buffers, light);
    }
    /** What it has between its teeth. */
    private static void holds(WyvernEntity mob, WyvernAnimator animator, PoseStack pose, MultiBufferSource buffers, int light) {
        QuarryRenderer.held(mob, animator, pose, buffers, light);
        if (mob.held().isEmpty()) return;
        Vec3 at = animator.jaws();
        float size = .75F * mob.getScale();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90 - mob.getYRot()));
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(mob.held(), net.minecraft.world.item.ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, mob.level(), mob.getId());
        pose.popPose();
    }

    private static ResourceLocation gear(WyvernEntity mob) {
        return ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "textures/entity/" + mob.kind().id() + "/" + (mob.female() ? "female" : "male") + "_gear.png");
    }
    /** Its saddle and its load, on the bones the body was just put on. Their corners go round as seen from without. */
    private void gear(WyvernGear.Worn on, MultiBufferSource buffers, RenderType type, int colour, int light) {
        if (on == null) return;
        int quads = on.owner.length;
        if (worn.length < quads * 12) worn = new float[quads * 12];
        hang(on, placed, worn);
        pen.on(buffers.getBuffer(type));
        float[] d = worn, uv = on.uvs;
        for (int q = 0; q < quads; q++) {
            int i = q * 12;
            float ax = d[i + 3] - d[i], ay = d[i + 4] - d[i + 1], az = d[i + 5] - d[i + 2], bx = d[i + 9] - d[i], by = d[i + 10] - d[i + 1], bz = d[i + 11] - d[i + 2];
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (l == 0) continue;
            if (mirrored) l = -l;
            pen.face(d, i, uv, q * 8, mirrored, colour, OverlayTexture.NO_OVERLAY, on.lamp[q] ? LightTexture.FULL_BRIGHT : light, nx / l, ny / l, nz / l);
        }
        pen.lift();
    }
    static void hang(WyvernGear.Worn on, float[][] placed, float[] d) {
        float[] a = on.points, b = on.next;
        float s = on.share, r = 1 - s;
        for (int q = 0; q < on.owner.length; q++) {
            float[] m = placed[on.owner[q]], n = placed[on.nextOwner[q]];
            for (int i = q * 12; i < q * 12 + 12; i += 3) for (int c = 0; c < 3; c++)
                d[i + c] = r * (m[c * 4] * a[i] + m[c * 4 + 1] * a[i + 1] + m[c * 4 + 2] * a[i + 2] + m[c * 4 + 3]) + s * (n[c * 4] * b[i] + n[c * 4 + 1] * b[i + 1] + n[c * 4 + 2] * b[i + 2] + n[c * 4 + 3]);
        }
    }

    /** The veins, and while a strike runs through it a second light on them and a gleam over all of it. */
    private void charge(WyvernModel model, MultiBufferSource buffers, WyvernEntity mob, float partial, WyvernAnimator animator) {
        double how = animator.storm(), surge = animator.surge(), size = mob.getScale();
        if (how < .02) return;
        ResourceLocation veins = WyvernPaint.storm(mob.coat(), mob.female(), mob.ageDays());
        Vec3 heart = joint(model, model.bone("chest"));
        float now = mob.tickCount + partial;
        float[] d = drawn, uv = skin(mob, model), n = normals;
        pen.on(buffers.getBuffer(RenderType.eyes(veins)));
        int[] lit = WyvernPaint.stormy(mob.coat(), mob.female(), model);
        for (int q : lit) if (drawn(q)) {
            for (int c = 0; c < 4; c++) {
                int i = q * 12 + c * 3;
                double x = d[i] - heart.x, y = d[i + 1] - heart.y, z = d[i + 2] - heart.z;
                int much = (int) (255 * Math.clamp(WyvernStorm.veins(Math.sqrt(x * x + y * y + z * z), size, now, mob.storm(), how, surge), 0, 1));
                tint[c] = FastColor.ARGB32.color(255, much, much, much);
            }
            pen.face(d, q * 12, uv, q * 8, turned[q], tint[0], tint[1], tint[2], tint[3], OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, n[q * 3], n[q * 3 + 1], n[q * 3 + 2]);
        }
        pen.lift();
        shine(model, uv, buffers, veins, lit, WyvernStorm.again(mob.storm(), how, surge));
        if (surge < .05 || Minecraft.getInstance().options.hideLightningFlash().get()) return;
        int neon = mob.coat().neon();
        double much = surge * .5;
        draw(model, uv, buffers.getBuffer(RenderType.eyes(getTextureLocation(mob))), FastColor.ARGB32.color(255, gleam(neon >> 16, much), gleam(neon >> 8, much), gleam(neon, much)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
    }
    /** Bands of light that wander out over the skin of its wings, at night and in its breath, in the colour of its eyes. */
    private void aurora(WyvernModel model, MultiBufferSource buffers, WyvernEntity mob, float partial, WyvernAnimator animator) {
        double how = animator.aurora();
        if (how < .02) return;
        Vec3 heart = joint(model, model.bone("chest"));
        double unit = 16 / mob.getScale(), now = (mob.tickCount + partial) / 20.0;
        float[] d = drawn, uv = skin(mob, model), n = normals;
        pen.on(buffers.getBuffer(RenderType.eyes(WyvernPaint.storm(mob.coat(), mob.female(), mob.ageDays()))));
        for (int q = 0; q < model.owner.length; q++) {
            if (!model.thin[q] || !drawn(q)) continue;
            for (int c = 0; c < 4; c++) {
                int i = q * 12 + c * 3;
                double x = d[i] - heart.x, y = d[i + 1] - heart.y, z = d[i + 2] - heart.z;
                int much = (int) (255 * Math.clamp(how * (.35 + .65 * (.55 + .45 * Math.sin(Math.sqrt(x * x + y * y + z * z) * unit * .045 - now * 1.5 + model.points[i + 2] * .02))), 0, 1));
                tint[c] = FastColor.ARGB32.color(255, much, much, much);
            }
            pen.face(d, q * 12, uv, q * 8, turned[q], tint[0], tint[1], tint[2], tint[3], OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, n[q * 3], n[q * 3 + 1], n[q * 3 + 2]);
        }
        pen.lift();
    }
    private static int gleam(int part, double much) { return (int) (((part & 255) * .6 + 255 * .4) * much); }

    /** Whether this face is among those that are drawn. */
    private boolean drawn(int q) { return !picked || here[q]; }
    /** Of the whole body only what has something on it that shines. */
    private void shine(WyvernModel model, float[] uv, MultiBufferSource buffers, ResourceLocation texture, int[] lit, double how) {
        int much = (int) Math.round(255 * Math.clamp(how, 0, 1));
        if (much <= 4) return;
        pen.on(buffers.getBuffer(RenderType.eyes(texture)));
        int colour = FastColor.ARGB32.color(255, much, much, much);
        for (int q : lit) if (drawn(q)) draw(q, uv, colour, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pen.lift();
    }

    /** Lightning over its body, in the colour of its eyes. */
    private void spark(WyvernModel model, VertexConsumer buffer, WyvernEntity mob, float partial, WyvernAnimator animator) {
        var anchors = WyvernStorm.anchors(model.adult);
        Vec3[] tips = new Vec3[anchors.tips().length];
        for (int i = 0; i < tips.length; i++) tips[i] = corner(model, anchors.tips()[i]);
        Vec3[][] limbs = new Vec3[anchors.limbs().length][];
        for (int i = 0; i < limbs.length; i++) {
            limbs[i] = new Vec3[anchors.limbs()[i].length];
            for (int k = 0; k < limbs[i].length; k++) limbs[i][k] = joint(model, anchors.limbs()[i][k]);
        }
        WyvernStorm.body(tips, limbs, mob.getId(), mob.tickCount + partial, mob.storm(), animator.storm(), animator.surge(), mob.coat().neon(), mob.getScale(), (a, b, wide, colour) -> ribbon(buffer, a, b, wide, colour));
    }
    private Vec3 joint(WyvernModel model, int bone) {
        float[] m = placed[bone];
        double[] p = model.pivot[bone];
        return new Vec3(m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[3], m[4] * p[0] + m[5] * p[1] + m[6] * p[2] + m[7], m[8] * p[0] + m[9] * p[1] + m[10] * p[2] + m[11]);
    }
    /** Where a corner is, drawn or not. */
    private Vec3 corner(WyvernModel model, int i) {
        float[] m = placed[model.owner[i / 12]], p = model.points;
        return new Vec3(m[0] * p[i] + m[1] * p[i + 1] + m[2] * p[i + 2] + m[3], m[4] * p[i] + m[5] * p[i + 1] + m[6] * p[i + 2] + m[7], m[8] * p[i] + m[9] * p[i + 1] + m[10] * p[i + 2] + m[11]);
    }
    /** A strip turned to the eye, which is where the view begins. */
    private static void ribbon(VertexConsumer buffer, Vec3 a, Vec3 b, double wide, int colour) {
        Vec3 s = b.subtract(a).cross(a).normalize().scale(wide / 2);
        Vec3[] c = {a.subtract(s), a.add(s), b.add(s), b.subtract(s)};
        for (int side = 0; side < 2; side++) for (int i = 0; i < 4; i++) {
            Vec3 v = c[side == 0 ? i : 3 - i];
            buffer.addVertex((float) v.x, (float) v.y, (float) v.z).setColor(colour);
        }
    }

    /** Every bone where the view has it. */
    private void put(WyvernAnimator animator, PoseStack pose, float unit) {
        double[][] bones = animator.bones();
        if (placed.length < bones.length) placed = new float[bones.length][12];
        double[] t = animator.turn();
        Vec3 origin = animator.fromFeet(new double[]{0, 0, 0});
        Matrix4f view = pose.last().pose();
        Vector3f v = new Vector3f();
        for (int b = 0; b < bones.length; b++) {
            double[] m = bones[b];
            // the bone in blocks from the feet, then in the view: four columns
            float[] o = placed[b];
            for (int c = 0; c < 4; c++) {
                double x = m[c] * unit, y = m[4 + c] * unit, z = m[8 + c] * unit;
                float wx = (float) (t[0] * x + t[1] * y + t[2] * z), wy = (float) (t[3] * x + t[4] * y + t[5] * z), wz = (float) (t[6] * x + t[7] * y + t[8] * z);
                if (c == 3) view.transformPosition(v.set(wx + (float) origin.x, wy + (float) origin.y, wz + (float) origin.z));
                else view.transformDirection(v.set(wx, wy, wz));
                o[c] = v.x;
                o[4 + c] = v.y;
                o[8 + c] = v.z;
            }
        }
    }
    /** Every corner that is drawn where the view has it, and the way its face looks. */
    private void place(WyvernModel model, PoseStack pose) {
        int quads = model.owner.length;
        if (drawn.length < quads * 12) {
            drawn = new float[quads * 12];
            normals = new float[quads * 3];
            turned = new boolean[quads];
        }
        float[] p = model.points, d = drawn;
        for (int k = 0; k < many; k++) {
            int q = kept == null ? k : kept[k];
            float[] m = placed[model.owner[q]];
            for (int i = q * 12; i < q * 12 + 12; i += 3) {
                float x = p[i], y = p[i + 1], z = p[i + 2];
                d[i] = m[0] * x + m[1] * y + m[2] * z + m[3];
                d[i + 1] = m[4] * x + m[5] * y + m[6] * z + m[7];
                d[i + 2] = m[8] * x + m[9] * y + m[10] * z + m[11];
            }
        }
        mirrored = pose.last().pose().determinant3x3() < 0;
        face(model, kept, many, d, normals, turned, mirrored, RenderSystem.getProjectionMatrix().m33() == 1);
    }
    /**
     * The way every face looks: out of the body, and the wings' skin at whoever sees it, having two sides. The models give the corners of
     * a face as seen from within, so those that look the other way are drawn from the last corner to the first: shader packs do not take
     * the normal they are given, they work it out again from that order.
     */
    static void face(WyvernModel model, int[] kept, int many, float[] d, float[] normals, boolean[] turned, boolean mirrored, boolean page) {
        for (int k = 0; k < many; k++) {
            int q = kept == null ? k : kept[k];
            int i = q * 12;
            float ax = d[i + 3] - d[i], ay = d[i + 4] - d[i + 1], az = d[i + 5] - d[i + 2], bx = d[i + 9] - d[i], by = d[i + 10] - d[i + 1], bz = d[i + 11] - d[i + 2];
            float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (l == 0) l = 1;
            turned[q] = model.thin[q] ? page ? nz < 0 : nx * d[i] + ny * d[i + 1] + nz * d[i + 2] > 0 : !mirrored;
            if (turned[q]) l = -l;
            normals[q * 3] = nx / l;
            normals[q * 3 + 1] = ny / l;
            normals[q * 3 + 2] = nz / l;
        }
    }
    private void draw(WyvernModel model, float[] uv, VertexConsumer buffer, int colour, int light, int overlay) {
        pen.on(buffer);
        for (int f = 0; f < many; f++) draw(kept == null ? f : kept[f], uv, colour, light, overlay);
        pen.lift();
    }
    private void draw(int q, float[] uv, int colour, int light, int overlay) {
        pen.face(drawn, q * 12, uv, q * 8, turned[q], colour, overlay, light, normals[q * 3], normals[q * 3 + 1], normals[q * 3 + 2]);
    }
}
