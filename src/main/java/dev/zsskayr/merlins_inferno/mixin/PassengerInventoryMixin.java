package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The wyvern's page opens for whoever flies it; the one taken along gets their own inventory. */
@Mixin(MultiPlayerGameMode.class)
public abstract class PassengerInventoryMixin {
    @Shadow @Final private Minecraft minecraft;

    @ModifyReturnValue(method = "isServerControlledInventory", at = @At("RETURN"))
    private boolean merlins_inferno$ownInventory(boolean mounts) {
        return mounts && !(minecraft.player.getVehicle() instanceof WyvernEntity wyvern && wyvern.behind(minecraft.player));
    }
}
