package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.portal.EvergardenDimension;
import dev.zsskayr.merlins_inferno.registry.ModParticles;

/**
 * The mist of Drownveil. Shader packs throw away the game's own fog, so the mist is made of particles, which they
 * still draw: wide, faint sheets lying on the ground of the moor and drifting slowly. Many overlap along a line of
 * sight, so the moor fades with distance the way fog does. The sheets are laid wherever the ground is Drownveil, not
 * wherever the player stands, so the mist is seen from outside as a bank over the moor.
 *
 * <p>It comes and goes: its strength follows a slow tide of the world's time, never so thick the way is lost. Without
 * a shader pack the game's fog is drawn in a little as well.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class DrownveilMist {
    public static final ResourceKey<Biome> DROWNVEIL = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "drownveil"));

    private static final int REACH = 56;
    private static final int PER_TICK = 5;
    /** How much the camera is inside the mist, eased, for the game's own fog. */
    private static float inside;

    private DrownveilMist() {
    }

    /** 0.35..1: the mist thickens and thins over about seven minutes. */
    private static float tide(ClientLevel level) {
        return 0.675F + 0.325F * Mth.sin(level.getGameTime() * (Mth.TWO_PI / 8400.0F));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused() || level.dimension() != EvergardenDimension.LEVEL) {
            inside = 0;
            return;
        }
        boolean here = level.getBiome(mc.player.blockPosition()).is(DROWNVEIL);
        inside += ((here ? 1.0F : 0.0F) - inside) * 0.04F;
        ParticleStatus status = mc.options.particles().get();
        int count = status == ParticleStatus.MINIMAL ? 1 : status == ParticleStatus.DECREASED ? 3 : PER_TICK;
        RandomSource random = level.random;
        float tide = tide(level);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            if (random.nextFloat() > tide) {
                continue;
            }
            double angle = random.nextDouble() * Math.PI * 2, distance = 6 + random.nextDouble() * (REACH - 6);
            double x = mc.player.getX() + Math.cos(angle) * distance, z = mc.player.getZ() + Math.sin(angle) * distance;
            cursor.set(x, mc.player.getY(), z);
            if (!level.hasChunkAt(cursor)) {
                continue;
            }
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cursor.getX(), cursor.getZ());
            cursor.setY(ground);
            if (!level.getBiome(cursor).is(DROWNVEIL)) {
                continue;
            }
            level.addParticle(ModParticles.DROWNVEIL_MIST.get(), true, x, ground + 0.6 + random.nextDouble() * 4.5, z,
                    (random.nextDouble() - 0.5) * 0.02, 0.0, (random.nextDouble() - 0.5) * 0.02);
        }
    }

    /** With no shader pack running, the game's fog closes in a little too. */
    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (inside < 0.01F || IrisFogCompat.irisReady()) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        float strength = inside * (level == null ? 1.0F : tide(level));
        event.setNearPlaneDistance(Mth.lerp(strength, event.getNearPlaneDistance(), 4.0F));
        event.setFarPlaneDistance(Mth.lerp(strength, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), 110.0F)));
        event.setCanceled(true);
    }

    /** One sheet of mist: it swells in, drifts, and thins out. */
    private static final class Sheet extends TextureSheetParticle {
        private final float peak;

        Sheet(ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            super(level, x, y, z);
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            this.hasPhysics = false;
            this.gravity = 0;
            this.friction = 1.0F;
            this.lifetime = 180 + this.random.nextInt(120);
            this.quadSize = 3.5F + this.random.nextFloat() * 3.5F;
            this.peak = 0.10F + this.random.nextFloat() * 0.07F;
            this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
            float shade = 0.80F + this.random.nextFloat() * 0.12F;
            this.setColor(shade * 0.96F, shade, shade * 1.02F);
            this.alpha = 0;
        }

        @Override
        public void tick() {
            super.tick();
            float t = this.age / (float) this.lifetime;
            // in over the first fifth, out over the last two fifths
            this.alpha = this.peak * Math.min(1.0F, Math.min(t / 0.2F, (1.0F - t) / 0.4F));
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            Sheet sheet = new Sheet(level, x, y, z, xd, yd, zd);
            sheet.pickSprite(this.sprites);
            return sheet;
        }
    }
}
