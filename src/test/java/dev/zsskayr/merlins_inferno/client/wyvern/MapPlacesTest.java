package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.HashSet;
import java.util.UUID;
import java.util.zip.ZipFile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

/** Reads the map mods' own classes, from the jars named in XAERO_JARS (paths apart by ;) and JOURNEYMAP_JAR. Neither mod is needed to build. */
class MapPlacesTest {
    private static final ResourceKey<Level> EVERGARDEN = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("merlins_inferno", "evergarden"));

    @TempDir(cleanup = CleanupMode.NEVER) static Path unpacked;

    /** A mod's jar with those it carries inside. */
    private static ClassLoader mod(String jar, String... beside) throws Exception {
        List<URL> urls = new ArrayList<>(List.of(new File(jar).toURI().toURL()));
        for (String other : beside) urls.add(new File(other).toURI().toURL());
        try (var zip = new ZipFile(jar)) {
            for (var e : zip.stream().filter(e -> e.getName().startsWith("META-INF/jarjar/") && e.getName().endsWith(".jar")).toList()) {
                Path to = Files.createTempFile(unpacked, "inner", ".jar");
                try (var from = zip.getInputStream(e)) { Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING); }
                urls.add(to.toUri().toURL());
            }
        }
        return new URLClassLoader(urls.toArray(URL[]::new), MapPlacesTest.class.getClassLoader());
    }
    private static Object blank(Class<?> type) throws Exception {
        Field unsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafe.setAccessible(true);
        return ((sun.misc.Unsafe) unsafe.get(null)).allocateInstance(type);
    }
    private static void set(Class<?> owner, Object on, String field, Object value) throws Exception {
        Field f = owner.getDeclaredField(field);
        f.setAccessible(true);
        f.set(on, value);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "XAERO_JARS", matches = ".+")
    void readsXaerosOwnWorlds() throws Exception {
        for (String jar : System.getenv("XAERO_JARS").split(";")) {
            MapPlaces.METHODS.clear();
            ClassLoader in = MapPlaces.loader = mod(jar);
            String w = "xaero.hud.minimap.world.";
            Class<?> sessions = in.loadClass("xaero.hud.minimap.module.MinimapSession"), managers = in.loadClass(w + "MinimapWorldManager"), states = in.loadClass(w + "state.MinimapWorldState"),
                    containers = in.loadClass(w + "container.MinimapWorldContainer"), roots = in.loadClass(w + "container.MinimapWorldRootContainer"), paths = in.loadClass("xaero.hud.path.XaeroPath");
            Object session = blank(in.loadClass("xaero.common.minimap.waypoints.WaypointsManager")), manager = blank(managers), state = states.getConstructor().newInstance(), root = blank(roots);
            Map<String, Object> worlds = new LinkedHashMap<>(), deeper = new LinkedHashMap<>();
            set(sessions, session, "worldManager", manager);
            set(sessions, session, "worldState", state);
            set(managers, manager, "session", session);
            set(managers, manager, "rootContainers", new HashMap<>(Map.of("test", root)));
            set(containers, root, "worlds", worlds);
            set(containers, root, "subContainers", deeper);

            var found = new LinkedHashMap<String, TripPlace>();
            MapPlaces.xaero(session, Level.OVERWORLD, found);
            assertTrue(found.isEmpty(), "nothing before it knows which world it is in");

            Object path = paths.getMethod("root", String.class).invoke(null, "test");
            set(containers, root, "path", path);
            for (Object[] dim : new Object[][]{{"dim%0", Level.OVERWORLD}, {"dim%merlins_inferno$evergarden", EVERGARDEN}}) {
                Object sub = blank(in.loadClass(w + "container.MinimapWorldContainer").getModifiers() == 1 ? containers : roots);
                Map<String, Object> own = new LinkedHashMap<>();
                set(containers, sub, "worlds", own);
                set(containers, sub, "subContainers", new LinkedHashMap<>());
                set(containers, sub, "path", paths.getMethod("resolve", String.class).invoke(path, dim[0]));
                own.put("mw$default", world(in, sub, "mw$default", dim[1]));
                own.put("mw$other", world(in, sub, "mw$other", dim[1]));
                deeper.put((String) dim[0], sub);
                boolean here = dim[1] == Level.OVERWORLD;
                put(in, own.get("mw$default"), "gui.xaero_default", here ? "Home" : "ocean", 330, 73, -198, "GREEN", false);
                if (!here) continue;
                put(in, own.get("mw$default"), "Bases", "Hidden", 1, 2, 3, "RED", true);
                put(in, own.get("mw$default"), "Bases", "Castle", -5790, 111, -6294, "WHITE", false);
                put(in, own.get("mw$other"), "Bases", "Another world's", 9, 9, 9, "RED", false);
            }
            Object auto = paths.getMethod("resolve", String.class).invoke(paths.getMethod("resolve", String.class).invoke(path, "dim%0"), "mw$default");
            states.getMethod("setAutoRootContainerPath", paths).invoke(state, path);
            states.getMethod("setAutoWorldPath", paths).invoke(state, auto);
            MapPlaces.xaero(session, Level.OVERWORLD, found);
            assertEquals(List.of("Home", "Castle", "ocean"), found.values().stream().map(TripPlace::name).toList(), jar);
            TripPlace castle = found.get("xaero:minecraft:overworld:-5790:111:-6294");
            assertEquals("Bases", castle.list());
            assertEquals(-5789.5, castle.x());
            assertEquals(-6293.5, castle.z());
            assertTrue(castle.light());
            assertEquals(EVERGARDEN, found.get("xaero:merlins_inferno:evergarden:330:73:-198").dimension());
            // and what is asked only in the game is there under those names
            assertNotNull(in.loadClass("xaero.hud.module.HudModule").getMethod("getCurrentSession"));
            assertNotNull(Class.forName("xaero.hud.minimap.BuiltInHudModules", false, in).getField("MINIMAP"));
            System.out.println("READ " + new File(jar).getName() + " " + found.keySet());
        }
    }
    private static Object world(ClassLoader in, Object container, String node, Object dimension) throws Exception {
        Class<?> builders = in.loadClass("xaero.hud.minimap.world.MinimapWorld$Builder");
        Object builder = null;
        for (var m : builders.getMethods()) if (m.getName().equals("begin")) builder = m.invoke(null);
        for (var m : builders.getMethods()) {
            if (m.getName().equals("setContainer")) m.invoke(builder, container);
            if (m.getName().equals("setNode")) m.invoke(builder, node);
            if (m.getName().equals("setDimId")) m.invoke(builder, dimension);
        }
        return builders.getMethod("build").invoke(builder);
    }
    private static void put(ClassLoader in, Object world, String set, String name, int x, int y, int z, String color, boolean hidden) throws Exception {
        Class<?> worlds = in.loadClass("xaero.hud.minimap.world.MinimapWorld"), points = in.loadClass("xaero.common.minimap.waypoints.Waypoint"),
                sets = in.loadClass("xaero.hud.minimap.waypoint.set.WaypointSet"), colors = in.loadClass("xaero.hud.minimap.waypoint.WaypointColor");
        Object into = worlds.getMethod("getWaypointSet", String.class).invoke(world, set);
        if (into == null) {
            worlds.getMethod("addWaypointSet", String.class).invoke(world, set);
            into = worlds.getMethod("getWaypointSet", String.class).invoke(world, set);
        }
        Object point = points.getConstructor(int.class, int.class, int.class, String.class, String.class, colors)
                .newInstance(x, y, z, name, name.substring(0, 1), colors.getMethod("valueOf", String.class).invoke(null, color));
        points.getMethod("setDisabled", boolean.class).invoke(point, hidden);
        sets.getMethod("add", points).invoke(into, point);
    }

    /** Through its API, from the jars in WAYSTONES_JARS, with BALM_JAR for the library it needs. */
    @Test
    @EnabledIfEnvironmentVariable(named = "WAYSTONES_JARS", matches = ".+")
    void readsTheWaystonesThatWereFound() throws Exception {
        for (String jar : System.getenv("WAYSTONES_JARS").split(";")) {
            MapPlaces.METHODS.clear();
            ClassLoader in = MapPlaces.loader = mod(jar, System.getenv("BALM_JAR"));
            String n = "net.blay09.mods.waystones.";
            Class<?> apis = in.loadClass(n + "api.WaystonesAPI"), inner = in.loadClass(n + "api.InternalMethods"), stones = in.loadClass(n + "api.Waystone");
            Object home = waystone(in, stones, "Home stone", Level.OVERWORLD, new BlockPos(-805, 70, 1600), true), nameless = waystone(in, stones, "", EVERGARDEN, new BlockPos(5, 60, 6), true),
                    broken = waystone(in, stones, "Broken", Level.OVERWORLD, BlockPos.ZERO, false);
            apis.getField("__internalMethods").set(null, Proxy.newProxyInstance(in, new Class<?>[]{inner}, (self, m, args) -> {
                if (!m.getName().equals("getActivatedWaystones")) throw new AssertionError(m);
                return List.of(home, nameless, broken);
            }));
            var found = new LinkedHashMap<String, TripPlace>();
            var at = new HashSet<String>();
            var copy = new TripPlace("xaero:minecraft:overworld:-805:71:1600", "Copied", 0, Level.OVERWORLD, 0, 0, false, 0, "Default");
            var near = new TripPlace("xaero:minecraft:overworld:-804:71:1600", "Mine", 0, Level.OVERWORLD, 0, 0, false, 0, "Default");
            found.put(copy.key(), copy);
            found.put(near.key(), near);
            MapPlaces.waystones(null, found, at);
            MapPlaces.once(found, at);
            assertEquals(List.of("Mine", "Home stone", "Waystone"), found.values().stream().map(TripPlace::name).toList(), jar);
            TripPlace first = found.values().stream().filter(p -> p.name().equals("Home stone")).findFirst().orElseThrow();
            assertEquals(-804.5, first.x());
            assertEquals("Waystones", first.list());
            // the classes it really hands over answer to the same names
            assertTrue(stones.isAssignableFrom(in.loadClass(n + "core.WaystoneImpl")));
            System.out.println("READ " + new File(jar).getName() + " " + found.keySet());
        }
    }
    private static Object waystone(ClassLoader in, Class<?> stones, String name, ResourceKey<Level> dimension, BlockPos at, boolean valid) {
        UUID id = UUID.nameUUIDFromBytes(name.getBytes());
        return Proxy.newProxyInstance(in, new Class<?>[]{stones}, (self, m, args) -> switch (m.getName()) {
            case "isValid" -> valid;
            case "getDimension" -> dimension;
            case "getPos" -> at;
            case "getEffectiveName", "getName" -> net.minecraft.network.chat.Component.literal(name);
            case "getWaystoneUid" -> id;
            default -> throw new AssertionError(m);
        });
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "JOURNEYMAP_JAR", matches = ".+")
    void readsJourneyMapThroughItsApi() throws Exception {
        ClassLoader in = MapPlaces.loader = mod(System.getenv("JOURNEYMAP_JAR"));
        Class<?> api = in.loadClass("journeymap.api.v2.client.IClientAPI"), impl = Class.forName("journeymap.api.client.impl.ClientAPI", false, in);
        assertTrue(api.isAssignableFrom(impl));
        assertEquals(impl, impl.getField("INSTANCE").getType());

        Object bases = answers(in, "WaypointGroup", Map.of("getGuid", "g1", "getName", "Bases"));
        List<Object> points = List.of(
                point(in, "Home", "g1", new BlockPos(-805, 70, 1600), "minecraft:overworld", true, "minecraft:overworld", "minecraft:the_nether"),
                point(in, "Fortress", "gone", new BlockPos(100, 60, 200), "minecraft:the_nether", true, "minecraft:the_nether"),
                point(in, "Hidden", "g1", BlockPos.ZERO, "minecraft:overworld", false, "minecraft:overworld"));
        Object client = Proxy.newProxyInstance(in, new Class<?>[]{api}, (self, m, args) -> switch (m.getName()) {
            case "getAllWaypoints" -> points;
            case "getAllWaypointGroups" -> List.of(bases);
            default -> throw new AssertionError(m);
        });
        var found = new LinkedHashMap<String, TripPlace>();
        MapPlaces.journey(client, found);
        assertEquals(3, found.size());
        assertEquals("Bases", found.get("journeymap:minecraft:overworld:-805:70:1600").list());
        // from the Overworld it is an eighth as far; one of the Nether's own is where it says
        assertEquals(-100.5, found.get("journeymap:minecraft:the_nether:-101:70:200").x());
        assertEquals("JourneyMap", found.get("journeymap:minecraft:the_nether:100:60:200").list());
    }
    private static Object point(ClassLoader in, String name, String group, BlockPos at, String primary, boolean shown, String... dimensions) throws Exception {
        return answers(in, "Waypoint", Map.of("getName", name, "getGroupId", group, "getBlockPos", at, "getPrimaryDimension", primary, "isEnabled", shown,
                "getColor", 0x55ff55, "getDimensions", new TreeSet<>(List.of(dimensions))));
    }
    private static Object answers(ClassLoader in, String type, Map<String, Object> says) throws Exception {
        return Proxy.newProxyInstance(in, new Class<?>[]{in.loadClass("journeymap.api.v2.common.waypoint." + type)}, (self, m, args) -> {
            if (!says.containsKey(m.getName())) throw new AssertionError(m);
            return says.get(m.getName());
        });
    }
}
