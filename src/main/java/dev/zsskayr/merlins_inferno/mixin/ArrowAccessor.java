package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Has an arrow stick in something that is no block: a Boreal's ice. */
@Mixin(AbstractArrow.class)
public interface ArrowAccessor {
    @Accessor("inGround") boolean merlins_inferno$stuck();
    @Accessor("inGround") void merlins_inferno$stick(boolean stuck);
    /** What the game takes it to stick in: it falls once that is another. */
    @Accessor("lastState") void merlins_inferno$in(BlockState state);
}
