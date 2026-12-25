package dev.zsskayr.merlins_inferno.entity.creature.editor;

import static dev.zsskayr.merlins_inferno.entity.creature.editor.BeastSheet.*;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.ProfileReading;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.IndividualityWeights;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeHabitat;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernRoster;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The server's side of the Beast Editor: who may use it, what a creature is now, and the changes themselves. */
public final class BeastEdits {
    private static final double REACH = 64;

    private BeastEdits() {}

    /** Asked again for every change: in Creative, editor in hand, the creature alive and at hand. */
    public static boolean may(ServerPlayer player, CreatureMount beast) {
        return player.isCreative() && player.isAlive() && beast.isAlive() && !beast.isRemoved() && beast.level() == player.level()
                && player.isHolding(ModItems.BEAST_EDITOR.get()) && player.distanceToSqr(beast) <= REACH * REACH;
    }

    public static BeastSheet read(CreatureMount beast, ServerPlayer reader) {
        BeastSheet s = new BeastSheet();
        s.name = beast.hasCustomName() ? beast.getCustomName().getString() : "";
        s.dyes = Beasts.dyes(beast);
        s.female = beast.female();
        s.age = Beasts.age(beast);
        s.nature = beast.individuality().encode();
        s.health = beast.getHealth() / Math.max(1, beast.getMaxHealth());
        s.stamina = beast.mountStamina() / (float) Math.max(1, beast.mountMaxStamina());
        s.hunger = (float) beast.vitals().hunger();
        s.shielded = beast.isInvulnerable();
        if (beast instanceof HydeEntity hyde) s.litter = hyde.kin().gestation();
        if (beast instanceof KrandalEntity krandal) s.rounds = reader.getUUID().equals(krandal.taming().challenger()) ? krandal.taming().rounds() : 0;
        s.owner = beast.getOwnerUUID();
        s.bond = beast.friendship().ordinal();
        s.order = beast.activeOrder().ordinal();
        s.hunting = beast.vitals().allowHunting();
        var note = WyvernRoster.get(reader.server).of(beast.getUUID());
        s.stays = note != null && note.keeps;
        return s;
    }

    /** Whose first, since the bond and the orders hang on it; the body before what it holds. Whatever does not fit is left as it was. */
    public static void apply(CreatureMount beast, BeastSheet s, int parts, ServerPlayer editor) {
        if ((parts & RANDOM) != 0) {
            randomize(beast);
            return;
        }
        if ((parts & NAME) != 0) {
            String name = properName(s.name);
            if (name != null) beast.setCustomName(name.isEmpty() ? null : Component.literal(name));
        }
        if ((parts & OWNER) != 0 && knows(editor, beast, s.owner)) beast.setKeeper(s.owner);
        if ((parts & BOND) != 0 && s.bond >= 0 && s.bond < CreatureBond.Friendship.values().length) {
            beast.bond().set(CreatureBond.Friendship.values()[s.bond]);
            // No longer trusting enough for what it was at.
            if (beast.isTame() && !beast.activeOrder().available(beast.friendship())) beast.setOrder(HydeBehaviour.Order.STAY);
            beast.note.used();
        }
        if ((parts & ORDER) != 0 && beast.isTame() && s.order >= 0 && s.order < HydeBehaviour.Order.values().length)
            beast.setOrder(HydeBehaviour.Order.values()[s.order]);
        if ((parts & COAT) != 0) Beasts.dyes(beast, s.dyes);
        if ((parts & SEX) != 0) Beasts.female(beast, s.female);
        if ((parts & AGE) != 0 && s.age >= 0) Beasts.age(beast, s.age);
        if ((parts & NATURE) != 0) {
            String species = Beasts.species(beast);
            Individuality next = Individuality.decode(s.nature, species);
            if (next != null && !next.traits().isEmpty()) Beasts.nature(beast, next);
        }
        if ((parts & HEALTH) != 0) beast.setHealth(Math.max(1, (float) held(s.health, 0, 1) * beast.getMaxHealth()));
        if ((parts & STAMINA) != 0) beast.setStaminaShare(held(s.stamina, 0, 1));
        if ((parts & HUNGER) != 0) beast.vitals().hunger(held(s.hunger, 0, 100));
        if ((parts & SHIELD) != 0) beast.setInvulnerable(s.shielded);
        if ((parts & LITTER) != 0 && beast instanceof HydeEntity hyde) litter(hyde, s.litter);
        if ((parts & ROUNDS) != 0 && beast instanceof KrandalEntity krandal && !krandal.owned()) krandal.taming().won(editor.getUUID(), s.rounds);
        if ((parts & HUNTING) != 0) beast.vitals().allowHunting(s.hunting);
        if ((parts & STAYS) != 0) WyvernCalls.keep(editor, beast.getUUID(), s.stays);
    }

