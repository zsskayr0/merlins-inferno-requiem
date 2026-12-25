package dev.zsskayr.merlins_inferno.client.wyvern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.BaseAshSmokeParticle;
import net.minecraft.client.particle.FlameParticle;
import net.minecraft.client.particle.LavaParticle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * Vanilla's flame, spark and large smoke, drawn after the creatures and not before them. Under a shader pack the ones drawn
 * before are laid over whatever stands in front of them, and a wyvern's fire is nearly always seen from behind its rider.
 */
public final class WyvernFire {
    private static final ParticleRenderType LATE = ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;

    private WyvernFire() {}

    private static final class Flame extends FlameParticle {
        private Flame(ClientLevel level, double x, double y, double z, double vx, double vy, double vz) { super(level, x, y, z, vx, vy, vz); }
        @Override public ParticleRenderType getRenderType() { return LATE; }
    }
    private static final class Smoke extends BaseAshSmokeParticle {
        private Smoke(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, float size, SpriteSet sprites) {
            super(level, x, y, z, .1F, .1F, .1F, vx, vy, vz, size, sprites, .3F, 8, -.1F, true);
        }
        @Override public ParticleRenderType getRenderType() { return LATE; }
    }
    private static final class Spark extends LavaParticle {
        private Spark(ClientLevel level, double x, double y, double z) { super(level, x, y, z); }
        @Override public ParticleRenderType getRenderType() { return LATE; }
        /** As vanilla's, but its trail is of the smoke that is drawn late too. */
        @Override public void tick() {
            xo = x;
            yo = y;
            zo = z;
            if (age++ >= lifetime) {
                remove();
                return;
            }
            yd -= .04 * gravity;
            move(xd, yd, zd);
            xd *= friction;
            yd *= friction;
            zd *= friction;
            if (onGround) {
                xd *= .7;
                zd *= .7;
            }
            if (smoke != null && random.nextFloat() > (float) age / lifetime)
                Minecraft.getInstance().particleEngine.add(new Smoke(level, x, y, z, xd, yd, zd, 1, smoke));
        }
    }
    /** A breath of frost: a cold puff that slows, spreads and sinks. */
    private static final class Frost extends BaseAshSmokeParticle {
        private final float full;
        private Frost(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, .1F, .1F, .1F, vx, vy, vz, 2, sprites, 0, 8, .03F, true);
            float light = .84F + random.nextFloat() * .16F;
            setColor(light * .86F, light * .95F, light);
            lifetime = 14 + random.nextInt(12);
            full = quadSize * 1.25F;
            alpha = .62F;
        }
        @Override public ParticleRenderType getRenderType() { return LATE; }
        @Override public float getQuadSize(float partial) { return full * (.45F + 1.3F * Math.min(1, (age + partial) / lifetime)); }
        @Override public void tick() {
            super.tick();
            alpha = .62F * (1 - age / (float) lifetime * .75F);
        }
    }
    /** A glint of rime in it, which falls. */
    private static final class Rime extends FlameParticle {
        private Rime(ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, vx, vy, vz);
            setColor(.86F, .96F, 1);
            quadSize *= .55F;
            lifetime = 18 + random.nextInt(14);
            gravity = .25F;
        }
        @Override public ParticleRenderType getRenderType() { return LATE; }
        @Override public void tick() {
            super.tick();
            yd -= .012;
        }
    }
    /** A breath of spring: a warm haze of pollen that slows, spreads and hangs. */
    private static final class Pollen extends BaseAshSmokeParticle {
        private final float full;
        private Pollen(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, .1F, .1F, .1F, vx, vy, vz, 1.8F, sprites, 0, 8, -.01F, true);
            float light = .82F + random.nextFloat() * .18F, green = random.nextFloat();
            setColor(light * (.86F - .20F * green), light * (.88F - .02F * green), light * (.50F - .06F * green));
            lifetime = 16 + random.nextInt(14);
            full = quadSize * 1.2F;
            alpha = .5F;
        }
        @Override public ParticleRenderType getRenderType() { return LATE; }
        @Override public float getQuadSize(float partial) { return full * (.4F + 1.3F * Math.min(1, (age + partial) / lifetime)); }
        @Override public void tick() {
            super.tick();
            alpha = .5F * (1 - age / (float) lifetime * .8F);
        }
    }
    /** A petal in it, which turns as it falls. */
    private static final class Petal extends net.minecraft.client.particle.TextureSheetParticle {
        private final float spin, sway;
        private Petal(ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            super(level, x, y, z, vx, vy, vz);
            float light = .86F + random.nextFloat() * .14F;
            setColor(light, light * (.80F + random.nextFloat() * .16F), light * .86F);
            quadSize = .07F + random.nextFloat() * .07F;
            lifetime = 24 + random.nextInt(22);
            gravity = .12F;
            friction = .9F;
            spin = (random.nextFloat() - .5F) * .5F;
            sway = random.nextFloat() * 6;
            roll = oRoll = random.nextFloat() * 6;
        }
        @Override public ParticleRenderType getRenderType() { return LATE; }
        @Override public void tick() {
            super.tick();
            oRoll = roll;
            roll += onGround ? 0 : spin;
            if (!onGround) {
                xd += Math.cos(age * .35 + sway) * .006;
                zd += Math.sin(age * .35 + sway) * .006;
            }
        }
    }
    private static SpriteSet smoke;

    public static ParticleProvider<SimpleParticleType> flames(SpriteSet sprites) {
        WyvernPlume.tongues = sprites;
        return (type, level, x, y, z, vx, vy, vz) -> {
            Flame one = new Flame(level, x, y, z, vx, vy, vz);
            one.pickSprite(sprites);
            return one;
        };
    }
    public static ParticleProvider<SimpleParticleType> sparks(SpriteSet sprites) {
        return (type, level, x, y, z, vx, vy, vz) -> {
            Spark one = new Spark(level, x, y, z);
            one.pickSprite(sprites);
            return one;
        };
    }
    public static ParticleProvider<SimpleParticleType> frosts(SpriteSet sprites) {
        WyvernPlume.puffs = sprites;
        return (type, level, x, y, z, vx, vy, vz) -> new Frost(level, x, y, z, vx, vy, vz, sprites);
    }
    public static ParticleProvider<SimpleParticleType> rimes(SpriteSet sprites) {
        return (type, level, x, y, z, vx, vy, vz) -> {
            Rime one = new Rime(level, x, y, z, vx, vy, vz);
            one.pickSprite(sprites);
            return one;
        };
    }
    public static ParticleProvider<SimpleParticleType> pollen(SpriteSet sprites) { return (type, level, x, y, z, vx, vy, vz) -> new Pollen(level, x, y, z, vx, vy, vz, sprites); }
    public static ParticleProvider<SimpleParticleType> petals(SpriteSet sprites) {
        WyvernPlume.petals = sprites;
        return (type, level, x, y, z, vx, vy, vz) -> {
            Petal one = new Petal(level, x, y, z, vx, vy, vz);
            one.pickSprite(sprites);
            return one;
        };
    }
    public static ParticleProvider<SimpleParticleType> smokes(SpriteSet sprites) {
        smoke = sprites;
        return (type, level, x, y, z, vx, vy, vz) -> new Smoke(level, x, y, z, vx, vy, vz, 2.5F, sprites);
    }
}
