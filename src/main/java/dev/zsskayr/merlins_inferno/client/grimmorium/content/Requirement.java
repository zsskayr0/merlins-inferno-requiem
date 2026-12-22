package dev.zsskayr.merlins_inferno.client.grimmorium.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;

/**
 * Something about the reader the book can tick off from what the server sent: the world's Circle reached, an item
 * obtained, a creature beaten, a place stood in. Written as one key, {@code {"circle": 2}}, {@code {"items": [...]}},
 * {@code {"entity": "..."}}, {@code {"dimension"|"biome"|"structure": ...}}; a list is met by any one of its ids.
 */
public record Requirement(Kind kind, List<ResourceLocation> ids, int circle) {
    public enum Kind { CIRCLE, ITEMS, ENTITY, DIMENSION, BIOME, STRUCTURE }

    public static Requirement read(JsonObject json, String path) {
        if (json.size() != 1) throw new IllegalArgumentException(path + ": a requirement names exactly one thing");
        String key = json.keySet().iterator().next();
        Kind kind;
        try {
            kind = Kind.valueOf(key.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(path + ": unknown requirement '" + key + "'");
        }
        JsonElement value = json.get(key);
        if (kind == Kind.CIRCLE) {
            int circle = value.getAsInt();
            if (circle < 1 || circle > 3) throw new IllegalArgumentException(path + ": a Circle is 1 to 3");
            return new Requirement(kind, List.of(), circle);
        }
        List<ResourceLocation> ids = new ArrayList<>();
        if (value.isJsonArray()) for (JsonElement e : value.getAsJsonArray()) ids.add(id(e.getAsString(), path));
        else ids.add(id(value.getAsString(), path));
        if (ids.isEmpty()) throw new IllegalArgumentException(path + ": '" + key + "' names nothing");
        return new Requirement(kind, List.copyOf(ids), 0);
    }

    private static ResourceLocation id(String s, String path) {
        ResourceLocation id = s.toLowerCase(Locale.ROOT).equals(s) ? ResourceLocation.tryParse(s) : null;
        if (id == null) throw new IllegalArgumentException(path + ": '" + s + "' is not a valid id");
        return id;
    }
}
