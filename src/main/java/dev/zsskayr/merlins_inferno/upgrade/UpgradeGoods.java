package dev.zsskayr.merlins_inferno.upgrade;

import dev.zsskayr.merlins_inferno.entity.hyde.FurColours;
import dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours;
import dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours;
import dev.zsskayr.merlins_inferno.recipe.ArmorUpgradeRecipe;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModRecipeTypes;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** What an upgrade is made of at the Artificer's Table, by the recipes of data/merlins_inferno/recipe/armor_upgrade. */
public final class UpgradeGoods {
    private UpgradeGoods() {}

    /** Every recipe of the table, in the order of the materials. */
    public static List<RecipeHolder<ArmorUpgradeRecipe>> all(Level level) {
        return level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.ARMOR_UPGRADE.get()).stream()
                .sorted(Comparator.<RecipeHolder<ArmorUpgradeRecipe>, UpgradeMaterial>comparing(r -> r.value().upgrade()).thenComparing(RecipeHolder::id)).toList();
    }
    /** The one a stack is the material of; null for what makes none. */
    @Nullable public static ArmorUpgradeRecipe of(List<RecipeHolder<ArmorUpgradeRecipe>> all, ItemStack stack) {
        if (!stack.isEmpty()) for (var each : all) if (each.value().material().ingredient().test(stack)) return each.value();
        return null;
    }
    public static boolean binds(List<RecipeHolder<ArmorUpgradeRecipe>> all, ItemStack stack) {
        return !stack.isEmpty() && all.stream().anyMatch(each -> each.value().binding().filter(b -> b.ingredient().test(stack)).isPresent());
    }

    /** The upgrade a stack makes, in the colours of the animal it is from. */
    public static ArmorUpgrade made(UpgradeMaterial material, ItemStack stack) {
        List<Integer> colours = List.of();
        if (stack.get(ModDataComponents.SCALE_COLOURS.get()) instanceof ScaleColours scale) colours = List.of(scale.body(), scale.wings());
        else if (stack.get(ModDataComponents.SCUTE_COLOURS.get()) instanceof ScuteColours scute) colours = List.of(scute.hide(), scute.plates());
        else if (stack.get(ModDataComponents.FUR_COLOURS.get()) instanceof FurColours fur) colours = fur.list();
        return new ArmorUpgrade(material, colours);
    }

    /** The armour that takes upgrades, by metal and from the head down. */
    public static List<ItemStack> pieces() {
        return ModItems.ITEMS.getEntries().stream().map(item -> new ItemStack(item.get())).filter(ArmorUpgrade::takes).toList();
    }

    /**
     * How many to take from each of these stacks for so many like the one chosen, which gives first, whatever the colours of the rest.
     * {@code has} tells what each holds of it. Null if they are not enough.
     */
    @Nullable static int[] taken(int[] has, int chosen, int wanted) {
        int[] take = new int[has.length];
        if (chosen >= 0) wanted -= take[chosen] = Math.min(has[chosen], wanted);
        for (int i = 0; i < has.length && wanted > 0; i++) if (i != chosen) wanted -= take[i] = Math.min(has[i], wanted);
        return wanted > 0 ? null : take;
    }
    private static int[] held(List<ItemStack> pack, Predicate<ItemStack> what) { return pack.stream().mapToInt(s -> !s.isEmpty() && what.test(s) ? s.getCount() : 0).toArray(); }
    /** From the inventory, for an upgrade of what lies in one of its slots; null if anything is wanting. */
    @Nullable public static int[] taken(ArmorUpgradeRecipe recipe, List<ItemStack> pack, int chosen) {
        int[] own = taken(held(pack, recipe.material().ingredient()), chosen, recipe.material().count());
        if (own == null || recipe.binding().isEmpty()) return own;
        // what is already spent as the material cannot bind it too
        int[] left = held(pack, recipe.binding().get().ingredient());
        for (int i = 0; i < left.length; i++) left[i] = Math.max(0, left[i] - own[i]);
        int[] binding = taken(left, -1, recipe.binding().get().count());
        if (binding == null) return null;
        for (int i = 0; i < own.length; i++) own[i] += binding[i];
        return own;
    }
}
