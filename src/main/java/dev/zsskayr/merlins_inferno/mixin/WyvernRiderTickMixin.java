package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** On a wyvern that is ahead of the land its rider does not feel about for blocks: each look would hold the whole server up until that land is made. */
@Mixin(ServerPlayer.class)
public class WyvernRiderTickMixin {
    @WrapWithCondition(method = "doTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;tick()V"))
    private boolean merlins_inferno$overNothing(Player self) {
        return !(self.getVehicle() instanceof WyvernEntity wyvern && wyvern.aheadOfTheLand());
    }
}
