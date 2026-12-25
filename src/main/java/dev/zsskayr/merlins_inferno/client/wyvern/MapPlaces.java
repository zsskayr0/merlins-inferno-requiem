package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.logging.LogUtils;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * What other mods know of places, as places to be sent to: the waypoints of Xaero's Minimap and JourneyMap, and the waystones
 * this player has activated. They are only read, and by name, so that none is needed to build or to play: Xaero's has no API
 * for its waypoints, and one that changes under us costs the player that mod's places in our list, never the game.
 */
public final class MapPlaces {
    private static final long FRESH = 500;
    static final Map<String, Method> METHODS = new HashMap<>();
    /** Whose classes are read; the test points it at the mods' own jars. */
    static ClassLoader loader = MapPlaces.class.getClassLoader();
    private static final int STONE = 0xff3f7f86;
    private static boolean xaero = true, journey = true, waystones = true, warned;
    private static List<TripPlace> last = List.of();
    private static long read;
    private static ResourceKey<Level> from;

    private MapPlaces() {}

    /** Every waypoint that is not hidden on its map, in this world's dimensions; read again twice a second at most. */
    public static List<TripPlace> all() {
        var level = Minecraft.getInstance().level;
        var player = Minecraft.getInstance().player;
        if (level == null || player == null) return List.of();
        long now = System.currentTimeMillis();
        if (from == level.dimension() && now - read < FRESH && now >= read) return last;
        read = now;
        from = level.dimension();
        var out = new LinkedHashMap<String, TripPlace>();
        if (xaero && ModList.get().isLoaded("xaerominimap") | ModList.get().isLoaded("xaerominimapfair")) xaero = tried("Xaero's Minimap", () -> {
            Object session = call("xaero.hud.module.HudModule", "getCurrentSession", type("xaero.hud.minimap.BuiltInHudModules").getField("MINIMAP").get(null));
            if (session != null) xaero(session, from, out);
        });
        if (journey && ModList.get().isLoaded("journeymap")) journey = tried("JourneyMap", () ->
                journey(type("journeymap.api.client.impl.ClientAPI").getField("INSTANCE").get(null), out));
        var stones = new HashSet<String>();
        if (waystones && ModList.get().isLoaded("waystones")) waystones = tried("Waystones", () -> waystones(player, out, stones));
        once(out, stones);
        return last = List.copyOf(out.values());
    }
    static void forget() {
        last = List.of();
        from = null;
    }

    private interface Reading { void run() throws ReflectiveOperationException; }
    /** Whether it is worth asking that mod again: a stumble of its own passes, a class or a method that is gone does not come back. */
    private static boolean tried(String mod, Reading reading) {
        try {
            reading.run();
            return true;
        } catch (InvocationTargetException | RuntimeException e) {
            if (!warned) LogUtils.getLogger().warn("Could not read the waypoints of {} just now", mod, e);
            warned = true;
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            LogUtils.getLogger().warn("This version of {} keeps its waypoints in another way; wyverns will not be offered them", mod, e);
            return false;
        }
    }

    // ---- Xaero's Minimap

    static void xaero(Object session, ResourceKey<Level> here, Map<String, TripPlace> out) throws ReflectiveOperationException {
        String manager = "xaero.hud.minimap.world.MinimapWorldManager", world = "xaero.hud.minimap.world.MinimapWorld", point = "xaero.common.minimap.waypoints.Waypoint";
        Object state = call("xaero.hud.minimap.module.MinimapSession", "getWorldState", session);
        // still finding out which world this is
        if (call("xaero.hud.minimap.world.state.MinimapWorldState", "getAutoWorldPath", state) == null) return;
        Object worlds = call("xaero.hud.minimap.module.MinimapSession", "getWorldManager", session);
        // A server may have several worlds in one dimension: of this one, only the world on the map.
        Object shown = call(manager, "getCurrentWorld", worlds);
        if (shown == null || !here.equals(call(world, "getDimId", shown))) shown = call(manager, "getAutoWorld", worlds);
        for (Object each : (Iterable<?>) call("xaero.hud.minimap.world.container.MinimapWorldContainer", "getAllWorldsIterable", call(manager, "getAutoRootContainer", worlds))) {
            if (!(call(world, "getDimId", each) instanceof ResourceKey<?> key) || here.equals(key) && each != shown) continue;
            for (Object set : (Iterable<?>) call(world, "getIterableWaypointSets", each)) {
                String list = I18n.get((String) call("xaero.hud.minimap.waypoint.set.WaypointSet", "getName", set));
                for (Object w : (Iterable<?>) call("xaero.hud.minimap.waypoint.set.WaypointSet", "getWaypoints", set)) {
                    if ((boolean) call(point, "isDisabled", w)) continue;
                    int color = (int) call("xaero.hud.minimap.waypoint.WaypointColor", "getHex", call(point, "getWaypointColor", w));
                    add(out, "xaero", list, (String) call(point, "getLocalizedName", w), color, key.location(),
                            (int) call(point, "getX", w), (int) call(point, "getY", w), (int) call(point, "getZ", w));
                }
            }
        }
    }

