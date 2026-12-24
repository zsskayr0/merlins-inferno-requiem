package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A glowing spore that drifts up from a Witchspore, wavering, and fades out. */
public class SporeParticle extends TextureSheetParticle {
    private final float phase;

    private SporeParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        phase = random.nextFloat() * Mth.TWO_PI;
        lifetime = 50 + random.nextInt(40);
        quadSize = 0.02F + random.nextFloat() * 0.025F;
        yd = 0.006 + random.nextDouble() * 0.008;
        friction = 1;
        float pale = random.nextFloat();
        setColor(Mth.lerp(pale, 0.35F, 0.85F), Mth.lerp(pale, 0.8F, 1), Mth.lerp(pale, 0.59F, 0.92F));
        alpha = 0;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        float angle = phase + age * 0.08F;
        xd = Mth.cos(angle) * 0.004;
        zd = Mth.sin(angle) * 0.004;
        super.tick();
        alpha = Math.min(1, Math.min(age / 10F, (lifetime - age) / 20F));
    }

    @Override
    public int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, xd, yd, zd) -> new SporeParticle(level, x, y, z, sprites);
    }
}
