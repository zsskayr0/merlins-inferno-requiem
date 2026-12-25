package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Whoever leaves a mount high over the ground with wings on, on the chest or in a Curios slot, is on them at once, going the way the mount went. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WingsLeapHandler {
    /** Blocks of nothing under the player for the wings to open by themselves; water is ground too. */
    static final double HIGH = 20;
    /** The most a player can be told to move, blocks a tick. */
    static final double MOST = 3.9;
    private static final Map<Player, Leap> LEAPS = new WeakHashMap<>();

    private WingsLeapHandler() {}

    /**
     * The first moments after the saddle. The glide is begun again if it does not hold: the last word of the client from the
     * saddle may still say the player stands on something.
     */
    static final class Leap {
        final Vec3 going;
        private int left = 10, held;
        private Boolean high;

        Leap(Vec3 going) {
            double fast = going.length();
            this.going = fast > MOST ? going.scale(MOST / fast) : going;
        }
        /** Once a tick; whether the wings are to be opened now. */
        boolean opens(boolean seated, boolean gliding, java.util.function.BooleanSupplier height) {
            left--;
            if (high == null && !seated) high = height.getAsBoolean();
            if (seated || !high) left = 0;
            held = gliding ? held + 1 : 0;
            if (held == 3) left = 0;
            return left > 0 && !gliding;
        }
        /** On the first tick of the glide they are given the way again: leaving a saddle sets them down twice, and each time they are stopped. */
        boolean again() { return held == 1; }
        boolean over() { return left <= 0; }
    }

    @SubscribeEvent static void dismount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityMounting() instanceof Player player && !player.level().isClientSide
                && event.getEntityBeingMounted() instanceof LivingEntity mount)
            LEAPS.put(player, new Leap(mount instanceof CreatureMount ours ? ours.going() : mount.getKnownMovement()));
    }
    @SubscribeEvent static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (LEAPS.isEmpty() || player.level().isClientSide) return;
        Leap leap = LEAPS.get(player);
        if (leap == null) return;
        if (leap.opens(player.isPassenger(), player.isFallFlying(), () -> high(player)) && player.isAlive() && !player.isSpectator() && !player.getAbilities().flying) {
            player.setOnGround(false);
            if (player.tryToStartFallFlying()) push(player, leap.going);
        } else if (leap.again()) push(player, leap.going);
        if (leap.over()) LEAPS.remove(player);
    }
    private static void push(Player player, Vec3 going) {
        player.setDeltaMovement(going);
        player.hurtMarked = true;
    }
    private static boolean high(Player player) {
        var from = player.position().add(0, .1, 0);
        return player.level().clip(new ClipContext(from, from.add(0, -HIGH - .1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player)).getType() == HitResult.Type.MISS;
    }
}
