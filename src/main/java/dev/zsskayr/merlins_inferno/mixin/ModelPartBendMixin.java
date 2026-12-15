package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.zsskayr.merlins_inferno.client.pose.Bendable;
import dev.zsskayr.merlins_inferno.client.pose.BentGeometry;

/**
 * Lets a model part bend at an elbow or knee. The bend travels with the pose through {@code copyFrom}, which is how sleeves,
 * trousers and worn armour follow the limb they cover.
 */
@Mixin(ModelPart.class)
public abstract class ModelPartBendMixin implements Bendable {
    @Shadow @Final private List<ModelPart.Cube> cubes;
    @Unique private float merlins_inferno$bendRadians, merlins_inferno$jointHeight;

    @Override public float merlins_inferno$bend() { return merlins_inferno$bendRadians; }

    @Override public float merlins_inferno$joint() { return merlins_inferno$jointHeight; }

    @Override
    public void merlins_inferno$bend(float radians, float joint) {
        merlins_inferno$bendRadians = radians;
        merlins_inferno$jointHeight = joint;
    }

    @Inject(method = "copyFrom", at = @At("TAIL"))
    private void merlins_inferno$copyBend(ModelPart other, CallbackInfo ci) {
        Bendable source = (Bendable) (Object) other;
        merlins_inferno$bend(source.merlins_inferno$bend(), source.merlins_inferno$joint());
    }

    @WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/geom/ModelPart;compile(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void merlins_inferno$compileBent(ModelPart part, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay,
            int color, Operation<Void> original) {
        if (merlins_inferno$bendRadians == 0) {
            original.call(part, pose, buffer, light, overlay, color);
            return;
        }
        BentGeometry.cubes(cubes, pose, buffer, light, overlay, color, merlins_inferno$bendRadians, merlins_inferno$jointHeight);
    }
}
