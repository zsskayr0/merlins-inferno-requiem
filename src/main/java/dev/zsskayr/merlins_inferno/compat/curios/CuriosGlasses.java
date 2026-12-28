package dev.zsskayr.merlins_inferno.compat.curios;

import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import top.theillusivec4.curios.api.CuriosCapability;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurio;

/** The Collector's Glasses sound the same in the Curios head slot as in the helmet slot. Only loaded when Curios is present. */
public final class CuriosGlasses {
    private CuriosGlasses() {}

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerItem(CuriosCapability.ITEM, (stack, context) -> new Glasses(stack), ModItems.COLLECTORS_GLASSES.get());
    }

    private record Glasses(ItemStack stack) implements ICurio {
        @Override public ItemStack getStack() { return stack; }
        @Override public SoundInfo getEquipSound(SlotContext context) { return new SoundInfo(ModSounds.GLASSES_EQUIP.get(), 1, 1); }
    }
}
