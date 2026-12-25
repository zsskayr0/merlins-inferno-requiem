package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WindPulse;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The wind a wyvern breathes: torn rings of vapour with the ground's own dust in them, what they tear off the ground, and the
 * lightning the rain hangs on them. All of it flat pieces of one white sprite, in the particles' own pass, so that shader
 * packs light it as they do any particle.
 */
public final class WyvernGale {
    /** The sky's colour low down: fair, raining, thundering. */
    private static final float[][] SKY = {{.74F, .83F, .91F}, {.56F, .61F, .66F}, {.31F, .34F, .41F}};
    private static final float[] VAPOUR = {1, .98F, .94F}, EARTH = {.74F, .59F, .37F}, NOWHERE = {.66F, .65F, .63F};
    /** The particle shader drops anything fainter. */
    private static final float FAINTEST = .1F;
    private static final double TAU = Math.PI * 2;
    private static SpriteSet white;

    private WyvernGale() {}

    /** Drawn over the creatures, and hiding nothing behind it. */
    public static final ParticleRenderType SHEET = new ParticleRenderType() {
        @Override public BufferBuilder begin(Tesselator tesselator, TextureManager textures) {
            RenderSystem.depthMask(false);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }
        @Override public String toString() { return "MERLINS_INFERNO_GALE"; }
    };

    /** A spark leaping from one place to another: the server names the first, and the way to the second as its speed. */
    public static ParticleProvider<ColorParticleOption> arcs(SpriteSet sprites) {
        white = sprites;
        return (spark, level, x, y, z, vx, vy, vz) -> new Bolt(level, new Vec3(x, y, z), new Vec3(x + vx, y + vy, z + vz), 5, .13F, .9,
                new Charge(1, Math.round(spark.getRed() * 255) << 16 | Math.round(spark.getGreen() * 255) << 8 | Math.round(spark.getBlue() * 255)));
    }

    /** The rain's charge in it, none, a shower's or a thunderstorm's, and the colour its lightning burns in. */
    public record Charge(int storm, int neon) {
        float[] spark() { return new float[]{(neon >> 16 & 255) / 255F, (neon >> 8 & 255) / 255F, (neon & 255) / 255F}; }
        float[] core() { return mix(spark(), new float[]{1, 1, 1}, .42F); }
    }

    // ---- what it does

    /** One pulse of a gust. */
    static void pulse(ClientLevel level, WindPulse pulse, Charge charge) { add(new Gust(level, pulse, charge)); }

