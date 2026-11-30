package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * In the haunts ({@code #merlins_inferno:undead_haunts}, the Gloommire) the sun does not burn the dead: a mob tagged
 * {@code #merlins_inferno:sun_shielded} that catches fire there during its own tick, with no fire or lava touching it,
 * caught it from the daylight, and the flames are put out at once. Fire from anything else (a torch's fire, lava, a
 * burning arrow, Fire Aspect, a fire charge) burns it as anywhere.
 *
 * <p>Other mods join in with tags alone: their biomes into {@code undead_haunts}, their mobs into
 * {@code sun_shielded} (which holds {@code #minecraft:undead} already). A haunt also lets every monster spawn there by
 * day (it is part of {@code evergarden_hostile_surface}) as long as no torch or lamp lights the spot.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class GloommireUndead {
    public static final TagKey<EntityType<?>> SUN_SHIELDED = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "sun_shielded"));
    private static final String WAS_BURNING = "merlins_inferno_was_burning";

    private GloommireUndead() {
    }

    @SubscribeEvent
    public static void beforeTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide && mob.getType().is(SUN_SHIELDED)) {
            mob.getPersistentData().putBoolean(WAS_BURNING, mob.getRemainingFireTicks() > 0);
        }
    }

    @SubscribeEvent
    public static void afterTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide || !mob.getType().is(SUN_SHIELDED)) {
            return;
        }
        if (mob.getRemainingFireTicks() <= 0 || mob.getPersistentData().getBoolean(WAS_BURNING)) {
            return;
        }
        if (!mob.level().getBiome(mob.blockPosition()).is(EvergardenRules.UNDEAD_HAUNTS)) {
            return;
        }
        boolean flames = mob.isInLava() || mob.level().getBlockStatesIfLoaded(mob.getBoundingBox().inflate(0.001))
                .anyMatch(state -> state.is(BlockTags.FIRE) || state.is(Blocks.LAVA) || state.is(Blocks.MAGMA_BLOCK));
        if (!flames && mob.level().isDay() && mob.level().canSeeSky(mob.blockPosition().above())) {
            mob.clearFire();
        }
    }
}
