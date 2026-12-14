package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Den site selection over synthetic height fields: no world, no registries. */
class HydeDenSitesTest {
    static final int CX = 8, CZ = 8, SEA = 32, MIN = 36, MAX = 210;

    /** Solid below the height field; lava wherever {@code lava} says so. */
    record Field(IntBinaryOperator h, Lava lava) implements HydeDenSites.Terrain {
        interface Lava { boolean at(int x, int y, int z); }
        Field(IntBinaryOperator h) { this(h, (x, y, z) -> false); }
        public int height(int x, int z) { return h.applyAsInt(x, z); }
        public boolean solid(int x, int y, int z) { return y < height(x, z); }
        public boolean fluid(int x, int y, int z) { return lava.at(x, y, z); }
    }

    static HydeDenSites.Site site(HydeDenKind kind, HydeDenSites.Terrain t) {
        return HydeDenSites.site(kind, t, CX, CZ, SEA, MIN, MAX);
    }

    static final Field FLAT = new Field((x, z) -> 80);
    /** Rises one block every three towards +x. */
    static final Field GENTLE = new Field((x, z) -> 80 + Math.floorDiv(x - CX, 3));
    /** Rises one block per block towards +x. */
    static final Field STEEP = new Field((x, z) -> 80 + (x - CX));
    /** Flat floor west of x=4, then a hill climbing three per block. */
    static final Field HILLSIDE = new Field((x, z) -> Math.min(140, 80 + Math.max(0, (x - (CX - 4)) * 3)));
    /** A thirty-block face: low ground west of the centre, high ground from it east. */
    static final Field CLIFF = new Field((x, z) -> x < CX ? 60 : 90);

    @Test
    void openGroundTakesOnlyExposedOrShelterDens() {
        var exposed = site(HydeDenKind.EXPOSED, FLAT);
        assertNotNull(exposed);
        assertEquals(new BlockPos(CX, 80, CZ), exposed.origin());
        assertNotNull(site(HydeDenKind.ROCK_SHELTER, FLAT));
        assertNull(site(HydeDenKind.CAVERN, FLAT), "no hill to dig into");
        assertNull(site(HydeDenKind.CLIFFSIDE, FLAT), "no face to cut a ledge in");
    }

    @Test
    void theMouthFacesDownhill() {
        assertEquals(Direction.WEST, site(HydeDenKind.EXPOSED, GENTLE).facing());
        assertEquals(Direction.WEST, site(HydeDenKind.ROCK_SHELTER, GENTLE).facing());
    }

    @Test
    void slopeLimitsDifferByKind() {
        assertNull(site(HydeDenKind.EXPOSED, STEEP), "an exposed bed needs near-level ground");
        var shelter = site(HydeDenKind.ROCK_SHELTER, STEEP);
        assertNotNull(shelter, "a rock shelter leans on a slope");
        assertEquals(Direction.WEST, shelter.facing());
    }

    @Test
    void altitudeAndSeaLevelAreRespected() {
        assertNull(site(HydeDenKind.EXPOSED, new Field((x, z) -> 34)), "too close to the lava sea");
        assertNull(site(HydeDenKind.EXPOSED, new Field((x, z) -> 230)), "above max_y");
        assertNotNull(HydeDenSites.site(HydeDenKind.EXPOSED, new Field((x, z) -> 230), CX, CZ, SEA, MIN, 250));
    }

    @Test
    void lavaUnderfootOrNearbyRejects() {
        assertNull(site(HydeDenKind.EXPOSED, new Field((x, z) -> 80, (x, y, z) -> x == CX && z == CZ && y == 79)));
        assertNull(site(HydeDenKind.ROCK_SHELTER, new Field((x, z) -> 80, (x, y, z) -> x == CX + 3 && y == 79)),
                "lava three blocks away is too close to sleep beside");
    }

    @Test
    void cavernsAreDugIntoAHillWithOpenGroundInFront() {
        var cavern = site(HydeDenKind.CAVERN, HILLSIDE);
        assertNotNull(cavern);
        assertEquals(new BlockPos(CX - 4, 80, CZ), cavern.origin());
        assertEquals(Direction.WEST, cavern.facing(), "the tunnel runs east, into the hill");
        var molten = new Field(HILLSIDE.h(), (x, y, z) -> x == CX && y <= 80);
        assertNull(site(HydeDenKind.CAVERN, molten), "never tunnel into a lava pocket");
        var hollow = new HydeDenSites.Terrain() {
            public int height(int x, int z) { return HILLSIDE.height(x, z); }
            public boolean solid(int x, int y, int z) { return HILLSIDE.solid(x, y, z) && !(x == CX + 1 && y == 82); }
            public boolean fluid(int x, int y, int z) { return false; }
        };
        assertNull(site(HydeDenKind.CAVERN, hollow), "a void at head height would open the tunnel into a cave");
    }

    @Test
    void cliffDensSitHalfwayUpAFace() {
        var cliff = site(HydeDenKind.CLIFFSIDE, CLIFF);
        assertNotNull(cliff);
        assertEquals(Direction.WEST, cliff.facing(), "the ledge looks out over the drop");
        assertEquals(CX, cliff.origin().getX());
        int y = cliff.origin().getY();
        assertTrue(y >= 64 && y <= 86, "at least four above the foot and four under the top, got " + y);
        assertNull(site(HydeDenKind.CLIFFSIDE, new Field((x, z) -> x < CX ? 80 : 86)), "a six-block step is no cliff");
    }

    @Test
    void everySiteStaysInsideItsChunk() {
        Field[] fields = {FLAT, GENTLE, STEEP, HILLSIDE, CLIFF};
        for (HydeDenKind kind : HydeDenKind.values()) {
            for (Field f : fields) {
                var s = site(kind, f);
                if (s == null) continue;
                assertTrue(Math.abs(s.origin().getX() - CX) <= 6 && Math.abs(s.origin().getZ() - CZ) <= 6, kind + " " + s);
            }
        }
    }

    @Test
    void denKindWeightsMatchTheDesignSplit() {
        int total = 0;
        for (HydeDenKind k : HydeDenKind.values()) total += k.defaultWeight;
        assertEquals(100, total);
        assertEquals(45, HydeDenKind.ROCK_SHELTER.defaultWeight);
        assertEquals(30, HydeDenKind.CLIFFSIDE.defaultWeight);
        assertEquals(20, HydeDenKind.CAVERN.defaultWeight);
        assertEquals(5, HydeDenKind.EXPOSED.defaultWeight);
        for (HydeDenKind k : HydeDenKind.values()) assertEquals(k, HydeDenKind.of(k.id()));
    }
}
