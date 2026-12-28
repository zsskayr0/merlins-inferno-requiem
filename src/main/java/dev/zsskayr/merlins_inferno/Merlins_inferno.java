package dev.zsskayr.merlins_inferno;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;

import dev.zsskayr.merlins_inferno.datagen.ModDataGenerators;
import dev.zsskayr.merlins_inferno.event.BossRewardChestHandler;
import dev.zsskayr.merlins_inferno.event.DebtCollectorHandler;
import dev.zsskayr.merlins_inferno.event.DemonbloodCombatHandler;
import dev.zsskayr.merlins_inferno.event.SylvanCombatHandler;
import dev.zsskayr.merlins_inferno.event.DruidsTouchHandler;
import dev.zsskayr.merlins_inferno.event.HolyCombatHandler;
import dev.zsskayr.merlins_inferno.event.VigilsSorrowHandler;
import dev.zsskayr.merlins_inferno.event.LyriumVillagerTrades;
import dev.zsskayr.merlins_inferno.event.MarkOfDebtHandler;
import dev.zsskayr.merlins_inferno.event.PandoraHandler;
import dev.zsskayr.merlins_inferno.event.SanctifiedCombatHandler;
import dev.zsskayr.merlins_inferno.event.SanctifiedTickHandler;
import dev.zsskayr.merlins_inferno.event.SeraphiumCombatHandler;
import dev.zsskayr.merlins_inferno.registry.ModArmorMaterials;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModCreativeModeTabs;
import dev.zsskayr.merlins_inferno.registry.ModBlockEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModFeatures;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModMenuTypes;
import dev.zsskayr.merlins_inferno.registry.ModParticles;
import dev.zsskayr.merlins_inferno.registry.ModRecipeSerializers;
import dev.zsskayr.merlins_inferno.registry.ModRecipeTypes;
import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;
import dev.zsskayr.merlins_inferno.registry.ModStructureProcessorTypes;
import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(Merlins_inferno.MODID)
public class Merlins_inferno {
    public static final String MODID = "merlins_inferno";
    private static final Logger LOGGER = LogUtils.getLogger();

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public Merlins_inferno(IEventBus modEventBus, ModContainer modContainer) {
        dev.zsskayr.merlins_inferno.attachment.ProgressionHelper.init();
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(dev.zsskayr.merlins_inferno.entity.hyde.HydeDiet::register);
        modEventBus.addListener(dev.zsskayr.merlins_inferno.entity.krandal.KrandalDiet::register);
        modEventBus.addListener(dev.zsskayr.merlins_inferno.entity.courser.CourserDiet::register);
        modEventBus.addListener(ModDataGenerators::gatherData);
        modEventBus.addListener(dev.zsskayr.merlins_inferno.compat.framedblocks.FramedBlocksCompat::enqueue);
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
            modEventBus.addListener(dev.zsskayr.merlins_inferno.compat.curios.CuriosMarks::register);
            modEventBus.addListener(dev.zsskayr.merlins_inferno.compat.curios.CuriosGlasses::register);
            if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
                modEventBus.addListener(dev.zsskayr.merlins_inferno.compat.curios.CuriosBraceletRenderer::onClientSetup);
                modEventBus.addListener(dev.zsskayr.merlins_inferno.compat.curios.CuriosLanternRenderer::onClientSetup);
            }
        }
        if (net.neoforged.fml.ModList.get().isLoaded("epicfight")) {
            dev.zsskayr.merlins_inferno.compat.epicfight.VigilsSorrowEpicFight.register(modEventBus);
            dev.zsskayr.merlins_inferno.compat.epicfight.EpicFightEggRules.register();
        }

        // Each registry class owns its DeferredRegister(s) and hooks itself onto the mod event bus.
        // ArmorMaterials go first since ModItems' armor pieces reference them.
        ModArmorMaterials.register(modEventBus);
        ModParticles.register(modEventBus);
        dev.zsskayr.merlins_inferno.registry.ModPlacementModifiers.register(modEventBus);
        ModEffects.register(modEventBus);
        dev.zsskayr.merlins_inferno.registry.ModPotions.register(modEventBus);
        dev.zsskayr.merlins_inferno.registry.ModDataComponents.register(modEventBus);
        ModAttachments.register(modEventBus);
        dev.zsskayr.merlins_inferno.mark.prophet.ProphetAttachments.register(modEventBus);
        modEventBus.addListener(dev.zsskayr.merlins_inferno.mark.prophet.ProphetConfig::onConfig);
        dev.zsskayr.merlins_inferno.registry.ModLootModifiers.register(modEventBus);
        dev.zsskayr.merlins_inferno.registry.ModLootConditions.register(modEventBus);
        dev.zsskayr.merlins_inferno.registry.ModLootEntries.register(modEventBus);
        ModRecipeTypes.register(modEventBus);
        ModRecipeSerializers.register(modEventBus);
        dev.zsskayr.merlins_inferno.registry.SporebloomFlora.register();
        ModItems.register(modEventBus);
        ModBlocks.register(modEventBus);
        dev.zsskayr.merlins_inferno.registry.ModFluids.register(modEventBus);
        ModBlockEntityTypes.register(modEventBus);
        ModMenuTypes.register(modEventBus);
        ModStructureProcessorTypes.register(modEventBus);
        ModFeatures.register(modEventBus);
        dev.zsskayr.merlins_inferno.registry.ModChunkGenerators.register(modEventBus);
        modEventBus.addListener(dev.zsskayr.merlins_inferno.event.EvergardenCompat::addPacks);
        ModStructureTypes.register(modEventBus);
        ModStructurePieceTypes.register(modEventBus);
        dev.zsskayr.merlins_inferno.worldgen.wildnest.WildNestContent.register(modEventBus);
        modEventBus.addListener(dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonCommands::registerRegistry);
        NeoForge.EVENT_BUS.addListener(dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonCommands::register);
        ModEntityTypes.register(modEventBus);
        dev.zsskayr.merlins_inferno.registry.ModSounds.register(modEventBus);
        ModCreativeModeTabs.register(modEventBus);

        // Register ourselves for server and other game events we are interested in.
        NeoForge.EVENT_BUS.register(this);
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.CircleSyncHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.ArganiteRetrogen());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.CircleAwakeningHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.CovenantCombatHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.KeyRepairHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.DraconicHeartHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.covenant.CovenantShrine());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.covenant.CovenantStoneIndex.Waker());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.CovenantMapTrade());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.RedLyriumSpikeRetrogen());
        NeoForge.EVENT_BUS.register(new DemonbloodCombatHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.OblivionSpawnBias());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.PurifiedObsidianDropHandler());
        NeoForge.EVENT_BUS.register(new DebtCollectorHandler());
        NeoForge.EVENT_BUS.register(new VigilsSorrowHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.EbonyArmorHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.KrandalShieldHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.HydeCloakHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.SkyboundHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.RouteHome());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.LuminiteCombatHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.EldrenCombatHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.CircleArmorHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.EbonyCombatHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.InnateEnchantmentHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.MeteorHandler());
        NeoForge.EVENT_BUS.register(new SylvanCombatHandler());
        NeoForge.EVENT_BUS.register(new DruidsTouchHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.AntivenomHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.SylvanUnlockHandler());
        NeoForge.EVENT_BUS.register(new SanctifiedTickHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.DemonifiedTickHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.DemonifiedCombatHandler());
        NeoForge.EVENT_BUS.register(new SanctifiedCombatHandler());
        NeoForge.EVENT_BUS.register(new SeraphiumCombatHandler());
        NeoForge.EVENT_BUS.register(new HolyCombatHandler());
        NeoForge.EVENT_BUS.register(new LyriumVillagerTrades());
        NeoForge.EVENT_BUS.register(new MarkOfDebtHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.MarkPickupHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.MarkOfCainHandler());
        NeoForge.EVENT_BUS.register(new PandoraHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.EssenceDropHandler());
        NeoForge.EVENT_BUS.register(new BossRewardChestHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.MonsterLeatherDropHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.OstaraSpawnHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.CinderSpawnHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.KrandalSpawner());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.event.EdenweedHandler());
        NeoForge.EVENT_BUS.register(new dev.zsskayr.merlins_inferno.mark.prophet.ProphetHandler());

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, dev.zsskayr.merlins_inferno.forge.ForgeClientConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, dev.zsskayr.merlins_inferno.client.MountHudConfig.SPEC,
                dev.zsskayr.merlins_inferno.client.MountHudConfig.FILE);
        modContainer.registerConfig(ModConfig.Type.COMMON, dev.zsskayr.merlins_inferno.mark.prophet.ProphetConfig.SPEC,
                dev.zsskayr.merlins_inferno.mark.prophet.ProphetConfig.FILE);
        modContainer.registerConfig(ModConfig.Type.SERVER, dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumConfig.SPEC,
                MODID + "-grimmorium-server.toml");
        modContainer.registerConfig(ModConfig.Type.CLIENT, dev.zsskayr.merlins_inferno.client.grimmorium.GrimmoriumClientConfig.SPEC,
                MODID + "-grimmorium-client.toml");
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("Merlin's Inferno common setup");
        event.enqueueWork(Merlins_inferno::registerFlammability);
        event.enqueueWork(dev.zsskayr.merlins_inferno.registry.ModFluids::registerInteractions);
    }

    /**
     * Ashwood behaves like any other wood: it catches fire and lets it spread, same rates as Oak.
     * Rowanwood is intentionally left out (its Obsidian-tier hardness reads as fire-resistant too).
     */
    private static void registerFlammability() {
        FireBlock fire = (FireBlock) Blocks.FIRE;
        fire.setFlammable(ModBlocks.ASHWOOD_LOG.get(), 5, 5);
        fire.setFlammable(ModBlocks.ASHWOOD_WOOD.get(), 5, 5);
        fire.setFlammable(ModBlocks.STRIPPED_ASHWOOD_LOG.get(), 5, 5);
        fire.setFlammable(ModBlocks.STRIPPED_ASHWOOD_WOOD.get(), 5, 5);
        fire.setFlammable(ModBlocks.ASHWOOD_FENCE_GATE.get(), 5, 20);
        fire.setFlammable(ModBlocks.ASHWOOD_PLANKS.get(), 5, 20);
        fire.setFlammable(ModBlocks.ASHWOOD_STAIRS.get(), 5, 20);
        fire.setFlammable(ModBlocks.ASHWOOD_SLAB.get(), 5, 20);
        fire.setFlammable(ModBlocks.ASHWOOD_FENCE.get(), 5, 20);
        fire.setFlammable(ModBlocks.ASHWOOD_LEAVES.get(), 30, 60);
        fire.setFlammable(ModBlocks.BRIARWOOD_LOG.get(), 5, 5);
        fire.setFlammable(ModBlocks.BRIARWOOD_WOOD.get(), 5, 5);
        fire.setFlammable(ModBlocks.STRIPPED_BRIARWOOD_LOG.get(), 5, 5);
        fire.setFlammable(ModBlocks.STRIPPED_BRIARWOOD_WOOD.get(), 5, 5);
        fire.setFlammable(ModBlocks.BRIARWOOD_FENCE_GATE.get(), 5, 20);
        fire.setFlammable(ModBlocks.BRIARWOOD_PLANKS.get(), 5, 20);
        fire.setFlammable(ModBlocks.BRIARWOOD_STAIRS.get(), 5, 20);
        fire.setFlammable(ModBlocks.BRIARWOOD_SLAB.get(), 5, 20);
        fire.setFlammable(ModBlocks.BRIARWOOD_FENCE.get(), 5, 20);
        fire.setFlammable(ModBlocks.BRIARWOOD_LEAVES.get(), 30, 60);
        fire.setFlammable(ModBlocks.PINK_ASHWOOD_LEAVES.get(), 30, 60);
        fire.setFlammable(ModBlocks.BLUE_SPRUCE_LEAVES.get(), 30, 60);
        fire.setFlammable(ModBlocks.WILD_GRASS.get(), 60, 100);
        fire.setFlammable(ModBlocks.TALL_WILD_GRASS.get(), 60, 100);
        fire.setFlammable(ModBlocks.WILDFLOWERS.get(), 60, 100);
        fire.setFlammable(ModBlocks.TALL_WILDFLOWERS.get(), 60, 100);
        fire.setFlammable(ModBlocks.WILD_FERN.get(), 60, 100);
        fire.setFlammable(ModBlocks.REEDS.get(), 60, 100);
        fire.setFlammable(ModBlocks.WILD_SHRUB.get(), 60, 100);
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("Merlin's Inferno server starting");
    }
}
