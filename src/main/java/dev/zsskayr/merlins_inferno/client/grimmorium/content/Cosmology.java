package dev.zsskayr.merlins_inferno.client.grimmorium.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * The Atlas's opening sketch, from {@code grimmorium/atlas.json}: the world's three floors from the sky down, each a
 * route's dimension with the vanilla world it hangs beside, the places worth naming on it and the portals that lead in.
 */
public record Cosmology(List<Floor> floors) {
    public static final Cosmology NONE = new Cosmology(List.of());
    /** How each floor is drawn: islands in the sky, hills with trees, a pit with dead trees and lava. */
    public static final Set<String> DRAWINGS = Set.of("isles", "hills", "pit");

    /**
     * A floor: {@code dimension} is visited to ink it, {@code circle} keeps it under a seal until the world reaches it,
     * {@code beside} names the vanilla dimension it sits next to (faint), {@code opens} is its entry.
     */
    public record Floor(ResourceLocation dimension, String route, int circle, String drawing, ResourceLocation beside,
                        ResourceLocation opens, List<Place> places, List<Portal> portals) {
        public String nameKey() { return "grimmorium.atlas.floor." + dimension.getPath(); }

        public String besideKey() { return "grimmorium.atlas.beside." + beside.getPath(); }
    }

    /** A biome or structure named on a floor, {@code at} across it (0 to 1), once visited. */
    public record Place(Requirement.Kind kind, ResourceLocation id, float at, ResourceLocation opens) {
        public String nameKey() {
            return kind == Requirement.Kind.BIOME ? "biome." + id.getNamespace() + "." + id.getPath()
                    : "grimmorium.atlas.place." + id.getPath();
        }
    }

    /** A way in, drawn as a dashed red line rising from the floor, {@code at} across it. */
    public record Portal(String id, float at, ResourceLocation opens) {
        public String nameKey() { return "grimmorium.atlas.portal." + id; }
    }

    public static Cosmology read(String namespace, JsonObject json) {
        String path = "grimmorium/atlas.json";
        List<Floor> floors = new ArrayList<>();
        Set<ResourceLocation> seen = new HashSet<>();
        for (JsonElement f : json.getAsJsonArray("floors")) {
            JsonObject o = f.getAsJsonObject();
            ResourceLocation dimension = id(o, "dimension", path);
            if (!seen.add(dimension)) throw new IllegalArgumentException(path + ": " + dimension + " twice");
            String route = o.get("route").getAsString();
            if (!EntryFormat.ROUTES.contains(route)) throw new IllegalArgumentException(path + ": no route '" + route + "'");
            int circle = o.get("circle").getAsInt();
            if (circle < 1 || circle > 3) throw new IllegalArgumentException(path + ": a Circle is 1 to 3");
            String drawing = o.get("drawing").getAsString();
            if (!DRAWINGS.contains(drawing)) throw new IllegalArgumentException(path + ": no drawing '" + drawing + "'");
            ResourceLocation opens = o.has("opens") ? EntryFormat.link(o.get("opens").getAsString(), namespace, path) : null;
            List<Place> places = new ArrayList<>();
            if (o.has("places")) for (JsonElement p : o.getAsJsonArray("places")) {
                JsonObject q = p.getAsJsonObject();
                boolean biome = q.has("biome");
                if (biome == q.has("structure")) throw new IllegalArgumentException(path + ": a place is a biome or a structure");
                places.add(new Place(biome ? Requirement.Kind.BIOME : Requirement.Kind.STRUCTURE, id(q, biome ? "biome" : "structure", path),
                        at(q, path), q.has("opens") ? EntryFormat.link(q.get("opens").getAsString(), namespace, path) : null));
            }
            List<Portal> portals = new ArrayList<>();
            if (o.has("portals")) for (JsonElement p : o.getAsJsonArray("portals")) {
                JsonObject q = p.getAsJsonObject();
                String id = q.get("id").getAsString();
                if (!id.matches("[a-z0-9_]+")) throw new IllegalArgumentException(path + ": portal id '" + id + "'");
                portals.add(new Portal(id, at(q, path), q.has("opens") ? EntryFormat.link(q.get("opens").getAsString(), namespace, path) : null));
            }
            floors.add(new Floor(dimension, route, circle, drawing, id(o, "beside", path), opens, List.copyOf(places), List.copyOf(portals)));
        }
        if (floors.size() > 3) throw new IllegalArgumentException(path + ": the sketch has room for three floors");
        return new Cosmology(List.copyOf(floors));
    }

    private static ResourceLocation id(JsonObject o, String key, String path) {
        ResourceLocation id = o.has(key) ? ResourceLocation.tryParse(o.get(key).getAsString()) : null;
        if (id == null) throw new IllegalArgumentException(path + ": missing or bad '" + key + "'");
        return id;
    }

    private static float at(JsonObject o, String path) {
        float at = o.get("at").getAsFloat();
        if (at < 0 || at > 1) throw new IllegalArgumentException(path + ": 'at' runs from 0 to 1");
        return at;
    }
}
