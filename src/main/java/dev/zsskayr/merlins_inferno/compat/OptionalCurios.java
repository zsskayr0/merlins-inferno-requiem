package dev.zsskayr.merlins_inferno.compat;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import dev.zsskayr.merlins_inferno.compat.curios.CuriosStacks;

/**
 * Optional Curios bridge: with Curios installed it asks {@link CuriosStacks}, which calls the API directly; without it,
 * nothing is worn there. CuriosStacks is only touched once Curios is known to be loaded, so its classes never resolve
 * otherwise.
 */
public final class OptionalCurios {
    private static Boolean loaded;
    /** Client render asks per player per frame; the answer only has to be as fresh as the tick. */
    private static final Map<LivingEntity, VisibleMemo> VISIBLE_MEMO = Collections.synchronizedMap(new WeakHashMap<>());
    private record VisibleMemo(long tick, List<ItemStack> stacks) {}

    private OptionalCurios() {}

    private static boolean loaded() {
        Boolean known = loaded;
        if (known == null) {
            known = ModList.get().isLoaded("curios");
            loaded = known;
        }
        return known;
    }

    /** Every non-empty stack in the entity's Curios slots. */
    public static List<ItemStack> equipped(LivingEntity entity) {
        return loaded() ? CuriosStacks.equipped(entity) : List.of();
    }

    public static boolean isEquipped(LivingEntity entity, Item item) {
        return loaded() && CuriosStacks.isEquipped(entity, item);
    }

    /** Like {@link #equipped}, but skips the stacks whose Curios visibility (eye) toggle is switched off. */
    public static List<ItemStack> visible(LivingEntity entity) {
        if (!loaded()) return List.of();
        if (!entity.level().isClientSide) return CuriosStacks.visible(entity);
        long tick = entity.level().getGameTime();
        VisibleMemo memo = VISIBLE_MEMO.get(entity);
        if (memo != null && memo.tick() == tick) return memo.stacks();
        List<ItemStack> stacks = CuriosStacks.visible(entity);
        VISIBLE_MEMO.put(entity, new VisibleMemo(tick, stacks));
        return stacks;
    }
}
