package dev.zsskayr.merlins_inferno;

import static org.junit.jupiter.api.Assertions.*;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;

/** Every option and every file has a name on the Config screen, in both languages. */
class ConfigNamesTest {
    private static final String KEY = "merlins_inferno.configuration.";

    private static void gather(UnmodifiableConfig level, Set<String> keys) {
        for (var entry : level.entrySet()) {
            keys.add(entry.getKey());
            if (entry.getRawValue() instanceof UnmodifiableConfig under) gather(under, keys);
        }
    }
    @Test void everyOptionHasAName() throws Exception {
        Set<String> keys = new TreeSet<>();
        for (ModConfigSpec spec : new ModConfigSpec[]{Config.SPEC, dev.zsskayr.merlins_inferno.forge.ForgeClientConfig.SPEC, dev.zsskayr.merlins_inferno.client.MountHudConfig.SPEC,
                dev.zsskayr.merlins_inferno.mark.prophet.ProphetConfig.SPEC, dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumConfig.SPEC,
                dev.zsskayr.merlins_inferno.client.grimmorium.GrimmoriumClientConfig.SPEC}) gather(spec.getSpec(), keys);
        assertTrue(keys.size() > 90 && keys.contains("solsticeGriefing"), keys.toString());
        for (String file : new String[]{"merlins_inferno-common.toml", "merlins_inferno-client.toml", dev.zsskayr.merlins_inferno.client.MountHudConfig.FILE,
                dev.zsskayr.merlins_inferno.mark.prophet.ProphetConfig.FILE, "merlins_inferno-grimmorium-server.toml", "merlins_inferno-grimmorium-client.toml"}) {
            String name = "section." + file.replaceAll("[^a-zA-Z0-9]+", ".");
            keys.add(name);
            keys.add(name + ".title");
        }
        for (String lang : new String[]{"en_us", "pt_br"})
            try (var in = new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/assets/merlins_inferno/lang/" + lang + ".json")), StandardCharsets.UTF_8)) {
                JsonObject names = JsonParser.parseReader(in).getAsJsonObject();
                assertEquals(Set.of(), new TreeSet<>(keys.stream().filter(k -> !names.has(KEY + k)).toList()), lang);
            }
    }
}
