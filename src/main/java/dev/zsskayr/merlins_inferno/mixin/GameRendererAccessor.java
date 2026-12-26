package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The blur behind menus, so that a screen can let it come on little by little. */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Accessor("blurEffect")
    @Nullable PostChain merlins_inferno$blur();
}
