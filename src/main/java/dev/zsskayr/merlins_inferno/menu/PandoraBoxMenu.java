package dev.zsskayr.merlins_inferno.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModMenuTypes;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Ingredient;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Recipe;

/** Four inputs, one forge action. The central rune is retained by its two key recipes. */
public class PandoraBoxMenu extends AbstractContainerMenu {
    public static final int BUTTON_FORGE = 0;
    public static final int CRAFT_TICKS = 60;
    private static final int INPUTS = 4;
    public static final int RESULT_SLOT = 4, INVENTORY_START = 5, INVENTORY_END = 41;
    private final Container container = new SimpleContainer(INPUTS);
    private final Container resultContainer = new SimpleContainer(1);
    private final Player player;
    private final ContainerData data;
    private final ItemStack[] workingInputs = new ItemStack[INPUTS];
    private int progress, completionSerial;
    private Recipe workingRecipe = Recipe.NONE, lastRecipe = Recipe.NONE;
    private long lastCraftTick = Long.MIN_VALUE;

    /** Where the placed Box this menu was opened from sits; null when opened from the item in the inventory. */
    private final @Nullable BlockPos boxPos;

    /** The client's: the server tells which Box was opened, if one that stands somewhere. */
    public PandoraBoxMenu(int containerId, Inventory inventory, FriendlyByteBuf data) {
        this(containerId, inventory, data.readBoolean() ? data.readBlockPos() : null);
    }

