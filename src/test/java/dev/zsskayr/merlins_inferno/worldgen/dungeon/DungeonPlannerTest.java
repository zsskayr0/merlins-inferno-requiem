package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * Runs the real planner over the shipped Gloommire profiles and templates (read straight from the resource files, no game):
 * every seed must reach its final room within the room budget, with no two pieces overlapping and every piece connected.
 * The plans are written to build/dungeon-plans for the preview renderer in tools/gloommire_structures/catacomb.
 */
class DungeonPlannerTest {
    private static final Path DATA = Path.of("src/main/resources/data/merlins_inferno");
    private static final int SEEDS = 40;

    private static DungeonTemplates.Shape read(ResourceLocation id, String kind) {
        Path file = DATA.resolve("structure").resolve(id.getPath() + ".nbt");
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            ListTag size = root.getList("size", Tag.TAG_INT);
            ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
            List<DungeonTemplates.Connector> conns = new ArrayList<>();
            List<DungeonTemplates.Marker> marks = new ArrayList<>();
            for (Tag t : root.getList("blocks", Tag.TAG_COMPOUND)) {
                CompoundTag b = (CompoundTag) t;
                CompoundTag state = palette.getCompound(b.getInt("state"));
                ListTag p = b.getList("pos", Tag.TAG_INT);
                BlockPos pos = new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2));
                String name = state.getString("Name");
                if (name.equals("minecraft:jigsaw")) {
                    String o = state.getCompound("Properties").getString("orientation");
                    String jname = b.getCompound("nbt").getString("name");
                    conns.add(new DungeonTemplates.Connector(pos, Direction.byName(o.substring(0, o.indexOf('_'))),
                            jname.substring(jname.lastIndexOf('/') + 1)));
                } else if (name.equals("minecraft:structure_block") && b.contains("nbt")) {
                    marks.add(new DungeonTemplates.Marker(pos, b.getCompound("nbt").getString("metadata")));
                }
            }
            String path = id.getPath();
            return new DungeonTemplates.Shape(id, kind, path.substring(path.lastIndexOf('/') + 1), new Vec3i(size.getInt(0), size.getInt(1), size.getInt(2)),
                    conns, marks, 0);
        } catch (IOException e) {
            throw new RuntimeException(file.toString(), e);
        }
    }

    private static DungeonProfile profile(String name) throws IOException {
        try (Reader r = Files.newBufferedReader(DATA.resolve("merlins_inferno/dungeon_profile/" + name + ".json"))) {
            JsonElement json = JsonParser.parseReader(r);
            return DungeonProfile.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        }
    }

    @Test
    void gloommireCatacombsPlanCleanly() throws IOException {
        Map<ResourceLocation, DungeonTemplates.Shape> cache = new HashMap<>();
        DungeonPlanner.ShapeSource source = (id, kind) -> cache.computeIfAbsent(id, k -> read(k, kind));
        Path out = Path.of("build/dungeon-plans");
        Files.createDirectories(out);
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        StringBuilder report = new StringBuilder();
        for (String name : List.of("gloommire_catacomb_medium", "gloommire_catacomb_large_01", "gloommire_catacomb_large_02")) {
            DungeonProfile profile = profile(name);
            DungeonProfile.Layout layout = profile.layout();
            Set<String> kindsSeen = new HashSet<>();
            int roomsMin = 99, roomsMax = 0, loopsTotal = 0, secrets = 0;
            for (int seed = 1; seed <= SEEDS; seed++) {
                DungeonPlanner.Plan plan = DungeonPlanner.plan(profile, source, new BlockPos(0, 70, 0), Direction.SOUTH, seed, -64);
                assertNotNull(plan, name + " seed " + seed + ": no plan");
                assertNotNull(plan.finalRoom(), name + " seed " + seed + ": no final room");
                assertEquals(layout.finalRoom(), plan.finalRoom().shape.kind());
                long rooms = plan.rooms();
                assertTrue(rooms <= layout.totalRooms().max(), name + " seed " + seed + ": " + rooms + " rooms");
                assertTrue(rooms >= Math.max(3, layout.totalRooms().min() - 1), name + " seed " + seed + ": " + rooms + " rooms");
                List<DungeonPlanner.Node> nodes = plan.nodes();
                for (int i = 0; i < nodes.size(); i++) {
                    for (int j = i + 1; j < nodes.size(); j++) {
                        assertFalse(nodes.get(i).box.intersects(nodes.get(j).box), name + " seed " + seed + ": overlap " + i + "/" + j);
                    }
                    if (!nodes.get(i).shape.kind().equals("entrance")) {
                        assertTrue(nodes.get(i).box.maxY() < 70 - 1, name + " seed " + seed + ": piece reaches the surface");
                    }
                }
                // every piece hangs on the graph from the stair
                Map<Integer, Set<Integer>> adj = new HashMap<>();
                for (int[] e : plan.edges()) {
                    adj.computeIfAbsent(e[0], k -> new HashSet<>()).add(e[1]);
                    adj.computeIfAbsent(e[1], k -> new HashSet<>()).add(e[0]);
                }
                Set<Integer> seen = new HashSet<>(List.of(nodes.get(0).id));
                ArrayDeque<Integer> q = new ArrayDeque<>(seen);
                while (!q.isEmpty()) {
                    for (int v : adj.getOrDefault(q.poll(), Set.of())) {
                        if (seen.add(v)) {
                            q.add(v);
                        }
                    }
                }
                assertEquals(nodes.size(), seen.size(), name + " seed " + seed + ": disconnected pieces");
                nodes.stream().filter(DungeonPlanner.Node::isRoom).forEach(n -> kindsSeen.add(n.shape.kind()));
                roomsMin = (int) Math.min(roomsMin, rooms);
                roomsMax = (int) Math.max(roomsMax, rooms);
                loopsTotal += plan.loops();
                secrets += nodes.stream().anyMatch(n -> "secret".equals(n.role)) ? 1 : 0;
                if (seed <= 3) {
                    Files.writeString(out.resolve(name + "_s" + seed + ".json"), gson.toJson(dump(plan)));
                }
            }
            report.append(String.format("%s: rooms %d-%d, loops %d, secret rooms in %d/%d, kinds %s%n", name, roomsMin, roomsMax, loopsTotal, secrets,
                    SEEDS, kindsSeen));
        }
        Files.writeString(out.resolve("report.txt"), report.toString());
        System.out.print(report);
    }

    private static Map<String, Object> dump(DungeonPlanner.Plan plan) {
        Map<String, Object> m = new HashMap<>();
        List<Map<String, Object>> nodes = new ArrayList<>();
        for (DungeonPlanner.Node n : plan.nodes()) {
            Map<String, Object> o = new HashMap<>();
            o.put("id", n.id);
            o.put("kind", n.shape.kind());
            o.put("template", n.shape.id() == null ? null : n.shape.id().toString());
            o.put("variant", n.shape.variant());
            o.put("param", n.shape.param());
            o.put("rotation", n.rotation.name());
            o.put("origin", new int[]{n.origin.getX(), n.origin.getY(), n.origin.getZ()});
            o.put("box", new int[]{n.box.minX(), n.box.minY(), n.box.minZ(), n.box.maxX(), n.box.maxY(), n.box.maxZ()});
            o.put("role", n.role);
            o.put("final", n == plan.finalRoom());
            nodes.add(o);
        }
        m.put("nodes", nodes);
        m.put("edges", plan.edges());
        m.put("seals", plan.seals().stream().map(s -> Map.of("pos", new int[]{s.pos().getX(), s.pos().getY(), s.pos().getZ()},
                "facing", s.facing().getName(), "type", s.type())).toList());
        Map<String, Object> acts = new HashMap<>();
        plan.actions().forEach((k, v) -> acts.put(String.valueOf(k), v.stream().map(a -> Map.of("pos",
                new int[]{a.pos().getX(), a.pos().getY(), a.pos().getZ()}, "action", a.action())).toList()));
        m.put("actions", acts);
        m.put("entrance", new int[]{plan.entrance().getX(), plan.entrance().getY(), plan.entrance().getZ()});
        m.put("attempts", plan.attempts());
        m.put("loops", plan.loops());
        return m;
    }
}
