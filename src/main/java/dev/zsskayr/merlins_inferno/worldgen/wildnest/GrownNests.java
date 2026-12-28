package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenTerrain;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestFit;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSite;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Tree;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** The nests whose chunks are being built. Each is grown once, whole, by whichever chunk comes first, and the others wait for it; only the last few are kept. */
final class GrownNests {
    private static final int KEPT = 4;
    private record Key(long seed, NestSite site) {}
    private static final Map<Key, CompletableFuture<NestFit>> GROWN = new LinkedHashMap<>(8, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, CompletableFuture<NestFit>> eldest) { return size() > KEPT && eldest.getValue().isDone(); }
    };
    private static final Map<String, Tree> TREES = new ConcurrentHashMap<>();

    private GrownNests() {}

    static NestFit of(long seed, NestSite site, ResourceManager files) {
        Key key = new Key(seed, site);
        CompletableFuture<NestFit> mine = new CompletableFuture<>(), first;
        synchronized (GROWN) { first = GROWN.putIfAbsent(key, mine); }
        if (first != null) return first.join();
        try {
            mine.complete(new NestFit(site, WildNests.grow(site.kind(), site.size(), site.seed(), name -> TREES.computeIfAbsent(name, n -> tree(files, n))), (x, z) -> EvergardenTerrain.column(x, z).top));
        } catch (RuntimeException | Error e) {
            mine.completeExceptionally(e);
            synchronized (GROWN) { GROWN.remove(key); }
            throw e;
        }
        return mine.join();
    }

    /** One of the mod's own trees out of its structure file, about the foot of its trunk. */
    private static Tree tree(ResourceManager files, String name) {
        try (InputStream in = files.open(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, file(name)))) {
            return tree(NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()));
        } catch (IOException e) {
            throw new UncheckedIOException("The tree " + name + " of the wild nests cannot be read", e);
        }
    }
    static String file(String name) { return "structure/" + (name.startsWith("amber") ? "amberwood/tree_0" + name.substring(5) : "emerald_grove/tree/" + name) + ".nbt"; }
    static Tree tree(CompoundTag all) {
        ListTag palette = all.getList("palette", Tag.TAG_COMPOUND), blocks = all.getList("blocks", Tag.TAG_COMPOUND);
        List<int[]> wood = new ArrayList<>(), leaves = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i), state = palette.getCompound(block.getInt("state"));
            ListTag at = block.getList("pos", Tag.TAG_INT);
            String what = state.getString("Name");
            if (what.contains("leaves")) leaves.add(new int[]{at.getInt(0), at.getInt(1), at.getInt(2)});
            else if (what.contains("wood") && !what.endsWith(":air") || what.contains("log"))
                wood.add(new int[]{at.getInt(0), at.getInt(1), at.getInt(2), Math.max(0, "yxz".indexOf(state.getCompound("Properties").getString("axis")))});
        }
        int low = wood.stream().mapToInt(w -> w[1]).min().orElseThrow();
        List<int[]> foot = wood.stream().filter(w -> w[1] <= low + 6).toList();
        int x = (int) Math.rint(foot.stream().mapToInt(w -> w[0]).average().orElseThrow()), z = (int) Math.rint(foot.stream().mapToInt(w -> w[2]).average().orElseThrow());
        for (List<int[]> part : List.of(wood, leaves)) for (int[] p : part) { p[0] -= x; p[1] -= low; p[2] -= z; }
        return new Tree(wood.toArray(int[][]::new), leaves.toArray(int[][]::new));
    }
}
