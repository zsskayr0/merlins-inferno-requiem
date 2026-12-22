package dev.zsskayr.merlins_inferno.client.grimmorium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Requirement;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Trail;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.ForgeModel;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.ForgeModel.Part;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Paginator;
import dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure.Layout;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The lessons' own parts: requirements, the Trail, the forge as the book builds it, and steps starting their own pages. */
class GrimmoriumLessonTest {
    private static Requirement req(String json) {
        return Requirement.read(JsonParser.parseString(json).getAsJsonObject(), "test");
    }

    @Test void requirementsRead() {
        assertEquals(2, req("{\"circle\": 2}").circle());
        assertEquals(Requirement.Kind.ENTITY, req("{\"entity\": \"merlins_inferno:cain\"}").kind());
        assertEquals(2, req("{\"items\": [\"a:b\", \"a:c\"]}").ids().size());
        assertThrows(IllegalArgumentException.class, () -> req("{\"circle\": 4}"));
        assertThrows(IllegalArgumentException.class, () -> req("{\"smell\": \"a:b\"}"));
        assertThrows(IllegalArgumentException.class, () -> req("{\"circle\": 2, \"items\": \"a:b\"}"));
    }

    @Test void trailReadsInOrder() {
        Trail t = Trail.read("merlins_inferno", JsonParser.parseString("""
                {"circles": [
                  {"circle": 2, "milestones": [{"id": "b", "icon": "a:b", "done": {"circle": 2}}]},
                  {"circle": 1, "milestones": [{"id": "a", "icon": "a:a", "done": {"items": "a:a"}, "opens": "teachings:x"}]}
                ]}""").getAsJsonObject());
        assertEquals(1, t.circles().getFirst().circle());
        assertEquals("merlins_inferno:teachings/x", t.circles().getFirst().milestones().getFirst().opens().toString());
        assertThrows(IllegalArgumentException.class, () -> Trail.read("m", JsonParser.parseString("""
                {"circles": [{"circle": 1, "milestones": [{"id": "a", "icon": "a:a", "done": {"circle": 1}},
                  {"id": "a", "icon": "a:a", "done": {"circle": 1}}]}]}""").getAsJsonObject()));
        assertEquals(1, Trail.reached(List.of(true, false, true)));
        assertEquals(2, Trail.reached(List.of(true, true)));
    }

    @Test void cubeIsClosedRoundItsCore() {
        var shape = ForgeModel.shape(Layout.CUBE_3, 3, true);
        var parts = ForgeModel.build(Layout.CUBE_3, shape, true);
        assertEquals(27, parts.size());
        assertEquals(Part.CORE, parts.get(BlockPos.ZERO));
        assertEquals(Part.CONTROLLER, parts.get(new BlockPos(0, 0, 1)));
        assertEquals(25, ForgeModel.count(parts, Part.SHELL));
        assertEquals(0, ForgeModel.count(parts, Part.SPEED));
    }

    @Test void towersFollowTheRules() {
        for (Layout layout : List.of(Layout.CUBE_5, Layout.CUBE_7, Layout.CUBE_9)) {
            int r = layout.radius();
            var shape = ForgeModel.shape(layout, 0, true);
            assertEquals(2 * r + 1, shape.height(), "a tower is at least as tall as it is wide");
            var parts = ForgeModel.build(layout, shape, true);
            assertEquals(Part.CORE, parts.get(BlockPos.ZERO), "the Core sits in the middle of the floor");
            assertEquals(Part.CONTROLLER, parts.get(new BlockPos(0, 0, r)));
            assertEquals(r - 1, ForgeModel.count(parts, Part.SPEED));
            assertEquals(r - 1, ForgeModel.count(parts, Part.YIELD));
            assertEquals(shape.shellBlocks() - 2, ForgeModel.count(parts, Part.SHELL), "shell = the box less the Core and Controller");
            parts.forEach((pos, part) -> {
                if (part == Part.SPEED || part == Part.YIELD) {
                    assertEquals(0, shape.axes(pos.getX(), pos.getY(), pos.getZ()), "catalysts stand inside");
                    assertTrue(pos.getY() == 1 || pos.getY() == 2, "in the two layers above the floor");
                }
            });
            var open = ForgeModel.shape(layout, 11, false);
            assertEquals(11, open.height());
            var openParts = ForgeModel.build(layout, open, false);
            assertTrue(openParts.keySet().stream().noneMatch(p -> p.getY() == 10 && Math.abs(p.getX()) < r && Math.abs(p.getZ()) < r),
                    "an open top has nothing inside its top layer");
        }
    }

    @Test void aStepStartsItsOwnPage() {
        var pages = Paginator.paginate(List.of(new Paginator.Size(10, false), new Paginator.Size(20, true, true),
                new Paginator.Size(10, false), new Paginator.Size(10, false, true)), 200);
        assertEquals(3, pages.size());
        assertEquals(1, pages.get(1)[0]);
        assertEquals(3, pages.get(2)[0]);
    }

    @Test void lozengesRunFromWeakestToStrongest() {
        var lo = dev.zsskayr.merlins_inferno.client.grimmorium.layout.CreaturePieces.class;
        assertEquals(1, dev.zsskayr.merlins_inferno.client.grimmorium.layout.CreaturePieces.lozenges(8, 8, 900));
        assertEquals(5, dev.zsskayr.merlins_inferno.client.grimmorium.layout.CreaturePieces.lozenges(900, 8, 900));
        assertEquals(0, dev.zsskayr.merlins_inferno.client.grimmorium.layout.CreaturePieces.lozenges(0, 8, 900));
        int andras = dev.zsskayr.merlins_inferno.client.grimmorium.layout.CreaturePieces.lozenges(370, 8, 900);
        assertTrue(andras >= 4, "a boss of 370 health is high on the scale");
    }
}
