package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.platform.InputConstants;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.wyvern.GaleFanItem;
import dev.zsskayr.merlins_inferno.network.CharmActionPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The Moss Mantle's two keys, and the Gale Fan's second jump. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class CharmKeys {
    private static final KeyMapping VANISH = key("mantle_vanish", GLFW.GLFW_KEY_N), ROOTS = key("mantle_roots", GLFW.GLFW_KEY_B);
    private static boolean wasJump, wasAir, jumped;
    private CharmKeys() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.merlins_inferno." + name, InputConstants.Type.KEYSYM, code, "key.categories.merlins_inferno");
    }
    @SubscribeEvent static void register(RegisterKeyMappingsEvent event) {
        event.register(VANISH);
        event.register(ROOTS);
    }
    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        while (VANISH.consumeClick()) PacketDistributor.sendToServer(CharmActionPayload.of(CharmActionPayload.VANISH));
        while (ROOTS.consumeClick()) PacketDistributor.sendToServer(CharmActionPayload.of(CharmActionPayload.ROOTS));
        boolean jump = player.input.jumping, air = !player.onGround() && !player.isInWater() && !player.onClimbable();
        if (!air) jumped = false;
        // only a press that begins in the air: the one that left the ground is not it
        else if (jump && !wasJump && wasAir && !jumped && !player.isFallFlying() && !player.getAbilities().flying && !player.isPassenger()) {
            for (InteractionHand hand : InteractionHand.values()) {
                if (!GaleFanItem.canJump(player, player.getItemInHand(hand))) continue;
                var was = player.getDeltaMovement();
                player.setDeltaMovement(was.x, .58, was.z);
                jumped = true;
                PacketDistributor.sendToServer(CharmActionPayload.of(CharmActionPayload.JUMP));
                break;
            }
        }
        wasJump = jump;
        wasAir = air;
    }
}
