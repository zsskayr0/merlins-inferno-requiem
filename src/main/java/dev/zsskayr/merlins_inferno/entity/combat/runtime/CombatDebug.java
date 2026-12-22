package dev.zsskayr.merlins_inferno.entity.combat.runtime;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The fight's instruments, for whoever is tuning it: hold time still, walk it a tick at a time, stop the body choosing
 * so one move can be studied, and show an operator the volumes that hurt and the reasons behind each choice. Nothing
 * here changes what a blow does.
 */
public final class CombatDebug {
    private final Set<UUID> watchers = new HashSet<>();
    private final Set<UUID> tracers = new HashSet<>();
    private boolean paused, dummy;
    private int steps;

    /** Whether time stands still this tick; a pending step is spent here. */
    boolean frozen() {
        if (!paused) return false;
        if (steps > 0) {
            steps--;
            return false;
        }
        return true;
    }

    public void pause(boolean on) {
        paused = on;
        steps = 0;
    }

    public boolean paused() {
        return paused;
    }

    public void step(int ticks) {
        paused = true;
        steps += Math.max(1, ticks);
    }

    /** A dummy never chooses a move or takes a link by itself: it only does what it is told. */
    public void dummy(boolean on) {
        dummy = on;
    }

    public boolean dummy() {
        return dummy;
    }

    public boolean overlay(ServerPlayer player, boolean on) {
        return on ? watchers.add(player.getUUID()) : watchers.remove(player.getUUID());
    }

    public boolean trace(ServerPlayer player, boolean on) {
        return on ? tracers.add(player.getUUID()) : tracers.remove(player.getUUID());
    }

    public boolean watched() {
        return !watchers.isEmpty();
    }

    /** A point of a volume, shown only to those watching. */
    void mark(ServerLevel level, ParticleOptions particle, Vec3 at) {
        for (Iterator<UUID> it = watchers.iterator(); it.hasNext(); ) {
            if (!(level.getServer().getPlayerList().getPlayer(it.next()) instanceof ServerPlayer player)) {
                it.remove();
                continue;
            }
            level.sendParticles(player, particle, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** The running state, on the action bar of those watching. */
    void status(ServerLevel level, String line) {
        for (UUID id : watchers) {
            if (level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer player) {
                player.displayClientMessage(Component.literal(line), true);
            }
        }
    }

    /** A decision, in the chat of those tracing. */
    void trace(ServerLevel level, String line) {
        for (Iterator<UUID> it = tracers.iterator(); it.hasNext(); ) {
            if (!(level.getServer().getPlayerList().getPlayer(it.next()) instanceof ServerPlayer player)) {
                it.remove();
                continue;
            }
            player.sendSystemMessage(Component.literal("[combat] " + line));
        }
    }

    boolean tracing() {
        return !tracers.isEmpty();
    }
}
