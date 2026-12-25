package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.client.wyvern.WyvernGoTo;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Where every line of the chat passes, also those a map mod writes there by itself, which no event tells of. */
@Mixin(ChatComponent.class)
public class ChatGoToMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At("HEAD"), argsOnly = true)
    private Component merlins_inferno$goTo(Component said) { return WyvernGoTo.with(said); }
}
