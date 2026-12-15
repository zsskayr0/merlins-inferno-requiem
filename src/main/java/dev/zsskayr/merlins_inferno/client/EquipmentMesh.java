package dev.zsskayr.merlins_inferno.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/** Bakes faceted equipment surfaces in rest-pose coordinates, grouped by their rig bone. */
final class EquipmentMesh {
    private EquipmentMesh() {}

    static Map<String, GeoCube> bake(JsonObject source) {
        JsonArray size = GsonHelper.getAsJsonArray(source, "texture_size");
        float width = size.get(0).getAsFloat();
        float height = size.get(1).getAsFloat();
        Map<String, List<GeoQuad>> bones = new LinkedHashMap<>();
        for (var entry : GsonHelper.getAsJsonArray(source, "parts")) {
            JsonObject part = entry.getAsJsonObject();
            String bone = GsonHelper.getAsString(part, "bone", "body");
            List<GeoQuad> triangles = bones.computeIfAbsent(bone, key -> new ArrayList<>());
            for (var face : GsonHelper.getAsJsonArray(part, "faces")) {
                JsonArray corners = face.getAsJsonArray();
                GeoVertex a = vertex(corners.get(0).getAsJsonArray(), width, height);
                GeoVertex b = vertex(corners.get(1).getAsJsonArray(), width, height);
                GeoVertex c = vertex(corners.get(2).getAsJsonArray(), width, height);
                GeoVertex d = vertex(corners.get(3).getAsJsonArray(), width, height);
                addTriangle(triangles, a, b, c);
                addTriangle(triangles, c, d, a);
            }
        }
        Map<String, GeoCube> meshes = new LinkedHashMap<>();
        bones.forEach((bone, faces) -> meshes.put(bone,
                new GeoCube(faces.toArray(GeoQuad[]::new), Vec3.ZERO, Vec3.ZERO, new Vec3(1, 1, 1), 0, false)));
        return Map.copyOf(meshes);
    }

    private static GeoVertex vertex(JsonArray point, float width, float height) {
        return new GeoVertex(new Vector3f(point.get(0).getAsFloat() / 16, point.get(1).getAsFloat() / 16,
                point.get(2).getAsFloat() / 16), point.get(3).getAsFloat() / width, point.get(4).getAsFloat() / height);
    }

    private static void addTriangle(List<GeoQuad> mesh, GeoVertex a, GeoVertex b, GeoVertex c) {
        Vector3f normal = new Vector3f(b.position()).sub(a.position())
                .cross(new Vector3f(c.position()).sub(a.position()));
        if (normal.lengthSquared() < 1.0e-12F) return;
        normal.normalize();
        // The entity render type submits quads. A duplicate corner keeps the second triangle degenerate.
        mesh.add(new GeoQuad(new GeoVertex[]{a, b, c, c}, normal, Direction.getNearest(normal.x, normal.y, normal.z)));
    }
}
