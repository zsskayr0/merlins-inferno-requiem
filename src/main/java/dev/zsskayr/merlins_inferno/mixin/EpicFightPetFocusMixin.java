package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the Epic Fight target guide and lock-on off the player's own Hyde. */
@org.spongepowered.asm.mixin.Pseudo
@Mixin(targets = "yesman.epicfight.api.client.camera.EpicFightCameraAPI", remap = false)
public class EpicFightPetFocusMixin {
    @ModifyReturnValue(method = "predicateFocusableEntity", at = @At("RETURN"))
    private boolean merlins_inferno$skipOwnHyde(boolean focusable, Entity entity) {
        var player = Minecraft.getInstance().player;
        return focusable && !(entity instanceof CreatureMount hyde && player != null && player.getUUID().equals(hyde.getOwnerUUID()));
    }
}
