package dev.zsskayr.merlins_inferno.vessel;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * A creature a Soul Vessel accepts. Implementing this is the whole opt-in: vanilla and other mods' entities never are.
 *
 * <p>Everything the creature saves goes into the vessel as it is, so new traits need nothing here. These hooks are only
 * for what a species does differently. Anything it keeps as an absolute game time has to be shifted in
 * {@link #afterVesselRelease}, or it will have "happened" while the creature was suspended.
 */
public interface VesselCreature extends OwnableEntity {
    /** A translatable message key when this creature may not be stored right now, otherwise null. */
    default String vesselRefusal(Player player) { return null; }

    /** Drop whatever must not be saved: inputs, targets, paths, momentary poses. */
    default void beforeVesselStore() {}

    /** It is back, in a new place. {@code storedTicks} of game time passed that it did not live through. */
    default void afterVesselRelease(long storedTicks) {}

    /** Coat, breed or colour, for the tooltip. */
    Component vesselVariant();

    /** Where its feet go when set down on this block, or NaN if it may not stand there. */
    default double vesselSurface(Level level, BlockPos floor) {
        var state = level.getBlockState(floor);
        var shape = state.getCollisionShape(level, floor);
        if (shape.isEmpty() || state.is(Blocks.CACTUS)) return Double.NaN;
        return floor.getY() + shape.max(Direction.Axis.Y);
    }

    /** Whether it may be set down with its body in this liquid. Most may not; what lives in one may. */
    default boolean vesselSwims(net.minecraft.world.level.material.FluidState fluid) { return false; }

    /** Extra lines for the read-only profile. */
    default void vesselProfile(List<Component> lines) {}
}
