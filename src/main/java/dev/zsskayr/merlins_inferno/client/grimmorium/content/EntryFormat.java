package dev.zsskayr.merlins_inferno.client.grimmorium.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads an entry's JSON (format 1). Strict: an unknown field value, block type or a missing field is an error naming the
 * file, so a broken entry is reported at load (and by {@code checkGrimmorium}) instead of drawing half a page.
 */
public final class EntryFormat {
    public static final int VERSION = 1;
    /** The groups of each chapter's index, in the order they are drawn. */
    public static final List<String> CATEGORIES = List.of(
            // Teachings
            "lessons",
            // Codex
            "core_materials", "materials", "equipment", "accessories", "consumables", "artifacts", "marks", "machines",
            "fluids", "enchantments", "effects", "blocks", "systems",
            // Bestiary
            "creatures", "elites", "minibosses", "bosses",
            // Atlas
            "dimensions", "biomes", "structures");
    public static final Set<String> ROUTES = Set.of("infernal", "mundane", "angelical");
    public static final Set<String> BLOCKS = Set.of("prose", "rubric", "fact", "heading", "items", "obtain", "used_in", "recipe",
            "tools", "armour", "related", "step", "build", "process", "note", "condition", "warning",
            "gate", "nature", "rumour", "rewards", "places");
    /** The levels a creature is known at, as a gate or a rumour names them. */
    public static final List<String> LEVELS = List.of("unknown", "seen", "faced", "mastered");
    public static final Set<String> NATURE = Set.of("health", "damage", "armour", "speed", "danger");
    public static final Set<String> PROVIDERS = Set.of("route_home", "forge_core");
    /** The multiblocks a build block can show, and the machines a process block can draw. */
    public static final Set<String> STRUCTURES = Set.of("hell_forge"), MACHINES = Set.of("hell_forge");

    private EntryFormat() {}

    /** The chapter whose index a category is drawn in. */
    public static Entry.Chapter chapterOf(String category) {
        int i = CATEGORIES.indexOf(category);
        if (i < 1) return Entry.Chapter.TEACHINGS;
        if (i <= CATEGORIES.indexOf("systems")) return Entry.Chapter.CODEX;
        if (i <= CATEGORIES.indexOf("bosses")) return Entry.Chapter.BESTIARY;
        return Entry.Chapter.ATLAS;
    }

    /** An entry, from the file at {@code <namespace>:grimmorium/entries/<chapter>/<name>.json}. */
    public static Entry read(String namespace, String path, JsonObject json) {
        String[] parts = path.split("/");
        if (parts.length != 2) throw error(path, "entries live at entries/<chapter>/<name>.json");
        Entry.Chapter chapter = Entry.Chapter.of(parts[0]);
        if (chapter == null || !chapter.written()) throw error(path, "no written chapter '" + parts[0] + "'");
        String name = parts[1];
        if (!name.matches("[a-z0-9_]+")) throw error(path, "the name must be lowercase letters, digits and _");
        int format = json.has("format") ? json.get("format").getAsInt() : VERSION;
        if (format != VERSION) throw error(path, "format " + format + " is not known (this build reads " + VERSION + ")");
        if (json.has("chapter") && !json.get("chapter").getAsString().equals(chapter.id()))
            throw error(path, "'chapter' disagrees with the folder it is in");

        String category = string(json, "category", path);
        if (!CATEGORIES.contains(category)) throw error(path, "unknown category '" + category + "'");
        if (chapterOf(category) != chapter) throw error(path, "'" + category + "' belongs to the " + chapterOf(category).id() + " chapter");
        Entry.Status status = switch (json.has("status") ? json.get("status").getAsString() : "published") {
            case "published" -> Entry.Status.PUBLISHED;
            case "hidden" -> Entry.Status.HIDDEN;
            case "draft" -> Entry.Status.DRAFT;
            default -> throw error(path, "status must be published, hidden or draft");
        };
        int circle = json.has("circle") ? json.get("circle").getAsInt() : 0;
        if (circle < 0 || circle > 3) throw error(path, "circle must be 1 to 3 (or left out)");
        String route = json.has("route") ? json.get("route").getAsString() : "";
        if (!route.isEmpty() && !ROUTES.contains(route)) throw error(path, "unknown route '" + route + "'");
        ResourceLocation icon = location(string(json, "icon", path), path);
        List<ResourceLocation> items = new ArrayList<>();
        if (json.has("items")) for (JsonElement e : json.getAsJsonArray("items")) items.add(location(e.getAsString(), path));
        if (!items.contains(icon)) items.addFirst(icon);
        List<EntryBlock> blocks = new ArrayList<>();
        Entry.Discover discover = discover(json, List.copyOf(items), path);
        if (json.has("blocks")) for (JsonElement e : json.getAsJsonArray("blocks")) blocks.add(block(e.getAsJsonObject(), namespace, path));
        return new Entry(ResourceLocation.fromNamespaceAndPath(namespace, path), name, chapter, category, status,
                json.has("secret") && json.get("secret").getAsBoolean(), circle, route, icon, List.copyOf(items), discover,
                json.has("order") ? json.get("order").getAsInt() : 0, List.copyOf(blocks));
    }

