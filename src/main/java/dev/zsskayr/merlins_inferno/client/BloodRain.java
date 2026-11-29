package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * The blood rain while a Circle opens (as long as the lightning barrage), in three layers so a shaderpack never hides it completely:
 * <ol>
 *   <li>the vanilla rain drawn with a red texture ({@code mixin.LevelRendererMixin});</li>
 *   <li>falling red drops as particles around the player, which shaderpacks leave alone;</li>
 *   <li>the fog (and with it the horizon) tinted red - most shaderpacks draw their own sky, so this one is a bonus.</li>
 * </ol>
 * Overworld only, like the storm itself.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class BloodRain {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/environment/blood_rain.png");
    private static final int FADE_TICKS = 40;
    private static final int DROPS_PER_TICK = 24;
    private static final float RADIUS = 14;

    private static int ticksLeft, total;

    private BloodRain() {}

    public static void start(int ticks) {
        ticksLeft = total = ticks;
    }

    public static boolean active() {
        ClientLevel level = Minecraft.getInstance().level;
        return ticksLeft > 0 && level != null && level.dimension() == Level.OVERWORLD;
    }

    /** 0..1: fades in at the start and out at the end. */
    private static float strength() {
        int elapsed = total - ticksLeft;
        return Mth.clamp(Math.min(elapsed, ticksLeft) / (float) FADE_TICKS, 0, 1);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (ticksLeft <= 0) return;
        ticksLeft--;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !active() || Minecraft.getInstance().isPaused()) return;
        ClientLevel level = player.clientLevel;
        RandomSource random = level.random;
        BlockParticleOption drop = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.REDSTONE_BLOCK.defaultBlockState());
        int count = Math.round(DROPS_PER_TICK * strength());
        for (int i = 0; i < count; i++) {
            double x = player.getX() + (random.nextDouble() * 2 - 1) * RADIUS;
            double z = player.getZ() + (random.nextDouble() * 2 - 1) * RADIUS;
            double y = player.getY() + 3 + random.nextDouble() * 12;
            if (!level.canSeeSky(BlockPos.containing(x, y, z))) continue;
            level.addParticle(drop, x, y, z, 0, 0, 0);
        }
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!active()) return;
        float t = strength() * 0.75F;
        event.setRed(Mth.lerp(t, event.getRed(), 0.32F));
        event.setGreen(Mth.lerp(t, event.getGreen(), 0.02F));
        event.setBlue(Mth.lerp(t, event.getBlue(), 0.03F));
    }
}