    /** Nobody, someone who is here, or the owner it had: never an id made up by a client. */
    private static boolean knows(ServerPlayer editor, CreatureMount beast, UUID owner) {
        return owner == null || editor.server.getPlayerList().getPlayer(owner) != null
                || editor.server.getProfileCache() != null && editor.server.getProfileCache().get(owner).isPresent();
    }

    /** As HydeBreeding#carry would leave her. The father, when there was one, is kept while the birth is only moved. */
    private static void litter(HydeEntity hyde, int ticks) {
        var kin = hyde.kin();
        if (ticks > 0 && !mayCarry(hyde)) return;
        kin.gestation(Math.clamp(ticks, 0, litterMost(hyde)));
        if (ticks > 0 && kin.litterCoat().isEmpty()) kin.litter(kin.sire(), hyde.coat().id());
    }
    /** A birth needs a grown mother with an owner for the cub to belong to. */
    private static boolean mayCarry(HydeEntity hyde) { return hyde.female() && !hyde.young() && hyde.owned(); }
    public static int litterMost(CreatureMount beast) {
        return beast instanceof HydeEntity ? Math.max(1, HydeHabitat.of(beast.level().dimension()).gestation()) : 0;
    }

    private static void randomize(CreatureMount beast) {
        var random = beast.getRandom();
        String species = Beasts.species(beast);
        Beasts.anyCoat(beast, random);
        Beasts.female(beast, random.nextBoolean());
        if (Beasts.age(beast) >= 0) Beasts.age(beast, Beasts.anyAge(beast, random));
        Beasts.nature(beast, IndividualityWeights.of(species).roll(species, random));
    }

    /** What it comes to, in the profile's own words; read here since not every attribute is known to a client. */
    public static List<ProfileReading> readings(CreatureMount beast) {
        List<ProfileReading> all = new ArrayList<>();
        all.add(new ProfileReading("Length", null, beast.bodyLength(), beast.bodyLength(), "%s blocks"));
        if (!(beast instanceof HydeEntity hyde)) {
            all.addAll(beast.readings(false));
            all.addAll(beast.readings(true));
            return all;
        }
        var t = hyde.tuning();
        double jump = Jump.MAX_HEIGHT * t.jumpPower() * HydeAge.bound(hyde.ageTicks()), rest = 20;
        reading(all, "Maximum health", CreatureStat.MAX_HEALTH, hyde.getMaxHealth(), "%s");
        reading(all, "Maximum stamina", CreatureStat.MAX_STAMINA, hyde.mountMaxStamina(), "%s");
        reading(all, "Bite damage", CreatureStat.ATTACK_DAMAGE, hyde.getAttributeValue(Attributes.ATTACK_DAMAGE), "%s");
        reading(all, "Knockback resistance", CreatureStat.KNOCKBACK_RESISTANCE, 100 * hyde.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), "%s%%");
        reading(all, "Sprint speed", CreatureStat.SPRINT_SPEED, t.sprintSpeed() * 20, "%s blocks/s");
        reading(all, "Jump height", CreatureStat.JUMP_POWER, jump, "%s blocks");
        reading(all, "Saddle", null, hyde.rideable() ? 1 : 0, "yes");
        reading(all, "Armor slot", null, hyde.armorable() ? 1 : 0, "yes");
        reading(all, "Toughness", CreatureStat.ARMOR_TOUGHNESS, hyde.getAttributeValue(Attributes.ARMOR_TOUGHNESS), "%s");
        reading(all, "Healing", CreatureStat.HEALING, 100 * t.healing(), "%s%%");
        reading(all, "Recovery at rest", CreatureStat.STAMINA_RECOVERY, rest * t.recovery(), "%s/s");
        reading(all, "Acceleration", CreatureStat.ACCELERATION, 100 * t.handling().acceleration(), "%s%%");
        reading(all, "Turning", CreatureStat.TURN_CONTROL, 100 * t.handling().turn(), "%s%%");
        reading(all, "Momentum", CreatureStat.MOMENTUM_RETENTION, 100 * t.handling().retention(), "%s%%");
        reading(all, "Grip on poor ground", CreatureStat.GRIP, 100 * t.multiplier(CreatureStat.GRIP), "%s%%");
        reading(all, "Sprint cost", CreatureStat.LOCOMOTION_COST, 4 * t.locomotion(), "%s stamina/s");
        reading(all, "Climbing cost", CreatureStat.CLIMB_COST, 4 * t.climb(), "%s stamina/s");
        reading(all, "Charge cost", CreatureStat.CHARGE_COST, t.chargeCost() / 10.0, "%s stamina");
        return all;
    }
    private static void reading(List<ProfileReading> all, String label, CreatureStat stat, double value, String pattern) {
        all.add(new ProfileReading(label, stat, value, value, pattern));
    }
}
