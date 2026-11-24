package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.GraciousHaloItem;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import dev.zsskayr.merlins_inferno.network.WingsBoostPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The boost key, shared by the wings and the Gracious Halo: asks the server for a boost only when one of them is ready. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WingsKeys {
    public static final KeyMapping BOOST = new KeyMapping("key.merlins_inferno.wings_boost", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.merlins_inferno");
    private WingsKeys() {}

    @SubscribeEvent static void register(RegisterKeyMappingsEvent event) { event.register(BOOST); }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
        // Always drained, so presses made outside a world or while not gliding never pile up.
        while (BOOST.consumeClick()) {
            if (player == null) continue;
            ItemStack wings = WingsItem.find(player);
            boolean wingsReady = player.isFallFlying() && !wings.isEmpty() && !player.getCooldowns().isOnCooldown(wings.getItem());
            if (wingsReady || GraciousHaloItem.canBoost(player)) {
                PacketDistributor.sendToServer(new WingsBoostPayload());
            }
        }
    }
}
