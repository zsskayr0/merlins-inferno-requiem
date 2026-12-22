package dev.zsskayr.merlins_inferno.entity.combat.runtime;

import javax.annotation.Nullable;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.entity.combat.kernel.CombatClock;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveSet;

/**
 * An entity whose fight runs on the combat engine, as either side sees it: everything here is read from synced data, so
 * renderers, effects and tests ask the same questions the server answers.
 */
public interface CombatActor {
    CombatSync combatSync();

    MoveSet moveSet();

    private Entity entity() {
        return (Entity) this;
    }

    private SynchedEntityData data() {
        return entity().getEntityData();
    }

    /** The move under way, or {@code null} between moves. */
    @Nullable
    default MoveDef move() {
        return moveSet().byId(data().get(combatSync().move()));
    }

    /** Grows with every move begun, so two uses of the same move in a row are told apart. */
    default int moveSerial() {
        return data().get(combatSync().serial());
    }

    /** Ticks into the current move, on its own clock. */
    default float moveElapsed(float partial) {
        long now = entity().level().getGameTime();
        return CombatClock.elapsed(now, data().get(combatSync().start()), data().get(combatSync().held())) + partial;
    }

    /** How many ticks the current move has been held so far; it grows on every tick that does not count. */
    default int moveHeld() {
        return data().get(combatSync().held());
    }

    private boolean state(int bit) {
        return (data().get(combatSync().state()) & bit) != 0;
    }

    default boolean airborne() {
        return state(CombatSync.AIR);
    }

    default boolean exposed() {
        return state(CombatSync.EXPOSED);
    }

    /** The current move has frozen its aim. */
    default boolean aimLocked() {
        return state(CombatSync.LOCKED);
    }

    /** The current move could not be carried out and will hurt nobody. */
    default boolean moveAborted() {
        return state(CombatSync.ABORTED);
    }

    /** -1 when the current move goes to the body's left, 1 to its right. */
    default int moveSide() {
        return state(CombatSync.RIGHT) ? 1 : -1;
    }

    default int combatPhase() {
        return data().get(combatSync().state()) >> CombatSync.PHASE_SHIFT & CombatSync.PHASE_MASK;
    }

    /** The facing frozen at the lock. */
    default float lockedYaw() {
        return data().get(combatSync().yaw());
    }

    /** Aim point {@code index} (0 to 2) of the current move, or {@code null} while it is not set. */
    @Nullable
    default Vec3 aim(int index) {
        Vector3f v = data().get(combatSync().aim(index));
        return v.y <= CombatSync.UNSET + 1 ? null : new Vec3(v.x, v.y, v.z);
    }
}
