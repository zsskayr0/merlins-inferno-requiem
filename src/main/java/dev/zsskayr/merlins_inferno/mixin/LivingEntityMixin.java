package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.zsskayr.merlins_inferno.item.SalamanderBracelet;
import dev.zsskayr.merlins_inferno.item.WingsCruise;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/** Keeps a glide going while the wings sit in a Curios slot: the per-tick check only looks at the chest slot. */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @WrapOperation(method = "updateFallFlying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack merlins_inferno$glideWings(LivingEntity self, EquipmentSlot slot, Operation<ItemStack> original) {
        return WingsItem.glideStack(self, original.call(self, slot));
    }

    @WrapOperation(method = "travel", slice = @org.spongepowered.asm.mixin.injection.Slice(
            from = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;checkSlowFallDistance()V")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;add(DDD)Lnet/minecraft/world/phys/Vec3;", ordinal = 3))
    private net.minecraft.world.phys.Vec3 merlins_inferno$turnWings(net.minecraft.world.phys.Vec3 motion, double x, double y, double z,
            Operation<net.minecraft.world.phys.Vec3> original) {
        LivingEntity entity = (LivingEntity)(Object)this;
        if (entity instanceof net.minecraft.world.entity.player.Player && WingsItem.usesTatteredWings(entity) && motion.horizontalDistanceSqr() > 0.0025)
            return WingsItem.steer(motion, entity.getLookAngle());
        return original.call(motion, x, y, z);
    }

    /** Reduce the horizontal acceleration produced by losing altitude in a dive. */
    @WrapOperation(method = "travel", slice = @Slice(
            from = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;checkSlowFallDistance()V")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;add(DDD)Lnet/minecraft/world/phys/Vec3;", ordinal = 1))
    private Vec3 merlins_inferno$wingDive(Vec3 motion, double x, double y, double z, Operation<Vec3> original) {
        if ((Object)this instanceof Player player && player.getXRot() > 32
                && WingsItem.glideStack(player, player.getItemBySlot(EquipmentSlot.CHEST)).getItem() instanceof WingsItem) {
            double dive = Mth.clamp((player.getXRot() - 32.0F) / 11.0F, 0, 1);
            double acceleration = 1 - 0.35 * dive;
            return original.call(motion, x * acceleration, y, z * acceleration);
        }
        return original.call(motion, x, y, z);
    }

    /** The mod's wings retain momentum and sink more slowly in a shallow glide. */
    @WrapOperation(method = "travel", slice = @Slice(
            from = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;checkSlowFallDistance()V")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;multiply(DDD)Lnet/minecraft/world/phys/Vec3;", ordinal = 0))
    private Vec3 merlins_inferno$wingGlide(Vec3 motion, double x, double y, double z, Operation<Vec3> original) {
        if ((Object)this instanceof Player player
                && WingsItem.glideStack(player, player.getItemBySlot(EquipmentSlot.CHEST)).getItem() instanceof WingsItem wings) {
            double glide = 1 - Mth.clamp((player.getXRot() - 10.0F) / 30.0F, 0, 1);
            // Calibrated for a 40% higher steady descent rate in level flight.
            double vertical = motion.y < 0 ? y * (1 - 0.01569 * glide) : y;
            Vec3 next = original.call(motion, wings.glide(), vertical, wings.glide());
            return WingsCruise.held.test(player) && player.level().getGameTime() >= player.getData(ModAttachments.WINGS_BOOST_UNTIL)
                    ? WingsCruise.fly(player.getDeltaMovement(), next, player.getYRot(), wings.glide(), WingsCruise.along) : next;
        }
        return original.call(motion, x, y, z);
    }

    /** Salamander Bracelet: in lava the wearer takes vanilla's water movement instead of lava's. */
    @WrapOperation(method = "travel", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isInWater()Z"))
    private boolean merlins_inferno$salamanderSwim(LivingEntity self, Operation<Boolean> original) {
        return original.call(self) || SalamanderBracelet.swimsIn(self);
    }

    /** Ebony is forged for the depths: a full set swims faster through lava with the Salamander Bracelet. */
    @WrapOperation(method = "travel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"))
    private void merlins_inferno$ebonyLavaSwim(LivingEntity self, float speed, net.minecraft.world.phys.Vec3 input, Operation<Void> original) {
        if (SalamanderBracelet.swimsIn(self) && dev.zsskayr.merlins_inferno.event.EbonyArmorHandler.wearsFullSet(self)) speed *= SalamanderBracelet.EBONY_SPEED;
        original.call(self, speed, input);
    }

    /** Soul Lava moves like lava, not like the water-style movement NeoForge gives other fluids. */
    @WrapOperation(method = "travel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/material/FluidState;getFluidType()Lnet/neoforged/neoforge/fluids/FluidType;"))
    private net.neoforged.neoforge.fluids.FluidType merlins_inferno$soulLavaIsLava(net.minecraft.world.level.material.FluidState state,
            Operation<net.neoforged.neoforge.fluids.FluidType> original) {
        var type = original.call(state);
        return type == dev.zsskayr.merlins_inferno.registry.ModFluids.SOUL_LAVA_TYPE.get() ? net.neoforged.neoforge.common.NeoForgeMod.LAVA_TYPE.value() : type;
    }
}
