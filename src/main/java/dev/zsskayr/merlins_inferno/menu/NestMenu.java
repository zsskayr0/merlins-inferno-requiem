package dev.zsskayr.merlins_inferno.menu;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.nest.NestBlockEntity;
import dev.zsskayr.merlins_inferno.nest.NestBlockEntity.Need;
import dev.zsskayr.merlins_inferno.nest.NestContent;
import dev.zsskayr.merlins_inferno.nest.NestPlan;
import dev.zsskayr.merlins_inferno.nest.NestSize;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** The page of a Nest block. It has no slots: both sides read the block itself, which tells its clients of every change. */
public class NestMenu extends AbstractContainerMenu {
    /** The buttons, for the vanilla container button click: one that hands over all that fits, and {@link #button} for each choice. */
    public static final int GIVE_ALL = 1;
    private static final int CHOICES = 100;
    /** From here on, one for each place of the inventory: hands over the stack there. */
    private static final int GIVE_SLOT = 10, SLOTS = 36;

    private final Player player;
    private final BlockPos pos;

    public NestMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) { this(id, inventory, data.readBlockPos()); }
    public NestMenu(int id, Inventory inventory, BlockPos pos) {
        super(NestContent.NEST_MENU.get(), id);
        player = inventory.player;
        this.pos = pos;
    }
    private NestBlockEntity nest() { return player.level().getBlockEntity(pos) instanceof NestBlockEntity nest ? nest : null; }

    /** The species chosen, or null. */
    public WyvernSpecies kind() { return nest() == null ? null : nest().kind(); }
    /** The size chosen, or null. */
    public NestSize size() { return nest() == null ? null : nest().size(); }
    /** The size it has come to, or null while it is none. */
    public NestSize standing() { return nest() == null ? null : nest().standing(); }
    public boolean canChoose(WyvernSpecies kind, NestSize size) { return nest() != null && nest().canChoose(kind, size); }
    public List<Need> needs() { return nest() == null ? List.of() : nest().needs(); }
    /** From 0 to 1. */
    public double built() { return nest() == null ? 0 : nest().progress(); }
    public int eggs() { return nest() == null ? 0 : nest().eggs().size(); }
    public int eggRoom() { return standing() == null ? 0 : standing().eggs; }
    /** The seed of the one drawn by lot. */
    public int seed() { return nest() == null ? 0 : nest().seed(); }
    /** The blocks of a design, from the Nest block, in the order in which they go up; it opens to the south. */
    public static Map<BlockPos, BlockState> design(WyvernSpecies kind, NestSize size, int seed) {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        for (NestPlan.Cell cell : NestPlan.of(kind, size, seed, 0).cells) blocks.put(cell.pos(), cell.with(cell.best()));
        return blocks;
    }
    public static int button(WyvernSpecies kind, NestSize size) { return CHOICES + kind.ordinal() * 3 + size.ordinal(); }

    @Override public boolean clickMenuButton(Player player, int id) {
        NestBlockEntity nest = nest();
        if (nest == null) return false;
        if (id == GIVE_ALL) {
            nest.giveAll(player);
            return true;
        }
        if (id >= GIVE_SLOT && id < GIVE_SLOT + SLOTS) {
            ItemStack stack = player.getInventory().getItem(id - GIVE_SLOT);
            if (nest.takes(stack, player) <= 0) return false;
            stack.consume(nest.give(stack, player), player);
            player.getInventory().setChanged();
            return true;
        }
        int choice = id - CHOICES;
        return choice >= 0 && choice < WyvernSpecies.values().length * 3 && nest.choose(WyvernSpecies.values()[choice / 3], NestSize.of(choice % 3));
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) { return stillValid(ContainerLevelAccess.create(player.level(), pos), player, NestContent.NEST.get()); }
}
