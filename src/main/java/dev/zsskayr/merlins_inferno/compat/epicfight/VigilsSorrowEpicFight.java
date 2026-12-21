package dev.zsskayr.merlins_inferno.compat.epicfight;

import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.IEventBus;

import yesman.epicfight.api.collider.Collider;
import yesman.epicfight.api.collider.MultiOBBCollider;
import yesman.epicfight.api.ex_cap.provider.ProviderConditional;
import yesman.epicfight.registry.deferred.ItemPresetRegister;
import yesman.epicfight.registry.deferred.holders.DeferredWeapon;
import yesman.epicfight.registry.entries.EpicFightMovesets;
import yesman.epicfight.registry.entries.EpicFightProviderConditionals;
import yesman.epicfight.registry.entries.EpicFightSounds;
import yesman.epicfight.world.capabilities.item.CapabilityItem;
import yesman.epicfight.world.capabilities.item.Style;
import yesman.epicfight.world.capabilities.item.WeaponCapability;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.compat.epicfight.vigil.VigilAnimations;
import dev.zsskayr.merlins_inferno.compat.epicfight.vigil.VigilCombatHooks;
import dev.zsskayr.merlins_inferno.compat.epicfight.vigil.VigilMoveset;
import dev.zsskayr.merlins_inferno.compat.epicfight.vigil.VigilSkills;
import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * Vigil's Sorrow's Epic Fight weapon type, {@code merlins_inferno:vigils_sorrow} (picked by
 * {@code data/merlins_inferno/capabilities/weapons/vigils_sorrow.json}).
 * <ul>
 *   <li>Alone it fights with its own moveset ({@link VigilMoveset}): two-handed, or one-handed behind a shield.</li>
 *   <li>With a second Vigil's Sorrow in the off hand, and only then, it switches to the {@link VigilStyles#TWIN} style.
 *       Any other blade in the off hand is ignored.</li>
 * </ul>
 * Only loaded when Epic Fight is present.
 */
public final class VigilsSorrowEpicFight {
    private VigilsSorrowEpicFight() {}

    /** Epic Fight's longsword box stretched to the blade as held (about 2 blocks from the hand instead of 1.7). */
    private static final Collider BLADE = new MultiOBBCollider(3, 0.2, 0.4, 1.0, 0, 0, -1.0);

    private static final ItemPresetRegister PRESETS = ItemPresetRegister.create(Merlins_inferno.MODID);

    public static final DeferredWeapon VIGILS_SORROW = PRESETS.registerWeapon("vigils_sorrow", VigilsSorrowEpicFight::build);

    public static void register(IEventBus modEventBus) {
        Style.ENUM_MANAGER.registerEnumCls(Merlins_inferno.MODID, VigilStyles.class);
        modEventBus.addListener(VigilAnimations::register);
        VigilSkills.register(modEventBus);
        VigilMoveset.register(modEventBus);
        PRESETS.register(modEventBus);
        VigilCombatHooks.register();
    }

    private static WeaponCapability.Builder build() {
        return WeaponCapability.builder()
                .category(CapabilityItem.WeaponCategories.LONGSWORD)
                .collider(BLADE)
                .hitSound(EpicFightSounds.BLADE_HIT)
                .canBePlacedOffhand(true)
                .setTierValues(0, 0, 0, 0)
                .addMoveset(CapabilityItem.Styles.ONE_HAND, VigilMoveset.ONE_HAND)
                .addMoveset(CapabilityItem.Styles.TWO_HAND, VigilMoveset.TWO_HAND)
                .addMoveset(VigilStyles.TWIN, EpicFightMovesets.SWORD_DUAL)
                // Custom conditionals rank above every other kind, so the pair always wins while it is held.
                .addConditionals(ProviderConditional.createCustom(VigilStyles.TWIN, VigilsSorrowEpicFight::holdsTwin, true))
                .addConditionals(
                        EpicFightProviderConditionals.SHIELD_OFFHAND,
                        EpicFightProviderConditionals.DEFAULT_2H_WIELD_STYLE);
    }

    /** The other hand holds a second Vigil's Sorrow. */
    private static boolean holdsTwin(yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch<?> patch) {
        return patch.getOriginal().getItemInHand(InteractionHand.OFF_HAND).is(ModItems.VIGILS_SORROW.get());
    }
}
