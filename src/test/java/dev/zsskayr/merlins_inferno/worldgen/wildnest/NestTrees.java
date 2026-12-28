package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Tree;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

/** The trees of the nests, read from the mod's own files. */
public final class NestTrees {
    private static final Map<String, Tree> TREES = new ConcurrentHashMap<>();
    public static Tree tree(String name) {
        return TREES.computeIfAbsent(name, n -> {
            try { return GrownNests.tree(NbtIo.readCompressed(Path.of("src/main/resources/data/merlins_inferno").resolve(GrownNests.file(n)), NbtAccounter.unlimitedHeap())); } catch (Exception e) { throw new IllegalStateException(e); }
        });
    }
    /** Where there is game about a nest: x and z. */
    public static java.util.List<double[]> glades(dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestFit nest) { return NestDwellers.plan(nest).glades; }
}
