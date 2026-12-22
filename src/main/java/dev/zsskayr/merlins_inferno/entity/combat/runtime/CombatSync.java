package dev.zsskayr.merlins_inferno.entity.combat.runtime;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import org.joml.Vector3f;

/**
 * The synced fields a fighting body needs, defined by its own entity class and handed here. With them and the shared
 * {@link dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveSet} a client can rebuild the whole action at any moment:
 * which move, when it began and how long it has been held, what was frozen at the lock, and the marks on the ground.
 * Someone who starts watching mid-move receives the same fields and sees the right tick.
 */
public record CombatSync(EntityDataAccessor<Integer> move, EntityDataAccessor<Integer> serial, EntityDataAccessor<Long> start,
                         EntityDataAccessor<Integer> held, EntityDataAccessor<Byte> state, EntityDataAccessor<Float> yaw,
                         EntityDataAccessor<Vector3f> aim0, EntityDataAccessor<Vector3f> aim1, EntityDataAccessor<Vector3f> aim2) {
    /** Bits of {@link #state}. */
    public static final int AIR = 1, EXPOSED = 2, LOCKED = 4, ABORTED = 8, RIGHT = 16, PHASE_SHIFT = 5, PHASE_MASK = 3;
    /** An aim point that was never set travels as this. */
    public static final float UNSET = -100000f;

    public void define(SynchedEntityData.Builder builder) {
        builder.define(move, -1);
        builder.define(serial, 0);
        builder.define(start, 0L);
        builder.define(held, 0);
        builder.define(state, (byte) (1 << PHASE_SHIFT));
        builder.define(yaw, 0f);
        builder.define(aim0, new Vector3f(UNSET));
        builder.define(aim1, new Vector3f(UNSET));
        builder.define(aim2, new Vector3f(UNSET));
    }

    public EntityDataAccessor<Vector3f> aim(int index) {
        return switch (index) {
            case 0 -> aim0;
            case 1 -> aim1;
            default -> aim2;
        };
    }
}
