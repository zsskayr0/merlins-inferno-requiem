package dev.zsskayr.merlins_inferno.item.wyvern;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Whom the things made of a wyvern work on: never their bearer, nor what is theirs or on their side. */
public final class Foes {
    private Foes() {}

    public static boolean fair(Entity by, LivingEntity victim) {
        if (victim == by || !victim.isAlive() || victim.isInvulnerable() || victim.isSpectator() || victim instanceof ArmorStand) return false;
        if (by == null) return true;
        if (victim.isPassengerOfSameVehicle(by) || victim.hasPassenger(by)) return false;
        if (victim instanceof OwnableEntity pet && by.getUUID().equals(pet.getOwnerUUID())) return false;
        if (victim instanceof Player other && by instanceof Player player && !player.canHarmPlayer(other)) return false;
        return !by.isAlliedTo(victim);
    }
    /** Of those, only what means them harm. */
    public static boolean hostile(Player by, LivingEntity victim) {
        return fair(by, victim) && victim instanceof Mob mob && (victim instanceof Enemy || mob.getTarget() == by);
    }
}
