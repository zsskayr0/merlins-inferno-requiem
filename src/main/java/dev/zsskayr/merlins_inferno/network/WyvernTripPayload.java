package dev.zsskayr.merlins_inferno.network;

import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import java.util.function.Predicate;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.wyvern.SavedPlace;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The profile's Royal Cruise: how a wyvern of the sender's likes to travel ({@code target} is the animal), or a change to
 * the sender's list of places ({@code target} is the place). A place is saved where its player stands, or kept from coordinates they were given.
 */
public record WyvernTripPayload(byte act, int target, int value, String name) implements CustomPacketPayload {
    public static final byte HABITS = 0, SAVE = 1, FAVOR = 2, FORGET = 3, STAR = 4, KEEP = 5, TRAVELS = 6;
    /** How long the key of a map's place may be, and how many of them a player may have as favorites: past that the oldest goes. */
    private static final int KEY = 200, STARS = 128;
    public static final Type<WyvernTripPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_trip"));
    public static final StreamCodec<ByteBuf, WyvernTripPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, WyvernTripPayload::act, ByteBufCodecs.VAR_INT, WyvernTripPayload::target, ByteBufCodecs.VAR_INT, WyvernTripPayload::value,
            ByteBufCodecs.stringUtf8(KEY), WyvernTripPayload::name, WyvernTripPayload::new);
    @Override public Type<WyvernTripPayload> type() { return TYPE; }

    public static WyvernTripPayload habits(WyvernEntity mob, int habits) { return new WyvernTripPayload(HABITS, mob.getId(), habits, ""); }
    /** Whether it is on its way somewhere by itself, with its rider on its back. */
    public static WyvernTripPayload travels(CreatureMount mob, boolean on) { return new WyvernTripPayload(TRAVELS, mob.getId(), on ? 1 : 0, ""); }
    public static WyvernTripPayload save(String name) { return new WyvernTripPayload(SAVE, 0, 0, SavedPlace.clean(name)); }
    public static WyvernTripPayload favor(int place) { return new WyvernTripPayload(FAVOR, place, 0, ""); }
    public static WyvernTripPayload forget(int place) { return new WyvernTripPayload(FORGET, place, 0, ""); }

    /** Makes a place of a map a favorite, or no longer one. */
    public static WyvernTripPayload star(String key) { return new WyvernTripPayload(STAR, 0, 0, key); }
    static List<String> starred(List<String> all, String key) {
        var out = new ArrayList<>(all);
        if (!out.remove(key)) out.add(key);
        return List.copyOf(out.subList(Math.max(0, out.size() - STARS), out.size()));
    }

    /** Keeps a place the player was told of, as a favorite. */
    public static WyvernTripPayload keep(ResourceKey<Level> dimension, int x, int z, String name) {
        return new WyvernTripPayload(KEEP, x, z, dimension.location() + " " + SavedPlace.clean(name));
    }
    private static final int EDGE = 30_000_000;
    /** The same list when that is no place of a world like {@code levels}. */
    static List<SavedPlace> kept(List<SavedPlace> all, WyvernTripPayload told, Predicate<ResourceKey<Level>> levels) {
        int gap = told.name.indexOf(' ');
        ResourceLocation id = gap < 0 ? null : ResourceLocation.tryParse(told.name.substring(0, gap));
        if (id == null || Math.abs((long) told.target) > EDGE || Math.abs((long) told.value) > EDGE) return all;
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, id);
        if (!levels.test(dimension)) return all;
        var out = SavedPlace.with(all, told.name.substring(gap + 1), dimension, new BlockPos(told.target, 64, told.value));
        return out == all ? all : SavedPlace.favored(out, out.getLast().id());
    }

    void handle(Player player) {
        if (act == STAR) {
            if (!name.isBlank()) player.setData(ModAttachments.WYVERN_STARS, starred(player.getData(ModAttachments.WYVERN_STARS), name));
            return;
        }
        if (act == HABITS) {
            if (player.level().getEntity(target) instanceof WyvernEntity mob) mob.requestHabits(player, value);
            return;
        }
        if (act == TRAVELS) {
            if (player.getVehicle() instanceof CreatureMount mob && mob.getId() == target) mob.travels(player, value != 0);
            return;
        }
        List<SavedPlace> all = player.getData(ModAttachments.WYVERN_PLACES), now = switch (act) {
            case SAVE -> SavedPlace.with(all, name, player.level().dimension(), player.blockPosition());
            case KEEP -> kept(all, this, key -> player.getServer() != null && player.getServer().getLevel(key) != null);
            case FAVOR -> SavedPlace.favored(all, target);
            case FORGET -> SavedPlace.without(all, target);
            default -> all;
        };
        if (!now.equals(all)) player.setData(ModAttachments.WYVERN_PLACES, now);
    }
}
