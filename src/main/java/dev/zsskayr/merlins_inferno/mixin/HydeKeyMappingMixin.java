package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.InputConstants;
import dev.zsskayr.merlins_inferno.client.HydeControls;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyMappingLookup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Keep mounted presses out of vanilla attack/sneak and overlapping mod actions. Always propagate releases. */
@Mixin(value = KeyMappingLookup.class, remap = false)
public abstract class HydeKeyMappingMixin {
    @ModifyReturnValue(method = "getAll(Lcom/mojang/blaze3d/platform/InputConstants$Key;Z)Ljava/util/List;", at = @At("RETURN"))
    private List<KeyMapping> merlins_inferno$mountedKeys(List<KeyMapping> matches, InputConstants.Key key, boolean releasing) {
        if (!releasing && matches.size() > 1) {
            for (KeyMapping binding : matches) {
                // The bite shares the attack button: the rider still swings his own weapon while the Hyde bites.
                if (binding == HydeControls.BITE) return matches;
                if (binding.getKeyConflictContext() == HydeControls.Mounted.INSTANCE && binding.getKey().equals(key)) {
                    return matches.stream().filter(m -> m.getKeyConflictContext() == HydeControls.Mounted.INSTANCE).toList();
                }
            }
        }
        return matches;
    }
}
