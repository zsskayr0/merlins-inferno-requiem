package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernGale;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What one Hyde leaves drawn in the world: the furrows of its claws, the cracks under its paws and, where it tears the air, thin
 * lines in that. All of them flat pieces in one particle, which stays for as long as there is anything of it to see. Times are in
 * ticks by its own {@link #now clock}.
 */
final class HydeMarks extends Particle {
    static final double FURROW = 52;
    private static final double GLOWS = 10, TIP = 3, UNSEEN = HydeCharge.FAR * HydeCharge.FAR;
    /** Two points of a furrow no nearer than this, and no farther than that, or they are of two; and no higher a step in one. */
    private static final double STEP = .4, LEAP = 7, RISE = .3;
    private static final float[] HAZE = {.87F, .915F, .955F};

    private record Point(Vec3 at, double t, float[] colour, float heat, int light) {}
    private record Furrow(double wide, Deque<Point> points) {}
    private record Crack(List<Vec3> points, double t, double life, double wide, float[] colour, float heat, int light) {}
    private record Line(Vec3 at, Vec3 speed, Vec3 way, double wide, double t, double life, float much, int light) {}
    private record Past(Vec3 at, double t, float strong) {}

    private final List<Furrow> furrows = new ArrayList<>();
    private final Furrow[] open = new Furrow[12];
    private final List<Crack> cracks = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();
    private final List<Deque<Past>> tips = List.of(new ArrayDeque<>(), new ArrayDeque<>());
    private final TextureAtlasSprite white;
    private int idle;
    private VertexConsumer buffer;
    private Vec3 eye;

    HydeMarks(ClientLevel level, Vec3 at) {
        super(level, at.x, at.y, at.z);
        hasPhysics = false;
        white = ((TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES)).getSprite(CoatPaint.at("white"));
    }

    int age() { return age; }
    double now(float partial) { return age + partial; }
    private int light(Vec3 at) { return LevelRenderer.getLightColor(level, BlockPos.containing(at.x, at.y + .5, at.z)); }

    // ---- what is told to it

    /** One of its twelve claws is in the ground there. */
    void claw(int claw, Vec3 at, double wide, float[] colour, float heat, float partial) {
        Furrow furrow = open[claw];
        Point last = furrow == null ? null : furrow.points.peekLast();
        double far = last == null ? 0 : last.at.distanceTo(at);
        if (last != null && far < STEP) return;
        if (last == null || far > LEAP || Math.abs(last.at.y - at.y) > RISE) furrows.add(open[claw] = furrow = new Furrow(wide, new ArrayDeque<>()));
        furrow.points.addLast(new Point(at, now(partial), colour, heat, light(at)));
    }
    /** That one is out of it. */
    void lift(int claw) { open[claw] = null; }
    void lift() { java.util.Arrays.fill(open, null); }

    void crack(List<Vec3> points, double life, double wide, float[] colour, float heat) {
        if (points.size() > 1) cracks.add(new Crack(points, age, life, wide, colour, heat, light(points.getFirst())));
    }
    /** Air torn off it: a line that goes on at that many blocks a second and reaches out {@code way} from there. */
    void air(Vec3 at, Vec3 speed, Vec3 way, double wide, double seconds, float much) {
        lines.add(new Line(at, speed.scale(.05), way, wide, age, seconds * 20, much, light(at)));
    }
    /** Where one of its hands is, 0 or 1, as this frame has it, and how hard that presses the air. */
    void tip(int hand, Vec3 at, float strong, float partial) {
        Deque<Past> past = tips.get(hand);
        if (!past.isEmpty() && past.getFirst().at.distanceToSqr(at) > 100) past.clear();
        past.addFirst(new Past(at, now(partial), strong));
    }

    @Override public void tick() {
        age++;
        for (Furrow f : furrows) while (!f.points.isEmpty() && age - f.points.getFirst().t > FURROW) f.points.removeFirst();
        furrows.removeIf(f -> f.points.isEmpty());
        for (int i = 0; i < open.length; i++) if (open[i] != null && open[i].points.isEmpty()) open[i] = null;
        cracks.removeIf(c -> age - c.t > c.life);
        lines.removeIf(l -> age - l.t > l.life);
        for (Deque<Past> past : tips) while (!past.isEmpty() && age - past.getLast().t > TIP) past.removeLast();
        idle = furrows.isEmpty() && cracks.isEmpty() && lines.isEmpty() && tips.stream().allMatch(Deque::isEmpty) ? idle + 1 : 0;
        if (idle > 40) remove();
    }

    // ---- as it is drawn

    @Override public ParticleRenderType getRenderType() { return WyvernGale.SHEET; }
    @Override public AABB getRenderBoundingBox(float partial) { return AABB.INFINITE; }
    @Override public void render(VertexConsumer buffer, Camera camera, float partial) {
        this.buffer = buffer;
        eye = camera.getPosition();
        double now = now(partial);
        for (Furrow f : furrows) {
            Point a = null;
            for (Point b : f.points) {
                if (a != null && a.at.distanceToSqr(eye) < UNSEEN) {
                    flat(a.at, b.at, f.wide, f.wide, b.colour, .85 * HydeCloud.smooth((FURROW - now + a.t) / 20), b.light);
                    double hot = b.heat * HydeCloud.smooth(1 - (now - b.t) / GLOWS);
                    flat(a.at, b.at, f.wide * .6, f.wide * .6, new float[]{1, (float) (.3 + .25 * hot), .16F}, hot, LightTexture.FULL_BRIGHT);
                }
                a = b;
            }
        }
        for (Crack c : cracks) if (c.points.getFirst().distanceToSqr(eye) < UNSEEN) crack(c, now - c.t);
        for (Line l : lines) {
            double t = now - l.t, u = t / l.life, much = l.much * HydeCloud.smooth(u * 6) * (1 - HydeCloud.smooth((u - .4) / .6));
            if (u > 1) continue;
            Vec3 at = l.at.add(l.speed.scale(t)), half = at.add(l.way.scale(.4)), end = at.add(l.way);
            ribbon(at, half, .004, l.wide, much, much, l.light);
            ribbon(half, end, l.wide, .004, much, 0, l.light);
        }
        for (Deque<Past> past : tips) {
            Past a = null;
            for (Past b : past) {
                if (a != null) {
                    double p = Mth.clamp(1 - (now - a.t) / TIP, 0, 1), q = Mth.clamp(1 - (now - b.t) / TIP, 0, 1);
                    ribbon(a.at, b.at, .032 * (.3 + .7 * p), .032 * (.3 + .7 * q), .6 * p * a.strong, .6 * q * b.strong, light(b.at));
                }
                a = b;
            }
        }
    }
    private void crack(Crack c, double t) {
        double u = t / c.life, run = HydeCloud.smooth(t / 1.8) * (c.points.size() - 1);
        int n = c.points.size();
        for (int i = 1; i < n && run > i - 1; i++) {
            double from = c.wide * (1 - (i - 1) / (double) n), to = c.wide * (1 - i / (double) n);
            Vec3 a = c.points.get(i - 1), b = a.lerp(c.points.get(i), Math.min(1, run - i + 1));
            flat(a, b, from, to, c.colour, .85 * HydeCloud.smooth((1 - u) * 2.5), c.light);
            flat(a, b, from * .5, to * .5, new float[]{1, .42F, .2F}, c.heat * (1 - u / .3), LightTexture.FULL_BRIGHT);
        }
    }

    /** On the ground, and a little nearer the eye than that; as wide as told on either side. */
    private void flat(Vec3 a, Vec3 b, double from, double to, float[] colour, double much, int light) {
        Vec3 side = new Vec3(b.z - a.z, 0, a.x - b.x);
        if (much <= .02 || side.lengthSqr() < 1e-8) return;
        side = side.normalize();
        piece(near(a.subtract(side.scale(from))), near(a.add(side.scale(from))), near(b.add(side.scale(to))), near(b.subtract(side.scale(to))), colour, much, much, light);
    }
    private Vec3 near(Vec3 at) { return at.add(0, .012, 0).lerp(eye, .004); }
    /** In the air, turned to the eye; thinner right before that. */
    private void ribbon(Vec3 a, Vec3 b, double from, double to, double much, double last, int light) {
        double near = HydeCloud.smooth((a.distanceTo(eye) - 1.5) / 2.5);
        Vec3 side = b.subtract(a).cross(a.subtract(eye));
        if (near <= .02 || Math.max(much, last) <= .02 || side.lengthSqr() < 1e-8) return;
        side = side.normalize().scale(near);
        piece(a.subtract(side.scale(from)), a.add(side.scale(from)), b.add(side.scale(to)), b.subtract(side.scale(to)), HAZE, much, last, light);
    }
    /** Its corners always go round against the clock as the eye has them. */
    private void piece(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] colour, double much, double last, int light) {
        boolean front = b.subtract(a).cross(c.subtract(a)).dot(a.subtract(eye)) < 0;
        corner(a, colour, much, light);
        corner(front ? b : d, colour, front ? much : last, light);
        corner(c, colour, last, light);
        corner(front ? d : b, colour, front ? last : much, light);
    }
    private void corner(Vec3 p, float[] c, double much, int light) {
        buffer.addVertex((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z)).setUv(white.getU(.5F), white.getV(.5F))
                .setColor(Math.min(1, c[0]), Math.min(1, c[1]), Math.min(1, c[2]), (float) Math.min(1, much)).setLight(light);
    }
}
