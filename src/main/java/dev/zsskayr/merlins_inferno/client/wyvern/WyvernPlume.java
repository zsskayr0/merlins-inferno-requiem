package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.BreathShape;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.Kind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The body of a held breath: billows that fill just the room it strikes in (BreathShape), out to its very end, and break over
 * whatever stops them. They burn with a light of their own, so that it is seen by day, by night and from afar. A bright heart
 * runs down its middle, and small bits fly in it: tongues of flame, splinters of ice, petals.
 */
final class WyvernPlume extends TextureSheetParticle {
    /** What one billow goes through from the mouth to its end: red, green, blue and how solid. */
    private static final float[][]
            FIRE = {{1, .97F, .74F, .95F}, {1, .80F, .28F, .92F}, {1, .47F, .10F, .84F}, {.80F, .20F, .05F, .62F}, {.22F, .13F, .11F, .30F}},
            ICE = {{1, 1, 1, .95F}, {.80F, .96F, 1, .88F}, {.52F, .84F, 1, .76F}, {.62F, .88F, 1, .54F}, {.88F, .96F, 1, .24F}},
            SPRING = {{1, 1, .80F, .92F}, {.84F, 1, .42F, .84F}, {.52F, .90F, .28F, .72F}, {.36F, .74F, .26F, .52F}, {.62F, .80F, .40F, .22F}},
            WIND = {{1, 1, 1, .62F}, {.90F, .97F, 1, .52F}, {.80F, .92F, 1, .40F}, {.82F, .92F, .98F, .26F}, {.9F, .95F, 1, .12F}};
    /** How a billow slows: the share of its speed left after each tick. */
    private static final double SLOWS = .93;
    static SpriteSet puffs, tongues, petals;

    private enum Part { BILLOW, HEART, BIT }

    private final float[][] through;
    private final Part part;
    private final SpriteSet sprites;
    private final float from, to, turn;
    private final double stops;
    private Vec3 own, carried;
    private double gone;