    private static EntryBlock block(JsonObject json, String namespace, String path) {
        String type = string(json, "type", path);
        return switch (type) {
            case "prose" -> new EntryBlock.Prose(part(json, "key", "prose"));
            case "rubric" -> new EntryBlock.Rubric(json.has("title") ? json.get("title").getAsString() : "", part(json, "key", "rubric"));
            case "heading" -> new EntryBlock.Heading(string(json, "key", path));
            case "items" -> new EntryBlock.Items(locations(json.getAsJsonArray("items"), path),
                    !json.has("named") || json.get("named").getAsBoolean());
            case "fact" -> {
                String provider = string(json, "provider", path);
                if (!PROVIDERS.contains(provider)) throw error(path, "unknown fact provider '" + provider + "'");
                ResourceLocation of = json.has("of") ? location(json.get("of").getAsString(), path) : null;
                if (provider.equals("forge_core") && of == null) throw error(path, "the forge_core fact names its core in 'of'");
                yield new EntryBlock.Fact(provider, of);
            }
            case "step" -> new EntryBlock.Step(string(json, "key", path));
            case "build" -> {
                String structure = string(json, "structure", path);
                if (!STRUCTURES.contains(structure)) throw error(path, "unknown structure '" + structure + "'");
                List<String> notes = new ArrayList<>();
                if (json.has("notes")) for (JsonElement e : json.getAsJsonArray("notes")) notes.add(e.getAsString());
                yield new EntryBlock.Build(structure, location(string(json, "core", path), path), List.copyOf(notes));
            }
            case "process" -> {
                String machine = string(json, "machine", path);
                if (!MACHINES.contains(machine)) throw error(path, "unknown machine '" + machine + "'");
                yield new EntryBlock.Process(machine, location(string(json, "core", path), path),
                        location(string(json, "input", path), path), part(json, "input_label", ""), part(json, "output_label", ""));
            }
            case "note" -> new EntryBlock.Note(location(string(json, "item", path), path), string(json, "key", path));
            case "condition" -> {
                if (!json.has("requires") || !json.get("requires").isJsonObject()) throw error(path, "a condition 'requires' something");
                Requirement r;
                try {
                    r = Requirement.read(json.getAsJsonObject("requires"), "grimmorium/entries/" + path + ".json");
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException(e.getMessage());
                }
                yield new EntryBlock.Condition(string(json, "key", path), r);
            }
            case "warning" -> new EntryBlock.Warning(string(json, "key", path));
            case "places" -> {
                boolean biomes = json.has("biomes");
                if (biomes == json.has("structures")) throw error(path, "places are biomes or structures");
                yield new EntryBlock.Places(string(json, "title", path), biomes ? Requirement.Kind.BIOME : Requirement.Kind.STRUCTURE,
                        locations(json.getAsJsonArray(biomes ? "biomes" : "structures"), path));
            }
            case "gate" -> new EntryBlock.Gate(level(string(json, "at", path), path));
            case "nature" -> {
                List<String> rows = new ArrayList<>();
                for (JsonElement e : json.getAsJsonArray("rows")) {
                    if (!NATURE.contains(e.getAsString())) throw error(path, "unknown nature row '" + e.getAsString() + "'");
                    rows.add(e.getAsString());
                }
                int danger = json.has("danger") ? json.get("danger").getAsInt() : 0;
                if (rows.contains("danger") && (danger < 1 || danger > 5)) throw error(path, "danger is 1 to 5");
                java.util.Map<String, String> notes = new java.util.LinkedHashMap<>();
                if (json.has("notes")) for (var n : json.getAsJsonObject("notes").entrySet()) {
                    if (!rows.contains(n.getKey())) throw error(path, "a note for the row '" + n.getKey() + "', which is not shown");
                    notes.put(n.getKey(), n.getValue().getAsString());
                }
                yield new EntryBlock.Nature(List.copyOf(rows), danger, java.util.Map.copyOf(notes));
            }
            case "rumour" -> new EntryBlock.Rumour(string(json, "key", path), string(json, "truth", path),
                    level(json.has("at") ? json.get("at").getAsString() : "faced", path));
            case "rewards" -> new EntryBlock.Rewards(locations(json.getAsJsonArray("items"), path),
                    json.has("chest") && json.get("chest").getAsBoolean(), part(json, "also", ""));
            case "obtain" -> {
                List<EntryBlock.Obtain.Slot> slots = new ArrayList<>();
                if (json.has("slots")) for (JsonElement e : json.getAsJsonArray("slots")) {
                    JsonObject slot = e.getAsJsonObject();
                    slots.add(new EntryBlock.Obtain.Slot(location(string(slot, "item", path), path), part(slot, "label", "")));
                }
                yield new EntryBlock.Obtain(List.copyOf(slots), part(json, "also", ""));
            }
            case "used_in" -> new EntryBlock.UsedIn();
            case "recipe" -> new EntryBlock.Recipe(location(string(json, "id", path), path));
            case "tools" -> {
                java.util.Map<ResourceLocation, String> notes = new java.util.LinkedHashMap<>();
                if (json.has("notes")) for (var n : json.getAsJsonObject("notes").entrySet())
                    notes.put(location(n.getKey(), path), n.getValue().getAsString());
                yield new EntryBlock.Tools(part(json, "title", ""), locations(json.getAsJsonArray("items"), path), java.util.Map.copyOf(notes));
            }
            case "armour" -> new EntryBlock.Armour(part(json, "title", ""), locations(json.getAsJsonArray("items"), path));
            case "related" -> {
                List<ResourceLocation> to = new ArrayList<>();
                for (JsonElement e : json.getAsJsonArray("entries")) to.add(link(e.getAsString(), namespace, path));
                yield new EntryBlock.Related(List.copyOf(to));
            }
            default -> throw error(path, "unknown block type '" + type + "'");
        };
    }

