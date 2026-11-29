package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * A feather shed by the wings: it drifts down slowly, swaying from side to side and turning as it falls, then fades.
 * The colour is in the sprite (one per pair of wings), not a tint.
 */
public final class FeatherParticle extends TextureSheetParticle {
    private final float phase;
    private final float sway;
    private final float spin;

    private FeatherParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
        super(level, x, y, z, xd, yd, zd);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.lifetime = 32 + this.random.nextInt(22);
        this.quadSize = 0.07F + this.random.nextFloat() * 0.04F;
        this.gravity = 0.012F;
        this.friction = 0.9F;
        this.hasPhysics = false;
        this.phase = this.random.nextFloat() * Mth.TWO_PI;
        this.sway = 0.004F + this.random.nextFloat() * 0.004F;
        this.spin = (this.random.nextFloat() - 0.5F) * 0.3F;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        this.roll += this.spin * (1F + Mth.sin(this.age * 0.3F + this.phase));
        this.xd += Mth.cos(this.age * 0.28F + this.phase) * this.sway;
        this.zd += Mth.sin(this.age * 0.23F + this.phase) * this.sway;
        int left = this.lifetime - this.age;
        this.alpha = left < 10 ? left / 10F : 1F;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            FeatherParticle particle = new FeatherParticle(level, x, y, z, xd, yd, zd);
            particle.pickSprite(this.sprites);
            return particle;
        }
    }
}
