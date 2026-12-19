package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.mark.prophet.ProphetMark;
import dev.zsskayr.merlins_inferno.network.ProphetSmitePayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Divine Smite key, G by default and rebindable. A tap is the Smite, sent on release; held for
 * {@code rebuke.holdTicks}, it is the Rebuke, sent as soon as the hold is long enough. Only that choice is sent: the server decides
 * everything else.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class ProphetKeys {
    public static final KeyMapping SMITE = new KeyMapping("key.merlins_inferno.divine_smite", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.merlins_inferno");

    /** Ticks the key has been held; -1 while it is up. */
    private static int held = -1;
    /** The hold already became a Rebuke: releasing sends nothing more. */
    private static boolean rebuked;

    private ProphetKeys() {}

    @SubscribeEvent static void register(RegisterKeyMappingsEvent event) { event.register(SMITE); }

    /** How far the hold is toward the Rebuke, 0 to 1; 0 while the key is up (for the charge indicator). */
    public static float charge() {
        if (held < 0 || rebuked) {
            return held >= 0 && rebuked ? 1.0F : 0.0F;
        }
        return Math.min(1.0F, held / (float) ProphetMark.settings().rebukeHoldTicks());
    }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean clicked = false;
        while (SMITE.consumeClick()) {
            clicked = true;
        }
        if (player == null || minecraft.screen != null || !ProphetMark.bears(player)) {
            held = -1;
            rebuked = false;
            return;
        }
        if (SMITE.isDown()) {
            held = held < 0 ? 0 : held + 1;
            if (!rebuked && held >= ProphetMark.settings().rebukeHoldTicks()) {
                rebuked = true;
                PacketDistributor.sendToServer(ProphetSmitePayload.REBUKE);
            }
        } else if (held >= 0 || clicked) {
            // Released (or pressed and let go between two ticks): a tap.
            if (!rebuked) {
                PacketDistributor.sendToServer(ProphetSmitePayload.SMITE);
            }
            held = -1;
            rebuked = false;
        }
    }
}
