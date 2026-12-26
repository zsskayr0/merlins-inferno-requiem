package dev.zsskayr.merlins_inferno.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

/** Whether EMI or JEI has its list on the screen; each says so itself, from its plugin. */
public final class RecipeViewers {
    private static final Map<String, BooleanSupplier> LISTS = new ConcurrentHashMap<>();

    private RecipeViewers() {}

    public static void add(String viewer, BooleanSupplier shown) { LISTS.put(viewer, shown); }
    public static void remove(String viewer) { LISTS.remove(viewer); }

    static boolean shown() { return LISTS.values().stream().anyMatch(BooleanSupplier::getAsBoolean); }
}
