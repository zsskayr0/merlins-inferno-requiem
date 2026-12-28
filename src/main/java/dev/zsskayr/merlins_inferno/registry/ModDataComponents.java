package dev.zsskayr.merlins_inferno.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/** Item data components this mod adds. */
public final class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Merlins_inferno.MODID);

    /** What a Dark Coven has killed while invoked, for the stage it is at. A sword that has moved up a stage starts over (see item.DarkCovenItem). */
    public record CovenTraining(int stage, int kills) {
        public static final Codec<CovenTraining> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("stage").forGetter(CovenTraining::stage),
                Codec.INT.fieldOf("kills").forGetter(CovenTraining::kills)).apply(i, CovenTraining::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, CovenTraining> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CovenTraining::stage, ByteBufCodecs.VAR_INT, CovenTraining::kills, CovenTraining::new);
    }

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CovenTraining>> COVEN_TRAINING = DATA_COMPONENTS.register("coven_training",
            () -> DataComponentType.<CovenTraining>builder().persistent(CovenTraining.CODEC).networkSynchronized(CovenTraining.STREAM_CODEC).build());

    /**
     * The stage a Dark Coven has finished training for: set once its kills reach what that stage asks, and what the
     * smithing recipes look for in the base sword (a stage-III sword with 2 here is ready to become stage IV...).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> COVEN_READY = DATA_COMPONENTS.register("coven_ready",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** What is left in a Gracious Halo (see item.GraciousHaloItem). A halo without it is full. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> HALO_CHARGE = DATA_COMPONENTS.register("halo_charge",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** What a filled Soul Vessel opens and shows (see vessel.SoulContents). Absent on an empty one. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.zsskayr.merlins_inferno.vessel.SoulContents>> SOUL_CONTENTS =
            DATA_COMPONENTS.register("soul_contents", () -> DataComponentType.<dev.zsskayr.merlins_inferno.vessel.SoulContents>builder()
                    .persistent(dev.zsskayr.merlins_inferno.vessel.SoulContents.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(dev.zsskayr.merlins_inferno.vessel.SoulContents.CODEC))
                    .build());

    /** The colours of the wyvern that shed a scale (see entity.wyvern.ScaleColours). One without them looks like the plainest of its kind. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours>> SCALE_COLOURS =
            DATA_COMPONENTS.register("scale_colours", () -> DataComponentType.<dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours>builder()
                    .persistent(dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours.CODEC)
                    .networkSynchronized(dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours.STREAM_CODEC)
                    .build());

    /** The colours of the Krandal a scute, or a shield of them, comes from (see entity.krandal.ScuteColours). One without them is the Blight's. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours>> SCUTE_COLOURS =
            DATA_COMPONENTS.register("scute_colours", () -> DataComponentType.<dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours>builder()
                    .persistent(dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours.CODEC)
                    .networkSynchronized(dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours.STREAM_CODEC)
                    .build());

    /** The colours of the Hyde that shed a tuft of fur (see entity.hyde.FurColours). One without them is the plain Basalt's. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.zsskayr.merlins_inferno.entity.hyde.FurColours>> FUR_COLOURS =
            DATA_COMPONENTS.register("fur_colours", () -> DataComponentType.<dev.zsskayr.merlins_inferno.entity.hyde.FurColours>builder()
                    .persistent(dev.zsskayr.merlins_inferno.entity.hyde.FurColours.CODEC)
                    .networkSynchronized(dev.zsskayr.merlins_inferno.entity.hyde.FurColours.STREAM_CODEC)
                    .build());

    /** What a piece of Circle 2 armour was upgraded with at an Artificer's Table (see upgrade.ArmorUpgrade). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade>> ARMOR_UPGRADE =
            DATA_COMPONENTS.register("armor_upgrade", () -> DataComponentType.<dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade>builder()
                    .persistent(dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade.CODEC)
                    .networkSynchronized(dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade.STREAM_CODEC)
                    .build());

    /** Things made of a wyvern (see item.wyvern.CharmItem): woken by its breath, woken further by a bonded one, and what they hold. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> TEMPERED = DATA_COMPONENTS.register("tempered",
            () -> DataComponentType.<Boolean>builder().persistent(com.mojang.serialization.Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> UPGRADED = DATA_COMPONENTS.register("upgraded",
            () -> DataComponentType.<Boolean>builder().persistent(com.mojang.serialization.Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<dev.zsskayr.merlins_inferno.item.wyvern.CharmState>> CHARM_STATE =
            DATA_COMPONENTS.register("charm_state", () -> DataComponentType.<dev.zsskayr.merlins_inferno.item.wyvern.CharmState>builder()
                    .persistent(dev.zsskayr.merlins_inferno.item.wyvern.CharmState.CODEC)
                    .networkSynchronized(dev.zsskayr.merlins_inferno.item.wyvern.CharmState.STREAM_CODEC)
                    .build());

    private ModDataComponents() {
    }

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
