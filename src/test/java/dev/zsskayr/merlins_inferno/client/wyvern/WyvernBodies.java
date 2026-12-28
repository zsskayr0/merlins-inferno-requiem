package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.client.scene.Body;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/** The wyverns as a scene has them, without a game about them. */
public final class WyvernBodies {
    private static final Map<String, WyvernModel> MODELS = new ConcurrentHashMap<>();

    private static WyvernModel adult(WyvernSpecies kind, boolean female) {
        return MODELS.computeIfAbsent(kind.id() + (female ? "_female" : "_male"), name -> {
            try (var in = new InputStreamReader(Objects.requireNonNull(WyvernBodies.class.getResourceAsStream("/assets/merlins_inferno/wyvern/" + name + ".json")), StandardCharsets.UTF_8)) { return new WyvernModel(in); }
            catch (IOException e) { throw new UncheckedIOException(e); }
        });
    }
    private static WyvernModel model(WyvernSpecies kind, boolean female, double days) {
        WyvernModel adult = adult(kind, female);
        return days == WyvernAge.ADULT ? adult : new WyvernModel(adult, new WyvernShape(kind, days));
    }
    public static Body body(WyvernSpecies kind, boolean female, double days) { return new WyvernBody(model(kind, female, days), kind, days); }
    public static double leg(WyvernSpecies kind, boolean female, double days) { return model(kind, female, days).leg(); }
}
