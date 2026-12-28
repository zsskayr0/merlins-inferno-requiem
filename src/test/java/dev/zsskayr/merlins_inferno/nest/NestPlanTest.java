package dev.zsskayr.merlins_inferno.nest;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class NestPlanTest {
    private interface Each { void at(WyvernSpecies kind, NestSize size, int seed, NestPlan plan); }
    private static void each(Each each) {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (NestSize size : NestSize.values()) for (int seed = 0; seed < 12; seed++) each.at(kind, size, seed, NestPlan.of(kind, size, seed, 0));
    }
    @Test void asksForAboutWhatWasDrawn() {
        int[] least = {60, 220, 600}, most = {220, 480, 1100};
        each((kind, size, seed, plan) -> {
            int n = plan.cells.size();
            assertTrue(n >= least[size.ordinal()] && n <= most[size.ordinal()], kind + " " + size + " " + seed + ": " + n);
            assertEquals(n, plan.wants().values().stream().mapToInt(i -> i).sum());
        });
    }
    @Test void leavesRoomForTheEggsAndTheWayIn() {
        each((kind, size, seed, plan) -> {
            Set<BlockPos> taken = new HashSet<>();
            for (NestPlan.Cell c : plan.cells) {
                assertTrue(taken.add(c.pos()), "twice at " + c.pos());
                assertTrue(c.pos().getY() >= -1);
            }
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y < 3; y++) assertFalse(taken.contains(new BlockPos(x, y, z)), kind + " " + size + " " + seed);
        });
    }
    @Test void isTheSameForTheSameSeedAndTurnsWhole() {
        for (WyvernSpecies kind : WyvernSpecies.values()) {
            var first = NestPlan.of(kind, NestSize.MEDIUM, 5, 0).cells;
            for (int i = 0; i < 80; i++) NestPlan.of(kind, NestSize.SMALL, 100 + i, 0); // out of memory with it
            assertEquals(first, NestPlan.of(kind, NestSize.MEDIUM, 5, 0).cells);
            assertNotEquals(first, NestPlan.of(kind, NestSize.MEDIUM, 6, 0).cells);
            var turned = NestPlan.of(kind, NestSize.MEDIUM, 5, 1).cells;
            assertEquals(first.size(), turned.size());
            for (int i = 0; i < first.size(); i++) assertEquals(new BlockPos(-first.get(i).pos().getZ(), first.get(i).pos().getY(), first.get(i).pos().getX()), turned.get(i).pos());
        }
    }
    @Test void anotherEggHelpsATenth() {
        assertEquals(1.25, EggPlaces.nested(1), 1e-9);
        assertEquals(1.25 * 1.2, EggPlaces.nested(3), 1e-9);
    }
    @Test void anEggIsReadyInThreeDaysAndNoSooner() {
        EggData egg = EggData.plain(WyvernSpecies.BOREAL);
        assertFalse(egg.warmed(71999).ready());
        assertTrue(egg.warmed(71999).warmed(5).ready());
        assertEquals(EggData.HATCHES, egg.warmed(1L << 40).warmth());
        assertEquals(WyvernSpecies.BOREAL, new EggData("nonsense", 1, 0, 0, java.util.Optional.empty(), java.util.Optional.empty()).colours(WyvernSpecies.BOREAL).species);
    }

    @Test void aLaidEggKeepsItsLineAndTellsNobody() {
        var line = new dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat.of(WyvernSpecies.TEMPEST).id(), "bold;robust", true, new java.util.UUID(1, 1), new java.util.UUID(2, 2));
        EggData egg = EggData.laid(line, new java.util.UUID(3, 3), net.minecraft.util.RandomSource.create(1));
        assertTrue(egg.female(net.minecraft.util.RandomSource.create(1)));
        EggData kept = egg.warmed(100).planted(net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, net.minecraft.core.BlockPos.ZERO)).keptBy(new java.util.UUID(4, 4)).at(5);
        assertEquals(line, kept.line().orElseThrow());
        var tag = EggData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, kept).getOrThrow();
        assertEquals(kept, EggData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow());
        assertTrue(EggData.shell(egg.coat(), egg.seed()).line().isEmpty());
    }

    @Test void everyNestHasRoomForAllItsEggs() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (NestSize size : NestSize.values()) for (int seed = 0; seed < 12; seed++) {
            java.util.Set<net.minecraft.core.BlockPos> full = new java.util.HashSet<>();
            for (var cell : NestPlan.of(kind, size, seed, seed & 3).cells) full.add(cell.pos());
            full.add(net.minecraft.core.BlockPos.ZERO);
            var spots = NestBlockEntity.spots(size, size.eggs, java.util.List.of(), p -> !full.contains(p) && full.contains(p.below()));
            assertEquals(size.eggs, spots.size(), kind + " " + size + " " + seed);
            assertEquals(new net.minecraft.core.BlockPos(0, 1, 0), spots.getFirst());
            if (size.eggs > 1) assertEquals(size.eggs - 1, NestBlockEntity.spots(size, size.eggs - 1, java.util.List.of(spots.getFirst()), p -> !full.contains(p) && full.contains(p.below())).size());
        }
    }
}
