package dev.zsskayr.merlins_inferno.client.grimmorium;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryBlock;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryFormat;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The Grimmorium's written content, checked as the book will read it: every entry file parses, every link lands on an
 * entry, every item is real, no item is covered twice, and every text it asks for is in both English and Portuguese.
 * {@code gradlew checkGrimmorium} runs this alone.
 */
class GrimmoriumContentTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets");
    private static final String[] LANGS = {"en_us", "pt_br"};

    @Test void entriesAreWhole() throws IOException {
        List<String> problems = new ArrayList<>();
        Map<ResourceLocation, Entry> entries = new HashMap<>();
        try (Stream<Path> namespaces = Files.list(ASSETS)) {
            for (Path ns : namespaces.toList()) {
                Path root = ns.resolve("grimmorium/entries");
                if (!Files.isDirectory(root)) continue;
                try (Stream<Path> files = Files.walk(root)) {
                    for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                        String path = root.relativize(file).toString().replace('\\', '/').replaceFirst("\\.json$", "");
                        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                            JsonObject json = JsonParser.parseReader(r).getAsJsonObject();
                            Entry e = EntryFormat.read(ns.getFileName().toString(), path, json);
                            entries.put(e.id(), e);
                        } catch (RuntimeException ex) {
                            problems.add(ex.getMessage());
                        }
                    }
                }
            }
        }
        if (entries.isEmpty() && problems.isEmpty()) problems.add("no entry was found under " + ASSETS.toAbsolutePath());
        Map<String, Map<String, String>> lang = new HashMap<>();
        for (String code : LANGS) lang.put(code, langOf(code));
        Map<ResourceLocation, ResourceLocation> coveredBy = new HashMap<>();
        for (Entry e : entries.values()) {
            if (e.chapter().id().equals("bestiary")) for (String code : LANGS) {
                String kind = "gui.merlins_inferno.grimmorium.bestiary.kind." + e.category();
                if (!lang.get(code).containsKey(kind)) problems.add(e.id() + ": '" + kind + "' is missing from " + code);
            }
            for (String key : keys(e))
                for (String code : LANGS)
                    if (!lang.get(code).containsKey(key)) problems.add(e.id() + ": '" + key + "' is missing from " + code);
            for (ResourceLocation item : e.items()) {
                if (!known(item, lang.get("en_us"))) problems.add(e.id() + ": no item " + item);
                ResourceLocation other = coveredBy.put(item, e.id());
                if (other != null && !other.equals(e.id())) problems.add(item + " is covered by both " + other + " and " + e.id());
            }
            for (EntryBlock block : e.blocks()) {
                if (block instanceof EntryBlock.Related related)
                    for (ResourceLocation to : related.entries())
                        if (!entries.containsKey(to)) problems.add(e.id() + ": links to " + to + ", which is not written");
                if (block instanceof EntryBlock.Rewards rewards)
                    for (ResourceLocation item : rewards.items())
                        if (!known(item, lang.get("en_us"))) problems.add(e.id() + ": no item " + item);
                if (block instanceof EntryBlock.Items items)
                    for (ResourceLocation item : items.items())
                        if (!known(item, lang.get("en_us"))) problems.add(e.id() + ": no item " + item);
            }
        }
        // The Trail: it parses, its words are in both languages, its icons are real.
        Path trailFile = ASSETS.resolve("merlins_inferno/grimmorium/trail.json");
        if (Files.exists(trailFile)) {
            try (Reader r = Files.newBufferedReader(trailFile, StandardCharsets.UTF_8)) {
                var trail = dev.zsskayr.merlins_inferno.client.grimmorium.content.Trail.read("merlins_inferno", JsonParser.parseReader(r).getAsJsonObject());
                for (var circle : trail.circles())
                    for (var m : circle.milestones()) {
                        for (String key : List.of(m.titleKey(), m.hintKey()))
                            for (String code : LANGS)
                                if (!lang.get(code).containsKey(key)) problems.add("trail: '" + key + "' is missing from " + code);
                        if (!known(m.icon(), lang.get("en_us"))) problems.add("trail: no item " + m.icon());
                        if (m.opens() != null && !entries.containsKey(m.opens()))
                            System.out.println("[grimmorium] trail " + m.id() + " opens " + m.opens() + ", not written yet");
                    }
            } catch (RuntimeException ex) {
                problems.add("trail: " + ex.getMessage());
            }
        }
        // The Atlas's sketch: it parses, every name on it is in both languages.
        Path atlasFile = ASSETS.resolve("merlins_inferno/grimmorium/atlas.json");
        if (Files.exists(atlasFile)) {
            try (Reader r = Files.newBufferedReader(atlasFile, StandardCharsets.UTF_8)) {
                var sketch = dev.zsskayr.merlins_inferno.client.grimmorium.content.Cosmology.read("merlins_inferno", JsonParser.parseReader(r).getAsJsonObject());
                for (var floor : sketch.floors()) {
                    List<String> names = new ArrayList<>(List.of(floor.nameKey(), floor.besideKey()));
                    List<ResourceLocation> opens = new ArrayList<>();
                    if (floor.opens() != null) opens.add(floor.opens());
                    for (var p : floor.places()) {
                        names.add(p.nameKey());
                        if (p.opens() != null) opens.add(p.opens());
                    }
                    for (var p : floor.portals()) {
                        names.add(p.nameKey());
                        if (p.opens() != null) opens.add(p.opens());
                    }
                    for (String key : names)
                        for (String code : LANGS)
                            if (!lang.get(code).containsKey(key)) problems.add("atlas sketch: '" + key + "' is missing from " + code);
                    for (ResourceLocation to : opens)
                        if (!entries.containsKey(to)) System.out.println("[grimmorium] atlas sketch opens " + to + ", not written yet");
                }
            } catch (RuntimeException ex) {
                problems.add("atlas sketch: " + ex.getMessage());
            }
        }
        // Links written into the text: a malformed one is an error; one to a page not written yet is only reported.
        for (Entry e : entries.values())
            for (String key : keys(e))
                for (String code : LANGS) {
                    String text = lang.get(code).get(key);
                    if (text == null) continue;
                    for (var word : dev.zsskayr.merlins_inferno.client.grimmorium.layout.LinkedText.parse(text)) {
                        if (word.link() == null) continue;
                        try {
                            ResourceLocation to = EntryFormat.link(word.link(), "merlins_inferno", e.id().getPath());
                            if (!entries.containsKey(to)) System.out.println("[grimmorium] " + e.id() + " (" + code + ") links to " + to + ", not written yet");
                        } catch (IllegalArgumentException ex) {
                            problems.add(e.id() + " (" + code + "): bad link '" + word.link() + "' in " + key);
                        }
                    }
                }
        assertTrue(problems.isEmpty(), () -> String.join("\n", problems));
    }

    /** Every lang key an entry's page will ask for. */
    static List<String> keys(Entry e) {
        List<String> keys = new ArrayList<>();
        keys.add(e.titleKey());
        for (EntryBlock block : e.blocks()) {
            switch (block) {
                case EntryBlock.Prose p -> keys.add(e.key(p.key()));
                case EntryBlock.Rubric r -> {
                    if (!r.titleKey().isEmpty()) keys.add(e.key(r.titleKey()));
                    keys.add(e.key(r.key()));
                }
                case EntryBlock.Heading h -> keys.add(h.key().contains(".") ? h.key() : e.key(h.key()));
                case EntryBlock.Step st -> keys.add(e.key(st.key()));
                case EntryBlock.Nature n -> n.notes().values().forEach(k -> keys.add(e.key(k)));
                case EntryBlock.Rumour r -> {
                    keys.add(e.key(r.key()));
                    keys.add(e.key(r.truth()));
                }
                case EntryBlock.Places pl -> {
                    for (ResourceLocation id : pl.ids()) {
                        if (pl.kind() == dev.zsskayr.merlins_inferno.client.grimmorium.content.Requirement.Kind.STRUCTURE)
                            keys.add("grimmorium.atlas.place." + id.getPath());
                        else if (!id.getNamespace().equals("minecraft")) keys.add("biome." + id.getNamespace() + "." + id.getPath());
                    }
                }
                case EntryBlock.Rewards r -> {
                    if (!r.also().isEmpty()) keys.add(e.key(r.also()));
                }
                case EntryBlock.Build b -> b.notes().forEach(n -> keys.add(e.key(n)));
                case EntryBlock.Process pr -> {
                    if (!pr.inputLabel().isEmpty()) keys.add(e.key(pr.inputLabel()));
                    if (!pr.outputLabel().isEmpty()) keys.add(e.key(pr.outputLabel()));
                }
                case EntryBlock.Note n -> keys.add(e.key(n.key()));
                case EntryBlock.Condition c -> keys.add(e.key(c.key()));
                case EntryBlock.Warning w -> keys.add(e.key(w.key()));
                case EntryBlock.Fact f -> {
                    keys.add("grimmorium.fact." + f.provider());
                    if (f.provider().equals("route_home") && !e.route().isEmpty()) keys.add("grimmorium.fact.home." + e.route());
                }
                case EntryBlock.Obtain o -> {
                    for (EntryBlock.Obtain.Slot slot : o.slots()) if (!slot.label().isEmpty()) keys.add(e.key(slot.label()));
                    if (!o.also().isEmpty()) keys.add(e.key(o.also()));
                }
                case EntryBlock.Tools t -> {
                    if (!t.titleKey().isEmpty()) keys.add(e.key(t.titleKey()));
                    t.notes().values().forEach(n -> keys.add(e.key(n)));
                }
                case EntryBlock.Armour ar -> {
                    if (!ar.titleKey().isEmpty()) keys.add(e.key(ar.titleKey()));
                }
                default -> {}
            }
        }
        return keys;
    }

    /** The mod's own items are checked by their names; vanilla's and other mods' are trusted. */
    private static boolean known(ResourceLocation item, Map<String, String> en) {
        if (!item.getNamespace().equals("merlins_inferno")) return true;
        return en.containsKey("item.merlins_inferno." + item.getPath()) || en.containsKey("block.merlins_inferno." + item.getPath());
    }

    private static Map<String, String> langOf(String code) throws IOException {
        Map<String, String> out = new HashMap<>();
        try (Reader r = Files.newBufferedReader(ASSETS.resolve("merlins_inferno/lang/" + code + ".json"), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(r).getAsJsonObject().entrySet().forEach(kv -> out.put(kv.getKey(), kv.getValue().getAsString()));
        }
        return out;
    }
}
