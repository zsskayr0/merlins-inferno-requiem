package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Intent;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;

/** One server-side sample per travel tick, even when a network burst contains press and release. */
public final class HydeInputBuffer {
    public static final int BITE = 32, CHARGE = 64, FREE_LOOK = 128, RUN = 256, CANCEL = 512, VALID_FLAGS = 511 | 1024 | 2048;
    /** It goes by itself, or is kept at its pace: how far forward is then a share of what it burns low at, and whether it does is as {@link #EMBERS} says. */
    public static final int PACED = 1024, EMBERS = 2048;
    private static final int TIMEOUT = 10;
    /** A bound leaves the ground for a few ticks over every ledge and drop: a jump asked for just then still counts. */
    public static final int COYOTE_TICKS = 5;
    /** A press this soon before landing is kept and used on touching down. */
    public static final int BUFFER_TICKS = 5;
    private long footingAt = -1, pressedAt = -1;
    private boolean heldOver;
    private Intent latest;
    private int held, pending, received;
    private long timestamp;
    private long jumpStart = -1;
    private boolean freeLook, paced, embers;

    public record Sample(Intent intent, boolean bite, boolean charge, Jump launch) {}

    public void offer(Intent next, int flags, long now) {
        if (flags == CANCEL) { clear(); return; }
        if (!next.finite() || (flags & ~VALID_FLAGS) != 0) return;
        if (latest == null || now != timestamp) received = 0;
        if (received >= 8) return;
        if (latest != null && !fresh(now)) { pending = 0; jumpStart = pressedAt = -1; }
        received++;
        latest = next.sanitized();
        freeLook = (flags & FREE_LOOK) != 0;
        paced = (flags & PACED) != 0;
        embers = paced && (flags & EMBERS) != 0;
        timestamp = now;
        int buttons = (next.jump() ? 8 : 0) | (next.toggleGlide() ? 16 : 0) | (flags & (BITE | CHARGE));
        pending |= buttons & ~held;
        held = buttons;
    }

    public boolean fresh(long now) {
        return latest != null && now >= timestamp && now - timestamp <= TIMEOUT;
    }

    public boolean chargeHeld(long now) { return fresh(now) && (held & CHARGE) != 0; }
    /** The jump key as it is now, held or not: a swimmer rises for as long as it is down. */
    public boolean jumpHeld(long now) { return fresh(now) && (held & 8) != 0; }
    /** The breath key as it is now. */
    public boolean breathHeld(long now) { return fresh(now) && (held & 16) != 0; }
    /** Whether it is being asked to go forward. */
    public boolean running(long now) { return fresh(now) && latest.forward() > 0; }
    public boolean freeLook(long now) { return fresh(now) && freeLook; }
    public boolean paced(long now) { return fresh(now) && paced; }
    public boolean embers(long now) { return fresh(now) && embers; }

    /** How full the jump being held is, from 0 to 1, or -1 when none is. */
    public float charge(long now) {
        return jumpStart < 0 ? -1 : Jump.chargeFor(now - jumpStart);
    }

    public Sample poll(long now, float yaw, boolean grounded, boolean stationary) {
        int pressed = pending;
        pending = 0;
        if (!fresh(now)) {
            jumpStart = pressedAt = -1;
            return new Sample(Intent.idle(yaw), false, false, Jump.NONE);
        }
        if ((pressed & 8) != 0) pressedAt = now;
        if (grounded) footingAt = now;
        boolean footing = footingAt >= 0 && now - footingAt <= COYOTE_TICKS;
        if (!footing) {
            // Off the ground for real: the charge is lost, but a key still held starts again on landing.
            if (jumpStart >= 0) heldOver = true;
            jumpStart = -1;
        } else if (jumpStart < 0 && (heldOver && latest.jump()
                || pressedAt >= 0 && (latest.jump() || now - pressedAt <= BUFFER_TICKS))) {
            jumpStart = now;
            pressedAt = -1;
            heldOver = false;
        }
        if (!latest.jump()) heldOver = false;
        Jump launch = Jump.NONE;
        if (jumpStart >= 0 && !latest.jump()) {
            launch = Jump.forTicks(now - jumpStart);
            jumpStart = -1;
            footingAt = -1; // one jump per footing
        }
        boolean lockYaw = freeLook || stationary && latest.forward() == 0 && latest.strafe() == 0;
        return new Sample(new Intent(latest.forward(), latest.strafe(), lockYaw ? yaw : latest.yaw(), latest.sprint(),
                latest.drift(), latest.brake(), (pressed & 8) != 0, (pressed & 16) != 0, latest.run()),
                (pressed & BITE) != 0, (pressed & CHARGE) != 0, launch);
    }

    public void clear() {
        latest = null;
        jumpStart = footingAt = pressedAt = -1;
        heldOver = false;
        held = pending = received = 0;
    }
}
