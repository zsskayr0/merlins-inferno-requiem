package dev.zsskayr.merlins_inferno.compat.epicfight;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.gamerule.EpicFightGameRules;

/**
 * Epic Fight's mode key shares R with the saddle's dismount, so a held R leaves the Hyde and a quick tap reaches here.
 * Only loaded when Epic Fight is present.
 */
public final class EpicFightModeCompat {
    private EpicFightModeCompat() {}

    /** Whether Epic Fight's own switch would have fired on {@code key}, so the tap is ours to forward. */
    public static boolean sharesKey(com.mojang.blaze3d.platform.InputConstants.Key key) {
        return EpicFightKeyMappings.SWITCH_MODE.getKey().equals(key);
    }

    /** Same rule as Epic Fight's own key: the game rule may forbid switching. */
    public static void toggle() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        LocalPlayerPatch patch = EpicFightCapabilities.getLocalPlayerPatch(player);
        if (patch == null) return;
        if (!EpicFightGameRules.CAN_SWITCH_PLAYER_MODE.getRuleValue(player.level())) {
            mc.gui.getChat().addMessage(net.minecraft.network.chat.Component
                    .translatable("epicfight.messages.mode_switching_disabled").withStyle(net.minecraft.ChatFormatting.RED));
            return;
        }
        patch.toggleMode();
    }
}
