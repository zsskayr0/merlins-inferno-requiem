package dev.zsskayr.merlins_inferno.covenant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.block.CovenantStoneBlock;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;

/**
 * A player's Covenant: the route sworn at a Covenant Stone (Circle 2 on), and its tier. Stored on the player, never as an item, so
 * every player of a world chooses their own; synced to that player only, so {@link #get}, {@link #tier} and {@link #strength} also
 * read right on the client. While sworn, the player deals more damage to the other two routes and takes less from their own.
 * <p>
 * The tier is the Circle of the stone the oath was last sworn at: II at the Overworld shrine, III at the shrine in the route's own
 * dimension (see {@link CovenantRules}). It only rises by going back to the stones; a lowered world Circle holds it down.
 * Oaths from before tiers existed read as tier II. A Scroll of Forsaken Oath, read before the stones, breaks it.
 * <p>
 * The route of a creature comes from the {@code route_*} entity type tags first (the mod's own mobs, wherever they are), then from
 * the dimension it stands in (the routes' home dimensions, see {@link Route#home}), so mobs from other mods are covered too. A player's
 * route is their own Covenant.
 */
public final class Covenants {
    public static final float BONUS_C2 = CovenantRules.STRENGTH_II;
    public static final float BONUS_C3 = CovenantRules.STRENGTH_III;
    /** How near a Covenant Stone counts as "before the stones": blocks out, and up or down. */
    public static final int SHRINE_REACH = 8, SHRINE_REACH_Y = 5;

    private static final TagKey<EntityType<?>> INFERNAL = tag("route_infernal");
    private static final TagKey<EntityType<?>> MUNDANE = tag("route_mundane");
    private static final TagKey<EntityType<?>> ANGELICAL = tag("route_angelical");

    private Covenants() {
    }

    private static TagKey<EntityType<?>> tag(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path));
    }

    @Nullable
    public static Route get(Player player) {
        String id = player.getData(ModAttachments.COVENANT);
        for (Route route : Route.values()) if (route.id.equals(id)) return route;
        return null;
    }

    /** The stored tier: 0 when not sworn, else 2 or 3. */
    public static int tier(Player player) {
        return CovenantRules.storedTier(get(player) != null, player.getData(ModAttachments.COVENANT_TIER));
    }

    /** The tier in effect, held down to the world's Circle: 0, 2 or 3. */
    public static int effectiveTier(Player player) {
        return CovenantRules.effectiveTier(tier(player), ProgressionHelper.circle(player));
    }

    /** Kept for older callers: swears {@code route} at tier II, or clears the oath. Prefer {@link #swear} and {@link #forsake}. */
    public static void set(Player player, @Nullable Route route) {
        player.setData(ModAttachments.COVENANT, route == null ? "" : route.id);
        player.setData(ModAttachments.COVENANT_TIER, route == null ? CovenantRules.NONE : CovenantRules.TIER_II);
    }

    /** Swears (or deepens) the player's Covenant. Server side; the caller has checked the rules. */
    public static void swear(ServerPlayer player, Route route, int tier) {
        player.setData(ModAttachments.COVENANT, route.id);
        player.setData(ModAttachments.COVENANT_TIER, tier);
    }

    /** Breaks the player's Covenant. Server side. */
    public static void forsake(ServerPlayer player) {
        set(player, null);
    }

    /** Damage share the oath adds against the other routes, and takes off what one's own route deals. */
    public static float strength(Player player) {
        return CovenantRules.strength(effectiveTier(player));
    }

    @Nullable
    public static Route routeOf(Entity entity) {
        if (entity instanceof Player player) return get(player);
        EntityType<?> type = entity.getType();
        if (type.is(INFERNAL)) return Route.INFERNAL;
        if (type.is(MUNDANE)) return Route.MUNDANE;
        if (type.is(ANGELICAL)) return Route.ANGELICAL;
        for (Route route : Route.values()) if (route.home.contains(entity.level().dimension())) return route;
        return null;
    }

    /** The dimension whose shrine holds this route's Third Circle stone. */
    public static ResourceKey<Level> thirdCircleHome(Route route) {
        String path = switch (route) {
            case INFERNAL -> "oblivion";
            case MUNDANE -> "evergarden";
            case ANGELICAL -> "elysium";
        };
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path));
    }

    /** True when a Covenant Stone stands within {@link #SHRINE_REACH} of {@code pos}: the player is "before the stones". */
    public static boolean nearShrine(Level level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-SHRINE_REACH, -SHRINE_REACH_Y, -SHRINE_REACH),
                pos.offset(SHRINE_REACH, SHRINE_REACH_Y, SHRINE_REACH))) {
            if (level.isLoaded(at) && level.getBlockState(at).getBlock() instanceof CovenantStoneBlock) return true;
        }
        return false;
    }
}
