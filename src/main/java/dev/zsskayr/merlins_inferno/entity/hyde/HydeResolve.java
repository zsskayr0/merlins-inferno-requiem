package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.UUID;

/** A challenge belongs to one player and one uninterrupted encounter. Never persisted as ownership. */
public final class HydeResolve {
    public enum Temper {
        CALM(3, 17, 9), BOLD(4, 12, 13), WARY(2, 22, 7);
        public final int dodges, warning, radius;
        Temper(int dodges, int warning, int radius) {
            this.dodges = dodges;
            this.warning = warning;
            this.radius = radius;
        }
        public static Temper read(String name, UUID id) {
            for (Temper value : values()) if (value.name().equals(name)) return value;
            return values()[Math.floorMod(id.hashCode(), values().length)];
        }
    }
    private UUID challenger;
    private int remaining, window;
    public int remaining() { return remaining; }
    public boolean active() { return challenger != null; }
    public boolean submitted() { return active() && remaining == 0; }
    public boolean matches(UUID player) { return player != null && player.equals(challenger); }
    public boolean canAccept(UUID player) { return submitted() && matches(player); }

    public boolean begin(UUID player, boolean young, Temper temper) {
        if (!young || player == null || active()) return false;
        challenger = player;
        remaining = temper.dodges;
        window = 400;
        return true;
    }
    public boolean evade(UUID player) {
        if (!matches(player) || submitted()) return false;
        if (--remaining == 0) window = 160;
        return true;
    }
    public void tick(boolean nearby) {
        if (active() && (!nearby || --window <= 0)) cancel();
    }
    public void cancel() {
        challenger = null;
        remaining = window = 0;
    }
}
