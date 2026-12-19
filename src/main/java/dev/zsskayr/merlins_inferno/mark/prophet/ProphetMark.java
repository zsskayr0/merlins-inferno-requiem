package dev.zsskayr.merlins_inferno.mark.prophet;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.mark.MarkHelper;
import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * The Mark of the Prophet's shared pieces: who bears it, the Smite's damage types, the server's {@link EchoLedger} and the reading
 * and writing of the player's {@link Fervor} and {@link Silence}. The behaviour lives in {@link ProphetHandler} and
 * {@link DivineSmite}.
 */
public final class ProphetMark {
    public static final ResourceKey<DamageType> SMITE = key("divine_smite");
    /** The same light, through armor (Fervor IV and up). */
    public static final ResourceKey<DamageType> SMITE_PIERCING = key("divine_smite_piercing");

    /** Demons and the undead: a Rebuke makes them flee instead of holding them. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> REBUKE_FLEES = net.minecraft.tags.TagKey.create(
            Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "rebuke_flees"));
    /** Bosses: a Rebuke only interrupts them. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> REBUKE_BOSS = net.minecraft.tags.TagKey.create(
            Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "rebuke_boss"));

    /** Server-side memory of the bearers' Echo and consecrations; cleared when the server stops. */
    public static final EchoLedger ECHO = new EchoLedger();

    private ProphetMark() {
    }

    private static ResourceKey<DamageType> key(String path) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path));
    }

    public static boolean bears(LivingEntity entity) {
        return MarkHelper.hasMark(entity, ModItems.MARK_OF_THE_PROPHET.get());
    }

    public static boolean isSmite(DamageSource source) {
        return source.is(SMITE) || source.is(SMITE_PIERCING);
    }

    public static ProphetSettings settings() {
        return ProphetConfig.settings();
    }

    // --- the relic ---

    /** The best Lyrium the player carries for the Fervor: a relic in the off hand first, else Raw anywhere. */
    public static Fervor.Relic relic(Player player) {
        ItemStack off = player.getOffhandItem();
        if (off.is(ModItems.LYRIUM_REFINED.get())) {
            return Fervor.Relic.REFINED;
        }
        if (off.is(ModItems.LYRIUM_RAW.get()) || off.is(ModItems.LYRIUM_IMPURE.get())) {
            return Fervor.Relic.RAW;
        }
        if (player.getInventory().contains(new ItemStack(ModItems.LYRIUM_RAW.get()))) {
            return Fervor.Relic.INVENTORY;
        }
        return Fervor.Relic.NONE;
    }

    /** What an Offering of the off-hand stack gives; 0 when it is no Lyrium the Offering takes. */
    public static int offeringGain(ItemStack offhand, ProphetSettings s) {
        if (offhand.is(ModItems.LYRIUM_REFINED.get())) {
            return s.offeringRefinedGain();
        }
        if (offhand.is(ModItems.LYRIUM_RAW.get()) || offhand.is(ModItems.LYRIUM_IMPURE.get())) {
            return s.offeringRawGain();
        }
        return 0;
    }

    // --- the player's state ---

    public static Fervor fervor(Player player) {
        return new Fervor(player.getData(ProphetAttachments.FERVOR), player.getData(ProphetAttachments.EMBERS),
                player.getData(ProphetAttachments.NEXT_STEP_AT));
    }

    public static void save(Player player, Fervor fervor) {
        player.setData(ProphetAttachments.FERVOR, fervor.level());
        player.setData(ProphetAttachments.EMBERS, fervor.embers());
        player.setData(ProphetAttachments.NEXT_STEP_AT, fervor.nextStepAt());
    }

    public static Silence silence(Player player) {
        return new Silence(player.getData(ProphetAttachments.SILENCE_TICKS), player.getData(ProphetAttachments.LAST_TRANSGRESSION_AT),
                player.getData(ProphetAttachments.TRANSGRESSION_STREAK));
    }

    public static void save(Player player, Silence silence) {
        player.setData(ProphetAttachments.SILENCE_TICKS, silence.remainingTicks());
        player.setData(ProphetAttachments.LAST_TRANSGRESSION_AT, silence.lastTransgressionAt());
        player.setData(ProphetAttachments.TRANSGRESSION_STREAK, silence.streak());
    }

    /** The Fervor that counts right now: none while Silenced. */
    public static int fervorLevel(Player player) {
        return silenced(player) ? 0 : player.getData(ProphetAttachments.FERVOR);
    }

    public static boolean silenced(Player player) {
        return player.getData(ProphetAttachments.SILENCE_TICKS) > 0;
    }

    public static void markCombat(Player player, long now) {
        player.setData(ProphetAttachments.LAST_COMBAT_AT, now);
    }

    public static boolean inCombat(Player player, long now, ProphetSettings s) {
        return now - player.getData(ProphetAttachments.LAST_COMBAT_AT) < s.combatTimeoutTicks();
    }
}
