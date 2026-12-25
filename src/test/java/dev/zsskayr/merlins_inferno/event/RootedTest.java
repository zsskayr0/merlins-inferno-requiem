package dev.zsskayr.merlins_inferno.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RootedTest {
    @BeforeAll static void boot() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    private static Map<Holder<Attribute>, Double> left(int level) {
        Map<Holder<Attribute>, Double> all = new HashMap<>();
        new RootedEffect(MobEffectCategory.HARMFUL, 0).createModifiers(level, (what, by) -> all.put(what, 1 + by.amount()));
        return all;
    }

    @Test void itStopsTheOnesItHoldsAndSlowsTheStrong() {
        var held = left(RootedEffect.HELD);
        for (var what : List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED, Attributes.JUMP_STRENGTH, Attributes.ATTACK_SPEED)) assertEquals(0, held.get(what), 1e-9);
        var strong = left(RootedEffect.DRAGGING);
        assertEquals(.6, strong.get(Attributes.MOVEMENT_SPEED), 1e-9);
        assertEquals(.6, strong.get(Attributes.FLYING_SPEED), 1e-9);
        assertEquals(1, strong.get(Attributes.JUMP_STRENGTH), 1e-9);
        assertEquals(1, strong.get(Attributes.ATTACK_SPEED), 1e-9);
    }
    @Test void fiveSecondsOfThornsAndThreeAfterTheGas() {
        assertEquals(5 * 20, WyvernTuning.THORNS_HOLD);
        assertEquals(3 * 20, WyvernTuning.GAS_HOLD);
        assertEquals(2, RootedEffect.DAMAGE_PER_SECOND);
    }
    @Test void whatItHoldsGoesNowhereButDown() {
        Vec3 was = new Vec3(3.2, 90, -7.7);
        assertEquals(was, RootedHandler.held(was, was.add(.3, .4, -.2)));
        assertEquals(was.add(0, -.2, 0), RootedHandler.held(was, was.add(.3, -.2, -.2)));
        double y = 90;
        int ticks = 0;
        for (; y > 64; ticks++) { // a ghast beating upwards, 26 blocks over the ground
            Vec3 at = RootedHandler.held(new Vec3(0, y, 0), new Vec3(.1, y + .1, .1));
            y = at.y - RootedHandler.drawn(false, y - at.y);
        }
        assertTrue(ticks < 50, "ticks " + ticks);
        assertEquals(0, RootedHandler.drawn(true, 0));
        assertEquals(0, RootedHandler.drawn(false, 2)); // already falling faster
    }
    @Test void itsWoundGoesThroughArmourAndShovesNobody() throws Exception {
        Path data = Path.of("src/main/resources/data");
        assertEquals("rooted", JsonParser.parseString(Files.readString(data.resolve("merlins_inferno/damage_type/rooted.json"))).getAsJsonObject().get("message_id").getAsString());
        for (String tag : List.of("bypasses_armor", "bypasses_cooldown", "no_knockback"))
            assertTrue(Files.readString(data.resolve("minecraft/tags/damage_type/" + tag + ".json")).contains(RootedEffect.DAMAGE_TYPE.location().toString()), tag);
        for (String language : List.of("en_us", "pt_br")) {
            var all = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/merlins_inferno/lang/" + language + ".json"))).getAsJsonObject();
            for (String key : List.of("effect.merlins_inferno.rooted", "effect.merlins_inferno.rooted.description", "death.attack.rooted", "death.attack.rooted.player")) assertTrue(all.has(key), key);
        }
    }
}
