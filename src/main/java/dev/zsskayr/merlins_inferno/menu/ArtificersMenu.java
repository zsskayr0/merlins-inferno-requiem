package dev.zsskayr.merlins_inferno.menu;

import dev.zsskayr.merlins_inferno.recipe.ArmorUpgradeRecipe;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModMenuTypes;
import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeGoods;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** The Artificer's Table. It holds nothing: what is worn is upgraded with what lies in the inventory, which is only taken as it is done. */
public class ArtificersMenu extends AbstractContainerMenu {
    /** The sheets: the pieces' at 0, 0, the inventory's right of it, farther where the window is wide. */
    public static final int SHEET_W = 164, HEIGHT = 308, WIDTH = 600, WIDEST = 688, BAG_W = 194, BAG_H = 146, BAG_X = WIDTH - BAG_W, BAG_Y = 81;
    public static final int PACK = 36;
    /** The pieces, from the head down. */
    public static final EquipmentSlot[] PIECES = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public final BlockPos table;
    private final Inventory inventory;

    public ArtificersMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) { this(id, inventory, buf.readBlockPos()); }
    public ArtificersMenu(int id, Inventory inventory, BlockPos table) {
        super(ModMenuTypes.ARTIFICERS_TABLE.get(), id);
        this.table = table;
        this.inventory = inventory;
        // a slot's place in the menu is its place in the inventory
        for (int i = 0; i < PACK; i++) addSlot(new Slot(inventory, i, BAG_X + 17 + i % 9 * 18, BAG_Y + 46 + (i < 9 ? 60 : (i / 9 - 1) * 18)));
        // never shown: they are here for the client to be told of what is worn
        for (int i = 0; i < 4; i++) addSlot(new Slot(inventory, PACK + 3 - i, 0, 0) {
            @Override public boolean isActive() { return false; }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        });
    }

    @Override public boolean stillValid(Player player) { return stillValid(ContainerLevelAccess.create(player.level(), table), player, ModBlocks.ARTIFICERS_TABLE.get()); }

    /** Between the hotbar and the rest, as there is nowhere else to go. */
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index >= PACK) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem(), was = stack.copy();
        if (stack.isEmpty() || !(index < 9 ? moveItemStackTo(stack, 9, PACK, false) : moveItemStackTo(stack, 0, 9, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return was;
    }

    public ItemStack worn(int piece) { return inventory.player.getItemBySlot(PIECES[piece]); }
    public List<RecipeHolder<ArmorUpgradeRecipe>> recipes() { return UpgradeGoods.all(inventory.player.level()); }
    /** What the stack in one of the inventory's slots is the material of; null for what is of none. */
    public ArmorUpgradeRecipe recipe(int from) { return UpgradeGoods.of(recipes(), inventory.getItem(from)); }
    /** The upgrade the stack in one of the inventory's slots would put on a piece; null if it takes none or has the very same. */
    public ArmorUpgrade offered(int piece, int from) {
        if (from < 0 || from >= PACK || !ArmorUpgrade.takes(worn(piece))) return null;
        ArmorUpgradeRecipe recipe = recipe(from);
        if (recipe == null) return null;
        ArmorUpgrade made = UpgradeGoods.made(recipe.upgrade(), inventory.getItem(from));
        return made.equals(ArmorUpgrade.of(worn(piece))) ? null : made;
    }
    /** What each of the inventory's slots would lose for it, or null if something is wanting. */
    public int[] cost(int from) {
        ArmorUpgradeRecipe recipe = recipe(from);
        return recipe == null ? null : UpgradeGoods.taken(recipe, inventory.items, from);
    }

    public static int button(int piece, int from) { return from * 4 + piece; }
    @Override public boolean clickMenuButton(Player player, int button) {
        if (button < 0 || button >= PACK * 4 || !stillValid(player)) return false;
        int piece = button % 4, from = button / 4;
        ArmorUpgrade made = offered(piece, from);
        int[] cost = made == null ? null : cost(from);
        if (cost == null) return false;
        if (player.level().isClientSide) return true;
        if (!player.hasInfiniteMaterials()) for (int i = 0; i < cost.length; i++) if (cost[i] > 0) inventory.removeItem(i, cost[i]);
        ItemStack upgraded = worn(piece).copy();
        upgraded.set(dev.zsskayr.merlins_inferno.registry.ModDataComponents.ARMOR_UPGRADE.get(), made);
        player.setItemSlot(PIECES[piece], upgraded);
        player.level().playSound(null, table, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, .95F + player.getRandom().nextFloat() * .1F);
        broadcastChanges();
        return true;
    }
}
