package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.zsskayr.merlins_inferno.client.FloraWind;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Optional Iris integration: reads the marks of the wild flora's corners as they are written. Applied only where FloraWindTarget fits. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.vertices.sodium.terrain.XHFPTerrainVertex", remap = false)
public class IrisFloraWindMixin implements FloraWind.Writer {
    @Shadow @Final private int blockIdOffset;
    @Shadow @Final private int midUvOffset;
    @Shadow @Final private int stride;
    @Unique private final int[] merlins_inferno$marks = new int[4];
    @Unique private int merlins_inferno$corner;

    /** Each corner's colour passes here once, by one of the two; a mark is taken off, and the pack sees a full colour. */
    @WrapOperation(method = "write", remap = false, at = {
            @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/api/util/ColorABGR;withAlpha(IF)I"),
            @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/api/util/ColorARGB;mulRGB(IF)I")})
    private int merlins_inferno$readMark(int colour, float light, Operation<Integer> original) {
        int alpha = colour >>> 24;
        merlins_inferno$marks[merlins_inferno$corner++ & 3] = alpha;
        return original.call(FloraWind.marks(alpha) ? colour | 0xFF000000 : colour, light);
    }

    @ModifyReturnValue(method = "write", at = @At("RETURN"), remap = false)
    private long merlins_inferno$moveByMark(long end) {
        merlins_inferno$corner = 0;
        if (FloraWind.marks(merlins_inferno$marks[0])) FloraWind.apply(end, stride, midUvOffset, blockIdOffset, merlins_inferno$marks);
        return end;
    }
}
