package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Intent;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;

/** One server-side sample per travel tick, even when a network burst contains press and release. */
public final class HydeInputBuffer {
    public static final int BITE = 32, CHARGE = 64, FREE_LOOK = 128, RUN = 256, CANCEL = 512, VALID_FLAGS = 511;
    private static final int TIMEOUT = 10;
    private Intent latest;
    private int held, pending, received;
    private long timestamp;
    private long jumpStart = -1;
    private boolean freeLook;

    public record Sample(Intent intent, boolean bite, boolean charge, Jump launch) {}

    public void offer(Intent next, int flags, long now) {
        if (flags == CANCEL) { clear(); return; }
        if (!next.finite() || (flags & ~VALID_FLAGS) != 0) return;
        if (latest == null || now != timestamp) received = 0;
        if (received >= 8) return;
        if (latest != null && !fresh(now)) { pending = 0; jumpStart = -1; }
        received++;
        latest = next.sanitized();
        freeLook = (flags & FREE_LOOK) != 0;
        timestamp = now;
        int buttons = (next.jump() ? 8 : 0) | (next.toggleGlide() ? 16 : 0) | (flags & (BITE | CHARGE));
        pending |= buttons & ~held;
        held = buttons;
    }

    public boolean fresh(long now) {
        return latest != null && now >= timestamp && now - timestamp <= TIMEOUT;
    }

    public boolean chargeHeld(long now) { return fresh(now) && (held & CHARGE) != 0; }

    public Jump charging(long now) {
        return jumpStart < 0 ? Jump.NONE : Jump.forTicks(now - jumpStart);
    }

    public Sample poll(long now, float yaw, boolean grounded, boolean stationary) {
        int pressed = pending;
        pending = 0;
        if (!fresh(now)) {
            jumpStart = -1;
            return new Sample(Intent.idle(yaw), false, false, Jump.NONE);
        }
        if (!grounded) jumpStart = -1;
        else if ((pressed & 8) != 0) jumpStart = now;
        Jump launch = Jump.NONE;
        if (jumpStart >= 0 && !latest.jump()) {
            launch = charging(now);
            jumpStart = -1;
        }
        boolean lockYaw = freeLook || stationary && latest.forward() == 0 && latest.strafe() == 0;
        return new Sample(new Intent(latest.forward(), latest.strafe(), lockYaw ? yaw : latest.yaw(), latest.sprint(),
                latest.drift(), latest.brake(), (pressed & 8) != 0, (pressed & 16) != 0, latest.run()),
                (pressed & BITE) != 0, (pressed & CHARGE) != 0, launch);
    }

    public void clear() {
        latest = null;
        jumpStart = -1;
        held = pending = received = 0;
    }
}
