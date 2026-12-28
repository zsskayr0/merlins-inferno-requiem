package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * When each planted egg will be ready, kept for the whole world: an egg goes on while its land is not loaded, and whoever
 * planted it is told once, wherever they are, or when they are next in the world.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class EggWatch extends SavedData {
    private static final String NAME = Merlins_inferno.MODID + "_eggs";
    private static final int LOOKS_EVERY = 40;
    /** An egg with its keeper by hatches of itself first, and there is nothing to tell. */
    static final int LATE = 60;

    static final class Waiting {
        final UUID keeper;
        final WyvernSpecies species;
        long at;
        boolean told;
        Waiting(UUID keeper, WyvernSpecies species, long at, boolean told) {
            this.keeper = keeper;
            this.species = species;
            this.at = at;
            this.told = told;
        }
        boolean due(long now) { return !told && now >= at + LATE; }
    }
    private final Map<GlobalPos, Waiting> eggs = new HashMap<>();

    static EggWatch of(MinecraftServer server) { return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(EggWatch::new, EggWatch::load), NAME); }

    /** It will be ready at that time of the world. */
    void expect(GlobalPos egg, UUID keeper, WyvernSpecies species, long at) {
        Waiting had = eggs.get(egg);
        if (had != null && had.keeper.equals(keeper) && had.species == species) {
            if (had.told || Math.abs(had.at - at) <= 1) return;
            had.at = at;
        } else eggs.put(egg, new Waiting(keeper, species, at, false));
        setDirty();
    }
    /** Gives back whether its keeper had been told. */
    boolean forget(GlobalPos egg) {
        Waiting had = eggs.remove(egg);
        if (had != null) setDirty();
        return had != null && had.told;
    }
    Map<GlobalPos, Waiting> eggs() { return eggs; }

    @SubscribeEvent static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % LOOKS_EVERY != 0) return;
        EggWatch watch = of(server);
        long now = server.overworld().getGameTime();
        watch.eggs.forEach((egg, one) -> {
            if (!one.due(now)) return;
            ServerPlayer keeper = server.getPlayerList().getPlayer(one.keeper);
            if (keeper == null) return;
            one.told = true;
            watch.setDirty();
            BlockPos p = egg.pos();
            tell(keeper, keeper.level().dimension().equals(egg.dimension()) ? "egg_ready" : "egg_ready_elsewhere", one.species, p.getX(), p.getY(), p.getZ());
        });
    }
    /** On the slip over the hotbar, and kept among the news of their mounts. */
    static void tell(ServerPlayer keeper, String key, WyvernSpecies species, Object... more) {
        Object[] all = new Object[more.length + 1];
        all[0] = NestContent.EGGS.get(species).get().getName();
        System.arraycopy(more, 0, all, 1, more.length);
        Component what = Component.translatable("message.merlins_inferno.wyvern." + key, all);
        dev.zsskayr.merlins_inferno.entity.creature.MountNews.tells(keeper.server, keeper.getUUID(), what);
        keeper.displayClientMessage(what, true);
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag all = new ListTag();
        eggs.forEach((egg, one) -> {
            CompoundTag t = new CompoundTag();
            t.putString("Dimension", egg.dimension().location().toString());
            t.putLong("Pos", egg.pos().asLong());
            t.putUUID("Keeper", one.keeper);
            t.putString("Species", one.species.name());
            t.putLong("At", one.at);
            t.putBoolean("Told", one.told);
            all.add(t);
        });
        tag.put("Eggs", all);
        return tag;
    }
    static EggWatch load(CompoundTag tag, HolderLookup.Provider registries) {
        EggWatch watch = new EggWatch();
        for (Tag one : tag.getList("Eggs", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) one;
            ResourceLocation where = ResourceLocation.tryParse(t.getString("Dimension"));
            WyvernSpecies species = java.util.Arrays.stream(WyvernSpecies.values()).filter(s -> s.name().equals(t.getString("Species"))).findFirst().orElse(null);
            if (where == null || species == null || !t.hasUUID("Keeper")) continue;
            watch.eggs.put(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, where), BlockPos.of(t.getLong("Pos"))), new Waiting(t.getUUID("Keeper"), species, t.getLong("At"), t.getBoolean("Told")));
        }
        return watch;
    }
}
