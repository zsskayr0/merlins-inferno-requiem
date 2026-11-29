package dev.zsskayr.merlins_inferno.covenant;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;

/**
 * A player's Covenant: the route sworn at a Covenant Stone (Circle 2 on). Stored on the player, never as an item, so every player
 * of a world chooses their own. While sworn, the player deals more damage to the other two routes and takes less from their own;
 * the oath deepens by itself in Circle 3. A Scroll of Forsaken Oath breaks it.
 * <p>
 * The route of a creature comes from the {@code route_*} entity type tags first (the mod's own mobs, wherever they are), then from
 * the dimension it stands in (the routes' home dimensions, see {@link Route#home}), so mobs from other mods are covered too. A player's
 * route is their own Covenant.
 */
public final class Covenants {
    public static final float BONUS_C2 = 0.20F;
    public static final float BONUS_C3 = 0.30F;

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

    public static void set(Player player, @Nullable Route route) {
        player.setData(ModAttachments.COVENANT, route == null ? "" : route.id);
    }

    /** Damage share the oath adds against the other routes, and takes off what one's own route deals. */
    public static float strength(Player player) {
        return ProgressionHelper.hasReached(player, ProgressionHelper.THIRD_CIRCLE) ? BONUS_C3 : BONUS_C2;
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
}