    /** What a wave of it throws off all round: a ring that opens as far as {@code most}, and the dust under it. */
    static void around(ClientLevel level, Vec3 at, double most, Vec3 carried, Charge charge) {
        double first = most * .3, seconds = .45;
        add(new Ring(level, at, new Vec3(0, 1, 0), carried.scale(20), first, (most - first) / (1.1 * seconds), seconds, .7F, charge));
        for (int i = 0; i < 8; i++) {
            double a = TAU * (i + level.random.nextDouble()) / 8;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), by = at.add(out.scale(most * .5));
            Ground under = Ground.under(level, by, 3);
            if (under == null) continue;
            kick(level, under, by, .5, 3, 2, 5, 9, out, 1);
            puff(level, under, by, .6, 1, 1.5, 9, out, .9F);
        }
    }

    /** A single shot, over as soon as it has gone that far. */
    static void shot(ClientLevel level, Vec3 mouth, Vec3 along, double far, boolean struck, Vec3 carried, Charge charge) {
        for (int i = 0; i < 3; i++) add(new Ring(level, mouth.add(along.scale(1.5 + i * 5)), along, carried.scale(10).add(along.scale(16)), .5 + i * .12, 5 - i, .32, .75F - i * .16F, charge).after(i * .7));
        for (double d = 7; d < far; d += 7) add(new Ring(level, mouth.add(along.scale(d - 1)), along, along.scale(7), .6, 4.4, .42, .7F, charge).after(d / Shot.FAST));
        add(new Shot(level, mouth, along, carried.scale(.25), far, struck, charge));
    }

    /** The breath that throws it on: three great rings, each let go a little later, which it flies through. */
    static void thrown(ClientLevel level, Vec3 mouth, Vec3 ahead, Vec3 carried, Charge charge) {
        for (int i = 0; i < 3; i++) {
            double wait = i * 2.2;
            add(new Ring(level, mouth.add(carried.scale(wait)).add(ahead.scale(3.5 + i * 2)), ahead, carried.scale(20 * (.72 - i * .05)), 1.6 - i * .2, 17 - i * 4, .62, 1 - i * .22F, charge).great().after(wait));
        }
        // and the charge bursts out of it to all sides
        Vec3 from = mouth.add(ahead.scale(2));
        Vec3[] across = across(ahead);
        int n = charge.storm == 2 ? 14 : charge.storm * 5;
        for (int i = 0; i < n; i++) {
            double a = TAU * (i + level.random.nextDouble() * .8) / n, far = (charge.storm == 2 ? 7 : 4) * (.7 + level.random.nextDouble() * .8);
            Vec3 way = across[0].scale(Math.cos(a)).add(across[1].scale(Math.sin(a))).add(ahead.scale(.7 - level.random.nextDouble() * 1.2)).normalize();
            add(new Bolt(level, from.add(carried), from.add(carried).add(way.scale(far)), 5, charge.storm == 2 ? .2F : .12F, 1.3, charge).after(i % 3 * .6));
        }
    }
    /** The wall of sound giving way about it. {@code speed} in blocks a second. */
    static void barrier(ClientLevel level, Vec3 at, Vec3 ahead, Vec3 speed, Charge charge) {
        add(new Ring(level, at, ahead, speed.scale(.3), 2.2, 20, .7, 1, charge).great());
    }

    /** A spine of ice, from a wing to what it was thrown at. */
    static void spine(ClientLevel level, Vec3 from, Vec3 to) { if (from.distanceToSqr(to) > 1) add(new Spine(level, from, to, true)); }
    /** Thorns off the joints of a tail, spread over as wide a place as they strike. */
    static void thorns(ClientLevel level, Vec3[] from, Vec3 to, double wide) {
        var random = level.random;
        for (int i = 0; i < 14; i++) {
            double a = TAU * i / 14 + random.nextDouble(), out = wide * Math.sqrt(random.nextDouble()) * .85;
            Vec3 end = to.add(Math.cos(a) * out, (random.nextDouble() - .5) * 1.2, Math.sin(a) * out), start = from[i % from.length];
            if (start.distanceToSqr(end) > 1) add(new Spine(level, start, end, false).after(i % 5 * .35));
        }
    }

    /** Lightning out of the sky into it, wherever it has got to meanwhile. */
    static void strike(ClientLevel level, Supplier<Vec3> on, Charge charge) { add(new Strike(level, on, charge)); }
    /** What a charged bolt leaves in the air behind one of its ends, from where that was a tick ago to where it is. */
    static void trail(ClientLevel level, Vec3 from, Vec3 to, Vec3 out, Charge charge) {
        boolean thunder = charge.storm == 2;
        add(new Bolt(level, from, to, thunder ? 10 : 6, thunder ? .2F : .12F, thunder ? .9 : .6, charge));
        RandomSource random = level.random;
        if (!thunder || random.nextFloat() < .45F) return;
        Vec3 at = from.lerp(to, random.nextDouble()), stray = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
        add(new Bolt(level, at, at.add(out.scale(1.5 + random.nextDouble() * 2.5)).add(stray), 4, .12F, .9, charge));
    }

    /** What its passing low and fast tears up on either side. */
    static void wake(ClientLevel level, Vec3 at, Vec3 ahead, Vec3 aside) {
        RandomSource random = level.random;
        for (int s = -1; s <= 1; s += 2) {
            Vec3 by = at.add(aside.scale(s * (2.5 + random.nextDouble() * 3.5)));
            Ground ground = Ground.under(level, by, 16);
            if (ground == null) continue;
            kick(level, ground, by, .5, 5, 3, 6, 8, ahead.scale(-1), 1);
            puff(level, ground, by, .5, 1, 2, 5, ahead.scale(-1), .9F);
        }
    }

    /**
     * One stroke of its wings near the ground: thin streaks run outward along it, with a little of its dust and loose bits.
     * {@code speed} in blocks a second, {@code size} 1 for a grown one.
     */
    static void stroke(ClientLevel level, Vec3 body, Vec3 speed, double size) {
        Ground below = Ground.under(level, body, 10);
        if (below == null) return;
        double much = (1 - smooth((body.y - below.top - 4) / 6)) * Math.min(1, size);
        if (much <= .2) return; // fainter than that, none of it would show
        RandomSource random = level.random;
        int n = some((int) Math.round(20 * much));
        Vec3 lean = new Vec3(speed.x, 0, speed.z).scale(.2 / 14);
        for (int i = 0; i < n; i++) {
            double a = (i + random.nextDouble()) / n * TAU, out = (1.6 + random.nextDouble() * 1.8) * size;
            Vec3 round = new Vec3(Math.cos(a), 0, Math.sin(a)), from = body.add(round.scale(out)), way = round.add(lean);
            Ground here = Ground.under(level, from, 10);
            if (here == null || way.lengthSqr() < .01) continue;
            way = way.normalize();
            add(new Streak(level, new Vec3(from.x, here.top, from.z), way, here, (float) (.5 * much)).after(random.nextDouble() * 2));
            boolean loose = here.state.is(BlockTags.SAND) || here.state.is(BlockTags.BASE_STONE_OVERWORLD);
            if (!here.wet && random.nextDouble() < (loose ? .9 : .4) * much) puff(level, here, from, .1, 1, 1, 8, way, .2F);
            if (random.nextDouble() < .7 * much) kick(level, here, from, .1, 1, 1, 2.8, 5, way, .75F);
        }
    }

    private static void add(Particle one) { Minecraft.getInstance().particleEngine.add(one); }
    /** As many as the player's particle setting lets through. */
    private static int some(int n) {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> n;
            case DECREASED -> (n + 1) / 2;
            case MINIMAL -> n / 5;
        };
    }

    // ---- the ground

    /** The top of what lies below a place, and the colours it breaks into. */
    public record Ground(BlockPos at, double top, BlockState state, float[] dust, boolean wet) {
        public static Ground under(ClientLevel level, Vec3 from, double depth) {
            BlockPos.MutableBlockPos at = BlockPos.containing(from.x, from.y + .5, from.z).mutable();
            for (int down = 0; down <= depth + 1; down++, at.move(0, -1, 0)) {
                BlockState state = level.getBlockState(at);
                boolean wet = !state.getFluidState().isEmpty();
                var shape = state.getCollisionShape(level, at);
                if (!wet && shape.isEmpty()) continue;
                BlockPos here = at.immutable();
                float[] mean = new float[3];
                for (int i = 0; i < 12; i++) {
                    float[] c = grain(level, here, state, wet, level.random);
                    for (int k = 0; k < 3; k++) mean[k] += c[k] / 12;
                }
                // brought to a dust that shows against what it rose from, and a little of the earth's own in it
                float bright = (mean[0] + mean[1] + mean[2]) / 3, tone = Mth.lerp(.6F, bright, wet ? .85F : .56F) / Math.max(.05F, bright);
                for (int k = 0; k < 3; k++) mean[k] = Math.min(1, mean[k] * tone);
                return new Ground(here, at.getY() + (wet ? .9 : shape.max(net.minecraft.core.Direction.Axis.Y)), state, wet ? mean : mix(mean, EARTH, .22F), wet);
            }
            return null;
        }
    }
    /** The colour of a grain of it: any speck of its own texture. */
    private static float[] grain(ClientLevel level, BlockPos at, BlockState state, boolean wet, RandomSource random) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state);
        int abgr = 0;
        for (int i = 0; i < 6 && abgr >>> 24 < 128; i++) abgr = sprite.getPixelRGBA(0, random.nextInt(sprite.contents().width()), random.nextInt(sprite.contents().height()));
        float[] c = {(abgr & 255) / 255F, (abgr >> 8 & 255) / 255F, (abgr >> 16 & 255) / 255F};
        // a sod breaks into earth, whose speck must not be tinted
        int tint = state.is(BlockTags.DIRT) ? -1 : Minecraft.getInstance().getBlockColors().getColor(state, level, at, 0);
        if (tint != -1) for (int k = 0; k < 3; k++) c[k] *= (tint >> 16 - 8 * k & 255) / 255F;
        return wet ? mix(c, new float[]{.86F, .93F, .97F}, .35F + random.nextFloat() * .5F) : c;
    }

    /** Pieces of the ground thrown out, up and along, in blocks a second; leaves too where a tree stands over it. */
    public static void kick(ClientLevel level, Ground ground, Vec3 at, double around, int n, double out, double up, double along, Vec3 way, float size) {
        RandomSource random = level.random;
        BlockPos crown = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, ground.at).below();
        BlockState above = level.getBlockState(crown);
        boolean leafy = above.is(BlockTags.LEAVES);
        for (int i = some(n); i > 0; i--) {
            boolean leaf = leafy && random.nextFloat() < .75F;
            double a = random.nextDouble() * TAU, k = .4 + random.nextDouble() * .6;
            Vec3 v = new Vec3(Math.cos(a) * out * k + way.x * along * k, up * (.35 + random.nextDouble() * .65), Math.sin(a) * out * k + way.z * along * k);
            Vec3 from = new Vec3(at.x + (random.nextDouble() - .5) * 2 * around, ground.top + .05 + random.nextDouble() * .1, at.z + (random.nextDouble() - .5) * 2 * around);
            float[] c = leaf ? grain(level, crown, above, false, random) : grain(level, ground.at, ground.state, ground.wet, random);
            add(new Bit(level, from, v, c, (leaf ? .16F + random.nextFloat() * .12F : .07F + random.nextFloat() * .12F) * size,
                    leaf ? 22 + random.nextInt(26) : 9 + random.nextInt(11), leaf ? Kind.LEAF : Kind.GRIT));
        }
    }
    /** What a paw at a charge tears out of the ground right under it. */
    public static void hoofs(ClientLevel level, Vec3 at, Vec3 back, float size) {
        Ground ground = Ground.under(level, at, 1);
        if (ground != null) kick(level, ground, at, .12 * size, 3, 1.4, 4, 5, back, .8F * size);
    }
    /** A breath of wind that runs along the ground from there, at first that many blocks a second, and that much paler than its dust. */
    public static void streak(ClientLevel level, Vec3 at, Vec3 way, Ground ground, float much, double fast, double wide, float pale) { add(new Streak(level, at, way, ground, much, fast, wide, pale)); }
    private static void puff(ClientLevel level, Ground ground, Vec3 at, double around, int n, double out, double along, Vec3 way, float size) {
        RandomSource random = level.random;
        for (int i = some(n); i > 0; i--) {
            double a = random.nextDouble() * TAU, k = .4 + random.nextDouble() * .6;
            Vec3 v = new Vec3(Math.cos(a) * out * k + way.x * along * k, .4 + random.nextDouble() * 1.2, Math.sin(a) * out * k + way.z * along * k);
            Vec3 from = new Vec3(at.x + (random.nextDouble() - .5) * 2 * around, ground.top + .1 + random.nextDouble() * .4, at.z + (random.nextDouble() - .5) * 2 * around);
            float shade = .9F + random.nextFloat() * .16F;
            float[] c = {ground.dust[0] * shade, ground.dust[1] * shade, ground.dust[2] * shade};
            add(new Bit(level, from, v, c, size * (.6F + random.nextFloat() * .6F), 10 + random.nextInt(11), Kind.DUST));
        }
    }

    private enum Kind { GRIT, LEAF, DUST }
    /** A speck, a leaf or a breath of dust. */
    private static final class Bit extends TextureSheetParticle {
        private final Kind kind;
        private final float full, turn;
        private Bit(ClientLevel level, Vec3 at, Vec3 speed, float[] c, float size, int life, Kind kind) {
            super(level, at.x, at.y, at.z);
            this.kind = kind;
            pickSprite(white);
            setColor(Math.min(1, c[0]), Math.min(1, c[1]), Math.min(1, c[2]));
            setSize(.05F, .05F);
            xd = speed.x / 20;
            yd = speed.y / 20;
            zd = speed.z / 20;
            full = size / 2;
            quadSize = full;
            lifetime = life;
            turn = random.nextFloat() * 6;
            hasPhysics = kind != Kind.DUST;
            alpha = kind == Kind.DUST ? .15F : 1;
        }
        @Override public ParticleRenderType getRenderType() { return SHEET; }
        @Override public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            float left = 1 - age / (float) lifetime;
            double drag = switch (kind) { case GRIT -> .956; case LEAF -> .878; case DUST -> .852; };
            yd -= switch (kind) { case GRIT -> .042; case LEAF -> .0125; case DUST -> -.001; };
            if (kind == Kind.LEAF) xd += Math.sin(turn + age * .35) * .022;
            move(xd, yd, zd);
            xd *= drag;
            zd *= drag;
            if (kind != Kind.GRIT) yd *= drag;
            if (onGround) {
                xd *= .4;
                zd *= .4;
                if (kind == Kind.GRIT) yd = 0;
            }
            if (kind == Kind.DUST) {
                quadSize += full * .08F;
                alpha = .44F * left;
            } else alpha = Math.min(1, left * 3);
        }
        @Override public void render(VertexConsumer buffer, Camera camera, float partial) { if (alpha > FAINTEST) super.render(buffer, camera, partial); }
    }

    // ---- the waves

    /** Something with a shape of its own, seen from afar whatever the particle settings. */
    private abstract static class Wave extends Particle {
        final Vec3 at;
        final Charge charge;
        final int storm, seed;
        /** Its life and what it still waits, in ticks. */
        double life, wait;
        Ground ground;
        private float[] vapour, shade, dust;
        private Vec3 eye;
        private VertexConsumer buffer;
        private int light;

        Wave(ClientLevel level, Vec3 at, double life, Charge charge) {
            super(level, at.x, at.y, at.z);
            this.at = at;
            this.life = life;
            this.charge = charge;
            storm = charge.storm;
            seed = random.nextInt(1000000);
            hasPhysics = false;
            lifetime = 200;
        }
        Wave after(double ticks) {
            wait = ticks;
            return this;
        }
        @Override public ParticleRenderType getRenderType() { return SHEET; }
        @Override public AABB getRenderBoundingBox(float partial) { return AABB.INFINITE; }
        @Override public void tick() {
            if (age++ >= wait + life) remove();
            else if (age >= wait) going(age - wait);
        }
        /** Once a tick, that far into its life. */
        void going(double t) {}
        /** {@code t} in ticks. */
        abstract void draw(double t);
        @Override public void render(VertexConsumer buffer, Camera camera, float partial) {
            double t = age + partial - wait;
            if (t < 0 || t > life) return;
            this.buffer = buffer;
            eye = camera.getPosition();
            int sky = level.isThundering() ? 2 : level.isRaining() ? 1 : 0;
            dust = ground == null ? NOWHERE : ground.dust;
            vapour = mix(mix(SKY[sky], VAPOUR, sky == 2 ? .2F : .45F), dust, .28F);
            shade = mix(new float[]{.11F, .18F, .31F}, new float[]{dust[0] * .42F, dust[1] * .42F, dust[2] * .42F}, .6F);
            draw(t);
        }

        /** The sky's colour low down, half gone white. */
        float[] haze() { return mix(SKY[level.isThundering() ? 2 : level.isRaining() ? 1 : 0], new float[]{1, 1, 1}, .5F); }
        void lit(Vec3 where) { light = LevelRenderer.getLightColor(level, BlockPos.containing(where)); }

        private void corner(Vec3 p, float[] c, float a) {
            buffer.addVertex((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z)).setUv(u, v).setColor(Math.min(1, c[0]), Math.min(1, c[1]), Math.min(1, c[2]), Math.min(1, a)).setLight(light);
        }
        private float u, v;
        /** A flat piece, turned to whichever side sees it. */
        void piece(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] colour, double much) {
            if (much <= FAINTEST) return;
            var sprite = white.get(0, 1);
            u = sprite.getU(.5F);
            v = sprite.getV(.5F);
            float o = (float) much;
            boolean front = b.subtract(a).cross(c.subtract(a)).dot(a.subtract(eye)) < 0;
            corner(a, colour, o);
            corner(front ? b : d, colour, o);
            corner(c, colour, o);
            corner(front ? d : b, colour, o);
        }
        void ribbon(Vec3 a, Vec3 b, double wide, float[] colour, double much) {
            // thinner right before the eye, or it would fill the view
            double near = a.distanceTo(eye);
            if (near < 2.5) return;
            if (near < 5) wide *= (near - 2.5) / 2.5;
            Vec3 side = b.subtract(a).cross(a.subtract(eye)).normalize().scale(wide / 2);
            piece(a.subtract(side), a.add(side), b.add(side), b.subtract(side), colour, much);
        }

        /** Torn vapour round a circle: a broken lip in front, and rags of light and dark trailing off it. */
        void ring(Vec3 middle, Vec3 way, double r, double a, double t, double thick, boolean flat) {
            Vec3[] across = across(way);
            int n = r > 8 ? 150 : r > 3 ? 100 : r > 1.2 ? 72 : 40, tick = (int) t;
            double lip = (.06 + .038 * r) * thick, deep = (.6 + .55 * r) * thick, low = ground == null ? -1e9 : ground.top;
            for (int i = 0; i < n; i++) {
                double g0 = TAU * i / n, g1 = TAU * (i + 1) / n;
                Vec3 o0 = across[0].scale(Math.cos(g0)).add(across[1].scale(Math.sin(g0))), o1 = across[0].scale(Math.cos(g1)).add(across[1].scale(Math.sin(g1)));
                double y = middle.y + o0.y * r;
                if (!flat && y < low - .3) continue;
                double clump = .5 + .5 * Math.sin(g0 * 3 + seed) * Math.sin(g0 * 7 + seed * 1.7 + t * .45), k = hash(i, seed, tick >> 1), k1 = hash(i, seed, 0);
                float near = flat ? .65F : (float) (smooth(1 - (y - low) / 2.2) * .85);
                float[] c = mix(vapour, dust, near);
                double here = Math.min(1, a) * (.55 + .45 * clump), tail = deep * (.25 + 1.25 * k1 * k1), slim = 1 - .2 * tail / deep, m = 1 - (1 - slim) * .4;
                Vec3 back = way.scale(-1);
                if (k > .16) piece(middle.add(o0.scale(r + lip)), middle.add(o1.scale(r + lip)), middle.add(o1.scale(r - lip * .4)).add(back.scale(lip)), middle.add(o0.scale(r - lip * .4)).add(back.scale(lip)), c, here * (.62 + .33 * k));
                if (hash(i >> 1, seed, 9) < .2) continue;
                boolean dark = hash(i >> 1, seed, 5) < .5;
                Vec3 p0 = middle.add(o0.scale(r)).add(back.scale(lip)), p1 = middle.add(o1.scale(r)).add(back.scale(lip));
                Vec3 q0 = middle.add(o0.scale(r * m)).add(back.scale(tail * .4)), q1 = middle.add(o1.scale(r * m)).add(back.scale(tail * .4));
                Vec3 e0 = middle.add(o0.lerp(o1, .25).scale(r * slim)).add(back.scale(tail)), e1 = middle.add(o0.lerp(o1, .75).scale(r * slim)).add(back.scale(tail));
                piece(p0, p1, q1, q0, dark ? shade : c, here * .57);
                piece(q0, q1, e1, e0, dark ? shade : c, here * .3);
            }
        }
        /** Lightning running round a circle, a new way each tick. */
        void crackle(Vec3 middle, Vec3 way, double r, int n, double t, double a) {
            light = LightTexture.FULL_BRIGHT;
            Vec3[] across = across(way);
            int tick = (int) t;
            for (int j = 0; j < n; j++) {
                double from = TAU * hash(j, seed, tick * 3 + 1), span = (.5 + hash(j, seed, tick * 3 + 2)) * (hash(j, seed, tick * 3 + 3) < .5 ? -1 : 1);
                int own = seed + tick * 31 + j * 7;
                int parts = 5 + (int) Math.ceil(Math.abs(span) * r * 1.3);
                bolt(i -> {
                    double g = from + span * i / parts, out = r * (1 + (hash(i, own, 0) - .5) * (.5 / Math.sqrt(r) + .06));
                    return middle.add(way.scale((hash(i, own, 3) - .5) * .5)).add(across[0].scale(Math.cos(g) * out)).add(across[1].scale(Math.sin(g) * out));
                }, parts, .022 + .009 * Math.sqrt(r), a);
            }
        }
        void bolt(IntFunction<Vec3> way, int parts, double wide, double a) {
            Vec3[] p = new Vec3[parts + 1];
            for (int i = 0; i <= parts; i++) p[i] = way.apply(i);
            float[] spark = charge.spark(), core = charge.core();
            for (int pass = 0; pass < 3; pass++) for (int i = 1; i <= parts; i++) {
                double f = wide * (1 - Math.abs(i / (double) (parts + 1) - .5) * .8);
                ribbon(p[i - 1], p[i], f * (pass == 0 ? 4.2 : pass == 1 ? 2 : .8), pass == 2 ? core : spark, a * (pass == 0 ? .14 : pass == 1 ? .32 : .97));
            }
        }
    }

    private static final class Ring extends Wave {
        private final Vec3 way, speed;
        private final double r, grow, seconds;
        private final float strong;
        private boolean great, flat;
        /** {@code speed} and {@code grow} in blocks a second, its life in seconds. */
        private Ring(ClientLevel level, Vec3 at, Vec3 way, Vec3 speed, double r, double grow, double seconds, float strong, Charge charge) {
            super(level, at, seconds * 20, charge);
            this.way = way;
            this.speed = speed;
            this.r = r;
            this.grow = grow;
            this.seconds = seconds;
            this.strong = strong;
            ground = Ground.under(level, at, 6);
        }
        private Ring great() {
            great = true;
            return this;
        }
        private Ring flat() {
            flat = true;
            return this;
        }
        @Override void draw(double ticks) {
            double t = ticks / 20, slows = great ? .6 : 2.5, wide = r + grow * (1.6 * (t - t * t / 2 / seconds) + .3 * t);
            Vec3 middle = at.add(speed.scale((1 - Math.exp(-slows * t)) / slows));
            double a = strong * 1.15 * (1 - smooth((t / seconds - .35) / .65));
            lit(middle);
            ring(middle, way, wide, a, ticks, great ? 1.25 : 1, flat);
            if (storm > 0 && (great || flat)) crackle(middle, way, wide, great ? storm == 2 ? 16 : 6 : 2 * storm, ticks, Math.min(1, a * 1.6));
        }
    }

    private static final class Gust extends Wave {
        private final WindPulse pulse;
        private boolean met;
        private Gust(ClientLevel level, WindPulse pulse, Charge charge) {
            super(level, pulse.from(), WindPulse.LASTS, charge);
            this.pulse = pulse;
        }
        @Override void going(double t) {
            Vec3 front = pulse.front(t), way = pulse.along();
            double ahead = pulse.ahead(t), r = pulse.wide(ahead);
            ground = Ground.under(level, front, r + 1);
            // a wall in its way ends it there
            if (!met && Math.abs(way.y) < .5 && ahead > 1 && level.getBlockState(BlockPos.containing(front)).isCollisionShapeFullBlock(level, BlockPos.containing(front))) {
                met = true;
                life = Math.min(life, t + 1);
            }
            if (ground == null) return;
            double drop = front.y - ground.top;
            if (drop > r) return;
            double half = Math.sqrt(Math.max(0, r * r - drop * drop));
            Vec3 aside = across(way)[0];
            Vec3 onward = new Vec3(way.x, 0, way.z);
            for (int i = 0; i < 6; i++) {
                Vec3 by = front.add(aside.scale((random.nextDouble() * 2 - 1) * half)).subtract(way.scale(random.nextDouble() * 1.8 - .4));
                Ground under = Ground.under(level, by.add(0, .5, 0), r + 1.5);
                if (under == null) continue;
                kick(level, under, by, .4, 5, 2.5, 8, 11, onward, 1);
                puff(level, under, by, .5, i % 2 + 1, 1.5, 11, onward, .95F);
            }
        }
        @Override void draw(double ticks) {
            double u = ticks / WindPulse.LASTS, ahead = pulse.ahead(ticks), r = pulse.wide(ahead);
            double a = (1 - smooth((u - .55) / .45)) * smooth(u * 12);
            Vec3 front = pulse.front(ticks), way = pulse.along();
            Vec3[] across = across(way);
            lit(front);
            ring(front, way, r, a, ticks, 1.15, false);
            if (ahead > 3) ring(front.subtract(way.scale(1.1 + r * .35)), way, r * .74, a * .55, ticks, .8, false);
            for (int i = 0; i < 30; i++) {
                double g = hash(i, seed, 0) * TAU, k = .3 + .66 * hash(i, seed, 1), l = 1 + ahead * .22 * hash(i, seed, 2);
                Vec3 out = across[0].scale(Math.cos(g) * k).add(across[1].scale(Math.sin(g) * k)), p = front.add(out.scale(r)).subtract(way.scale(.4));
                ribbon(p, p.subtract(way.scale(l)).subtract(out.scale(l * .2)), .03 + .03 * hash(i, seed, 4) + .008 * r, i % 4 == 0 ? super.shade : super.vapour, .7 * a);
            }
            if (storm > 0) crackle(front, way, r, 3 * storm, ticks, Math.min(1, a * 1.5));
        }
    }

    private static final class Shot extends Wave {
        /** Blocks a tick. */
        private static final double FAST = 9.5;
        private final Vec3 way, carried;
        private final double far;
        private final boolean struck;
        private int beats;
        private Shot(ClientLevel level, Vec3 at, Vec3 way, Vec3 carried, double far, boolean struck, Charge charge) {
            super(level, at, far / FAST, charge);
            this.way = way;
            this.carried = carried;
            this.far = far;
            this.struck = struck;
        }
        @Override public void tick() {
            super.tick();
            for (; beats < Math.min(far, age * FAST) / 7 - 1; beats++) {
                Vec3 by = at.add(way.scale((beats + 1) * 7));
                Ground under = Ground.under(level, by, 3);
                if (under != null) kick(level, under, by, .5, 8, 3, 5, 9, way, 1);
            }
            if (!isAlive()) lands(at.add(way.scale(far)));
        }
        private void lands(Vec3 end) {
            Ground under = Ground.under(level, end, 3);
            boolean met = struck || far < 39;
            if (met && under != null && end.y - under.top < 2.6) {
                Vec3 low = new Vec3(end.x, under.top + .08, end.z);
                WyvernGale.add(new Ring(level, low, new Vec3(0, 1, 0), Vec3.ZERO, .5, 15, .45, 1, charge).flat());
                kick(level, under, low, .5, 70, 9, 10, 7, way, 1.3F);
                puff(level, under, low, .6, 22, 8, 4, way, 1);
            }
            if (met) WyvernGale.add(new Ring(level, end, way.scale(-1), Vec3.ZERO, .4, 11, .26, .8F, charge));
            if (storm == 0) return;
            WyvernGale.add(new Bolt(level, at, end, 4, .16F + .05F * storm, 1, charge));
            WyvernGale.add(new Bolt(level, at, end, 3, .08F, 1.5, charge));
        }
        @Override void draw(double ticks) {
            double d = Math.min(far, ticks * FAST);
            Vec3 p = at.add(carried.scale(ticks)).add(way.scale(d));
            lit(p);
            ring(p, way, .8, 1, ticks, 1.9, false);
            ring(p.subtract(way.scale(.9)), way, .55, .7, ticks, 1.5, false);
            ribbon(p.subtract(way.scale(Math.min(d, 9))), p, .1, super.vapour, .24);
            if (storm > 0) crackle(p, way, .8, 2 * storm, ticks, 1);
        }
    }

    /** Six long sides of ice with a cold trail, which break where they end; or of wood, smaller, which go in there. */
    private static final class Spine extends Wave {
        private static final double FAST = 5;
        private static final float[][] ICE = {{.90F, .97F, 1}, {.42F, .66F, .86F}}, WOOD = {{.66F, .56F, .38F}, {.26F, .24F, .15F}};
        private final double LONG, STOUT;
        private final float[] LIGHT, DEEP;
        private final boolean ice;
        private final Vec3 way;
        private final double far;
        private boolean broken;
        private Spine(ClientLevel level, Vec3 from, Vec3 to, boolean ice) {
            super(level, from, from.distanceTo(to) / FAST + 1, new Charge(0, 0xFFFFFF));
            this.ice = ice;
            LONG = ice ? 2.1 : 1.1;
            STOUT = ice ? .15 : .075;
            LIGHT = (ice ? ICE : WOOD)[0];
            DEEP = (ice ? ICE : WOOD)[1];
            far = from.distanceTo(to);
            way = to.subtract(from).scale(1 / far);
        }
        @Override void going(double t) {
            if (broken || t * FAST < far) return;
            broken = true;
            if (!ice) return; // the server tells of the splinters
            Vec3 end = at.add(way.scale(far));
            for (int i = some(16); i > 0; i--) {
                float k = random.nextFloat();
                Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian() + .6, random.nextGaussian()).scale(3.2).subtract(way.scale(3));
                add(new Bit(level, end, v, mix(DEEP, LIGHT, k), .08F + random.nextFloat() * .12F, 9 + random.nextInt(10), Kind.GRIT));
            }
            for (int i = some(4); i > 0; i--) add(new Bit(level, end, new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()), LIGHT, .8F, 12, Kind.DUST));
            level.playLocalSound(end.x, end.y, end.z, dev.zsskayr.merlins_inferno.registry.ModSounds.BOREAL_SPINE_HIT.get(), net.minecraft.sounds.SoundSource.NEUTRAL, 1.4F, .92F + random.nextFloat() * .16F, true);
        }
        @Override void draw(double ticks) {
            double d = Math.min(far, ticks * FAST);
            if (ticks * FAST > far + LONG) return;
            Vec3 tip = at.add(way.scale(d)), waist = tip.subtract(way.scale(LONG * .62)), tail = tip.subtract(way.scale(Math.min(LONG, d + .3)));
            Vec3[] across = across(way);
            lit(tip);
            for (int i = 0; i < 6; i++) {
                double a = TAU * i / 6 + ticks * .3, b = a + TAU / 6;
                Vec3 p = waist.add(across[0].scale(Math.cos(a) * STOUT)).add(across[1].scale(Math.sin(a) * STOUT)), q = waist.add(across[0].scale(Math.cos(b) * STOUT)).add(across[1].scale(Math.sin(b) * STOUT));
                float[] c = mix(DEEP, LIGHT, i % 2 == 0 ? .95F : .35F);
                piece(tip, p, q, tip, c, .95);
                piece(tail, q, p, tail, c, .8);
            }
            ribbon(tail.subtract(way.scale(Math.min(ice ? 4 : 1.5, d))), tail, ice ? .1 : .05, LIGHT, ice ? .28 : .2);
        }
    }

    /** A thin breath of wind running along the ground, over every step of it. */
    private static final class Streak extends Wave {
        private static final double DRAG = 2.6, STEP = .5;
        private static final int PARTS = 4;
        private final Vec3 way;
        private final double fast, long_, wide, over;
        private final float much;
        private final float[] colour;
        /** The ground's top each half block of its way, from as far behind its start as it is long. */
        private final double[] tops;
        private Streak(ClientLevel level, Vec3 at, Vec3 way, Ground ground, float much) {
            this(level, at, way, ground, much, 9 + level.random.nextDouble() * 5, .06 + level.random.nextDouble() * .05, ground.wet ? .5F : .62F);
        }
        private Streak(ClientLevel level, Vec3 at, Vec3 way, Ground ground, float much, double fast, double wide, float pale) {
            super(level, at, 8 + level.random.nextDouble() * 5, new Charge(0, 0));
            this.way = way;
            this.ground = ground;
            this.much = much;
            this.fast = fast;
            long_ = .9 + random.nextDouble();
            this.wide = wide;
            // over what grows there, which would hide it
            over = ground.wet || level.getBlockState(BlockPos.containing(at.x, at.y + .1, at.z)).isAir() ? .1 : .55;
            colour = mix(ground.dust, new float[]{1, 1, .96F}, pale);
            tops = new double[(int) Math.ceil((long_ + gone(life)) / STEP) + 1];
            var place = new BlockPos.MutableBlockPos();
            double last = at.y;
            for (int i = 0; i < tops.length; i++) {
                Vec3 p = at.add(way.scale(i * STEP - long_));
                double top = top(level, place, p.x, last, p.z);
                tops[i] = top;
                if (!Double.isNaN(top)) last = top;
            }
        }
        /** How far it has run after so many ticks. */
        private double gone(double ticks) { return fast * (1 - Math.exp(-DRAG * ticks / 20)) / DRAG; }
        /** The top of the ground there, a step up or down from {@code near} at most, or not a number. */
        private static double top(ClientLevel level, BlockPos.MutableBlockPos at, double x, double near, double z) {
            for (int down = 1; down >= -2; down--) {
                at.set(Mth.floor(x), Mth.floor(near - .01) + down, Mth.floor(z));
                BlockState state = level.getBlockState(at);
                if (!state.getFluidState().isEmpty()) return at.getY() + .9;
                var shape = state.getCollisionShape(level, at);
                if (!shape.isEmpty()) return at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            }
            return Double.NaN;
        }
        @Override void draw(double ticks) {
            double u = ticks / life, head = gone(ticks), now = long_ * smooth(u * 5), a = much * smooth(u * 8) * (1 - smooth((u - .4) / .6));
            if (a <= FAINTEST) return;
            lit(at.add(way.scale(head)).add(0, .5, 0));
            Vec3 before = null;
            for (int i = 0; i <= PARTS; i++) {
                double far = head - now * i / PARTS, top = tops[Math.clamp((int) ((far + long_) / STEP), 0, tops.length - 1)];
                Vec3 p = Double.isNaN(top) ? null : new Vec3(at.x + way.x * far, top + over, at.z + way.z * far);
                if (before != null && p != null && Math.abs(before.y - p.y) < .1) ribbon(before, p, wide * Math.sin(Math.PI * (i - .3) / PARTS), colour, a);
                before = p;
            }
        }
    }

    /** What the tip of a wing draws in the air while it is hard pressed. It follows the tip as it is drawn, and fades behind it. */
    static final class Trail extends Wave {
        private static final int KEPT = 11;
        private record Past(Vec3 at, double strong) {}
        private final Supplier<Vec3> tip;
        private final java.util.function.DoubleSupplier strong;
        private final double size;
        private final java.util.ArrayDeque<Past> past = new java.util.ArrayDeque<>();
        private Trail(ClientLevel level, Supplier<Vec3> tip, java.util.function.DoubleSupplier strong, double size) {
            super(level, tip.get(), Double.MAX_VALUE, new Charge(0, 0));
            this.tip = tip;
            this.strong = strong;
            this.size = size;
        }
        @Override public void tick() {
            Vec3 now = tip.get();
            // out of sight it is not posed, and further than this in a tick it was put somewhere else
            if (now == null || !past.isEmpty() && past.getFirst().at.distanceToSqr(now) > 100) past.clear();
            if (now != null) past.addFirst(new Past(now, strong.getAsDouble()));
            if (past.size() > KEPT) past.removeLast();
            if (past.stream().allMatch(p -> p.strong <= 0)) remove();
        }
        @Override void draw(double ticks) {
            Vec3 now = tip.get();
            if (now == null || past.isEmpty() || past.getFirst().at.distanceToSqr(now) > 100) return;
            lit(now);
            float[] haze = haze();
            Past before = new Past(now, strong.getAsDouble());
            int i = 1;
            for (Past p : past) {
                double left = 1 - i++ / (KEPT + 1.0);
                if (before.at.distanceToSqr(p.at) > 1e-4) ribbon(before.at, p.at, .09 * size * (.35 + .65 * left), haze, .34 * left * Math.min(before.strong, p.strong));
                before = p;
            }
        }
    }
    static Trail trail(ClientLevel level, Supplier<Vec3> tip, java.util.function.DoubleSupplier strong, double size) {
        Trail one = new Trail(level, tip, strong, size);
        add(one);
        return one;
    }

    /** Lightning from one place to another. */
    private static final class Bolt extends Wave {
        private final Vec3 to;
        private final float wide;
        private final double rough;
        private Bolt(ClientLevel level, Vec3 from, Vec3 to, double life, float wide, double rough, Charge charge) {
            super(level, from, life, charge);
            this.to = to;
            this.wide = wide;
            this.rough = rough;
        }
        @Override void draw(double ticks) {
            Vec3 way = to.subtract(at);
            Vec3[] across = across(way.normalize());
            int n = Math.max(5, (int) Math.ceil(way.length() * 1.1)), own = seed + (int) ticks * 17;
            lit(at);
            super.light = LightTexture.FULL_BRIGHT;
            bolt(i -> {
                double e = Math.min(1, Math.min(i, n - i) / 2.0) * rough;
                return at.add(way.scale(i / (double) n)).add(across[0].scale((hash(i, own, 0) - .5) * e)).add(across[1].scale((hash(i, own, 1) - .5) * e));
            }, n, wide * .45, 1 - ticks / life * .6);
        }
    }

    /** A bolt of the sky's own, which goes on flickering in it for a moment. */
    private static final class Strike extends Wave {
        private final Supplier<Vec3> on;
        private Strike(ClientLevel level, Supplier<Vec3> on, Charge charge) {
            super(level, on.get(), 9, charge);
            this.on = on;
        }
        @Override void draw(double ticks) {
            Vec3 to = on.get();
            super.light = LightTexture.FULL_BRIGHT;
            double left = 1 - smooth((ticks - 4) / 5), a = left * (hash((int) ticks, seed, 1) < .22 ? .5 : 1);
            for (WyvernStorm.Path path : WyvernStorm.strike(to, seed, (int) ticks)) bolt(i -> path.at()[i], path.at().length - 1, path.wide() * (.5 + .5 * left), a);
            // where it goes in, it runs out over it
            crackle(to, new Vec3(0, 1, 0), 1.6 + ticks * .55, 9, ticks, a);
        }
    }

    // ---- sums

    static Vec3[] across(Vec3 way) {
        Vec3 side = Math.abs(way.y) > .95 ? new Vec3(1, 0, 0) : way.cross(new Vec3(0, 1, 0)).normalize();
        return new Vec3[]{side, side.cross(way).normalize()};
    }
    static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
    static float[] mix(float[] a, float[] b, float t) { return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t}; }
    /** The same number from 0 to 1 for the same three. */
    static double hash(int a, int b, int c) {
        int h = a * 374761393 ^ b * 668265263 ^ c * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0x1000000;
    }
}
