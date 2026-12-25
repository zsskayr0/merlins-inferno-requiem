package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.zsskayr.merlins_inferno.block.BorealFrostBlock;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The ground under a Boreal's frost is slippery, though the frost is only a skin over it: the game asks nothing but the block below. */
@Mixin(LivingEntity.class)
abstract class FrostGripMixin {
    @ModifyExpressionValue(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getFriction(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/Entity;)F"))
    private float merlins_inferno$frostUnderfoot(float ground) { return BorealFrostBlock.grip((LivingEntity) (Object) this, ground); }
}
