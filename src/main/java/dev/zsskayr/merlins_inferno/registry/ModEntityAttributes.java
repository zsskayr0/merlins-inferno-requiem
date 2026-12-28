package dev.zsskayr.merlins_inferno.registry;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.AndrasEntity;
import dev.zsskayr.merlins_inferno.entity.DruidEntity;
import dev.zsskayr.merlins_inferno.entity.DullahanEntity;
import dev.zsskayr.merlins_inferno.entity.ImpEntity;
import dev.zsskayr.merlins_inferno.entity.EliasEntity;
import dev.zsskayr.merlins_inferno.entity.OstaraEntity;
import dev.zsskayr.merlins_inferno.entity.SacredPriestEntity;
import dev.zsskayr.merlins_inferno.entity.GrymnEntity;
import dev.zsskayr.merlins_inferno.entity.StarvedEntity;
import dev.zsskayr.merlins_inferno.entity.SacredCultistEntity;

/** Registers the default {@code AttributeSupplier} for every custom {@code LivingEntity} this mod adds. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class ModEntityAttributes {
    private ModEntityAttributes() {
    }

    @SubscribeEvent
    static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(ModEntityTypes.HYDE.get(), dev.zsskayr.merlins_inferno.entity.HydeEntity.createAttributes().build());
        event.put(ModEntityTypes.KRANDAL.get(), dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity.createAttributes().build());
        event.put(ModEntityTypes.COURSER.get(), dev.zsskayr.merlins_inferno.entity.courser.CourserEntity.createAttributes().build());
        event.put(ModEntityTypes.SOLSTICE_WYVERN.get(), dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity.createAttributes(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.SOLSTICE).build());
        event.put(ModEntityTypes.TEMPEST_WYVERN.get(), dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity.createAttributes(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.TEMPEST).build());
        event.put(ModEntityTypes.BOREAL_WYVERN.get(), dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity.createAttributes(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.BOREAL).build());
        event.put(ModEntityTypes.VERDANT_WYVERN.get(), dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity.createAttributes(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.VERDANT).build());
        event.put(ModEntityTypes.CINDER.get(), dev.zsskayr.merlins_inferno.entity.CinderEntity.createAttributes().build());
        event.put(ModEntityTypes.DRUID.get(), DruidEntity.createAttributes().build());
        event.put(ModEntityTypes.IMP.get(), ImpEntity.createAttributes().build());
        event.put(ModEntityTypes.STARVED.get(), StarvedEntity.createAttributes().build());
        event.put(ModEntityTypes.GRYMN.get(), GrymnEntity.createAttributes().build());
        event.put(ModEntityTypes.DULLAHAN.get(), DullahanEntity.createAttributes().build());
        event.put(ModEntityTypes.ELIAS.get(), EliasEntity.createAttributes().build());
        event.put(ModEntityTypes.SACRED_CULTIST.get(), SacredCultistEntity.createAttributes().build());
        event.put(ModEntityTypes.TEMPLAR.get(), dev.zsskayr.merlins_inferno.entity.TemplarEntity.createAttributes().build());
        event.put(ModEntityTypes.SACRED_PRIEST.get(), SacredPriestEntity.createAttributes().build());
        event.put(ModEntityTypes.ANDRAS.get(), AndrasEntity.createAttributes().build());
        event.put(ModEntityTypes.OSTARA.get(), OstaraEntity.createAttributes().build());
        event.put(ModEntityTypes.CIRCE.get(), dev.zsskayr.merlins_inferno.entity.circe.CirceEntity.createAttributes().build());
        event.put(ModEntityTypes.GROVE_WOLF.get(), dev.zsskayr.merlins_inferno.entity.circe.GroveWolf.createAttributes().build());
        event.put(ModEntityTypes.GROVE_PIG.get(), dev.zsskayr.merlins_inferno.entity.circe.GrovePig.createAttributes().build());
        event.put(ModEntityTypes.CAIN.get(), dev.zsskayr.merlins_inferno.entity.CainEntity.createAttributes().build());
        event.put(ModEntityTypes.FLESH_GOLEM.get(), dev.zsskayr.merlins_inferno.entity.FleshGolemEntity.createAttributes().build());
        event.put(ModEntityTypes.GEVRIEL.get(), dev.zsskayr.merlins_inferno.entity.celestial.GevrielEntity.createAttributes().build());
        event.put(ModEntityTypes.MIKHAEL.get(), dev.zsskayr.merlins_inferno.entity.celestial.MikhaelEntity.createAttributes().build());
    }
}
