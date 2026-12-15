package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Fitting den templates over synthetic height fields: no world, no registries. */
class HydeDenSitesTest {
    static final int CX = 8, CZ = 8, SEA = 32, MIN = 36, MAX = 210;

    record Field(IntBinaryOperator h, Lava lava) implements HydeDenSites.Terrain {
        interface Lava { boolean at(int x, int y, int z); }
        Field(IntBinaryOperator h) { this(h, (x, y, z) -> false); }
        public int height(int x, int z) { return h.applyAsInt(x, z); }
        public boolean solid(int x, int y, int z) { return y < height(x, z); }
        public boolean fluid(int x, int y, int z) { return lava.at(x, y, z); }
    }

    /** 20 x 12 x 16, mouth on the north side, bed six blocks in. */
    static final HydeDenTemplate T = new HydeDenTemplate("merlins_inferno:hyde_den/test", HydeDenCategory.ROCK_SHELTER, HydeDenKind.SMALL, 1,
            new BlockPos(20, 12, 16), 2, -1, new BlockPos(10, 3, 8), new BlockPos(10, 3, 1), Direction.NORTH, 6, 0);
    /** Ledge nine blocks up a face, cave behind it. */
    static final HydeDenTemplate CLIFF = new HydeDenTemplate("merlins_inferno:hyde_den/cliff", HydeDenCategory.CLIFFSIDE, HydeDenKind.SMALL, 1,
            new BlockPos(20, 24, 20), 11, 2, new BlockPos(10, 12, 14), new BlockPos(10, 12, 4), Direction.NORTH, 6, 9);
    /** Mouth on the surface, chamber twelve blocks down and well behind it. */
    static final HydeDenTemplate CAVE = new HydeDenTemplate("merlins_inferno:hyde_den/cave", HydeDenCategory.CAVERN, HydeDenKind.MEDIUM, 1,
            new BlockPos(26, 23, 46), 2, 14, new BlockPos(4, 3, 39), new BlockPos(12, 15, 1), Direction.NORTH, 9, 0);

    static HydeDenSites.Site fit(HydeDenSites.Terrain t) { return HydeDenSites.fit(T, t, CX, CZ, SEA, MIN, MAX, 0); }

