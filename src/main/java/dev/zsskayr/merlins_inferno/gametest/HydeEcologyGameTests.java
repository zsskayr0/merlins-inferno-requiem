package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.ecology.Territory;
import dev.zsskayr.merlins_inferno.ecology.TerritoryRegistry;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeDenKind;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeEcology;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeHabitat;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Role;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSpawnRules;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Wild Hyde ecology against a real server level: territories, residents, recolonisation, dens on synthetic ground. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class HydeEcologyGameTests {

    // ---- residents in a real level

    private static void floor(GameTestHelper h) {
        for (int x = 1; x <= 7; x++) for (int z = 1; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    private static List<HydeEntity> group(GameTestHelper h, HydeSocial social, long seed) {
        floor(h);
        var level = h.getLevel();
        BlockPos anchor = h.absolutePos(new BlockPos(4, 2, 4));
        UUID id = HydeEcology.denTerritoryId(anchor);
        return HydeEcology.spawnGroup(level, id, anchor, 20, HydeDenKind.SMALL.id(), Direction.SOUTH, social,
                HydeHabitat.DEFAULT, RandomSource.create(seed), MobSpawnType.STRUCTURE);
    }

    @GameTest(template = "bench_empty")
    public static void aMotherAndHerCubsShareARealTerritory(GameTestHelper h) {
        var group = group(h, HydeSocial.MOTHER_AND_OFFSPRING, 9);
        h.assertTrue(group.size() >= 2, "mother and at least one cub fit, got " + group.size());
        var registry = TerritoryRegistry.get(h.getLevel());
        HydeEntity mother = group.stream().filter(x -> x.kin().role() == Role.MOTHER).findFirst().orElseThrow();
        Territory t = registry.ofResident(mother.getUUID());
        h.assertTrue(t != null && t.state() == Territory.State.OCCUPIED, "the den is registered as occupied");
        h.assertTrue(t.population() == group.size(), "every member counted: " + t.population() + "/" + group.size());
        h.assertTrue(!mother.young() && mother.kin().sex(mother.getUUID()) == HydeSocial.Sex.FEMALE, "an adult female leads");
        for (HydeEntity cub : group) {
            if (cub == mother) continue;
            h.assertTrue(cub.young() && cub.kin().role() == Role.CUB, "cub is young");
            h.assertTrue(mother.getUUID().equals(cub.kin().mother()), "cub knows its mother");
            h.assertTrue(registry.ofResident(cub.getUUID()) == t, "cub lives in its mother's den");
        }

        // A cub dies: its place is freed, the den stays occupied.
        HydeEntity cub = group.get(1);
        cub.kill();
        h.assertTrue(registry.ofResident(cub.getUUID()) == null && t.state() == Territory.State.OCCUPIED, "dead cub released");

        // The mother is tamed: she leaves the wild population but keeps her identity and coat.
        var coat = mother.phenotype();
        var player = h.makeMockPlayer(GameType.CREATIVE);
        h.assertTrue(mother.bind(player), "creative bond");
        h.assertTrue(registry.ofResident(mother.getUUID()) == null && !mother.kin().resident(), "tamed mother left the territory");
        h.assertTrue(mother.phenotype() == coat && mother.kin().sex(mother.getUUID()) == HydeSocial.Sex.FEMALE, "identity kept");
        for (HydeEntity other : group) if (other != mother && other != cub) other.discard();
        h.assertTrue(t.state() == Territory.State.VACANT && t.population() == 0, "empty den is vacant, state " + t.state());
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void aBreedingPairKnowsEachOther(GameTestHelper h) {
        var group = group(h, HydeSocial.BREEDING_PAIR, 4);
        h.assertTrue(group.size() == 2, "both mates fit");
        HydeEntity a = group.get(0), b = group.get(1);
        h.assertTrue(b.getUUID().equals(a.kin().mate()) && a.getUUID().equals(b.kin().mate()), "mates linked");
        h.assertTrue(a.kin().sex(a.getUUID()) != b.kin().sex(b.getUUID()), "one of each sex");
        h.assertTrue(!a.young() && !b.young(), "a pair is two adults");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void aLoneResidentGetsAMate(GameTestHelper h) {
        var group = group(h, HydeSocial.MOTHER_AND_OFFSPRING, 9);
        var level = h.getLevel();
        var registry = TerritoryRegistry.get(level);
        HydeEntity mother = group.stream().filter(x -> x.kin().role() == Role.MOTHER).findFirst().orElseThrow();
        Territory t = registry.ofResident(mother.getUUID());

        HydeEntity female = h.spawn(ModEntityTypes.HYDE.get(), 6, 2, 6);
        female.setNoAi(true);
        female.kin().sex(HydeSocial.Sex.FEMALE);
        h.assertFalse(HydeEcology.claimMate(female), "a female moved in as the mother's mate");
        female.discard();

        HydeEntity male = h.spawn(ModEntityTypes.HYDE.get(), 6, 2, 6);
        male.setNoAi(true);
        male.kin().sex(HydeSocial.Sex.MALE);
        h.assertTrue(HydeEcology.claimMate(male), "a passing male pairs with the lone mother");
        h.assertTrue(male.getUUID().equals(mother.kin().mate()) && mother.getUUID().equals(male.kin().mate()), "mates linked");
        h.assertTrue(male.kin().role() == Role.MATE && mother.kin().role() == Role.MOTHER, "roles: mate and mother");
        h.assertTrue(registry.ofResident(male.getUUID()) == t && t.social().equals(HydeSocial.FAMILY.id()), "he lives in her den");

        // He dies: she is single again, and after a while the den itself brings her one.
        UUID first = male.getUUID();
        male.kill();
        var habitat = HydeHabitat.parse(HydeEcology.SPECIES,
                com.google.gson.JsonParser.parseString("{\"wanderers\":{\"tamed_clearance\":6}}").getAsJsonObject());
        String waiting = HydeEcology.bringMate(level, registry, t, habitat, false);
        h.assertTrue(waiting.equals("lonely"), "a mate arrived at once: " + waiting);
        String forced = HydeEcology.bringMate(level, registry, t, habitat, true);
        h.assertTrue(forced.equals("paired"), "forced arrival: " + forced);
        UUID second = mother.kin().mate();
        h.assertTrue(second != null && !second.equals(first) && t.resident(second) != null, "a new mate lives in the den");
        h.assertTrue(level.getEntity(second) instanceof HydeEntity m && m.kin().sex(second) == HydeSocial.Sex.MALE && !m.young(),
                "the newcomer is an adult male");
        h.assertTrue(HydeEcology.bringMate(level, registry, t, habitat, true).equals("no_opening"), "a paired den took another");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void anUnloadedResidentIsNotADeadOne(GameTestHelper h) {
        var group = group(h, HydeSocial.SOLITARY_ADULT, 2);
        h.assertTrue(group.size() == 1, "solitary adult placed");
        var level = h.getLevel();
        var registry = TerritoryRegistry.get(level);
        HydeEntity hyde = group.get(0);
        Territory t = registry.ofResident(hyde.getUUID());
        CompoundTag saved = hyde.saveWithoutId(new CompoundTag());
        hyde.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        h.assertTrue(registry.ofResident(hyde.getUUID()) == t, "unloading kept the place");
        h.assertTrue(t.state() == Territory.State.OCCUPIED && !t.resident(hyde.getUUID()).loaded, "occupied, marked unloaded");

        // The chunk comes back: the same animal is recognised, not counted twice.
        HydeEntity back = ModEntityTypes.HYDE.get().create(level);
        back.load(saved);
        HydeEcology.link(level, back);
        h.assertTrue(t.population() == 1 && t.resident(back.getUUID()).loaded && back.kin().resident(), "rejoined as itself");

        // Meanwhile the den was given to someone else: a returning animal that was counted out does not reclaim it.
        HydeEntity late = ModEntityTypes.HYDE.get().create(level);
        late.load(saved);
        registry.vacate(t, level.getGameTime());
        HydeEcology.link(level, late);
        h.assertTrue(!late.kin().resident() && t.population() == 0, "counted-out animal became a wanderer");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void recolonisationWaitsAndRespectsTamedHydes(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        var registry = TerritoryRegistry.get(level);
        BlockPos anchor = h.absolutePos(new BlockPos(4, 2, 4));
        long now = level.getGameTime();
        Territory t = registry.register(new Territory(UUID.randomUUID(), HydeEcology.SPECIES, anchor, 20,
                HydeDenKind.SMALL.id(), HydeSocial.SOLITARY_ADULT.id(), now));
        registry.vacate(t, now);
        // Neighbouring tests own tamed Hydes too: keep the clearance inside this test's own floor.
        var habitat = HydeHabitat.parse(HydeEcology.SPECIES,
                com.google.gson.JsonParser.parseString("{\"wanderers\":{\"tamed_clearance\":6}}").getAsJsonObject());
        h.assertTrue(HydeEcology.recolonise(level, registry, t, habitat, false).equals("cooldown"), "refilled before the cooldown");

        HydeEntity pet = h.spawn(ModEntityTypes.HYDE.get(), 2, 2, 2);
        pet.configureDevelopmentMount(h.makeMockPlayer(GameType.SURVIVAL));
        h.assertTrue(pet.owned(), "pet is tamed");
        h.assertTrue(HydeEcology.recolonise(level, registry, t, habitat, true).equals("tamed_nearby"), "settlers next to a pet");
        pet.discard();

        h.setBlock(new BlockPos(4, 2, 4), Blocks.STONE);
        h.assertTrue(HydeEcology.recolonise(level, registry, t, habitat, true).equals("blocked"), "settled a filled-in den");
        h.setBlock(new BlockPos(4, 2, 4), Blocks.AIR);

        String result = HydeEcology.recolonise(level, registry, t, habitat, true);
        h.assertTrue(result.startsWith("settled:"), "forced recolonisation: " + result);
        h.assertTrue(t.state() == Territory.State.OCCUPIED && t.population() > 0, "settlers registered");
        h.assertTrue(HydeEcology.recolonise(level, registry, t, habitat, true).equals("occupied"), "never stacked on residents");

        t.abandon(level.getGameTime());
        h.assertTrue(HydeEcology.recolonise(level, registry, t, habitat, true).equals("abandoned"), "abandoned ground refilled");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void wanderersNeverSpawnOutsideTheirHabitat(GameTestHelper h) {
        floor(h);
        var pos = h.absolutePos(new BlockPos(4, 2, 4));
        var verdict = HydeSpawnRules.check(ModEntityTypes.HYDE.get(), h.getLevel(), MobSpawnType.NATURAL, pos, RandomSource.create(1), false);
        h.assertTrue(verdict == HydeSpawnRules.Verdict.DIMENSION, "overworld spawn verdict " + verdict);
        h.succeed();
    }
}
