package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.portal.OblivionDimension;
import dev.zsskayr.merlins_inferno.portal.OblivionPortals;
import dev.zsskayr.merlins_inferno.portal.OblivionSwords;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.structure.AncientBattlefieldStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;

/** The Battlefield islands and their Oblivion swords: one lands on the other, both ways, off the world's own seed. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class OblivionSwordGameTests {
    private static final int REGIONS = 6;

    /** First island (nearest the origin) the world's seed gives the Nether, with the sword Oblivion plans for it. */
    private static OblivionSwords.Plan firstPlan(MinecraftServer server, ServerLevel oblivion) {
        RandomSpreadStructurePlacement placement = new RandomSpreadStructurePlacement(AncientBattlefieldStructure.SPACING,
                AncientBattlefieldStructure.SEPARATION, RandomSpreadType.LINEAR, AncientBattlefieldStructure.SALT);
        var chunks = oblivion.getChunkSource();
        OblivionSwords.Plan best = null;
        long bestDist = Long.MAX_VALUE;
        for (int rx = -REGIONS; rx <= REGIONS; rx++) {
            for (int rz = -REGIONS; rz <= REGIONS; rz++) {
                ChunkPos start = placement.getPotentialStructureChunk(oblivion.getSeed(), rx, rz);
                Optional<OblivionSwords.Plan> plan = OblivionSwords.plan(server, start, chunks.getGenerator(), oblivion,
                        chunks.randomState(), server.getStructureManager());
                if (plan.isPresent()) {
                    long dx = plan.get().nether().getX(), dz = plan.get().nether().getZ();
                    long dist = dx * dx + dz * dz;
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = plan.get();
                    }
                }
            }
        }
        return best;
    }

    /** Stepping into a Battlefield's portal sets you down in its sword, lit, and the pair is on the books. */
    @GameTest(template = "bench_empty", timeoutTicks = 1200)
    public static void islandLandsOnItsSword(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        ServerLevel oblivion = server.getLevel(OblivionDimension.LEVEL);
        helper.assertTrue(nether != null && oblivion != null, "Nether and Oblivion are loaded");
        OblivionSwords.Plan plan = firstPlan(server, oblivion);
        helper.assertTrue(plan != null, "The seed gives the Nether at least one Battlefield island near the origin");

        BlockPos arrival = OblivionDimension.ensureArrival(oblivion, plan.nether(), Level.NETHER);
        BlockPos portal = plan.portal();
        helper.assertTrue(arrival.equals(portal.offset(2, 0, 2)), "The traveller arrives beside the sword's portal, not on some other sword");
        helper.assertTrue(oblivion.getBlockState(portal).is(ModBlocks.OBLIVION_PORTAL.get()), "The sword's opening is lit");
        helper.assertTrue(OblivionPortals.get(oblivion).all().contains(portal), "The sword is among Oblivion's portals");

        OblivionPortals.Link link = OblivionPortals.get(oblivion).linkAt(portal);
        helper.assertTrue(link != null, "The sword is linked");
        helper.assertTrue(link.nether().equals(plan.nether()), "The link points at the island's portal");
        helper.assertTrue(link.exit().equals(plan.exit()), "The link points at the way out of the island");
        helper.succeed();
    }

    /** Asking again, from the same island, lands on the same sword and does not raise another. */
    @GameTest(template = "bench_empty", timeoutTicks = 1200)
    public static void sameIslandSameSword(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel oblivion = server.getLevel(OblivionDimension.LEVEL);
        helper.assertTrue(oblivion != null, "Oblivion is loaded");
        OblivionSwords.Plan plan = firstPlan(server, oblivion);
        helper.assertTrue(plan != null, "A Battlefield island exists near the origin");

        BlockPos first = OblivionDimension.ensureArrival(oblivion, plan.nether(), Level.NETHER);
        int portals = OblivionPortals.get(oblivion).all().size();
        int links = OblivionPortals.get(oblivion).links().size();
        BlockPos second = OblivionDimension.ensureArrival(oblivion, plan.nether().offset(3, 0, 1), Level.NETHER);
        helper.assertTrue(first.equals(second), "Standing a few blocks off in the island's portal still gives the same sword");
        helper.assertTrue(OblivionPortals.get(oblivion).all().size() == portals, "No second portal was registered");
        helper.assertTrue(OblivionPortals.get(oblivion).links().size() == links, "No second link was written");
        helper.succeed();
    }

    /** A Nether portal that is no Battlefield's is not matched to any sword. */
    @GameTest(template = "bench_empty", timeoutTicks = 600)
    public static void farFromAnyIslandHasNoSword(GameTestHelper helper) {
        ServerLevel oblivion = helper.getLevel().getServer().getLevel(OblivionDimension.LEVEL);
        helper.assertTrue(oblivion != null, "Oblivion is loaded");
        helper.assertTrue(OblivionSwords.resolve(oblivion, new BlockPos(1_000_003, 64, 1_000_003)) == null,
                "Far from every island, the sword is none: the old nearest-land way applies");
        helper.succeed();
    }

    /** A sword reached by exploring carries the same link out: leaving it goes to its own island. */
    @GameTest(template = "bench_empty", timeoutTicks = 1200)
    public static void swordLeadsBackToItsIsland(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel oblivion = server.getLevel(OblivionDimension.LEVEL);
        helper.assertTrue(oblivion != null, "Oblivion is loaded");
        OblivionSwords.Plan plan = firstPlan(server, oblivion);
        helper.assertTrue(plan != null, "A Battlefield island exists near the origin");

        OblivionDimension.ensureArrival(oblivion, plan.nether(), Level.NETHER);
        // Anywhere along the blade counts as that sword, the way the portal block asks it.
        BlockPos onTheBlade = plan.portal().offset(3, 5, 0);
        OblivionPortals.Link link = OblivionPortals.get(oblivion).linkAt(onTheBlade);
        helper.assertTrue(link != null, "A spot on the blade finds the sword's link");
        helper.assertTrue(link.exit().equals(plan.exit()), "Leaving it leads out to the island's own way out");
        helper.assertTrue(OblivionPortals.get(oblivion).linkAt(plan.portal().offset(60, 0, 0)) == null,
                "A spot far along the ground is not that sword");
        helper.succeed();
    }
}
