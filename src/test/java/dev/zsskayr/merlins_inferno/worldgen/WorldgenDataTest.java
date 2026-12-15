package dev.zsskayr.merlins_inferno.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Reads the mod's worldgen data with the game's own codecs: a value out of their range keeps every world from opening. */
class WorldgenDataTest {
    private static final List<Path> ROOTS = List.of(Path.of("src/main/resources/data/merlins_inferno"), Path.of("src/generated/resources/data/merlins_inferno"));

    @BeforeAll
    static void boot() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of()); // the loader with no mods: nothing of the game is run
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static List<Path> files(String folder) throws IOException {
        List<Path> files = new ArrayList<>();
        for (Path root : ROOTS) {
            if (Files.isDirectory(root.resolve(folder))) {
                try (Stream<Path> walk = Files.walk(root.resolve(folder))) {
                    walk.filter(f -> f.toString().endsWith(".json")).forEach(files::add);
                }
            }
        }
        return files;
    }

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static void read(Codec<?> codec, JsonElement json, String what, List<String> wrong) {
        codec.parse(JsonOps.INSTANCE, json).ifError(e -> wrong.add(what + ": " + e.message()));
    }

    /** Vanilla's placement modifiers only: the mod's own are not registered without the game, and take no numbers out of range. */
    @Test
    void placementsAreWithinTheGamesLimits() throws IOException {
        List<String> wrong = new ArrayList<>();
        int read = 0;
        for (Path file : files("worldgen/placed_feature")) {
            for (JsonElement modifier : json(file).getAsJsonArray("placement")) {
                String type = modifier.getAsJsonObject().get("type").getAsString();
                // predicates and biome filters may name the mod's own blocks and tags
                if (type.startsWith("minecraft:") && !type.endsWith("block_predicate_filter") && !type.endsWith("environment_scan")) {
                    read(PlacementModifier.CODEC, modifier, file.getFileName() + " " + type, wrong);
                    read++;
                }
            }
        }
        assertTrue(read > 100, "read only " + read);
        assertEquals(List.of(), wrong);
    }

    @Test
    void dimensionsAreWithinTheGamesLimits() throws IOException {
        List<String> wrong = new ArrayList<>();
        for (Path file : files("dimension_type")) {
            read(DimensionType.DIRECT_CODEC, json(file), file.toString(), wrong);
        }
        for (Path file : files("worldgen/noise_settings")) {
            read(NoiseSettings.CODEC, json(file).get("noise"), file.toString(), wrong);
        }
        assertEquals(List.of(), wrong);
    }
}
