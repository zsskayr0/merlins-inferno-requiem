package dev.zsskayr.merlins_inferno.entity.creature;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What every tamed mount of the mod is to the systems they share: the intent channel, the orders, the Creature Profile,
 * the mount HUD and the rider's camera. The Hyde was the first and its methods are the contract; the Krandal is the
 * second. A species keeps its own movement, combat, taming and animation.
 */
public abstract class CreatureMount extends TamableAnimal implements MountVitals {
    protected CreatureMount(EntityType<? extends CreatureMount> type, Level level) { super(type, level); }

    // ---- who it is
    public abstract Individuality individuality();
    public Personality personality() { return individuality().personality(); }
    /** The traits' sum, as the profile breaks its readings down. */
    public abstract StatSheet traitSheet();
    /** Coat, breed or colour, as the profile's heading names it. */
    public abstract Component coatName();
    /** A file under textures/gui/mount_hud, without its extension. */
    public abstract String portrait();
    public abstract String ageStageKey();
    public abstract double ageDays();
    public abstract double growthProgress();
    /** Blocks from nose to tail at the size it is now, for the profile. */
    public double bodyLength() { return getBbWidth(); }
    public abstract boolean female();
    /** What the profile calls a stat on this species: the Hyde's charge is the Krandal's roll. */
    public String statKey(CreatureStat stat) { return "stat.merlins_inferno." + stat.id(); }

    // ---- how it is doing
    public abstract int hungerShown();
    public abstract boolean huntingAllowed();
    /** Hunger a piece of this gives back; 0 when it is not food to this species. */
    public abstract int foodValue(ItemStack stack);
    public abstract int sharedExperiences();
    public abstract int requiredExperiences();
    /** The profile's second page when the species does not draw its own: condition first, then movement. */
    public List<ProfileReading> readings(boolean movement) { return List.of(); }

    // ---- tack
    public abstract boolean hasSaddle();
    public abstract ItemStack getSaddleItem();
    public abstract void setSaddleItem(ItemStack stack);
    public abstract boolean isSaddleItem(ItemStack stack);
    public abstract int youthSeconds();
    public abstract int armorYouthSeconds();

    // ---- its owner's say
    public abstract boolean mayRide(Player player);
    public abstract boolean canReceiveOrder(Player player);
    public abstract HydeBehaviour.Order activeOrder();
    public abstract void receiveOrder(Player player, int choice);
    public abstract void requestHunting(Player player, boolean allow);
    public abstract void feedFromCursor(Player player);
    public abstract void openProfile(ServerPlayer owner);
    /** The rider's intent, straight from the network: validated here, used by the server's own physics. */
    public abstract void acceptInput(Player sender, HydeLocomotion.Intent intent, int flags);

    // ---- what the rider's view reads
    public abstract float groundSpeed();
    /** How far it stands up a wall, 0 to 1; only a climber ever does. */
    public float wallAmount(float partial) { return 0; }
}
