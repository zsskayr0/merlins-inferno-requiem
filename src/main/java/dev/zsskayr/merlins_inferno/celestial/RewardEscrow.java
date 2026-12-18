package dev.zsskayr.merlins_inferno.celestial;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

/**
 * Rewards of a valid defeat that found no safe place in the world: kept, saved with the world, until one of the players who
 * fought for them can take them. Each parcel exists once and is handed over whole, to exactly one claimant
 * ({@link #claim}), so nothing is ever duplicated and nothing is ever lost.
 *
 * @param <T> the reward type (item stacks in the game; anything in tests)
 */
public final class RewardEscrow<T> {
    /** One fallen Celestial's rewards and who may claim them. */
    public record Parcel<T>(List<T> rewards, Set<UUID> claimants) {
        public Parcel {
            rewards = List.copyOf(rewards);
            claimants = Set.copyOf(claimants);
        }
    }

    private final List<Parcel<T>> parcels;

    public RewardEscrow() {
        this(List.of());
    }

    private RewardEscrow(List<Parcel<T>> parcels) {
        this.parcels = new ArrayList<>(parcels);
    }

    public static <T> Codec<RewardEscrow<T>> codec(Codec<T> rewardCodec) {
        Codec<Parcel<T>> parcel = RecordCodecBuilder.create(instance -> instance.group(
                rewardCodec.listOf().fieldOf("rewards").forGetter(Parcel::rewards),
                UUIDUtil.CODEC_SET.fieldOf("claimants").forGetter(Parcel::claimants)
        ).apply(instance, Parcel::new));
        return parcel.listOf().xmap(RewardEscrow::new, escrow -> List.copyOf(escrow.parcels));
    }

    /** Keeps {@code rewards} for {@code claimants}. Nothing is kept if there is nothing to keep or nobody to give it to. */
    public boolean deposit(List<T> rewards, Set<UUID> claimants) {
        if (rewards.isEmpty() || claimants.isEmpty()) {
            return false;
        }
        this.parcels.add(new Parcel<>(rewards, claimants));
        return true;
    }

    /** Hands {@code player} the oldest parcel they may claim, removing it; empty if there is none. */
    public Optional<List<T>> claim(UUID player) {
        for (Iterator<Parcel<T>> it = this.parcels.iterator(); it.hasNext(); ) {
            Parcel<T> parcel = it.next();
            if (parcel.claimants().contains(player)) {
                it.remove();
                return Optional.of(parcel.rewards());
            }
        }
        return Optional.empty();
    }

    /** Puts a parcel back (its claimant could not take it after all), at the front so it keeps its turn. */
    public void restore(List<T> rewards, Set<UUID> claimants) {
        if (!rewards.isEmpty() && !claimants.isEmpty()) {
            this.parcels.add(0, new Parcel<>(rewards, claimants));
        }
    }

    public boolean canClaim(UUID player) {
        return this.parcels.stream().anyMatch(parcel -> parcel.claimants().contains(player));
    }

    public boolean isEmpty() {
        return this.parcels.isEmpty();
    }

    public int size() {
        return this.parcels.size();
    }

    public List<Parcel<T>> parcels() {
        return List.copyOf(this.parcels);
    }
}
