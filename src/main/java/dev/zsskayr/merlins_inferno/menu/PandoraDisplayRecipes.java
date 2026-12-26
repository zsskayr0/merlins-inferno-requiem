package dev.zsskayr.merlins_inferno.menu;

import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Ingredient;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Recipe;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Display data for both recipe viewers; the quantities and results come from the real ritual rules. */
public final class PandoraDisplayRecipes {
    public record Entry(Recipe rule, Ingredient catalyst, List<Ingredient> offerings) {
        public ItemStack catalystStack() { return stack(catalyst); }
        public List<ItemStack> offeringStacks() {
            return offerings.stream().map(offering -> {
                ItemStack stack = stack(offering);
                stack.setCount(PandoraRecipeRules.required(rule, offering));
                return stack;
            }).toList();
        }
        public ItemStack result() { return PandoraBoxMenu.result(rule); }
    }

    public static final List<Entry> ALL = List.of(
            new Entry(Recipe.AWAKENING, Ingredient.STAR, List.of(Ingredient.BOOK, Ingredient.WILD, Ingredient.FLAME)),
            new Entry(Recipe.FOREST, Ingredient.STAR, List.of(Ingredient.MUNDANE, Ingredient.WILD, Ingredient.ELDREN_SCRAP)),
            new Entry(Recipe.OBLIVION, Ingredient.STAR, List.of(Ingredient.INFERNAL, Ingredient.BOOK, Ingredient.DEMONBLOOD_SCRAP)),
            new Entry(Recipe.ELYSIUM, Ingredient.DRACONIC, List.of(Ingredient.ANGELIC, Ingredient.FLAME, Ingredient.LUMINITE)),
            new Entry(Recipe.TATTERED_WINGS, Ingredient.HEART, List.of(Ingredient.EVE, Ingredient.FAE, Ingredient.PARAGON)),
            new Entry(Recipe.SERAPH_WINGS, Ingredient.FALLEN_WINGS, List.of(Ingredient.LUMINITE, Ingredient.CELESTIAL, Ingredient.FLAME)),
            new Entry(Recipe.FALLEN_WINGS, Ingredient.TATTERED_WINGS, List.of(Ingredient.EBONY_SCRAP, Ingredient.WRATH, Ingredient.DAEDRIC)));

    private PandoraDisplayRecipes() {}

    public static Entry of(Recipe rule) { return ALL.stream().filter(entry -> entry.rule() == rule).findFirst().orElseThrow(); }

    public static ItemStack stack(Ingredient ingredient) {
        return switch (ingredient) {
            case BOOK -> new ItemStack(ModItems.SOUL_OF_AVARICE.get());
            case EVE -> new ItemStack(ModItems.SOUL_OF_SPRING.get());
            case WILD -> new ItemStack(ModItems.SOUL_OF_THE_WILD.get());
            case FLAME -> new ItemStack(ModItems.SOUL_OF_VIGIL.get());
            case STAR -> new ItemStack(dev.zsskayr.merlins_inferno.registry.ModItems.WITHERED_ESSENCE.get());
            case FAE -> new ItemStack(ModItems.FAE_ESSENCE.get());
            case INFERNAL -> new ItemStack(ModItems.INFERNAL_ESSENCE.get());
            case ANGELIC -> new ItemStack(ModItems.ANGELIC_ESSENCE.get());
            case MUNDANE -> new ItemStack(ModItems.MUNDANE_ESSENCE.get());
            case DRACONIC -> new ItemStack(ModItems.DRACONIC_ESSENCE.get());
            case HEART -> new ItemStack(ModItems.DRACONIC_HEART.get());
            case PARAGON -> new ItemStack(ModItems.PARAGON_INGOT.get());
            case EBONY_SCRAP -> new ItemStack(ModItems.EBONY_SCRAP.get());
            case WRATH -> new ItemStack(ModItems.SOUL_OF_WRATH.get());
            case DAEDRIC -> new ItemStack(ModItems.DAEDRIC_ESSENCE.get());
            case FALLEN_WINGS -> new ItemStack(ModItems.FALLEN_WINGS.get());
            case CELESTIAL -> new ItemStack(ModItems.CELESTIAL_ESSENCE.get());
            case LUMINITE -> new ItemStack(ModItems.LUMINITE_GEM.get());
            case ELDREN_SCRAP -> new ItemStack(ModItems.ELDREN_SCRAP.get());
            case DEMONBLOOD_SCRAP -> new ItemStack(ModItems.DEMONBLOOD_SCRAP.get());
            case SERAPHIUM_SCRAP -> new ItemStack(ModItems.SERAPHIUM_SCRAP.get());
            case NETHERITE -> new ItemStack(Items.NETHERITE_INGOT);
            case TATTERED_WINGS -> new ItemStack(ModItems.TATTERED_WINGS.get());
            default -> throw new IllegalArgumentException(ingredient.name());
        };
    }
}
