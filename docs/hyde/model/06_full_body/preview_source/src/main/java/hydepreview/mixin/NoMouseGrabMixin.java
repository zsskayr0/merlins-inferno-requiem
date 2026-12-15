package hydepreview.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class NoMouseGrabMixin {
    @Inject(method={"grabMouse","releaseMouse"}, at=@At("HEAD"), cancellable=true)
    private void previewNeverGrabMouse(CallbackInfo ci) { ci.cancel(); }
}
