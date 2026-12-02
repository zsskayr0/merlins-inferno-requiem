package dev.zsskayr.merlins_inferno.blockentity;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import dev.zsskayr.merlins_inferno.block.HellForgeControllerBlock;
import dev.zsskayr.merlins_inferno.block.HellForgeVaultBlock;
import dev.zsskayr.merlins_inferno.multiblock.HellForgeIndex;
import dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure;

/**
 * What a hopper or pipe sees when it touches a {@link HellForgeVaultBlock}: independent channels
 * mapped onto the forge's Controller, filtered by its channel mask and mode - input and fuel only
 * accept, output only gives out (a fuel vault also gives back the empty bucket). Does nothing
 * while the structure is not formed.
 * <p>
 * The handler never keeps the Controller or the mode: every call looks both up again. Pipe mods and
 * cable managers cache capabilities, so anything captured at lookup time could go stale. The lookup
 * is one entry in {@link HellForgeIndex}, so calling it on every slot read costs nothing; the forge
 * also invalidates its Vaults' capabilities when it forms or unforms.
 */
public final class HellForgeVaultHandler implements IItemHandler {
    /** How many items one automatic transfer moves at most. */
    private static final int AUTO_AMOUNT = 8;
    /** How much lava (mB) one automatic transfer pulls from an adjacent tank at most. */
    private static final int AUTO_FLUID_MB = 250;

    private final Level level;
    private final BlockPos vaultPos;

    private HellForgeVaultHandler(Level level, BlockPos vaultPos) {
        this.level = level;
        this.vaultPos = vaultPos.immutable();
    }

    /** Capability provider: always hands out a handler; it simply refuses everything while not formed. */
    public static IItemHandler of(Level level, BlockPos vaultPos) {
        return new HellForgeVaultHandler(level, vaultPos);
    }

    @Nullable
    private HellForgeBlockEntity forge() {
        return findForge(this.level, this.vaultPos);
    }

    /** The formed Controller the vault at {@code vaultPos} currently belongs to, or {@code null}. */
    @Nullable
    public static HellForgeBlockEntity findForge(Level level, BlockPos vaultPos) {
        HellForgeBlockEntity forge = findForgeAround(level, vaultPos);
        return forge != null && forge.isFormed() && forge.vaultFace(vaultPos) >= 0 ? forge : null;
    }

