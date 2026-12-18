package dev.zsskayr.merlins_inferno.celestial;

import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

/**
 * Where the world keeps its {@link CelestialPursuit}: the Overworld's data storage, like the Circle's other world state
 * (see {@code meteor.MeteorData}), together with the {@link RewardEscrow} of fallen angels' rewards that found no safe place.
 * Whoever changes either calls {@link #changed()}.
 */
public final class SinCounterData extends SavedData {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String KEY = "merlins_inferno_sin_counter";
    private static final SavedData.Factory<SinCounterData> FACTORY = new SavedData.Factory<>(SinCounterData::new, SinCounterData::load, null);

    private static final com.mojang.serialization.Codec<RewardEscrow<net.minecraft.world.item.ItemStack>> ESCROW_CODEC =
            RewardEscrow.codec(net.minecraft.world.item.ItemStack.CODEC);

    private final CelestialPursuit pursuit;
    private final RewardEscrow<net.minecraft.world.item.ItemStack> escrow;

    private SinCounterData() {
        this(new CelestialPursuit(), new RewardEscrow<>());
    }

    private SinCounterData(CelestialPursuit pursuit, RewardEscrow<net.minecraft.world.item.ItemStack> escrow) {
        this.pursuit = pursuit;
        this.escrow = escrow;
    }

    public static SinCounterData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    public CelestialPursuit pursuit() {
        return this.pursuit;
    }

    public RewardEscrow<net.minecraft.world.item.ItemStack> escrow() {
        return this.escrow;
    }

    public void changed() {
        this.setDirty();
    }

    private static SinCounterData load(CompoundTag tag, HolderLookup.Provider registries) {
        CelestialPursuit pursuit = !tag.contains("pursuit") ? new CelestialPursuit()
                : CelestialPursuit.CODEC.parse(NbtOps.INSTANCE, tag.get("pursuit"))
                        .resultOrPartial(error -> LOGGER.error("Unreadable Sin Counter, starting over: {}", error))
                        .orElseGet(CelestialPursuit::new);
        RewardEscrow<net.minecraft.world.item.ItemStack> escrow = !tag.contains("reward_escrow") ? new RewardEscrow<>()
                : ESCROW_CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("reward_escrow"))
                        .resultOrPartial(error -> LOGGER.error("Unreadable celestial reward custody: {}", error))
                        .orElseGet(RewardEscrow::new);
        return new SinCounterData(pursuit, escrow);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CelestialPursuit.CODEC.encodeStart(NbtOps.INSTANCE, this.pursuit)
                .resultOrPartial(error -> LOGGER.error("Could not save the Sin Counter: {}", error))
                .ifPresent(encoded -> tag.put("pursuit", encoded));
        if (!this.escrow.isEmpty()) {
            ESCROW_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this.escrow)
                    .resultOrPartial(error -> LOGGER.error("Could not save the celestial reward custody: {}", error))
                    .ifPresent(encoded -> tag.put("reward_escrow", encoded));
        }
        return tag;
    }
}
