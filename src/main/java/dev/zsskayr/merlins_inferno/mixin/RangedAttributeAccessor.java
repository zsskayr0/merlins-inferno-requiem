package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The most an attribute may come to, which the game sets for health at 1024. */
@Mixin(RangedAttribute.class)
public interface RangedAttributeAccessor {
    @Mutable @Accessor("maxValue") void merlins_inferno$setMaxValue(double most);
}