    /**
     * The forge that has this block anywhere in its shell or interior, or null. On the server that is one lookup in
     * {@link HellForgeIndex} (only formed forges are there); the client, which has no index, searches the blocks around.
     */
    @Nullable
    public static HellForgeBlockEntity findForgeAround(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            return HellForgeIndex.controllerFor(level, pos);
        }
        return searchAround(level, pos);
    }

    /** Looks for a Controller among the Cores whose box could hold the block: up to ~1,700 block reads, so never per pipe call. */
    @Nullable
    private static HellForgeBlockEntity searchAround(Level level, BlockPos pos) {
        for (HellForgeStructure.Core core : HellForgeStructure.coresAround(level, pos)) {
            for (Direction toController : Direction.Plane.HORIZONTAL) {
                BlockPos controllerPos = core.layout().controllerPos(core.pos(), toController);
                if (!level.hasChunkAt(controllerPos)) {
                    continue;
                }
                BlockState controller = level.getBlockState(controllerPos);
                if (controller.getBlock() instanceof HellForgeControllerBlock
                        && controller.getValue(HellForgeControllerBlock.FACING) == toController
                        && level.getBlockEntity(controllerPos) instanceof HellForgeBlockEntity forge) {
                    return forge;
                }
            }
        }
        return null;
    }

    @Nullable
    private HellForgeVaultBlock.Mode mode() {
        BlockState state = this.level.getBlockState(this.vaultPos);
        return state.getBlock() instanceof HellForgeVaultBlock ? state.getValue(HellForgeVaultBlock.MODE) : null;
    }

    private int slotFor(HellForgeBlockEntity forge, HellForgeVaultBlock.Mode mode, int index) {
        if (index < 0) return -1;
        if (mode == HellForgeVaultBlock.Mode.REDSTONE) return -1;
        if (mode == HellForgeVaultBlock.Mode.FUEL)
            return index == 0 ? HellForgeBlockEntity.FUEL_SLOT : index == 1 ? HellForgeBlockEntity.BUCKET_SLOT : -1;
        if (mode == HellForgeVaultBlock.Mode.BOTH) {
            // 0-8 take input, 9-17 give the results, 18 and 19 the dross and scrap.
            if (index >= 18) return index == 18 ? HellForgeBlockEntity.DROSS_SLOT : index == 19 ? HellForgeBlockEntity.SCRAP_SLOT : -1;
            int lane = index % 9;
            if ((forge.vaultMask(vaultPos) & (1 << lane)) == 0) return -1;
            if (index < 9) return lane >= forge.getProcessingSlots() ? -1 : HellForgeBlockEntity.inputSlot(lane);
            return HellForgeBlockEntity.outputSlot(lane);
        }
        if (mode == HellForgeVaultBlock.Mode.OUTPUT && index >= 9)
            return index == 9 ? HellForgeBlockEntity.DROSS_SLOT : index == 10 ? HellForgeBlockEntity.SCRAP_SLOT : -1;
        if (index >= 9 || (forge.vaultMask(vaultPos) & (1 << index)) == 0) return -1;
        if (mode == HellForgeVaultBlock.Mode.INPUT && index >= forge.getProcessingSlots()) return -1;
        return mode == HellForgeVaultBlock.Mode.INPUT ? HellForgeBlockEntity.inputSlot(index) : HellForgeBlockEntity.outputSlot(index);
    }

    /**
     * One automatic transfer for an {@link HellForgeVaultBlock#AUTO} vault: in output mode the
     * forge's result goes into the first adjacent inventory that takes it; in input/fuel mode the
     * first adjacent inventory with something the forge accepts is drained into it. The other
     * Hell Forge vaults are never treated as an adjacent inventory.
     */
    public static void autoTransfer(ServerLevel level, BlockPos vaultPos, BlockState vaultState) {
        IItemHandler own = of(level, vaultPos);
        int scale = vaultState.getBlock() instanceof HellForgeVaultBlock vault ? vault.transferScale() : 1;
        int amount = AUTO_AMOUNT * scale;
        HellForgeVaultBlock.Mode mode = vaultState.getValue(HellForgeVaultBlock.MODE);
        boolean both = mode == HellForgeVaultBlock.Mode.BOTH;
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = vaultPos.relative(dir);
            if (level.getBlockState(neighborPos).getBlock() instanceof HellForgeVaultBlock) {
                continue;
            }
            IItemHandler neighbor = level.getCapability(Capabilities.ItemHandler.BLOCK, neighborPos, dir.getOpposite());
            if (neighbor != null) {
                // A fuel vault first hands the empty bucket back out, then takes the next fuel in.
                boolean moved = both ? (move(own, neighbor, amount) || move(neighbor, own, amount))
                        : mode == HellForgeVaultBlock.Mode.OUTPUT ? move(own, neighbor, amount)
                        : (mode == HellForgeVaultBlock.Mode.FUEL && move(own, neighbor, amount)) || move(neighbor, own, amount);
                if (moved) {
                    return;
                }
            }
            if (mode == HellForgeVaultBlock.Mode.FUEL) {
                IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, dir.getOpposite());
                if (tank != null && FluidUtil.tryFluidTransfer(HellForgeVaultFluidHandler.of(level, vaultPos), tank, AUTO_FLUID_MB * scale, true).getAmount() > 0) {
                    return;
                }
            }
        }
    }

    /** Moves up to {@code amount} items from the first slot of {@code from} that {@code to} accepts. */
    private static boolean move(IItemHandler from, IItemHandler to, int amount) {
        for (int slot = 0; slot < from.getSlots(); slot++) {
            ItemStack offered = from.extractItem(slot, amount, true);
            if (offered.isEmpty()) {
                continue;
            }
            ItemStack leftover = insertDistributed(to, offered, true);
            int moved = offered.getCount() - leftover.getCount();
            if (moved <= 0) {
                continue;
            }
            ItemStack taken = from.extractItem(slot, moved, false);
            if (!taken.isEmpty()) {
                insertDistributed(to, taken, false);
                return true;
            }
        }
        return false;
    }

    private static ItemStack insertDistributed(IItemHandler to, ItemStack offered, boolean simulate) {
        if (!(to instanceof HellForgeVaultHandler vault) || (vault.mode() != HellForgeVaultBlock.Mode.INPUT && vault.mode() != HellForgeVaultBlock.Mode.BOTH)
                || vault.forge() == null || !vault.forge().autoSortEnabled())
            return ItemHandlerHelper.insertItem(to, offered, simulate);
        int[] counts = new int[9];
        for (int lane = 0; lane < 9; lane++) counts[lane] = to.getStackInSlot(lane).getCount();
        ItemStack remaining = offered.copy();
        while (!remaining.isEmpty()) {
            int selected = -1;
            ItemStack one = remaining.copyWithCount(1);
            for (int lane = 0; lane < 9; lane++) {
                if (counts[lane] < one.getMaxStackSize() && (selected < 0 || counts[lane] < counts[selected])
                        && to.insertItem(lane, one, true).isEmpty()) selected = lane;
            }
            if (selected < 0) break;
            if (!simulate && !to.insertItem(selected, one, false).isEmpty()) break;
            counts[selected]++;
            remaining.shrink(1);
        }
        return remaining;
    }

    @Override
    public int getSlots() {
        return 20;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        HellForgeBlockEntity forge = this.forge();
        HellForgeVaultBlock.Mode mode = this.mode();
        if (forge == null || mode == null) return ItemStack.EMPTY;
        int slot = slotFor(forge, mode, index);
        return slot < 0 ? ItemStack.EMPTY : forge.getItem(slot);
    }

    @Override
    public ItemStack insertItem(int index, ItemStack stack, boolean simulate) {
        HellForgeBlockEntity forge = this.forge();
        HellForgeVaultBlock.Mode mode = this.mode();
        if (forge == null || mode == null || mode == HellForgeVaultBlock.Mode.OUTPUT || stack.isEmpty()
                || (mode == HellForgeVaultBlock.Mode.BOTH && index >= 9)) {
            return stack;
        }
        // A coolant pushed into an input vault is thrown straight in (one at a time, like a hopper's pace).
        if (index == 0 && (mode == HellForgeVaultBlock.Mode.INPUT || mode == HellForgeVaultBlock.Mode.BOTH)
                && dev.zsskayr.merlins_inferno.forge.ForgeThermalData.chill(this.level, stack) > 0 && !stack.hasCraftingRemainingItem()) {
            if (!simulate) forge.quench(dev.zsskayr.merlins_inferno.forge.ForgeThermalData.chill(this.level, stack), 1);
            return stack.copyWithCount(stack.getCount() - 1);
        }
        int slot = slotFor(forge, mode, index);
        // A Blighted forge takes dross through its input vaults too, into the dross slot it burns from.
        if (index == 0 && mode != HellForgeVaultBlock.Mode.FUEL && mode != HellForgeVaultBlock.Mode.REDSTONE && forge.canPlaceItem(HellForgeBlockEntity.DROSS_SLOT, stack)) {
            slot = HellForgeBlockEntity.DROSS_SLOT;
        }
        if (slot < 0 || !forge.canPlaceItem(slot, stack)) {
            return stack;
        }
        ItemStack existing = forge.getItem(slot);
        int limit = Math.min(forge.getMaxStackSize(), stack.getMaxStackSize());
        if (existing.isEmpty()) {
            int moved = Math.min(limit, stack.getCount());
            if (!simulate) {
                forge.setItem(slot, stack.copyWithCount(moved));
            }
            return moved == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
        }
        if (!ItemStack.isSameItemSameComponents(existing, stack)) {
            return stack;
        }
        int moved = Math.min(limit - existing.getCount(), stack.getCount());
        if (moved <= 0) {
            return stack;
        }
        if (!simulate) {
            existing.grow(moved);
            forge.setChanged();
        }
        return moved == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public ItemStack extractItem(int index, int amount, boolean simulate) {
        HellForgeBlockEntity forge = this.forge();
        HellForgeVaultBlock.Mode mode = this.mode();
        if (forge == null || mode == null || mode == HellForgeVaultBlock.Mode.INPUT || amount <= 0
                || (mode == HellForgeVaultBlock.Mode.BOTH && index < 9)) {
            return ItemStack.EMPTY;
        }
        int slot = slotFor(forge, mode, index);
        if (slot < 0) return ItemStack.EMPTY;
        ItemStack existing = forge.getItem(slot);
        // Output vaults give out the result; fuel vaults only give back the empty bucket a lava bucket leaves.
        if (existing.isEmpty() || (mode == HellForgeVaultBlock.Mode.FUEL && !existing.is(Items.BUCKET))) {
            return ItemStack.EMPTY;
        }
        int taken = Math.min(amount, existing.getCount());
        ItemStack result = existing.copyWithCount(taken);
        if (!simulate) {
            forge.removeItem(slot, taken);
        }
        return result;
    }

    @Override
    public int getSlotLimit(int index) {
        return 64;
    }

    @Override
    public boolean isItemValid(int index, ItemStack stack) {
        HellForgeBlockEntity forge = this.forge();
        HellForgeVaultBlock.Mode mode = this.mode();
        if (forge == null || mode == null || mode == HellForgeVaultBlock.Mode.OUTPUT) return false;
        int slot = slotFor(forge, mode, index);
        return slot >= 0 && forge.canPlaceItem(slot, stack);
    }
}
