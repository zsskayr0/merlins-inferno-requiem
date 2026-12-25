package dev.zsskayr.merlins_inferno.entity.creature;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CreatureMountTest {
    @BeforeAll static void start() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of()); // the loader with no mods: nothing of the game is run
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    @Test void ordersAreGivenWithAWeaponInHandButNotWithWhatIsForTheAnimal() {
        assertTrue(CreatureMount.idle(ItemStack.EMPTY));
        for (Item item : new Item[]{Items.DIAMOND_SWORD, Items.IRON_AXE, Items.STONE_PICKAXE, Items.BOW, Items.CROSSBOW, Items.TRIDENT, Items.MACE}) assertTrue(CreatureMount.idle(new ItemStack(item)), item.toString());
        for (Item item : new Item[]{Items.BEEF, Items.SHEARS, Items.CHEST, Items.LEAD, Items.NAME_TAG, Items.SADDLE}) assertFalse(CreatureMount.idle(new ItemStack(item)), item.toString());
    }
}