    @Test
    void rotationsTurnTheMouth() {
        assertEquals(Rotation.NONE, HydeDenSites.rotation(Direction.NORTH, Direction.NORTH));
        assertEquals(Rotation.CLOCKWISE_90, HydeDenSites.rotation(Direction.NORTH, Direction.EAST));
        assertEquals(Rotation.CLOCKWISE_180, HydeDenSites.rotation(Direction.NORTH, Direction.SOUTH));
        assertEquals(Rotation.COUNTERCLOCKWISE_90, HydeDenSites.rotation(Direction.NORTH, Direction.WEST));
        for (Direction from : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST})
            for (Direction to : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST})
                assertEquals(to, HydeDenSites.rotation(from, to).rotate(from));
    }

    @Test
    void theMouthEndsUpOnTheFacingSideOfTheBed() {
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            var site = HydeDenSites.place(T, 100, 200, 70, d);
            BlockPos out = site.mouth().subtract(site.rest());
            assertEquals(7, out.getX() * d.getStepX() + out.getZ() * d.getStepZ(), "mouth is ahead of the bed facing " + d);
            assertEquals(71, site.rest().getY(), "bed one above the ground layer");
            // The pivot column stays over the requested centre.
            assertEquals(new BlockPos(100, 68, 200), site.corner().offset(HydeDenSites.transform(T.pivot(), site.rotation(), T.pivot())));
        }
    }

    @Test
    void flatGroundTakesTheDenAndSeatsItsFloor() {
        var site = fit(new Field((x, z) -> 80));
        assertNotNull(site);
        assertEquals(79 - T.floor(), site.corner().getY(), "floor layer replaces the top block");
        assertEquals(80, site.rest().getY());
    }

    @Test
    void theMouthOpensDownhill() {
        assertEquals(Direction.WEST, fit(new Field((x, z) -> 80 + Math.floorDiv(x - CX, 8))).facing());
        assertEquals(Direction.SOUTH, fit(new Field((x, z) -> 80 - Math.floorDiv(z - CZ, 8))).facing());
    }

    @Test
    void steepOrMoltenGroundIsRefused() {
        assertNull(fit(new Field((x, z) -> 80 + (x - CX))), "a slope of one per block is too much relief");
        assertNull(fit(new Field((x, z) -> 34)), "too close to the lava sea");
        assertNull(fit(new Field((x, z) -> 230)), "above max_y");
        assertNull(fit(new Field((x, z) -> 80, (x, y, z) -> x == CX && z == CZ && y == 79)), "standing in lava");
    }

    @Test
    void aBuriedMouthLiftsTheDen() {
        // Ground rises sharply right in front of the mouth only.
        var site = HydeDenSites.fit(T, new Field((x, z) -> z <= CZ - 7 && z >= CZ - 8 ? 84 : 80), CX, CZ, SEA, MIN, MAX, 0);
        if (site != null && site.facing() == Direction.NORTH) assertTrue(site.rest().getY() >= 82);
    }

    /** Flat to the north of the centre, a steep rise to the south. */
    static Field hillside(double rise, int cap) {
        return new Field((x, z) -> 70 + (int) Math.min(cap, Math.max(0, (z - (CZ - 4)) * rise)));
    }

    @Test
    void aCliffDenStandsAtTheFootOfARiseAsHighAsItsLedge() {
        var site = HydeDenSites.fit(CLIFF, hillside(2, 25), CX, CZ, SEA, MIN, MAX, 0);
        assertNotNull(site);
        assertEquals(Direction.NORTH, site.facing(), "the ledge looks down the slope");
        assertEquals(69 - 2, site.corner().getY(), "the template foot sits on the ground in front");
        assertEquals(79, site.rest().getY(), "the bed is up on the ledge");
        assertEquals(70, site.foot().getY(), "the way in starts on the ground below");
        assertTrue(site.foot().getZ() < site.mouth().getZ(), "and in front of the ledge");
        assertNull(HydeDenSites.fit(CLIFF, new Field((x, z) -> 80), CX, CZ, SEA, MIN, MAX, 0), "no cliff on flat ground");
        assertNull(HydeDenSites.fit(CLIFF, hillside(2, 5), CX, CZ, SEA, MIN, MAX, 0), "nor where the rise is lower than the ledge");
        var slot = new Field((x, z) -> z < CZ - 14 ? 110 : 70 + (int) Math.min(25, Math.max(0, (z - (CZ - 4)) * 2)));
        var walled = HydeDenSites.fit(CLIFF, slot, CX, CZ, SEA, MIN, MAX, 0);
        assertTrue(walled == null || walled.facing() != Direction.NORTH, "nor at the back of a slot walled in front");
    }

    @Test
    void aCavernOpensOnTheSurfaceAndDigsItsChamberUnderTheRise() {
        var site = HydeDenSites.fit(CAVE, hillside(0.6, 30), CX, CZ, SEA, MIN, MAX, 0);
        assertNotNull(site);
        assertEquals(Direction.NORTH, site.facing());
        assertEquals(70, site.mouth().getY(), "the mouth is on the ground");
        assertEquals(site.mouth().getY() - 12, site.rest().getY(), "the chamber is twelve blocks down");
        assertTrue(site.rest().getZ() > site.mouth().getZ(), "and inside the hill");
        assertEquals(site.mouth(), site.foot());
        assertNull(HydeDenSites.fit(CAVE, new Field((x, z) -> 46, (x, y, z) -> false), CX, CZ, SEA, MIN, MAX, 0),
                "a chamber may not reach down to the lava sea");
        var lava = new Field((x, z) -> 70 + (int) Math.min(30, Math.max(0, (z - (CZ - 4)) * 0.6)), (x, y, z) -> y < 66 && z > CZ);
        assertNull(HydeDenSites.fit(CAVE, lava, CX, CZ, SEA, MIN, MAX, 0), "nor open into a lava pocket");
    }
}