    // ---- JourneyMap

    static void journey(Object api, Map<String, TripPlace> out) throws ReflectiveOperationException {
        String client = "journeymap.api.v2.client.IClientAPI", point = "journeymap.api.v2.common.waypoint.Waypoint", group = "journeymap.api.v2.common.waypoint.WaypointGroup";
        var lists = new HashMap<String, String>();
        for (Object g : (Collection<?>) call(client, "getAllWaypointGroups", api)) lists.put((String) call(group, "getGuid", g), I18n.get((String) call(group, "getName", g)));
        for (Object w : (Collection<?>) call(client, "getAllWaypoints", api)) {
            if (!(boolean) call(point, "isEnabled", w)) continue;
            BlockPos at = (BlockPos) call(point, "getBlockPos", w);
            boolean nether = Level.NETHER.location().toString().equalsIgnoreCase((String) call(point, "getPrimaryDimension", w));
            for (Object d : (Collection<?>) call(point, "getDimensions", w)) {
                ResourceLocation dimension = ResourceLocation.tryParse((String) d);
                if (dimension == null) continue;
                // As it shows them itself: one from elsewhere is an eighth as far in the Nether, and nothing else is scaled.
                int by = !nether && dimension.equals(Level.NETHER.location()) ? 3 : 0;
                add(out, "journeymap", lists.getOrDefault((String) call(point, "getGroupId", w), "JourneyMap"), (String) call(point, "getName", w),
                        (int) call(point, "getColor", w), dimension, at.getX() >> by, at.getY(), at.getZ() >> by);
            }
        }
    }

    // ---- Waystones

    /** Those the player has found, which is all their machine is told of; {@code stones} is where they stand. */
    static void waystones(Player player, Map<String, TripPlace> out, Set<String> stones) throws ReflectiveOperationException {
        String stone = "net.blay09.mods.waystones.api.Waystone";
        // older ones know no names of the player's own giving
        boolean own = Arrays.stream(type(stone).getMethods()).anyMatch(m -> m.getName().equals("getEffectiveName"));
        for (Object w : (Collection<?>) type("net.blay09.mods.waystones.api.WaystonesAPI").getMethod("getActivatedWaystones", Player.class).invoke(null, player)) {
            if (!(boolean) call(stone, "isValid", w)) continue;
            ResourceKey<?> dimension = (ResourceKey<?>) call(stone, "getDimension", w);
            BlockPos at = (BlockPos) call(stone, "getPos", w);
            String name = ((Component) call(stone, own ? "getEffectiveName" : "getName", w)).getString(), key = "waystones:" + call(stone, "getWaystoneUid", w);
            out.put(key, new TripPlace(key, name.isBlank() ? "Waystone" : TripPlace.plain(name), STONE, ResourceKey.create(Registries.DIMENSION, dimension.location()),
                    at.getX() + .5, at.getZ() + .5, false, 0, "Waystones"));
            for (int y = -1; y <= 2; y++) stones.add(spot(dimension.location(), at.getX(), at.getY() + y, at.getZ()));
        }
    }
    /** A waypoint on a waystone is that waystone, copied to the map by one of the mods that do. */
    static void once(Map<String, TripPlace> out, Set<String> stones) { out.keySet().removeIf(key -> stones.contains(key.substring(key.indexOf(':') + 1))); }

    // ----

    private static String spot(ResourceLocation dimension, int x, int y, int z) { return dimension + ":" + x + ":" + y + ":" + z; }
    /** Known by where it is, so that a favorite is still one under another name. */
    private static void add(Map<String, TripPlace> out, String mod, String list, String name, int color, ResourceLocation dimension, int x, int y, int z) {
        String key = mod + ":" + spot(dimension, x, y, z);
        out.putIfAbsent(key, new TripPlace(key, TripPlace.plain(name), TripPlace.inked(color), ResourceKey.create(Registries.DIMENSION, dimension), x + .5, z + .5, false, 0, TripPlace.plain(list)));
    }
    private static Class<?> type(String name) throws ClassNotFoundException { return Class.forName(name, true, loader); }
    private static Object call(String type, String name, Object on) throws ReflectiveOperationException {
        String key = type + "." + name;
        Method method = METHODS.get(key);
        if (method == null) METHODS.put(key, method = type(type).getMethod(name));
        return method.invoke(on);
    }
}
