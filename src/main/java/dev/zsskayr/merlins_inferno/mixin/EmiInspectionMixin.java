package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.client.CreatureProfileScreen;
import dev.zsskayr.merlins_inferno.client.EggScreen;
import dev.zsskayr.merlins_inferno.client.TraderScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** To EMI the creature profile, the trades and the egg are no screens at all: its search bar and buttons would sit on the creature. */
@Pseudo
@Mixin(targets = "dev.emi.emi.screen.EmiScreenBase", remap = false)
public class EmiInspectionMixin {
    @ModifyVariable(method = "of", at = @At("HEAD"), argsOnly = true)
    private static Screen merlins_inferno$skipProfile(Screen screen) {
        return screen instanceof CreatureProfileScreen || screen instanceof TraderScreen || screen instanceof EggScreen ? null : screen;
    }
}
