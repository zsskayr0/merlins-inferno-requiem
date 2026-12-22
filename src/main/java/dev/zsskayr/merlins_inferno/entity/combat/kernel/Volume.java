package dev.zsskayr.merlins_inferno.entity.combat.kernel;

/**
 * The space a blow occupies while its window is open. Every shape is resolved on the server ({@link Contacts}) and drawn
 * from the same numbers on the client, so the warning on the floor is the area that hurts.
 */
public sealed interface Volume {
    /** A limb: the capsule its socket sweeps from one tick to the next. */
    record Sweep(SocketTrack track, double radius) implements Volume {
    }

    /**
     * A sector around the body: everything within {@code radius} whose bearing is within {@code halfDeg} of
     * {@code centreDeg} (0 ahead, positive to the right), from the feet up to {@code height}.
     */
    record Arc(double centreDeg, double halfDeg, double radius, double height) implements Volume {
    }

    /** A cone from the chest ({@code originUp} above the feet, {@code originForward} ahead) along the locked aim. */
    record Cone(double length, double halfDeg, double originUp, double originForward) implements Volume {
    }

    /**
     * A shaft of light from the same origin as a {@link Cone}, along the locked aim: everything within {@code radius}
     * of its axis, {@code length} blocks out.
     */
    record Beam(double length, double radius, double originUp, double originForward) implements Volume {
    }

    /** A disc on the ground at aim point {@code aim}, reaching {@code height} above it. */
    record Disc(int aim, double radius, double height) implements Volume {
    }

    /**
     * A wave along the ground from aim point {@code aim}: its front leaves {@code startRadius} when the window opens and
     * travels {@code speed} blocks a tick up to {@code maxRadius}. It is {@code thickness} deep and {@code height} tall:
     * whoever is in the air above it when it passes is spared.
     */
    record Ring(int aim, double startRadius, double speed, double maxRadius, double thickness, double height) implements Volume {
        public double front(int ticksOpen) {
            return Math.min(maxRadius, startRadius + speed * Math.max(0, ticksOpen));
        }
    }

    /** The body itself, grown sideways by {@code inflate}: a charge. */
    record Body(double inflate) implements Volume {
    }
}
