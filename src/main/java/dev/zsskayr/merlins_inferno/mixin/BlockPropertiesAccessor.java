package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets a block stand off centre in some of its states only. */
@Mixin(BlockBehaviour.Properties.class)
public interface BlockPropertiesAccessor {
    @Accessor("offsetFunction") BlockBehaviour.OffsetFunction merlins_inferno$getOffset();
    @Accessor("offsetFunction") void merlins_inferno$setOffset(BlockBehaviour.OffsetFunction offset);
}