    public PandoraBoxMenu(int containerId, Inventory inventory, @Nullable BlockPos boxPos) {
        super(ModMenuTypes.PANDORA_BOX.get(), containerId);
        this.boxPos = boxPos;
        player = inventory.player;
        // Client reads the server's synchronized values, not its local progression attachment.
        data = player.level().isClientSide ? new SimpleContainerData(5) : new SimpleContainerData(5) {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> ProgressionHelper.circle(player);
                    case 1 -> progress;
                    case 2 -> workingRecipe.ordinal();
                    case 3 -> completionSerial;
                    case 4 -> lastRecipe.ordinal();
                    default -> 0;
                };
            }
        };
        for (int i = 0; i < INPUTS; i++) addSlot(new InputSlot(i));
        addSlot(new ResultSlot());
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9,
                    PandoraPlaces.BAG_X + PandoraPlaces.SLOTS_X + col * 18, PandoraPlaces.BAG_Y + PandoraPlaces.SLOTS_Y + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col,
                PandoraPlaces.BAG_X + PandoraPlaces.SLOTS_X + col * 18, PandoraPlaces.BAG_Y + PandoraPlaces.HOTBAR_Y));
        addDataSlots(data);
    }

    /** Opens the Box that stands at {@code pos}, or the one the player has on them when null. */
    public static void open(ServerPlayer player, @Nullable BlockPos pos) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new PandoraBoxMenu(id, inventory, pos),
                Component.translatable("container.merlins_inferno.pandora_box")), data -> {
            data.writeBoolean(pos != null);
            if (pos != null) data.writeBlockPos(pos);
        });
    }

    public @Nullable BlockPos getBoxPos() { return boxPos; }
    public int getCircle() { return data.get(0); }
    public boolean isCrafting() { return data.get(1) > 0; }
    public float getCraftProgress() { return Math.min(1, data.get(1) / (float) CRAFT_TICKS); }
    public int getCompletionSerial() { return data.get(3); }
    public Recipe getLastRecipe() { return recipeValue(data.get(4)); }
    private static Recipe recipeValue(int ordinal) {
        return ordinal >= 0 && ordinal < Recipe.values().length ? Recipe.values()[ordinal] : Recipe.NONE;
    }
    public Recipe getDisplayedRecipe() { return isCrafting() ? recipeValue(data.get(2)) : getMatchedRecipe(); }
    public boolean hasResult() { return !resultContainer.isEmpty(); }
    public boolean canForge() { return !hasResult() && !isCrafting() && getMatchedRecipe() != Recipe.NONE; }
    public int getOfferingCount() {
        int count = 0;
        for (int i = 0; i < 3; i++) if (getSlot(i).hasItem()) count++;
        return count;
    }

    public Recipe getMatchedRecipe() {
        Ingredient[] offerings = new Ingredient[3];
        int[] counts = new int[3];
        for (int i = 0; i < 3; i++) {
            ItemStack stack = container.getItem(i);
            offerings[i] = ingredient(stack);
            counts[i] = stack.getCount();
        }
        return PandoraRecipeRules.match(getCircle(),
                ingredient(container.getItem(3)), offerings, counts);
    }

    public static Ingredient ingredient(ItemStack stack) {
        if (stack.isEmpty()) return Ingredient.EMPTY;
        if (stack.is(ModItems.SOUL_OF_AVARICE.get())) return Ingredient.BOOK;
        if (stack.is(ModItems.SOUL_OF_SPRING.get())) return Ingredient.EVE;
        if (stack.is(ModItems.SOUL_OF_THE_WILD.get())) return Ingredient.WILD;
        if (stack.is(ModItems.SOUL_OF_VIGIL.get())) return Ingredient.FLAME;
        if (stack.is(dev.zsskayr.merlins_inferno.registry.ModItems.WITHERED_ESSENCE.get())) return Ingredient.STAR;
        if (stack.is(ModItems.FAE_ESSENCE.get())) return Ingredient.FAE;
        if (stack.is(ModItems.INFERNAL_ESSENCE.get())) return Ingredient.INFERNAL;
        if (stack.is(ModItems.ANGELIC_ESSENCE.get())) return Ingredient.ANGELIC;
        if (stack.is(ModItems.MUNDANE_ESSENCE.get())) return Ingredient.MUNDANE;
        if (stack.is(ModItems.DRACONIC_ESSENCE.get())) return Ingredient.DRACONIC;
        if (stack.is(ModItems.DRACONIC_HEART.get())) return Ingredient.HEART;
        if (stack.is(ModItems.PARAGON_INGOT.get())) return Ingredient.PARAGON;
        if (stack.is(ModItems.EBONY_SCRAP.get())) return Ingredient.EBONY_SCRAP;
        if (stack.is(ModItems.SOUL_OF_WRATH.get())) return Ingredient.WRATH;
        if (stack.is(ModItems.DAEDRIC_ESSENCE.get())) return Ingredient.DAEDRIC;
        if (stack.is(ModItems.FALLEN_WINGS.get())) return Ingredient.FALLEN_WINGS;
        if (stack.is(ModItems.CELESTIAL_ESSENCE.get())) return Ingredient.CELESTIAL;
        if (stack.is(ModItems.LUMINITE_GEM.get())) return Ingredient.LUMINITE;
        if (stack.is(ModItems.ELDREN_SCRAP.get())) return Ingredient.ELDREN_SCRAP;
        if (stack.is(ModItems.DEMONBLOOD_SCRAP.get())) return Ingredient.DEMONBLOOD_SCRAP;
        if (stack.is(ModItems.SERAPHIUM_SCRAP.get())) return Ingredient.SERAPHIUM_SCRAP;
        if (stack.is(Items.NETHERITE_INGOT)) return Ingredient.NETHERITE;
        if (stack.is(ModItems.TATTERED_WINGS.get())) return Ingredient.TATTERED_WINGS;
        return Ingredient.OTHER;
    }

    public static ItemStack result(Recipe recipe) {
        return switch (recipe) {
            case FOREST -> new ItemStack(ModItems.EVERGARDEN_KEY.get());
            case OBLIVION -> new ItemStack(ModItems.OBLIVION_KEY.get());
            case ELYSIUM -> new ItemStack(ModItems.ELYSIUM_KEY.get());
            case TATTERED_WINGS -> new ItemStack(ModItems.TATTERED_WINGS.get());
            case SERAPH_WINGS -> new ItemStack(ModItems.SERAPH_WINGS.get());
            case FALLEN_WINGS -> new ItemStack(ModItems.FALLEN_WINGS.get());
            default -> ItemStack.EMPTY;
        };
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer) || id != BUTTON_FORGE || !stillValid(player) || !canForge()) return false;
        workingRecipe = getMatchedRecipe();
        for (int i = 0; i < INPUTS; i++) workingInputs[i] = container.getItem(i).copy();
        progress = 1;
        lastCraftTick = player.level().getGameTime();
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 0.6F);
        broadcastChanges();
        return true;
    }

    @Override
    public void broadcastChanges() {
        // ServerPlayer broadcasts once per tick. Guard against additional calls in the same game tick.
        if (player instanceof ServerPlayer server && progress > 0 && lastCraftTick != player.level().getGameTime()) {
            lastCraftTick = player.level().getGameTime();
            if (hasResult() || !stillValid(player) || getMatchedRecipe() != workingRecipe || !inputsUnchanged()) cancelCraft();
            else if (++progress >= CRAFT_TICKS) finishCraft(server);
        }
        super.broadcastChanges();
    }

    private boolean inputsUnchanged() {
        for (int i = 0; i < INPUTS; i++) if (!ItemStack.matches(workingInputs[i], container.getItem(i))) return false;
        return true;
    }

    private void cancelCraft() { progress = 0; workingRecipe = Recipe.NONE; }

    private void finishCraft(ServerPlayer server) {
        Recipe completed = workingRecipe;
        // Exact recipe quantities, retaining surplus stacks.
        for (int i = 0; i < 3; i++) container.removeItem(i, PandoraRecipeRules.required(completed, ingredient(container.getItem(i))));
        container.removeItem(3, 1);
        lastRecipe = completed;
        completionSerial = (completionSerial + 1) & 0x7FFF;
        cancelCraft();
        if (completed == Recipe.AWAKENING) {
            ProgressionHelper.setCircle(server, ProgressionHelper.SECOND_CIRCLE);
            server.level().playSound(null, server.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 1, 0.6F);
            boolean spared = server.level().getLevelData().isHardcore() || server.isCreative();
            server.displayClientMessage(Component.translatable(spared
                    ? "message.merlins_inferno.pandora_box.opened_spared" : "message.merlins_inferno.pandora_box.opened"), false);
            if (!spared) {
                server.closeContainer();
                server.kill();
            }
        } else {
            resultContainer.setItem(0, result(completed));
            server.level().playSound(null, server.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 1, 0.8F);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < INVENTORY_START) {
            if (!moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)) return ItemStack.EMPTY;
        } else {
            if (isCrafting()) return ItemStack.EMPTY;
            Ingredient kind = ingredient(stack);
            boolean catalyst = kind == Ingredient.STAR || kind == Ingredient.DRACONIC || kind == Ingredient.HEART || kind == Ingredient.TATTERED_WINGS || kind == Ingredient.FALLEN_WINGS;
            if (catalyst && hasResult()) return ItemStack.EMPTY;
            if (!moveItemStackTo(stack, catalyst ? 3 : 0, catalyst ? 4 : 3, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        if (boxPos != null) {
            return player.level().getBlockState(boxPos).is(ModBlocks.PANDORA_BOX.get())
                    && player.distanceToSqr(boxPos.getX() + 0.5, boxPos.getY() + 0.5, boxPos.getZ() + 0.5) <= 64.0;
        }
        return player.getInventory().contains(stack -> stack.is(ModItems.PANDORA_BOX.get()));
    }

    @Override
    public void removed(Player player) {
        cancelCraft();
        super.removed(player);
        clearContainer(player, container);
        clearContainer(player, resultContainer);
    }

    private class InputSlot extends Slot {
        InputSlot(int index) {
            super(PandoraBoxMenu.this.container, index, PandoraPlaces.x(index) - 8, PandoraPlaces.y(index) - 8);
        }
        @Override public boolean isActive() { return getContainerSlot() != 3 || !hasResult(); }
        @Override public boolean mayPlace(ItemStack stack) { return isActive() && !isCrafting(); }
        @Override public boolean mayPickup(Player player) { return isActive() && !isCrafting(); }
    }

    /** Shares the catalyst's screen position, but has its own storage and never accepts input. */
    private class ResultSlot extends Slot {
        ResultSlot() {
            super(PandoraBoxMenu.this.resultContainer, 0, PandoraPlaces.CENTER_X - 8, PandoraPlaces.CENTER_Y - 8);
        }
        @Override public boolean isActive() { return hasResult(); }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public boolean mayPickup(Player player) { return !isCrafting() && hasResult(); }
    }

}
