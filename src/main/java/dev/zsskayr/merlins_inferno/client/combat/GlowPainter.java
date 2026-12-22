package dev.zsskayr.merlins_inferno.client.combat;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Soft light: bands, discs and rings that add to what is behind them, are seen from both sides and never hide one
 * another, so a bright core can sit inside wider and fainter layers and read as glow instead of as solid shapes.
 * <p>
 * Points are given in any one space (the world, or an entity's own); {@code origin} is the point of that space the pose
 * matrix draws at its centre and {@code eye} is where the camera is in it, which is what the shapes turn to face.
 */
public final class GlowPainter {
    /** Angelic light: white, a blue that is almost white, sky and a deeper blue kept for the faint outer layers. */
    public static final float[] WHITE = {1, 1, 1}, PALE = {.84f, .93f, 1}, SKY = {.6f, .8f, 1}, AZURE = {.34f, .58f, 1};

    /** Additive, unlit, double-sided light that writes colour only and is hidden by blocks in front of it. */
    private static final class Soft extends RenderType {
        static final RenderType TYPE = RenderType.create("merlins_inferno_soft_light", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 8192, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                        .setWriteMaskState(COLOR_WRITE)
                        .setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setOutputState(WEATHER_TARGET)
                        .createCompositeState(false));

        private Soft(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort,
                     Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }

    public static RenderType type() {
        return Soft.TYPE;
    }

    private final Matrix4f pose;
    private final VertexConsumer out;
    private final Vec3 origin, eye;

    public GlowPainter(Matrix4f pose, VertexConsumer out, Vec3 origin, Vec3 eye) {
        this.pose = pose;
        this.out = out;
        this.origin = origin;
        this.eye = eye;
    }

    private void vertex(Vec3 p, float[] c, float alpha) {
        this.out.addVertex(this.pose, (float) (p.x - this.origin.x), (float) (p.y - this.origin.y), (float) (p.z - this.origin.z))
                .setColor(c[0], c[1], c[2], Math.clamp(alpha, 0, 1));
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] ca, float aa, float[] cb, float ab) {
        vertex(a, ca, aa);
        vertex(b, ca, aa);
        vertex(c, cb, ab);
        vertex(d, cb, ab);
    }

    /** A band from a to b, turned to face the camera, {@code widthA} wide at a and {@code widthB} at b. */
    public void ribbon(Vec3 a, Vec3 b, float widthA, float widthB, float[] ca, float aa, float[] cb, float ab) {
        Vec3 side = b.subtract(a).cross(a.add(b).scale(.5).subtract(this.eye));
        if (side.lengthSqr() < 1e-10) return;
        side = side.normalize();
        Vec3 sa = side.scale(widthA / 2), sb = side.scale(widthB / 2);
        quad(a.subtract(sa), a.add(sa), b.add(sb), b.subtract(sb), ca, aa, cb, ab);
    }

    public void ribbon(Vec3 a, Vec3 b, float width, float[] c, float aa, float ab) {
        ribbon(a, b, width, width, c, aa, c, ab);
    }

    /**
     * A band with soft edges: bright along its middle and fading to nothing at {@code width}, which is what gives a
     * shaft of light a round body instead of a flat strip.
     */
    public void beam(Vec3 a, Vec3 b, float widthA, float widthB, float[] c, float aa, float ab) {
        Vec3 side = b.subtract(a).cross(a.add(b).scale(.5).subtract(this.eye));
        if (side.lengthSqr() < 1e-10) return;
        side = side.normalize();
        Vec3 sa = side.scale(widthA / 2), sb = side.scale(widthB / 2);
        // The middle line carries the light; quad() gives one alpha to each end pair, so the halves are laid by hand.
        vertex(a.subtract(sa), c, 0);
        vertex(a, c, aa);
        vertex(b, c, ab);
        vertex(b.subtract(sb), c, 0);
        vertex(a.add(sa), c, 0);
        vertex(a, c, aa);
        vertex(b, c, ab);
        vertex(b.add(sb), c, 0);
    }

    /** A band through the axis, square to the camera-facing one, so the shaft keeps a body seen along its length. */
    public void ribbonAround(Vec3 a, Vec3 b, float width, float[] c, float alpha) {
        Vec3 axis = b.subtract(a);
        Vec3 side = axis.cross(a.add(b).scale(.5).subtract(this.eye));
        if (side.lengthSqr() < 1e-10) return;
        Vec3 normal = side.cross(axis).normalize().scale(width / 2);
        quad(a.subtract(normal), a.add(normal), b.add(normal), b.subtract(normal), c, alpha, c, alpha);
    }

    /** A glow facing the camera: {@code alpha} at its centre, nothing at its rim. */
    public void disk(Vec3 centre, float radius, float[] c, float alpha) {
        if (radius <= 0 || alpha <= 0) return;
        Vec3 view = centre.subtract(this.eye);
        Vec3 u = view.cross(new Vec3(0, 1, 0));
        if (u.lengthSqr() < 1e-8) u = new Vec3(1, 0, 0);
        u = u.normalize();
        Vec3 v = u.cross(view).normalize();
        int segments = 20;
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2 / segments, a1 = (i + 1) * Math.PI * 2 / segments;
            Vec3 p0 = centre.add(u.scale(Math.cos(a0) * radius)).add(v.scale(Math.sin(a0) * radius));
            Vec3 p1 = centre.add(u.scale(Math.cos(a1) * radius)).add(v.scale(Math.sin(a1) * radius));
            vertex(centre, c, alpha);
            vertex(centre, c, alpha);
            vertex(p1, c, 0);
            vertex(p0, c, 0);
        }
    }

    /** A thin band of light around {@code axis}; it fades at both edges. */
    public void ring(Vec3 centre, Vec3 axis, float radius, float width, float[] c, float alpha, float phase) {
        if (alpha <= 0 || radius <= 0) return;
        Vec3 n = axis.normalize();
        Vec3 u = n.cross(Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 v = n.cross(u);
        int segments = 32;
        float r0 = Math.max(0, radius - width / 2), r1 = radius + width / 2;
        for (int i = 0; i < segments; i++) {
            double a0 = phase + i * Math.PI * 2 / segments, a1 = phase + (i + 1) * Math.PI * 2 / segments;
            Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
            Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            Vec3 m0 = centre.add(d0.scale(radius)), m1 = centre.add(d1.scale(radius));
            quad(centre.add(d0.scale(r0)), centre.add(d1.scale(r0)), m1, m0, c, 0, c, alpha);
            quad(m0, m1, centre.add(d1.scale(r1)), centre.add(d0.scale(r1)), c, alpha, c, 0);
        }
    }

    /**
     * A star of light facing the camera: {@code rays} long thin points through {@code centre}, the first leaning
     * {@code turn} radians from upright. Four of them make the cross a bright light throws.
     */
    public void flare(Vec3 centre, float length, float width, int rays, float turn, float[] c, float alpha) {
        if (length <= 0 || alpha <= 0) return;
        Vec3 view = centre.subtract(this.eye);
        Vec3 u = view.cross(new Vec3(0, 1, 0));
        if (u.lengthSqr() < 1e-8) u = new Vec3(1, 0, 0);
        u = u.normalize();
        Vec3 v = u.cross(view).normalize();
        for (int i = 0; i < rays; i++) {
            double a = turn + i * Math.PI / rays;
            Vec3 along = u.scale(Math.sin(a)).add(v.scale(Math.cos(a))), across = u.scale(Math.cos(a)).subtract(v.scale(Math.sin(a))).scale(width / 2);
            Vec3 tipA = centre.add(along.scale(length)), tipB = centre.subtract(along.scale(length));
            quad(centre.subtract(across), centre.add(across), tipA, tipA, c, alpha, c, 0);
            quad(centre.subtract(across), centre.add(across), tipB, tipB, c, alpha, c, 0);
        }
    }
}
