package dev.zsskayr.merlins_inferno.client.scene;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernGale;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Take;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;
import dev.zsskayr.merlins_inferno.registry.ModFluids;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What two that swim do to the lava: it is thrown up where a part of them breaks through its surface, and rings go out over it from there
 * and from whatever moves along it. All of one scene, or of one that swims by itself, is a single particle, which stays until the last ring is gone.
 */
public final class LavaWake {
    private static final String[] POINTS = LavaTrail.POINTS;
    private static final double FAR = 64;
    private static final float[] LAVA = {1, .80F, .34F}, LAVA_COOL = {.45F, .10F, .03F}, SOUL = {.60F, .95F, .98F}, SOUL_COOL = {.04F, .17F, .36F};

    private final double[][][] was = new double[2][POINTS.length][];
    private final Ear ear = new Ear();
    private int last = -2;
    private Surface surface;

    /** Goes on to that frame. {@code there}: which of the two are in the world. */
    void tick(ClientLevel level, Duet duet, int frame, boolean[] there) {
        var land = duet.take.land;
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        boolean next = frame == last + 1;
        last = frame;
        for (int w = 0; w < 2; w++) {
            Actor a = duet.who[w];
            Take.Moment s = duet.take.at(w, frame);
            if (!there[w] || eye.distanceToSqr(land.x + s.x(), land.y + s.y(), land.z + s.z()) > FAR * FAR) {
                was[w] = new double[POINTS.length][];
                continue;
            }
            double[][] m = a.model.bones(duet.pose(w, s, frame, null));
            for (int c = 0; c < POINTS.length; c++) {
                if (!a.model.jointed(POINTS[c])) continue;
                int b = a.model.bone(POINTS[c]);
                double[] p = a.model.pivot[b], at = a.toScene(s, Skeleton.at(m[b], p[0], p[1], p[2])), old = was[w][c];
                was[w][c] = at;
                if (old == null || !next) continue;
                double vx = (at[0] - old[0]) * 20, vy = (at[1] - old[1]) * 20, vz = (at[2] - old[2]) * 20, fast = Math.hypot(vx, vz), size = a.k * 16 * LavaTrail.share(c);
                if (old[1] < 0 != at[1] < 0 && Math.abs(vy) > LavaTrail.BREAKS) {
                    surface(level, land.x, land.y, land.z).splash(at[0], at[2], Math.abs(vy), size, vx, vz);
                    Splash heard = ear.hears(frame, vy, size);
                    if (heard != Splash.NONE) level.playLocalSound(land.x + at[0], land.y, land.z + at[2], (heard == Splash.BIG ? ModSounds.KRANDAL_SPLASH_BIG : ModSounds.KRANDAL_SPLASH_SMALL).get(), SoundSource.NEUTRAL,
                            heard == Splash.BIG ? 1.1F : (float) Math.min(.6, .3 + Math.abs(vy) * .03), KrandalAge.voice(a.k * 16) * (.95F + level.random.nextFloat() * .1F), false);
                }
                if (LavaTrail.stirs(c) && frame % 3 == 0 && fast > LavaTrail.STIRS && Math.abs(at[1]) < a.k * 16 * .75) surface(level, land.x, land.y, land.z).wake(at[0], at[2], fast, size);
            }
        }
    }
    enum Splash { NONE, SMALL, BIG }
    /** Which splashes are heard: many parts of the two go through the surface within a few ticks, and one after another they would rattle. */
    static final class Ear {
        /** Fewest ticks between two of a kind. */
        static final int BIG_GAP = 24, SMALL_GAP = 12;
        /** Blocks a second: down for the big one, either way for the small. */
        private static final double FALLS = 3.5, LIFTS = 2;
        private int big = -BIG_GAP, small = -SMALL_GAP;

        /** {@code vy}: up or, below 0, down. The big one is a grown body that falls back in. */
        Splash hears(int frame, double vy, double size) {
            if (vy < -FALLS && size > .8 && frame - big >= BIG_GAP) {
                big = small = frame;
                return Splash.BIG;
            }
            if (Math.abs(vy) < LIFTS || frame - small < SMALL_GAP) return Splash.NONE;
            small = frame;
            return Splash.SMALL;
        }
    }
    private Surface surface(ClientLevel level, double x, double y, double z) {
        // what is on another surface, or on other lava, fades there by itself
        if (surface == null || !surface.isAlive() || surface.lost() || !surface.at(y) || surface.soul != soul(level, x, y, z)) Minecraft.getInstance().particleEngine.add(surface = new Surface(level, x, y, z));
        return surface;
    }

