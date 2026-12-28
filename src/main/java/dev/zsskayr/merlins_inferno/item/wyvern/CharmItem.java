package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A thing made of one kind of wyvern. It is crafted unlit and tempered in that kind's breath; with the holder's own wyvern
 * bonded to them, a breath over it wakes its upgrade. It holds a {@link CharmState}.
 */
public abstract class CharmItem extends Item {
    protected CharmItem(Properties properties) { super(properties); }

    public abstract WyvernSpecies species();
    /** Whether a bonded wyvern's breath has anything to give it. */
    public boolean upgrades() { return true; }
    /** What it holds when it has just been tempered. */
    protected float filled() { return CharmState.MOST; }

    public static boolean tempered(ItemStack stack) { return stack.getOrDefault(ModDataComponents.TEMPERED.get(), false); }
    public static boolean upgraded(ItemStack stack) { return stack.getOrDefault(ModDataComponents.UPGRADED.get(), false); }
    public static CharmState state(ItemStack stack) {
        CharmState state = stack.get(ModDataComponents.CHARM_STATE.get());
        return state != null ? state : new CharmState(0, 0, 0);
    }
    static void set(ItemStack stack, float fill, float heat) {
        CharmState next = state(stack).with(fill, heat);
        if (!next.equals(stack.get(ModDataComponents.CHARM_STATE.get()))) stack.set(ModDataComponents.CHARM_STATE.get(), next);
    }
    public static void temper(ItemStack stack, long now) {
        stack.set(ModDataComponents.TEMPERED.get(), true);
        stack.set(ModDataComponents.CHARM_STATE.get(), new CharmState(((CharmItem) stack.getItem()).filled(), 0, now));
    }
    /** Takes that much of what it holds, if it has it. Never of somebody in creative. */
    protected static boolean spend(Player player, ItemStack stack, float much) {
        if (player.hasInfiniteMaterials()) return true;
        CharmState state = state(stack);
        if (state.fill() < much) return false;
        set(stack, state.fill() - much, state.heat());
        return true;
    }

    /** What it holds gains or loses with the time passed, as much as where it is now has it. */
    protected void passes(ItemStack stack, Level level, Entity bearer, long ticks) {}
    /** Server, every few ticks, wherever it is on somebody. */
    public final void keep(ItemStack stack, Level level, Entity bearer) {
        if (level.isClientSide || !tempered(stack)) return;
        long now = level.getGameTime(), since = now - state(stack).at();
        if (since >= 0 && since < 5) return;
        if (since > 0) passes(stack, level, bearer, since);
        CharmState state = state(stack);
        stack.set(ModDataComponents.CHARM_STATE.get(), new CharmState(state.fill(), state.heat(), now));
    }
    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        keep(stack, level, entity);
        if (!level.isClientSide && entity instanceof LivingEntity living && tempered(stack) && (selected || living.getOffhandItem() == stack))
            held(stack, level, living);
    }
    /** Server, once a tick, in either hand. */
    protected void held(ItemStack stack, Level level, LivingEntity by) {}

    // its gauge changes as it is used; that is not another item being taken up
    @Override public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) { return slotChanged || before.getItem() != after.getItem(); }
    @Override public boolean shouldCauseBlockBreakReset(ItemStack before, ItemStack after) { return before.getItem() != after.getItem(); }
}
