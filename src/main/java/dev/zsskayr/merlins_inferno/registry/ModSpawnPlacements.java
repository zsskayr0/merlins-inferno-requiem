package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.AndrasEntity;
import dev.zsskayr.merlins_inferno.entity.DullahanEntity;
import dev.zsskayr.merlins_inferno.entity.GrymnEntity;
import dev.zsskayr.merlins_inferno.entity.ImpEntity;
import dev.zsskayr.merlins_inferno.entity.OstaraEntity;
import dev.zsskayr.merlins_inferno.entity.StarvedEntity;

/** Natural-spawn placement rules for every custom mob this mod adds. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class ModSpawnPlacements {
    private ModSpawnPlacements() {
    }

    @SubscribeEvent
    static void onRegisterSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(ModEntityTypes.HYDE.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour::spawnAllowed, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // A family at a time, on open ground by day; which breed is the land's own (tags courser_<breed>, biome_modifier/courser_spawns.json).
        event.register(ModEntityTypes.COURSER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                dev.zsskayr.merlins_inferno.entity.courser.CourserEntity::spawns, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // Standard ground-dweller placement (same as most vanilla passive mobs) - the actual "only
        // in Hallowed Grove" restriction isn't here at all, it's simply that ModBiomeProvider only
        // ever adds ModEntityTypes.DRUID to that one biome's mob spawn list.
        event.register(ModEntityTypes.DRUID.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mob::checkMobSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        // Flying mob: no ground requirement, just open air that isn't above a lava lake. Its
        // actual biomes (every Nether biome) come from data/.../neoforge/biome_modifier/imp_spawns.json.
        event.register(ModEntityTypes.IMP.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                ImpEntity::checkImpSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        // Circle 2 common Nether mob (the rule carries the Circle gate); biomes from biome_modifier/starved_spawns.json.
        event.register(ModEntityTypes.STARVED.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                StarvedEntity::checkStarvedSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        // Rare, solitary, deep-and-dark Circle 1 Nether miniboss (spawns on the ground, then hovers up);
        // biomes come from biome_modifier/grymn_spawns.json.
        event.register(ModEntityTypes.GRYMN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GrymnEntity::checkGrymnSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        // Night-only, Hallowed-Grove-only, one at a time - the rule itself carries all three (the
        // biome's spawn list just makes it a rare entry, see ModBiomeProvider).
        event.register(ModEntityTypes.DULLAHAN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                DullahanEntity::checkDullahanSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        // Andras: no natural spawn - only his Ancient Battlefield places him (spawn egg/command still work). Ostara: no natural
        // spawn either - OstaraSpawnHandler calls her to a Rowanwood tree at dawn every third day.
        event.register(ModEntityTypes.ANDRAS.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AndrasEntity::checkAndrasSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ModEntityTypes.OSTARA.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                OstaraEntity::checkOstaraSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        // Sacred Cultists also wander the world (biome_modifier/sacred_cultist_spawns.json); the church places its own.
        event.register(ModEntityTypes.SACRED_CULTIST.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mob::checkMobSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        // Templars: Circle 2 patrols, rare (biome_modifier/templar_spawns.json); the rule carries the circle gate.
        event.register(ModEntityTypes.TEMPLAR.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                dev.zsskayr.merlins_inferno.entity.TemplarEntity::checkTemplarSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        // Loaded lava lakes are populated by CinderSpawnHandler, rather than the ground spawn list.
        event.register(ModEntityTypes.CINDER.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                dev.zsskayr.merlins_inferno.entity.CinderEntity::checkCinderSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        // Cain and the Flesh Golem: Circle 2 only (the rule carries the gate); which biomes list them is Oblivion's own data.
        event.register(ModEntityTypes.CAIN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                dev.zsskayr.merlins_inferno.entity.CainEntity::checkCainSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ModEntityTypes.FLESH_GOLEM.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                dev.zsskayr.merlins_inferno.entity.FleshGolemEntity::checkFleshGolemSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
