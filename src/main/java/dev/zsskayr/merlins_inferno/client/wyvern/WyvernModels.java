package dev.zsskayr.merlins_inferno.client.wyvern;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Gestures;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** The wyverns' bodies and gestures, read when the resources are so that the first one seen costs nothing. */
public final class WyvernModels {
    private record Kind(WyvernModel male, WyvernModel female, WyvernGear his, WyvernGear hers, Gestures gestures) {}
    private static final Map<WyvernSpecies, Kind> ALL = new EnumMap<>(WyvernSpecies.class);
    private WyvernModels() {}

    public static void reload(ResourceManager manager) {
        AGED.clear();
        WyvernHide.clear();
        for (WyvernSpecies species : WyvernSpecies.values()) {
            String id = species.id();
            try (var m = manager.openAsReader(file(id + "_male")); var f = manager.openAsReader(file(id + "_female")); var g = manager.openAsReader(file(id + "_gestures"));
                 var his = manager.openAsReader(file(id + "_male_gear")); var hers = manager.openAsReader(file(id + "_female_gear"))) {
                WyvernModel male = new WyvernModel(m), female = new WyvernModel(f);
                ALL.put(species, new Kind(male, female, new WyvernGear(his, male), new WyvernGear(hers, female), new Gestures(new Gson().fromJson(g, JsonObject.class), species.library)));
            } catch (IOException e) {
                throw new IllegalStateException("Cannot load the body of the " + id, e);
            }
        }
    }
    private static ResourceLocation file(String name) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern/" + name + ".json");
    }
    public static WyvernModel body(WyvernSpecies species, boolean female) { return female ? ALL.get(species).female : ALL.get(species).male; }

    /** Bodies of other ages than the adult's, those of late; and how far apart two of them are, as growing counts the days. */
    private static final int KEPT = 64;
    private static final double STEP = .01;
    private record Aged(WyvernSpecies species, boolean female, int step) {}
    private static final Map<Aged, WyvernModel> AGED = new java.util.LinkedHashMap<>(64, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Aged, WyvernModel> eldest) { return size() > KEPT; }
    };
    public static WyvernModel body(WyvernSpecies species, boolean female, double days) {
        double adult = WyvernAge.along(WyvernAge.ADULT);
        int step = (int) Math.round((WyvernAge.along(days) - adult) / STEP);
        if (step == 0) return body(species, female);
        return AGED.computeIfAbsent(new Aged(species, female, step), a -> new WyvernModel(body(species, female), new WyvernShape(species, WyvernAge.days(adult + step * STEP))));
    }
    public static WyvernGear gear(WyvernSpecies species, boolean female) { return female ? ALL.get(species).hers : ALL.get(species).his; }
    public static Gestures gestures(WyvernSpecies species) { return ALL.get(species).gestures; }
}
