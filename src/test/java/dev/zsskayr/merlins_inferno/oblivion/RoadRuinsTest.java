package dev.zsskayr.merlins_inferno.oblivion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.RoadRuins;

class RoadRuinsTest {
    private static final long[] SEEDS = {1234L, 6797933909460951086L, 42L};
    private static final int REACH = 8000;

    private static List<RoadRuins.Group> standing(RoadRuins roads) {
        List<RoadRuins.Group> all = new ArrayList<>();
        roads.near(-REACH, -REACH, REACH, REACH, all);
        all.removeIf(group -> roads.deck(group) == RoadRuins.NONE);
        return all;
    }

    @Test
    void aboutAThirdOfTheRuinsKeepAChest() {
        for (long seed : SEEDS) {
            RoadRuins roads = new RoadRuins(new OblivionWorld(seed), seed, OblivionWorld.WORLD_TOP);
            List<RoadRuins.Group> all = standing(roads);
            long chests = all.stream().filter(RoadRuins.Group::hasChest).count();
            assertTrue(chests > all.size() * 0.22 && chests < all.size() * 0.38, "chests: " + chests + " of " + all.size());
        }
    }

    @Test
    void ruinsNeverStandBesideEachOther() {
        for (long seed : SEEDS) {
            RoadRuins roads = new RoadRuins(new OblivionWorld(seed), seed, OblivionWorld.WORLD_TOP);
            List<RoadRuins.Group> all = standing(roads);
            assertTrue(all.size() > 120, "too few road ruins: " + all.size());
            long eastWest = all.stream().filter(RoadRuins.Group::alongX).count();
            assertTrue(eastWest > all.size() * 0.65 && eastWest < all.size(), "east-west roads: " + eastWest + " of " + all.size());
            for (RoadRuins.Group a : all) {
                for (RoadRuins.Group b : all) {
                    if (a == b) {
                        continue;
                    }
                    int gapX = Math.max(0, Math.max(a.minX() - b.maxX(), b.minX() - a.maxX()));
                    int gapZ = Math.max(0, Math.max(a.minZ() - b.maxZ(), b.minZ() - a.maxZ()));
                    boolean sameRoad = a.alongX() == b.alongX() && a.across() == b.across();
                    if (sameRoad) {
                        assertTrue(gapX + gapZ > 0, "two groups of a road overlap");
                    } else {
                        assertTrue(Math.max(gapX, gapZ) >= 150, "a ruin stands " + Math.max(gapX, gapZ) + " blocks beside another, seed " + seed);
                    }
                }
            }
        }
    }

    @Test
    void aGroupHasOneHeightAndGroupsDiffer() {
        RoadRuins roads = new RoadRuins(new OblivionWorld(SEEDS[0]), SEEDS[0], OblivionWorld.WORLD_TOP);
        List<RoadRuins.Group> all = standing(roads);
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (RoadRuins.Group group : all) {
            int deck = roads.deck(group);
            assertEquals(deck, roads.deck(group));
            assertTrue(deck + 8 <= OblivionWorld.WORLD_TOP);
            low = Math.min(low, deck);
            high = Math.max(high, deck);
            // every block of the group maps into its piece
            for (int x = group.minX(); x <= group.maxX(); x += 7) {
                for (int z = group.minZ(); z <= group.maxZ(); z += 7) {
                    int px = group.pieceX(x, z), pz = group.pieceZ(x, z);
                    assertTrue(px >= 0 && px < RoadRuins.WIDTH && pz >= 0 && pz < group.length());
                }
            }
        }
        assertTrue(high - low > 40, "road heights barely change between groups");
    }
}
