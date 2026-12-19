package dev.zsskayr.merlins_inferno.mark.prophet;

import com.mojang.serialization.Codec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * The Prophet's state on the player. All of it belongs to the player, not to the Mark item.
 * <ul>
 *     <li>Fervor and embers are saved but not kept through death: a death empties them.</li>
 *     <li>The Silence of El (time left, last transgression, streak) is saved and kept through death, so neither a death, a
 *     relog nor taking the Mark off and on again shortens it.</li>
 *     <li>The Offering's cooldown and the last blow are saved and kept, so a relog or a death does not reset them.</li>
 * </ul>
 */
public final class ProphetAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Merlins_inferno.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> FERVOR =
            ATTACHMENT_TYPES.register("prophet_fervor", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> EMBERS =
            ATTACHMENT_TYPES.register("prophet_embers", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());
    /** Game time of the next contact step; not saved, it simply restarts. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> NEXT_STEP_AT =
            ATTACHMENT_TYPES.register("prophet_next_step_at", () -> AttachmentType.builder(() -> 0L).build());
    /** Game time of the last blow the bearer gave or took. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> LAST_COMBAT_AT =
            ATTACHMENT_TYPES.register("prophet_last_combat_at", () -> AttachmentType.builder(() -> Long.MIN_VALUE / 2)
                    .serialize(Codec.LONG).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> SMITE_READY_AT =
            ATTACHMENT_TYPES.register("prophet_smite_ready_at", () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> OFFERING_READY_AT =
            ATTACHMENT_TYPES.register("prophet_offering_ready_at", () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG).copyOnDeath().build());
    /** Game time from which the Aegis may take a blow again; not saved, it is a matter of ticks. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> AEGIS_READY_AT =
            ATTACHMENT_TYPES.register("prophet_aegis_ready_at", () -> AttachmentType.builder(() -> 0L).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> SILENCE_TICKS =
            ATTACHMENT_TYPES.register("prophet_silence_ticks", () -> AttachmentType.builder(() -> 0)
                    .serialize(Codec.INT).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Long>> LAST_TRANSGRESSION_AT =
            ATTACHMENT_TYPES.register("prophet_last_transgression_at", () -> AttachmentType.builder(() -> Silence.NEVER)
                    .serialize(Codec.LONG).copyOnDeath().build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> TRANSGRESSION_STREAK =
            ATTACHMENT_TYPES.register("prophet_transgression_streak", () -> AttachmentType.builder(() -> 0)
                    .serialize(Codec.INT).copyOnDeath().build());

    private ProphetAttachments() {
    }

    public static void register(IEventBus bus) {
        ATTACHMENT_TYPES.register(bus);
    }
}