    /** One that swims by itself throws it up there, or stirs it: {@code y} is where its surface is. */
    public void splash(ClientLevel level, double x, double y, double z, double v, double size, double vx, double vz) {
        Surface on = surface(level, x, y, z);
        on.splash(x - on.x(), z - on.z(), v, size, vx, vz);
    }
    public void wake(ClientLevel level, double x, double y, double z, double v, double size) {
        Surface on = surface(level, x, y, z);
        on.wake(x - on.x(), z - on.z(), v, size);
    }
    private static boolean soul(ClientLevel level, double x, double y, double z) { return level.getFluidState(BlockPos.containing(x, y - .2, z)).getFluidType() == ModFluids.SOUL_LAVA_TYPE.get(); }

    /** A ring: how wide it starts and by how much it grows, and how bright it is at first. */
    record Ring(double x, double z, double born, double life, double wide, double grows, double bright, double fades) {
        double radius(double u) { return wide + u * grows; }
        double strong(double u) { return bright * Math.pow(1 - u, fades); }
    }
    private record Drop(double x, double z, double born, double out, double up, double cos, double sin, double from, double vx, double vz, float size, float cool) {}

    /** Puts one piece of a ring down: from there to there, and how strong. */
    interface Piece { void put(double x0, double z0, double x1, double z1, double much); }
    /** A ring in squares of that size that lie with the world's, as many in a row as are alike in one piece. */
    static void pieces(double x, double z, double radius, double bright, double cell, Piece to) {
        double soft = .11 + radius * .13, reach = radius + soft * 1.6;
        int i0 = (int) Math.floor((x - reach) / cell), i1 = (int) Math.floor((x + reach) / cell), j0 = (int) Math.floor((z - reach) / cell), j1 = (int) Math.floor((z + reach) / cell);
        for (int j = j0; j <= j1; j++) {
            int from = i0, level = 0;
            for (int i = i0; i <= i1 + 1; i++) {
                double g = (Math.hypot((i + .5) * cell - x, (j + .5) * cell - z) - radius) / soft;
                // the steps in which lava itself goes from dark to bright
                int now = i > i1 ? 0 : (int) Math.round(Math.min(.75, bright * Math.exp(-g * g)) * 9);
                if (now == level) continue;
                if (level > 0) to.put(from * cell, j * cell, i * cell, (j + 1) * cell, level / 9.0);
                from = i;
                level = now;
            }
        }
    }
    /** How large its squares are: a pixel of the lava close by, more for wide rings and farther off. */
    static double cell(double radius, double far) {
        double cell = 1 / 16.0;
        while (cell < .5 && (radius > cell * 14 || far > cell * 160)) cell *= 2;
        return cell;
    }

    private static final class Surface extends Particle {
        private static final int RINGS = 48, DROPS = 900;
        private static final double FALLS = 7.5;
        private final TextureAtlasSprite white = ((TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES)).getSprite(ResourceLocation.fromNamespaceAndPath("merlins_inferno", "white"));
        private final List<Ring> rings = new ArrayList<>();
        private final List<Drop> drops = new ArrayList<>();
        private final RandomGenerator random = RandomGenerator.getDefault();
        private final float[] hot, cool;
        private final long began;
        final boolean soul;
        private VertexConsumer buffer;
        private Vec3 eye;

        Surface(ClientLevel level, double x, double y, double z) {
            super(level, x, y, z);
            hasPhysics = false;
            began = level.getGameTime();
            soul = soul(level, x, y, z);
            hot = soul ? SOUL : LAVA;
            cool = soul ? SOUL_COOL : LAVA_COOL;
        }
        double x() { return x; }
        double z() { return z; }
        boolean at(double y) { return Math.abs(this.y - y) < .01; }
        /** Whether the game has let go of it. */
        boolean lost() { return level != Minecraft.getInstance().level || level.getGameTime() - began - age > 40; }

