package dev.zsskayr.merlins_inferno.mixin;

import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The mount overlay only reads timestamps to avoid covering recent chat. */
@Mixin(ChatComponent.class)
public interface ChatLinesAccessor {
    @Accessor("trimmedMessages")
    List<GuiMessage.Line> merlins_inferno$lines();
}
