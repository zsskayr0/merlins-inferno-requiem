package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The rush of a boost, for the local player: the field of view widens at once and eases back over the boost. Strong on
 * the wings, a faint touch on the Gracious Halo. It follows the game's FOV Effects slider.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class BoostEffects {
    private static final float WINGS_FOV = 0.16F;
    private static final float HALO_FOV = 0.04F;
    /** Ticks the rush takes to swell in; it then eases out over the rest of the boost. */
    private static final float ATTACK = 4F;
    private static final float BOOST_TICKS = 30F;

    private static float previous, current;

    private BoostEffects() {}

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        previous = current;
        if (player == null) { current = 0F; return; }
        long now = player.level().getGameTime();
        float wings = envelope(player.getData(ModAttachments.WINGS_BOOST_UNTIL) - now);
        float halo = envelope(player.getData(ModAttachments.HALO_BOOST_UNTIL) - now);
        float fov = Math.max(wings * WINGS_FOV, halo * HALO_FOV);
        // a light smoothing on top, so a boost cut short fades instead of snapping
        current = Mth.lerp(fov > current ? 0.6F : 0.25F, current, fov);
    }

    /** 0 to 1 over a boost with this many ticks left: quick in, long ease out. */
    private static float envelope(long left) {
        if (left <= 0 || left > BOOST_TICKS) return 0F;
        float elapsed = BOOST_TICKS - left;
        float in = Math.min(1F, (elapsed + 1F) / ATTACK);
        float out = (float) Math.pow(left / BOOST_TICKS, 0.6);
        return in * out;
    }

    private static float scale() {
        return Minecraft.getInstance().options.fovEffectScale().get().floatValue();
    }

    @SubscribeEvent static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float k = Mth.lerp((float) event.getPartialTick(), previous, current) * scale();
        if (k > 0.0005F) event.setFOV(event.getFOV() * (1.0 + k));
    }
}
