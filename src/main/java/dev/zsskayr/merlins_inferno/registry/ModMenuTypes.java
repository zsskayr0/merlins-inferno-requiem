package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.menu.HellForgeMenu;
import dev.zsskayr.merlins_inferno.menu.PandoraBoxMenu;

/** Central registry for every {@code MenuType} this mod adds. */
public final class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, Merlins_inferno.MODID);

    // No extra data needed on menu-open - the client just builds a blank container/data (see
    // HellForgeMenu's client-side constructor) and gets it filled in via the normal slot/data sync,
    // same as vanilla's own furnace menu.
    public static final DeferredHolder<MenuType<?>, MenuType<HellForgeMenu>> HELL_FORGE = MENU_TYPES.register("hell_forge",
            () -> new MenuType<>(HellForgeMenu::new, FeatureFlags.VANILLA_SET));

    // Told where the Box stands, so that its screen can open that very Box.
    public static final DeferredHolder<MenuType<?>, MenuType<PandoraBoxMenu>> PANDORA_BOX = MENU_TYPES.register("pandora_box",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create((id, inventory, data) -> new PandoraBoxMenu(id, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu>>
            PROFILE = MENU_TYPES.register("creature_profile", () ->
            net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                    dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<dev.zsskayr.merlins_inferno.menu.TraderMenu>> TRADER = MENU_TYPES.register("trader",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(dev.zsskayr.merlins_inferno.menu.TraderMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<dev.zsskayr.merlins_inferno.menu.ArtificersMenu>> ARTIFICERS_TABLE = MENU_TYPES.register("artificers_table",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(dev.zsskayr.merlins_inferno.menu.ArtificersMenu::new));

    private ModMenuTypes() {
    }

    public static void register(IEventBus modEventBus) {
        MENU_TYPES.register(modEventBus);
    }
}