    private WyvernPlume(ClientLevel level, Vec3 at, Vec3 own, Vec3 carried, Kind kind, Part part, SpriteSet sprites, double from, double to, double stops, int life) {
        super(level, at.x, at.y, at.z);
        this.own = own;
        this.carried = carried;
        this.part = part;
        this.sprites = sprites;
        this.from = (float) from;
        this.to = (float) to;
        this.stops = stops;
        through = switch (kind) { case FIRE -> FIRE; case ICE -> ICE; case SPRING -> SPRING; case WIND -> WIND; };
        lifetime = life;
        hasPhysics = false;
        turn = (random.nextFloat() - .5F) * .22F;
        roll = oRoll = random.nextFloat() * Mth.TWO_PI;
        quadSize = this.from;
        if (part == Part.BILLOW || part == Part.HEART) setSpriteFromAge(sprites);
        else pickSprite(sprites);
        colour();
        // drawn from where the mouth was, or at full speed it would come out of the back
        xo = x - carried.x;
        yo = y - carried.y;
        zo = z - carried.z;
    }
    /** After everything that stands before it: see WyvernFire. */
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partial) { return LightTexture.FULL_BRIGHT; }
    @Override public float getQuadSize(float partial) {
        float u = Math.min(1, (age + partial) / lifetime);
        return part == Part.BIT ? from * (1 - .5F * u * u) : Mth.lerp(1 - (1 - u) * (1 - u), from, to);
    }
    @Override public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        double step = own.length();
        if (gone < stops && gone + step >= stops && stops < 1e6) { // it has come to something, and spreads over it
            own = new Vec3(random.nextGaussian(), Math.abs(random.nextGaussian()) * .7, random.nextGaussian()).normalize().scale(step * .22);
            gone = 1e7;
        }
        setPos(x + own.x + carried.x, y + own.y + carried.y, z + own.z + carried.z);
        if (gone < stops) gone += step;
        own = own.scale(SLOWS);
        carried = carried.scale(.985);
        roll += turn;
        if (part != Part.BIT) setSpriteFromAge(sprites);
        colour();
    }
    private void colour() {
        float u = Math.min(1, age / (float) lifetime) * (part == Part.HEART ? .45F : 1) * (through.length - 1);
        int i = Math.min(through.length - 2, (int) u);
        float[] a = through[i], b = through[i + 1];
        u -= i;
        setColor(Mth.lerp(u, a[0], b[0]), Mth.lerp(u, a[1], b[1]), Mth.lerp(u, a[2], b[2]));
        alpha = part == Part.BIT ? 1 - .6F * age / lifetime : Mth.lerp(u, a[3], b[3]) * (part == Part.HEART ? 1 - age / (float) lifetime * .7F : 1);
    }

    /** As fast at first as takes it so far in so many ticks. */
    static double pace(double far, int ticks) { return far * (1 - SLOWS) / (1 - Math.pow(SLOWS, ticks)); }
    private static int some(double n) {
        return (int) Math.ceil(switch (Minecraft.getInstance().options.particles().get()) { case ALL -> n; case DECREASED -> n * .7; case MINIMAL -> n * .4; });
    }
    private static void add(WyvernPlume one) { Minecraft.getInstance().particleEngine.add(one); }

    /** One tick of a stream out of a mouth that itself goes on by {@code carried}; {@code open} blocks off something stops it. */
    static void stream(Kind kind, Vec3 mouth, Vec3 along, Vec3 carried, BreathShape shape, double open, RandomSource random) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || puffs == null) return;
        Vec3 right = along.cross(Math.abs(along.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = right.cross(along);
        double reach = shape.reach(), wide = shape.wide(reach), stops = open < reach - .5 ? open : 1e9;
        int life = reach > 30 ? 13 : 11;
        for (int i = some(reach > 30 ? 30 : 20); i > 0; i--) { // the billows, wherever in it they may
            double a = random.nextDouble() * Math.PI * 2, out = Math.sqrt(random.nextDouble()) * .78;
            shoot(level, kind, Part.BILLOW, puffs, mouth, along, right, up, carried, a, out * wide, reach * (.86 + random.nextDouble() * .1), stops, life, .22 + random.nextDouble() * .1, wide * (.24 + random.nextDouble() * .14) + .35, random);
        }
        for (int i = some(12); i > 0; i--) { // its heart
            double a = random.nextDouble() * Math.PI * 2;
            shoot(level, kind, Part.HEART, puffs, mouth, along, right, up, carried, a, random.nextDouble() * wide * .16, reach * (.55 + random.nextDouble() * .3), stops, life - 2, .2, wide * .13 + .3, random);
        }
        SpriteSet bits = kind == Kind.SPRING ? petals : kind == Kind.FIRE ? tongues : null;
        for (int i = some(12); i > 0; i--) {
            double a = random.nextDouble() * Math.PI * 2, out = Math.sqrt(random.nextDouble()) * .95;
            shoot(level, kind, Part.BIT, bits == null ? puffs : bits, mouth, along, right, up, carried, a, out * wide, reach * (.8 + random.nextDouble() * .25), stops, life + random.nextInt(5), bits == null ? .1 : .16 + wide * .03, 0, random);
        }
    }
    private static void shoot(ClientLevel level, Kind kind, Part part, SpriteSet sprites, Vec3 mouth, Vec3 along, Vec3 right, Vec3 up, Vec3 carried, double a, double out, double far, double stops,
                              int life, double from, double to, RandomSource random) {
        Vec3 own = along.scale(far).add(right.scale(Math.cos(a) * out)).add(up.scale(Math.sin(a) * out));
        double pace = pace(own.length(), life);
        own = own.normalize().scale(pace);
        // born all along the first tick of its way, or it would come in clots
        Vec3 ahead = own.scale(random.nextDouble());
        add(new WyvernPlume(level, mouth.add(ahead).add(carried), own, carried, kind, part, sprites, from, to, stops, life));
    }
    /** What rolls out all round it, low, as far as that strikes. */
    static void around(Kind kind, Vec3 core, double up, double most, Vec3 carried, RandomSource random) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || puffs == null) return;
        for (int i = some(18); i > 0; i--) {
            double a = random.nextDouble() * Math.PI * 2, from = most * (.25 + random.nextDouble() * .3);
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), own = out.scale(pace(most - from, 10)).add(0, random.nextDouble() * .05, 0);
            add(new WyvernPlume(level, core.add(out.scale(from)).add(0, -up * (.35 + random.nextDouble() * .5), 0).add(carried), own, carried, kind, Part.BILLOW, puffs, .35, .9 + random.nextDouble() * .5, 1e9, 10));
        }
    }
    /** The vapour a wave of wind drives before it. */
    static void gust(Vec3 mouth, Vec3 along, Vec3 carried, BreathShape shape, double open, RandomSource random) {
        for (int i = 0; i < 2; i++) stream(Kind.WIND, mouth, along, carried, shape, open, random);
    }
}
