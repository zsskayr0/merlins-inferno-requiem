package dev.zsskayr.merlins_inferno.client;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonArray;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/** Bakes the sculpted leather surfaces for GeckoLib's existing creature vertex format. */
final class HydeSaddleLeather {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            Merlins_inferno.MODID, "geometry/hyde_saddle_leather.json");
    private static GeoCube mesh;

    private HydeSaddleLeather() {}

    static GeoCube mesh() { return mesh; }

    static void reload(ResourceManager manager) {
        try (var reader = manager.openAsReader(MODEL)) {
            var source = GsonHelper.parse(reader);
            JsonArray size = GsonHelper.getAsJsonArray(source, "texture_size");
            float width = size.get(0).getAsFloat();
            float height = size.get(1).getAsFloat();
            List<GeoQuad> triangles = new ArrayList<>();
            for (var part : GsonHelper.getAsJsonArray(source, "parts")) {
                for (var face : GsonHelper.getAsJsonArray(part.getAsJsonObject(), "faces")) {
                    JsonArray corners = face.getAsJsonArray();
                    GeoVertex a = vertex(corners.get(0).getAsJsonArray(), width, height);
                    GeoVertex b = vertex(corners.get(1).getAsJsonArray(), width, height);
                    GeoVertex c = vertex(corners.get(2).getAsJsonArray(), width, height);
                    GeoVertex d = vertex(corners.get(3).getAsJsonArray(), width, height);
                    addTriangle(triangles, a, b, c);
                    addTriangle(triangles, c, d, a);
                }
            }
            mesh = new GeoCube(triangles.toArray(GeoQuad[]::new), Vec3.ZERO, Vec3.ZERO, new Vec3(1, 1, 1), 0, false);
        } catch (IOException | RuntimeException error) {
            mesh = null;
            LogUtils.getLogger().error("Unable to load the Hyde saddle leather mesh {}", MODEL, error);
        }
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