    /**
     * {@code "discover": {"items": true}} (the entry's own items) or a list of ids under one kind: {@code items},
     * {@code entity}, {@code dimension}, {@code biome}, {@code structure}, {@code fragment}; or {@code {"always": true}}.
     * Left out, an entry with items is found by them and one without is always known.
     */
    private static Entry.Discover discover(JsonObject json, List<ResourceLocation> items, String path) {
        if (!json.has("discover")) return items.isEmpty() ? Entry.Discover.ALWAYS : new Entry.Discover(Entry.Discover.Kind.ITEMS, items);
        JsonObject d = json.getAsJsonObject("discover");
        if (d.size() != 1) throw error(path, "'discover' names exactly one way to be found");
        String kind = d.keySet().iterator().next();
        JsonElement value = d.get(kind);
        Entry.Discover.Kind k;
        try {
            k = Entry.Discover.Kind.valueOf(kind.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw error(path, "unknown way to be found '" + kind + "'");
        }
        if (k == Entry.Discover.Kind.ALWAYS) return Entry.Discover.ALWAYS;
        List<ResourceLocation> ids = value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()
                ? k == Entry.Discover.Kind.ITEMS ? items : List.of()
                : value.isJsonArray() ? locations(value.getAsJsonArray(), path) : List.of(location(value.getAsString(), path));
        if (ids.isEmpty()) throw error(path, "'discover' " + kind + " names nothing");
        return new Entry.Discover(k, ids);
    }

    private static int level(String s, String path) {
        int i = LEVELS.indexOf(s);
        if (i < 2) throw error(path, "a creature is gated at faced or mastered, not '" + s + "'");
        return i;
    }

    /** {@code codex:ebony} is short for {@code <this namespace>:codex/ebony}; a full id is taken as it is. */
    public static ResourceLocation link(String s, String namespace, String path) {
        if (s.contains("/")) return location(s, path);
        int colon = s.indexOf(':');
        if (colon < 0) throw error(path, "a link is written <chapter>:<name>, not '" + s + "'");
        return ResourceLocation.fromNamespaceAndPath(namespace, s.substring(0, colon) + "/" + s.substring(colon + 1));
    }

    private static String part(JsonObject json, String field, String fallback) {
        return json.has(field) ? json.get(field).getAsString() : fallback;
    }

    private static String string(JsonObject json, String field, String path) {
        if (!json.has(field)) throw error(path, "'" + field + "' is missing");
        return json.get(field).getAsString();
    }

    private static List<ResourceLocation> locations(JsonArray array, String path) {
        List<ResourceLocation> out = new ArrayList<>();
        if (array != null) for (JsonElement e : array) out.add(location(e.getAsString(), path));
        return List.copyOf(out);
    }

    private static ResourceLocation location(String s, String path) {
        ResourceLocation id = ResourceLocation.tryParse(s.toLowerCase(Locale.ROOT).equals(s) ? s : "");
        if (id == null) throw error(path, "'" + s + "' is not a valid id");
        return id;
    }

    private static IllegalArgumentException error(String path, String what) {
        return new IllegalArgumentException("grimmorium/entries/" + path + ".json: " + what);
    }
}