        void splash(double x, double z, double v, double size, double vx, double vz) {
            double now = age / 20.0, hard = v * Math.sqrt(size);
            ring(new Ring(x, z, now, 1.9, size * .35, (1 + v * .28) * 1.5, Math.min(.8, .16 + v * size * .09), 1.3));
            double share = switch (Minecraft.getInstance().options.particles().get()) { case ALL -> 1; case DECREASED -> .6; case MINIMAL -> .3; };
            int n = (int) Math.round(Math.min(170, 5 + hard * (size > .5 ? 13 : 7)) * share);
            for (int i = 0; i < n && drops.size() < DROPS; i++) {
                double way = random.nextDouble() * Math.PI * 2;
                drops.add(new Drop(x, z, now, (.25 + .75 * random.nextDouble()) * (.5 + hard * .20), (.35 + .65 * random.nextDouble()) * (1 + hard * .62), Math.cos(way), Math.sin(way),
                        size * .45 * random.nextDouble(), vx * .22, vz * .22, (float) (.05 + .13 * random.nextDouble() * (.4 + size * .9)) / 2, random.nextFloat() * .25F));
            }
        }
        void wake(double x, double z, double v, double size) { ring(new Ring(x, z, age / 20.0, 1.3, size * .5, .9 * Math.sqrt(size + .1), Math.min(.22, v * .05), 1.5)); }
        private void ring(Ring ring) {
            if (rings.size() == RINGS) rings.removeFirst();
            rings.add(ring);
        }

        @Override public void tick() {
            age++;
            double now = age / 20.0;
            rings.removeIf(r -> now - r.born > r.life);
            drops.removeIf(d -> now - d.born > d.up / FALLS + .05);
            if (rings.isEmpty() && drops.isEmpty()) remove();
        }

        @Override public ParticleRenderType getRenderType() { return WyvernGale.SHEET; }
        @Override public AABB getRenderBoundingBox(float partial) { return AABB.INFINITE; }
        @Override public void render(VertexConsumer buffer, Camera camera, float partial) {
            this.buffer = buffer;
            eye = camera.getPosition();
            double now = (age + partial) / 20;
            for (Ring r : rings) {
                double u = (now - r.born) / r.life, far = eye.distanceTo(new Vec3(x + r.x, y, z + r.z));
                if (u < 0 || u >= 1 || far > FAR * 1.5) continue;
                pieces(x + r.x, z + r.z, r.radius(u), r.strong(u), cell(r.radius(u), far), (x0, z0, x1, z1, much) -> flat(x0, z0, x1, z1, Math.min(1, much * 1.5)));
            }
            Vec3 right = new Vec3(camera.getLeftVector()).scale(-1), up = new Vec3(camera.getUpVector());
            for (Drop d : drops) {
                double t = now - d.born, high = d.up * t - FALLS * t * t, out = d.from + d.out * t;
                if (t < 0 || high < -.05) continue;
                float glow = (float) Math.clamp(1.15 - t * .8 - d.cool, 0, 1);
                float[] c = {lerp(glow, 0), lerp(glow, 1), lerp(glow, 2)};
                Vec3 at = new Vec3(x + d.x + d.cos * out + d.vx * t, y + high + .03, z + d.z + d.sin * out + d.vz * t), a = right.scale(d.size), b = up.scale(d.size);
                corner(at.subtract(a).subtract(b), c, 1);
                corner(at.add(a).subtract(b), c, 1);
                corner(at.add(a).add(b), c, 1);
                corner(at.subtract(a).add(b), c, 1);
            }
        }
        private float lerp(float glow, int i) { return cool[i] + (hot[i] - cool[i]) * glow; }
        /** On the lava, and a little nearer the eye than that; it is seen from above only. */
        private void flat(double x0, double z0, double x1, double z1, double much) {
            if (eye.y < y) return;
            corner(near(x0, z0), hot, much);
            corner(near(x0, z1), hot, much);
            corner(near(x1, z1), hot, much);
            corner(near(x1, z0), hot, much);
        }
        private Vec3 near(double x, double z) { return new Vec3(x, y + .012, z).lerp(eye, .004); }
        private void corner(Vec3 p, float[] c, double much) {
            buffer.addVertex((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z)).setUv(white.getU(.5F), white.getV(.5F)).setColor(c[0], c[1], c[2], (float) much).setLight(LightTexture.FULL_BRIGHT);
        }
    }
}
