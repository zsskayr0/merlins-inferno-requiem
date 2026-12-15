package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Reads every den template the structure lists and checks it can hold a Hyde: bed, room, way out, no loose lava. */
class HydeDenTemplatesTest {
    record Cells(BlockPos size, Map<BlockPos, String> blocks) {
        String at(BlockPos p) { return blocks.get(p); }
        boolean inside(BlockPos p) {
            return p.getX() >= 0 && p.getY() >= 0 && p.getZ() >= 0 && p.getX() < size.getX() && p.getY() < size.getY() && p.getZ() < size.getZ();
        }
    }

    static boolean solid(String name) {
        if (name == null || name.equals("minecraft:air") || name.equals("minecraft:lava")) return false;
        String b = name.substring(name.indexOf(':') + 1);
        if (b.contains("black_grass") || b.contains("black_sprouts") || b.contains("black_roots")) return false;
        return !(b.contains("coral") && !b.endsWith("block"));
    }

    static List<HydeDenTemplate> templates() throws Exception {
        try (InputStream in = HydeDenTemplatesTest.class.getResourceAsStream("/data/merlins_inferno/worldgen/structure/hyde_den.json")) {
            assertNotNull(in, "hyde_den.json on the classpath");
            var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().get("templates");
            return HydeDenTemplate.CODEC.listOf().parse(JsonOps.INSTANCE, json).getOrThrow();
        }
    }

    static Cells load(HydeDenTemplate t) throws Exception {
        String path = t.id().substring(t.id().indexOf(':') + 1);
        try (InputStream in = HydeDenTemplatesTest.class.getResourceAsStream("/data/merlins_inferno/structure/" + path + ".nbt")) {
            assertNotNull(in, t.id() + " template file");
            CompoundTag root = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            ListTag size = root.getList("size", Tag.TAG_INT);
            ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
            Map<BlockPos, String> blocks = new HashMap<>();
            for (Tag e : root.getList("blocks", Tag.TAG_COMPOUND)) {
                CompoundTag b = (CompoundTag) e;
                ListTag pos = b.getList("pos", Tag.TAG_INT);
                blocks.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), palette.getCompound(b.getInt("state")).getString("Name"));
            }
            return new Cells(new BlockPos(size.getInt(0), size.getInt(1), size.getInt(2)), blocks);
        }
    }

    @Test
    void everySizeAndCategoryIsListed() throws Exception {
        Set<HydeDenKind> kinds = new HashSet<>();
        Set<HydeDenCategory> categories = new HashSet<>();
        for (var t : templates()) { kinds.add(t.kind()); categories.add(t.category()); }
        assertEquals(Set.of(HydeDenKind.values()), kinds);
        assertEquals(Set.of(HydeDenCategory.values()), categories);
    }

    @Test
    void everyTemplateMatchesItsEntryAndHoldsAHyde() throws Exception {
        for (var t : templates()) {
            Cells c = load(t);
            assertEquals(t.size(), c.size(), t.id() + " size");
            BlockPos rest = t.rest();
            // A Hyde is 1.35 wide and 1.55 tall: two by two columns, two blocks high, over solid floor, under a roof.
            for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
                BlockPos col = rest.offset(a, 0, b);
                assertFalse(solid(c.at(col)) || solid(c.at(col.above())), t.id() + " has no room at " + col);
                assertTrue(solid(c.at(col.below())), t.id() + " has no floor under " + col);
                if (t.category() == HydeDenCategory.EXPOSED) continue;   // open to the sky by design
                boolean roof = false;
                for (int y = col.getY() + 2; y < c.size().getY() && !roof; y++) roof = solid(c.at(new BlockPos(col.getX(), y, col.getZ())));
                assertTrue(roof, t.id() + " bed is not under a roof at " + col);
            }
            assertFalse(solid(c.at(t.mouth())), t.id() + " mouth is blocked");
            assertTrue(walkable(c, rest, t.mouth(), t.floor()), t.id() + " has no way from the bed to the mouth");
        }
    }

    @Test
    void lavaIsAlwaysContained() throws Exception {
        for (var t : templates()) {
            Cells c = load(t);
            for (var e : c.blocks().entrySet()) {
                if (!e.getValue().equals("minecraft:lava")) continue;
                for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN}) {
                    String n = c.at(e.getKey().relative(d));
                    assertTrue(n != null && !n.equals("minecraft:air"), t.id() + " lava at " + e.getKey() + " can run " + d);
                }
            }
        }
    }

    /**
     * A Hyde (1.35 wide, 1.55 tall) walks from {@code from} to within a block of {@code to}: its two by two footprint, two
     * high, steps at most one block, never stands in lava and has ground under at least one of its four columns.
     */
    static boolean walkable(Cells c, BlockPos from, BlockPos to, int floor) {
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(from);
        seen.add(from);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            if (Math.abs(p.getX() - to.getX()) <= 1 && Math.abs(p.getZ() - to.getZ()) <= 1 && Math.abs(p.getY() - to.getY()) <= 1) return true;
            for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos n = p.relative(d).above(dy);
                    if (seen.contains(n) || !fits(c, n)) continue;
                    seen.add(n);
                    queue.add(n);
                }
            }
        }
        return false;
    }

    static boolean fits(Cells c, BlockPos p) {
        if (!c.inside(p) || !c.inside(p.offset(1, 1, 1))) return false;
        boolean ground = false;
        for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
            BlockPos q = p.offset(a, 0, b);
            if (solid(c.at(q)) || solid(c.at(q.above())) || "minecraft:lava".equals(c.at(q))) return false;
            ground |= solid(c.at(q.below()));
        }
        return ground;
    }
}
