package dev.zsskayr.merlins_inferno.registry;

import com.mojang.serialization.Codec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.SanctifiedProgress;

/**
 * Central registry for every NeoForge data attachment this mod adds. First use of the attachment
 * system in this mod - previously nothing needed per-entity custom state.
 */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Merlins_inferno.MODID);

    /** Brightness of the carried Dawn flame, shared with the carrier's shader and observers' belt renderers. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> WITCHLIGHT_HAND_LIGHT =
            ATTACHMENT_TYPES.register("witchlight_hand_light", () -> AttachmentType.builder(() -> 0)
                    .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());

    /** See {@link SanctifiedProgress} - deliberately not serialized, this is throwaway state. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<SanctifiedProgress>> SANCTIFIED_PROGRESS =
            ATTACHMENT_TYPES.register("sanctified_progress", () -> AttachmentType.builder(SanctifiedProgress::new).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<SanctifiedProgress>> DEMONIFIED_PROGRESS =
            ATTACHMENT_TYPES.register("demonified_progress", () -> AttachmentType.builder(SanctifiedProgress::new).build());

    /** Set when the player died holding a Pandora Box: it is handed back on respawn (see PandoraHandler). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> RETURN_PANDORA_BOX =
            ATTACHMENT_TYPES.register("return_pandora_box", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());

    /** Set once the player has ever held a Sylvan Scrap: it opens the Druid's tool and enchantment trades. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> SYLVAN_UNLOCKED =
            ATTACHMENT_TYPES.register("rowanwood_unlocked", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());

    /** Where a player stood when they last entered Oblivion; the arrival portal brings them back there. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<net.minecraft.core.GlobalPos>> OBLIVION_ORIGIN =
            ATTACHMENT_TYPES.register("oblivion_origin", () -> AttachmentType.builder(() -> net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, net.minecraft.core.BlockPos.ZERO))
                    .serialize(net.minecraft.core.GlobalPos.CODEC).copyOnDeath().build());

    /** Where a player stood when they last entered El'ysium; the arrival portal brings them back there. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<net.minecraft.core.GlobalPos>> ELYSIUM_ORIGIN =
            ATTACHMENT_TYPES.register("elysium_origin", () -> AttachmentType.builder(() -> net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, net.minecraft.core.BlockPos.ZERO))
                    .serialize(net.minecraft.core.GlobalPos.CODEC).copyOnDeath().build());

    /** The spot in El'ysium a player last arrived at: only the portal there leads back to {@link #ELYSIUM_ORIGIN}; any other opens at its own coordinates. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<net.minecraft.core.BlockPos>> ELYSIUM_GATE =
            ATTACHMENT_TYPES.register("elysium_gate", () -> AttachmentType.builder(() -> net.minecraft.core.BlockPos.ZERO)
                    .serialize(net.minecraft.core.BlockPos.CODEC).copyOnDeath().build());

    /** The places a player has saved for their wyverns to fly to. Only that player is told of them. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<java.util.List<dev.zsskayr.merlins_inferno.entity.wyvern.SavedPlace>>> WYVERN_PLACES =
            ATTACHMENT_TYPES.register("wyvern_places", () -> AttachmentType.<java.util.List<dev.zsskayr.merlins_inferno.entity.wyvern.SavedPlace>>builder(() -> java.util.List.of())
                    .serialize(dev.zsskayr.merlins_inferno.entity.wyvern.SavedPlace.CODEC.listOf()).copyOnDeath()
                    .sync((holder, to) -> holder == to, dev.zsskayr.merlins_inferno.entity.wyvern.SavedPlace.STREAM.apply(net.minecraft.network.codec.ByteBufCodecs.list())).build());

    /** The map waypoints among a player's favorites, by their keys (client MapPlaces); the maps themselves are only on that player's machine. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<java.util.List<String>>> WYVERN_STARS =
            ATTACHMENT_TYPES.register("wyvern_stars", () -> AttachmentType.<java.util.List<String>>builder(() -> java.util.List.of())
                    .serialize(Codec.STRING.listOf()).copyOnDeath()
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8.apply(net.minecraft.network.codec.ByteBufCodecs.list())).build());

    /** Level attachment: the world day Ostara was last called to a Rowanwood tree (see OstaraSpawnHandler). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> OSTARA_LAST_DAY =
            ATTACHMENT_TYPES.register("ostara_last_day", () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG).build());

    /** Ticks of wings boost a player still has left (see WingsItem). Throwaway state: not saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> WINGS_BOOST_TICKS =
            ATTACHMENT_TYPES.register("wings_boost_ticks", () -> AttachmentType.builder(() -> 0).build());
    /** One timestamp per impulse lets tracking clients play the same frame without sending each tick. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> WINGS_BOOST_UNTIL =
            ATTACHMENT_TYPES.register("wings_boost_until", () -> AttachmentType.builder(() -> 0L)
                    .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG).build());
    /** Vanilla does not send another player's ability-flight flag to spectators of that player. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> WINGS_ABILITY_FLIGHT =
            ATTACHMENT_TYPES.register("wings_ability_flight", () -> AttachmentType.builder(() -> false)
                    .sync(net.minecraft.network.codec.ByteBufCodecs.BOOL).build());
    /** Game time until which a player's Gracious Halo boost lasts (see GraciousHaloItem). Throwaway state: not saved, but synced so the halo can glow blue for everyone while it lasts. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> HALO_BOOST_UNTIL =
            ATTACHMENT_TYPES.register("halo_boost_until", () -> AttachmentType.builder(() -> 0L)
                    .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG).build());
    /** Held by a Verdant's roots (event.RootedHandler keeps it). A mob's effects are not told to clients, and they draw the roots. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> ROOTED =
            ATTACHMENT_TYPES.register("rooted", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL)
                    .sync(net.minecraft.network.codec.ByteBufCodecs.BOOL).build());
    /** Game time at which the wings' cooldown ends, kept so it can run faster on the ground (see WingsItem). Not saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> WINGS_READY_AT =
            ATTACHMENT_TYPES.register("wings_ready_at", () -> AttachmentType.builder(() -> 0L).build());

    /** Item id of the Mark the player bears, "" for none; the source of truth for Marks (see MarkHelper). Soulbound: kept on death. Synced, so the client can draw what a Mark does to the HUD. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<String>> EQUIPPED_MARK =
            ATTACHMENT_TYPES.register("equipped_mark", () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).copyOnDeath()
                    .sync(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8).build());

    /** Mark of Cain: the game time by which the bearer must have killed something (0 = not started; see MarkOfCainHandler). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> CAIN_KILL_DEADLINE =
            ATTACHMENT_TYPES.register("cain_kill_deadline", () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).copyOnDeath().build());
    /** Mark of Cain: the game time of the next roll for "Mark of the Murder". */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> CAIN_MURDER_AT =
            ATTACHMENT_TYPES.register("cain_murder_at", () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).copyOnDeath().build());
    /** Mark of Cain: whether "Mark of the Murder" is waiting for the next blow its bearer takes. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> CAIN_MURDER_ARMED =
            ATTACHMENT_TYPES.register("cain_murder_armed", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());
    /** Mark of the Damned: game time of the last time the Mark refused its bearer's death; 0 when never. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> CAIN_REVIVE_AT =
            ATTACHMENT_TYPES.register("cain_revive_at", () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG).copyOnDeath().build());
    /** Mark of the Damned: revivals in a row (each within 20 min of the last); 0 once the streak is over. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> CAIN_REVIVE_COUNT =
            ATTACHMENT_TYPES.register("cain_revive_count", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).copyOnDeath().build());

    /** Dark Coven: game time up to which a held right-click keeps the coven going; -1 when it is not in "hold" mode. Not saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> COVEN_HOLD_UNTIL =
            ATTACHMENT_TYPES.register("coven_hold_until", () -> AttachmentType.builder(() -> -1L).build());
    /** Dark Coven: game time of the last right-click, to tell a fresh press from the repeats of a held button. Not saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> COVEN_LAST_USE =
            ATTACHMENT_TYPES.register("coven_last_use", () -> AttachmentType.builder(() -> -100L).build());

    /** Dark Coven swords a player died holding: handed back on respawn (see DarkCovenKeepHandler). Throwaway, not saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>>> KEPT_COVENS =
            ATTACHMENT_TYPES.register("kept_covens", () -> AttachmentType.builder(() -> (java.util.List<net.minecraft.world.item.ItemStack>) new java.util.ArrayList<net.minecraft.world.item.ItemStack>()).build());

    /** Chunk attachment: set once the Arganite vein retrogen has run on the chunk (see ArganiteRetrogen). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> ARGANITE_VEINS_DONE =
            ATTACHMENT_TYPES.register("arganite_veins_done", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    /** Chunk attachment: set once the Oblivion's Red Lyrium spikes have been rolled on the chunk (see RedLyriumSpikeRetrogen). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> RED_SPIKES_DONE =
            ATTACHMENT_TYPES.register("red_spikes_done", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    /**
     * The Excalibur a player's awakening took out of their inventory (entity.ExcaliburAwakening), until it is put back.
     * Saved and kept through death, so a ritual cut short by death, logout or a crash still gives the sword back.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<net.minecraft.world.item.ItemStack>> EXCALIBUR_HELD =
            ATTACHMENT_TYPES.register("excalibur_held", () -> AttachmentType.builder(() -> net.minecraft.world.item.ItemStack.EMPTY)
                    .serialize(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC).copyOnDeath().build());

    /** Gehenna's Bloody (event.GehennaHandler): blows left of the fed boon, the tick the frenzy runs out, the last damage dealt. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> GEHENNA_FED =
            ATTACHMENT_TYPES.register("gehenna_fed", () -> AttachmentType.builder(() -> 0).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> GEHENNA_FRENZY_UNTIL =
            ATTACHMENT_TYPES.register("gehenna_frenzy_until", () -> AttachmentType.builder(() -> 0L).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Float>> GEHENNA_LAST_DAMAGE =
            ATTACHMENT_TYPES.register("gehenna_last_damage", () -> AttachmentType.builder(() -> 0.0F).build());

    private ModAttachments() {
    }

    /** The route a player swore at a Covenant Stone ("" = none); see covenant.Covenants. Synced to its owner only. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<String>> COVENANT =
            ATTACHMENT_TYPES.register("covenant", () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).copyOnDeath()
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8).build());
    /** The Circle of the stone the Covenant was last sworn at (2 or 3; 0 = unset, read as 2 for oaths from before tiers). Synced to its owner only. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> COVENANT_TIER =
            ATTACHMENT_TYPES.register("covenant_tier", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).copyOnDeath()
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());

    /** On the Overworld: set when a new world picks its spawn, cleared once the spawn Covenant shrine is built. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> COVENANT_SHRINE_PENDING =
            ATTACHMENT_TYPES.register("covenant_shrine_pending", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    /** Game time the player last woke from a bed: a pending celestial manifestation prefers that moment (see celestial.CelestialPursuitHandler). Throwaway, not saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> CELESTIAL_WOKE_AT =
            ATTACHMENT_TYPES.register("celestial_woke_at", () -> AttachmentType.builder(() -> Long.MIN_VALUE).build());

    /** The players who hurt a boss of the reward_chest_bosses tag: only they may open its reward chest (see event.BossChestAccess). Saved with the boss. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<java.util.Set<java.util.UUID>>> BOSS_PARTICIPANTS =
            ATTACHMENT_TYPES.register("boss_participants", () -> AttachmentType.<java.util.Set<java.util.UUID>>builder(() -> new java.util.HashSet<>())
                    .serialize(net.minecraft.core.UUIDUtil.STRING_CODEC.listOf()
                            .<java.util.Set<java.util.UUID>>xmap(java.util.HashSet::new, java.util.ArrayList::new)).build());

    /** How a mount's bond has gone since it had its owner, for the line on its profile. Saved with the mount. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<dev.zsskayr.merlins_inferno.entity.creature.BondHistory>> BOND_HISTORY =
            ATTACHMENT_TYPES.register("bond_history", () -> AttachmentType.builder(() -> new dev.zsskayr.merlins_inferno.entity.creature.BondHistory())
                    .serialize(dev.zsskayr.merlins_inferno.entity.creature.BondHistory.CODEC).build());

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
