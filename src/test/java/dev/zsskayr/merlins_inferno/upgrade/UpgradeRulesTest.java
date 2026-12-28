package dev.zsskayr.merlins_inferno.upgrade;

import static dev.zsskayr.merlins_inferno.upgrade.UpgradeRules.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The numbers of merlins_inferno_docs/docs/armor_upgrades/spec.md. */
class UpgradeRulesTest {
    @Test void twoAreWeakAndFourAreFull() {
        int[] strengths = {NONE, NONE, WEAK, WEAK, FULL};
        for (int pieces = 0; pieces <= 4; pieces++) assertEquals(strengths[pieces], strength(pieces));
    }

    @Test void theSolsticeTakesLessToBeginThanToGoOn() {
        assertTrue(ablaze(false, .25F, false));
        assertFalse(ablaze(false, .26F, false));
        assertTrue(ablaze(true, .4F, false));
        assertFalse(ablaze(true, .41F, false));
        assertTrue(ablaze(false, .35F, true));
        assertFalse(ablaze(false, .36F, true));
        assertTrue(ablaze(true, .5F, true));
        assertFalse(ablaze(true, .51F, true));
        assertEquals(40, fire(false));
        assertEquals(80, fire(true));
    }

    @Test void theyWaitAsLongAsAgreed() {
        int[][] seconds = {{0, 0}, {12, 8}, {10, 6}, {16, 8}, {20, 10}, {0, 0}};
        for (UpgradeMaterial m : UpgradeMaterial.values()) {
            assertEquals(seconds[m.ordinal()][0] * 20, UpgradeRules.wait(m, false), m.id());
            assertEquals(seconds[m.ordinal()][1] * 20, UpgradeRules.wait(m, true), m.id());
        }
    }

    @Test void onlyAHardBlowWakesTheCold() {
        assertTrue(hard(4, 20));
        assertFalse(hard(3.9F, 20));
        assertFalse(hard(0, 0));
    }

    @Test void everyThirdBlowInARowOpensAWound() {
        int run = 0;
        int[] want = {1, 2, 3, 1, 2, 3};
        for (int each : want) assertEquals(each, run = run(run, true, 12));
        assertEquals(1, run(2, false, 12), "another one struck");
        assertEquals(3, run(2, true, 60));
        assertEquals(1, run(2, true, 61), "too long since");
        assertEquals(1.5F, bleed(10, false) * bleeds(false), 1e-5);
        assertEquals(4, bleed(10, true) * bleeds(true), 1e-5);
    }

    @Test void theChosenGivesFirst() {
        assertArrayEquals(new int[]{0, 0, 2}, UpgradeGoods.taken(new int[]{5, 0, 3}, 2, 2));
        assertArrayEquals(new int[]{1, 0, 1}, UpgradeGoods.taken(new int[]{5, 0, 1}, 2, 2));
        assertArrayEquals(new int[]{0, 1, 0}, UpgradeGoods.taken(new int[]{0, 4, 1}, -1, 1));
        assertNull(UpgradeGoods.taken(new int[]{0, 1, 0}, 1, 2));
    }

    /** Each material has its recipe, read as the game reads it: two of its own and a leather. */
    @Test void everyMaterialHasItsRecipe() throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        for (UpgradeMaterial m : UpgradeMaterial.values()) try (var file = new InputStreamReader(getClass().getResourceAsStream("/data/merlins_inferno/recipe/armor_upgrade/" + m.id() + ".json"), StandardCharsets.UTF_8)) {
            var json = JsonParser.parseReader(file).getAsJsonObject();
            String own = switch (m) {
                case KRANDAL -> "krandal_scute";
                case HYDE -> "hyde_fur";
                default -> m.id() + "_scale";
            };
            assertEquals("merlins_inferno:" + own, json.getAsJsonObject("material").get("item").getAsString());
            assertEquals("merlins_inferno:monster_leather", json.getAsJsonObject("binding").get("item").getAsString());
            // the mod's items are not there in a test, so any others stand for them
            json.getAsJsonObject("material").addProperty("item", "minecraft:feather");
            json.getAsJsonObject("binding").addProperty("item", "minecraft:leather");
            var recipe = dev.zsskayr.merlins_inferno.recipe.ArmorUpgradeRecipe.Serializer.CODEC.codec().parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
            assertEquals(m, recipe.upgrade());
            assertEquals(2, recipe.material().count());
            assertEquals(1, recipe.binding().orElseThrow().count());
            var pack = java.util.List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FEATHER, 1), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER, 3),
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FEATHER, 5));
            assertArrayEquals(new int[]{1, 1, 1}, UpgradeGoods.taken(recipe, pack, 0));
            assertNull(UpgradeGoods.taken(recipe, pack.subList(0, 2), 0));
        }
    }

    /** A wound ignores what already cut the blow it is a share of; lightning does not. */
    @Test void bloodIsNotCutTwice() throws Exception {
        for (String tag : new String[]{"bypasses_armor", "bypasses_enchantments", "bypasses_resistance", "bypasses_cooldown", "no_knockback"}) assertTrue(in(tag, "hyde_claws"), tag);
        for (String tag : new String[]{"bypasses_cooldown", "no_knockback"}) assertTrue(in(tag, "tempest_discharge"), tag);
        assertFalse(in("bypasses_armor", "tempest_discharge"));
        for (String type : new String[]{"hyde_claws", "tempest_discharge"}) assertNotNull(getClass().getResource("/data/merlins_inferno/damage_type/" + type + ".json"));
    }
    private boolean in(String tag, String type) throws Exception {
        try (var file = new InputStreamReader(getClass().getResourceAsStream("/data/minecraft/tags/damage_type/" + tag + ".json"), StandardCharsets.UTF_8)) {
            for (var each : JsonParser.parseReader(file).getAsJsonObject().getAsJsonArray("values")) if (each.getAsString().equals("merlins_inferno:" + type)) return true;
        }
        return false;
    }
}
