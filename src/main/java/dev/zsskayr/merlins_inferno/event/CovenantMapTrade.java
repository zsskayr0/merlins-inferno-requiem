package dev.zsskayr.merlins_inferno.event;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/** A Journeyman Cleric sells a map to the nearest Overworld Covenant shrine. The routes' own shrines are found only by searching. */
public final class CovenantMapTrade {
    public static final TagKey<Structure> ON_COVENANT_MAPS = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "on_covenant_maps"));

    @SubscribeEvent
    public void onVillagerTrades(VillagerTradesEvent event) {
        if (event.getType() != VillagerProfession.CLERIC) return;
        event.getTrades().get(3).add(new VillagerTrades.TreasureMapForEmeralds(14, ON_COVENANT_MAPS, "filled_map.merlins_inferno.covenant_shrine",
                MapDecorationTypes.TARGET_X, 12, 10));
    }
}
