package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.zsskayr.merlins_inferno.client.WingsBank;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

/** Epic Fight draws the gliding body from its own matrix: the mod wings lean and swing there the same as in vanilla. */
@org.spongepowered.asm.mixin.Pseudo
@Mixin(targets = "yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch", remap = false)
public class EpicFightWingBankMixin {
    private Player merlins_inferno$wingPlayer() {
        Object original = ((AbstractClientPlayerPatch<?>)(Object)this).getOriginal();
        return original instanceof Player player && player.isFallFlying() && WingsItem.usesModWings(player) ? player : null;
    }

    /** The mod wings lean with the turn; its angle replaces the one from the velocity (in radians, signed here). */
    @ModifyExpressionValue(method = "getModelMatrix", at = @At(value = "INVOKE", target = "Ljava/lang/Math;acos(D)D", remap = false))
    private double merlins_inferno$bank(double angle, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) float partialTick) {
        Player player = merlins_inferno$wingPlayer();
        return player == null ? angle : Math.toRadians(WingsBank.BODY_SIGN * WingsBank.degrees(player, partialTick));
    }

    /** The velocity's side no longer decides the direction of the lean. */
    @ModifyExpressionValue(method = "getModelMatrix", at = @At(value = "INVOKE", target = "Ljava/lang/Math;signum(D)D", remap = false))
    private double merlins_inferno$side(double side) {
        return merlins_inferno$wingPlayer() == null ? side : 1.0;
    }

    /** The body swings out of the line of flight, away from where it points. */
    @ModifyReturnValue(method = "getModelMatrix", at = @At("RETURN"))
    private OpenMatrix4f merlins_inferno$swing(OpenMatrix4f matrix, float partialTick) {
        Player player = merlins_inferno$wingPlayer();
        if (player == null) return matrix;
        float degrees = WingsBank.degrees(player, partialTick);
        float nod = WingsBank.bodyPitchFraction(player, partialTick);
        return degrees == 0F && nod == 0F ? matrix
                : matrix.translate(WingsBank.SWING_SIGN * degrees / WingsBank.MAX_DEGREES * 0.55F, 0F, WingsBank.PITCH_SWING_SIGN * nod * 0.55F);
    }
}
