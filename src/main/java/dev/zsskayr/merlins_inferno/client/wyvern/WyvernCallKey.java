package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.platform.InputConstants;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.HydeControls;
import dev.zsskayr.merlins_inferno.client.WyvernCallScreen;
import dev.zsskayr.merlins_inferno.network.WyvernCallPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** H by default. A tap calls the mount last ridden or ordered, and the server says whether it comes; held, it opens the sheet with all of them. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WyvernCallKey {
    public static final KeyMapping CALL = new KeyMapping("key.merlins_inferno.wyvern_call", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.merlins_inferno.hyde");
    private static final CallHold HOLD = new CallHold(HydeControls.HOLD_TICKS);
    private WyvernCallKey() {}

    @SubscribeEvent static void register(RegisterKeyMappingsEvent event) { event.register(CALL); }
    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        boolean pressed = false;
        while (CALL.consumeClick()) pressed = true;
        Minecraft mc = Minecraft.getInstance();
        switch (HOLD.tick(pressed, CALL.isDown(), mc.player != null && mc.screen == null)) {
            case TAP -> PacketDistributor.sendToServer(WyvernCallPayload.latest());
            case HOLD -> WyvernCallScreen.open(mc);
            default -> { }
        }
    }
}
