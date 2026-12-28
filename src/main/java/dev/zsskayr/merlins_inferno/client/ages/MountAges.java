package dev.zsskayr.merlins_inferno.client.ages;

import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.FarShadow;
import dev.zsskayr.merlins_inferno.client.scene.Body;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;

/**
 * The bodies of the Hyde and of the Krandal by age and sex, each made the first time it is drawn; those of late are
 * kept. The grown male is the model itself, untouched, and so has none here.
 */
public final class MountAges {
    public static final MountAges HYDE = new MountAges(AgeForm.HYDE, AgedBody.HYDE, true), KRANDAL = new MountAges(AgeForm.KRANDAL, AgedBody.KRANDAL, false);
    /** So many bodies while its clock goes on by one: a few hours of a young one's life, weeks of an old one's. */
    private static final int STEPS = 64, KEPT = 64;

    private final AgeForm form;
    private final AgedBody.Kind kind;
    private final String name;
    private final ResourceLocation model;
    /** Whether parts of it share their place on the texture, and so must be given one each to grow old by themselves. */
    private final boolean shares;
    private final Map<Integer, Aged> bodies = new LinkedHashMap<>(16, .75F, true);
    private AgeRig rig;
    private AgeHide hide;
    private BakedGeoModel source;
    private Map<GeoCube, Aged.Eye> eyes;
    /** By body and by how much is drawn: what is left out of its shadow. */
    private final Map<BakedGeoModel, Map<Integer, Set<GeoQuad>>> unseen = new IdentityHashMap<>();
    private boolean broken;

    private MountAges(AgeForm form, AgedBody.Kind kind, boolean shares) {
        this.form = form;
        this.kind = kind;
        this.shares = shares;
        name = form.name().toLowerCase(Locale.ROOT);
        model = asset("geo/" + name + ".geo.json");
    }
    static ResourceLocation asset(String path) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path); }

    AgeRig rig() {
        if (rig == null) rig = AgeRig.read(name);
        return rig;
    }
    AgeHide hide() {
        if (hide == null) hide = new AgeHide(rig(), AgePaint.read(asset("textures/entity/" + name + "/ages_wear.png")), shares);
        return hide;
    }

    /** The body of an age, or null where that is the model as it is. */
    public Aged of(double day, boolean female) {
        BakedGeoModel now = GeckoLibCache.getBakedModels().get(model);
        if (now == null) return null;
        if (now != source) {
            // the resources were read again
            source = now;
            broken = false;
            hide = null;
            eyes = null;
            bodies.clear();
            unseen.clear();
            AgePaint.clear();
        }
        if (broken) return null;
        try {
            AgeRig rig = rig();
            int step = step(rig, day);
            if (step == 0 && !female) return null;
            Aged known = bodies.get(step * 2 + (female ? 1 : 0));
            if (known != null) return known;
            if (bodies.size() >= KEPT) {
                var eldest = bodies.entrySet().iterator();
                eldest.next();
                eldest.remove();
            }
            Aged made = new Aged(hide(), new AgeBody(rig, form, day(rig, step), female), source, asset("geo/aged/" + name + "/" + step + (female ? "_female" : "") + ".geo.json"));
            bodies.put(step * 2 + (female ? 1 : 0), made);
            return made;
        } catch (RuntimeException e) {
            // a model from a resource pack, most likely: it is drawn as it is, at any age
            LogUtils.getLogger().error("The {} is not of the shape its ages were made for", name, e);
            broken = true;
            return null;
        }
    }
    /** The eyes of the model itself. */
    Map<GeoCube, Aged.Eye> eyes() {
        if (eyes == null) eyes = source == null ? Map.of() : Aged.eyes(rig(), source);
        return eyes;
    }
    /** The faces that its shadow does without so far away ({@link FarShadow}): none where it is drawn whole. */
    public Set<GeoQuad> unseen(BakedGeoModel body, boolean female, int much) {
        if (much == FarShadow.WHOLE) return Set.of();
        if (unseen.size() > KEPT * 2) unseen.clear();
        return unseen.computeIfAbsent(body, b -> new HashMap<>()).computeIfAbsent(much * 2 + (female ? 1 : 0), k -> {
            int[] kept = FarShadow.faces(name + (female ? "_female" : "_male"), rig().cube.length, much);
            if (kept == null) return Set.of();
            Set<GeoQuad> out = Collections.newSetFromMap(new IdentityHashMap<>());
            Aged.faces(rig(), body).forEach((quad, face) -> { if (Arrays.binarySearch(kept, face) < 0) out.add(quad); });
            return out;
        });
    }
    /** The same as a scene has it. */
    public Body scene(double day, boolean female) {
        Aged aged = of(day, female);
        return new AgedBody(kind, rig(), aged == null ? null : aged.body, day);
    }
    /** Steps from the grown one, so that it is one of them. */
    static int step(AgeRig rig, double day) { return (int) Math.round((rig.clock(Math.min(day, rig.oldest())) - rig.clock(rig.grown)) * STEPS); }
    static double day(AgeRig rig, int step) { return step == 0 ? rig.grown : Math.min(rig.oldest(), rig.day(rig.clock(rig.grown) + step / (double) STEPS)); }

    /** The body this place of a model stands for, or null: only ages have such. */
    Aged at(ResourceLocation where) {
        if (!where.getPath().startsWith("geo/aged/")) return null;
        for (Aged body : bodies.values()) if (body.model.equals(where)) return body;
        return null;
    }
}
