package dev.zsskayr.merlins_inferno.menu;

import dev.zsskayr.merlins_inferno.entity.creature.BondHistory;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage;
import dev.zsskayr.merlins_inferno.entity.creature.ties.TiesPage;
import dev.zsskayr.merlins_inferno.network.BondLinePayload;
import dev.zsskayr.merlins_inferno.network.LineagePagePayload;
import dev.zsskayr.merlins_inferno.network.TiesPagePayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import dev.zsskayr.merlins_inferno.registry.ModMenuTypes;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;

public final class CreatureProfileMenu extends AbstractContainerMenu {
    public static final int ARMOR_SLOT = 0;
    public static final int SADDLE_SLOT = 1;
    private static final int INVENTORY_START = 2;
    private static final int HOTBAR_START = INVENTORY_START + 27;
    /** Where the slots of its own load begin, for one that has any: rows of nine, as many as its kind will ever have. */
    public static final int PACK_START = HOTBAR_START + 9;
    /** What the right-hand sheet shows over the player's inventory; nothing while the sheet is still changing size. */
    public static final int GEAR = 0, PACK = 1, NOTHING = -1;
    private int shown = GEAR;
    public int shown() { return shown; }
    /** Client: what is on the sheet. The server is told by {@link #clickMenuButton}. */
    public void show(int what) { shown = what; }
    /** Three rows lie where the gear did; the sheet is made taller, upwards, for each one more. */
    public static int loadTop(int rows) { return 37 - 18 * Math.max(0, rows - 3); }
    /** Turned to its load, or on the way to it, and it has one. */
    private boolean loading() { return shown != GEAR && creature != null && creature.opensLoad(); }
    public int packRows() { return Math.max(0, slots.size() - PACK_START) / 9; }

    public final CreatureMount creature;
    private final DataSlot youth, armorYouth;
    private final DataSlot bond = DataSlot.standalone();
    /** From this stage of the bond to the next, in hundredths. */
    public int bondProgress() { return bond.get(); }
    /** What it is to its owner's others; null on the client until it has come. The server sends it once it is open, and when it changes. */
    private TiesPage ties;
    private int looks;
    private final Player viewer;
    public TiesPage ties() { return ties; }
    public void ties(TiesPage page) { ties = page; }
    /** Where it comes from; as with the ties. */
    private LineagePage lineage;
    public LineagePage lineage() { return lineage; }
    public void lineage(LineagePage page) { lineage = page; }
    /** How its bond has gone; as with the ties, and null too for one that has no owner about. */
    private BondLinePayload.Line bondLine;
    public BondLinePayload.Line bondLine() { return bondLine; }
    public void bondLine(BondLinePayload.Line line) { bondLine = line; }
    private final DataSlot female = DataSlot.standalone();
    public String sex() { return female.get()==1 ? "Female" : "Male"; }

    /** Open to one it does not belong to, who may look and no more: there are no slots, and nothing of it can be changed. */
    public final boolean guest;

    public CreatureProfileMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, resolve(inv, buf), buf.isReadable() && buf.readBoolean());
    }

    /** Whether somebody it does not belong to may have its page open: they have to be able to read its blood. Server only. */
    private static boolean mayLook(Player player, CreatureMount mount) {
        return player.isAlive() && !player.isSpectator() && mount.isAlive() && !mount.isRemoved() && mount.company.reader(player) != null;
    }
    /** Opens the page of one that is wild or somebody else's, only to be looked at; its own owner gets the whole of it. False if it may not be. */
    public static boolean look(ServerPlayer player, CreatureMount mount) {
        if (player.containerMenu != player.inventoryMenu) return false;
        if (mount.mayRide(player)) {
            mount.openProfile(player);
            return true;
        }
        if (!mayLook(player, mount)) return false;
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new CreatureProfileMenu(id, inv, mount, true), mount.getDisplayName()), buf -> {
            buf.writeVarInt(mount.getId());
            buf.writeUUID(mount.getUUID());
            buf.writeBoolean(true);
        });
        return true;
    }

    private static CreatureMount resolve(Inventory inv, RegistryFriendlyByteBuf buf) {
        var entity = inv.player.level().getEntity(buf.readVarInt());
        var uuid = buf.readUUID();
        return entity instanceof CreatureMount h && uuid.equals(h.getUUID()) ? h : null;
    }

    /**
     * Slot places are measured from the corner of the screen's right-hand sheet. Personality and traits are read from the
     * creature itself, which syncs them.
     */
    public CreatureProfileMenu(int id, Inventory inv, CreatureMount h) { this(id, inv, h, false); }
    CreatureProfileMenu(int id, Inventory inv, CreatureMount h, boolean guest) {
        super(ModMenuTypes.PROFILE.get(), id);
        this.guest = guest;
        creature = h;
        viewer = inv.player;
        if (!guest) slots(inv, h);
        youth = addDataSlot(DataSlot.standalone());
        armorYouth = addDataSlot(DataSlot.standalone());
        addDataSlot(female);
        addDataSlot(bond);
        if (h != null && !h.level().isClientSide) {
            female.set(h.female() ? 1 : 0);
            youth.set(h.youthSeconds());
            armorYouth.set(h.armorYouthSeconds());
        }
    }
    private void slots(Inventory inv, CreatureMount h) {
        // The client gets vanilla slot sync. The server works directly against BODY.
        SimpleContainer body = h == null || h.level().isClientSide ? new SimpleContainer(1) : new SimpleContainer(1) {
            @Override public ItemStack getItem(int index) { return h.getBodyArmorItem(); }
            @Override public void setItem(int index, ItemStack stack) { h.setBodyArmorItem(stack); }
            @Override public ItemStack removeItem(int index, int count) {
                if (count < 1) return ItemStack.EMPTY;
                ItemStack result = h.getBodyArmorItem();
                h.setBodyArmorItem(ItemStack.EMPTY);
                return result;
            }
        };
        addSlot(new Slot(body,0,16,68) {
            @Override public int getMaxStackSize() { return 1; }
            @Override public boolean isActive() { return shown == GEAR; }
            @Override public boolean mayPlace(ItemStack stack) {
                return creature != null && armorYouthSeconds() == 0 && creature.isBodyArmorItem(stack);
            }
        });
        SimpleContainer saddle = h == null || h.level().isClientSide ? new SimpleContainer(1) : new SimpleContainer(1) {
            @Override public ItemStack getItem(int index) { return h.getSaddleItem(); }
            @Override public void setItem(int index, ItemStack stack) { h.setSaddleItem(stack); }
            @Override public ItemStack removeItem(int index, int count) {
                if (count < 1) return ItemStack.EMPTY;
                return removeItemNoUpdate(index);
            }
            @Override public ItemStack removeItemNoUpdate(int index) {
                ItemStack result = h.getSaddleItem();
                h.setSaddleItem(ItemStack.EMPTY);
                return result;
            }
            @Override public boolean isEmpty() { return !h.hasSaddle(); }
        };
        addSlot(new Slot(saddle, 0, 16, 38) {
            @Override public int getMaxStackSize() { return 1; }
            @Override public boolean isActive() { return shown == GEAR; }
            @Override public boolean mayPlace(ItemStack stack) {
                return creature != null && youthSeconds() == 0 && creature.isSaddleItem(stack);
            }
        });
        for (int row=0; row<4; row++) for (int col=0; col<9; col++)
            addSlot(new Slot(inv, (row==3?0:row+1)*9+col, 8+col*18, 112+row*18+(row==3?6:0)));
        int rows = h == null ? 0 : h.mostLoadRows(), top = loadTop(rows);
        Container load = rows == 0 || h.level().isClientSide ? new SimpleContainer(rows * 9) : h.loadContainer();
        for (int row = 0; row < rows; row++) for (int col = 0; col < 9; col++) {
            int at = row;
            addSlot(new Slot(load, row * 9 + col, 8 + col * 18, top + row * 18) {
                @Override public boolean isActive() { return shown == PACK && at < h.loadRows(); }
                @Override public boolean mayPlace(ItemStack stack) { return loading() && at < h.loadRows(); }
                @Override public boolean mayPickup(Player player) { return loading() && at < h.loadRows(); }
            });
        }
    }

    public int youthSeconds() { return youth.get(); }
    public int armorYouthSeconds() { return armorYouth.get(); }

    @Override public void broadcastChanges() {
        if (creature != null && !creature.level().isClientSide) {
            youth.set(creature.youthSeconds());
            armorYouth.set(creature.armorYouthSeconds());
            bond.set(creature.bondProgress());
            if (looks++ % 20 == 0 && viewer instanceof ServerPlayer player && (guest || creature.getOwnerUUID() != null)) {
                LineagePage from = LineagePage.of(creature, creature.company.reader(player));
                if (!from.equals(lineage)) PacketDistributor.sendToPlayer(player, new LineagePagePayload(containerId, lineage = from));
                if (guest) {
                    super.broadcastChanges();
                    return;
                }
                TiesPage now = TiesPage.of(creature);
                if (!now.equals(ties)) PacketDistributor.sendToPlayer(player, new TiesPagePayload(containerId, ties = now));
                BondHistory all = BondHistory.of(creature);
                BondLinePayload.Line line = all == null ? null : BondLinePayload.Line.of(all);
                if (line != null && !line.equals(bondLine)) PacketDistributor.sendToPlayer(player, new BondLinePayload(containerId, bondLine = line));
            }
        }
        super.broadcastChanges();
    }

    /** How far one that is only looked at may go before its page closes, in blocks past the reach of a hand. */
    private static final double LOOK = 12;
    @Override public boolean stillValid(Player player) {
        if (guest) return creature != null && !creature.isRemoved() && creature.isAlive() && player.isAlive() && player.level() == creature.level()
                && player.canInteractWithEntity(creature, LOOK) && (creature.level().isClientSide || mayLook(player, creature));
        return creature != null && !creature.isRemoved() && player.level() == creature.level()
                && creature.isAlive() && creature.mayRide(player) && (player.getVehicle() == creature
                || !creature.ridden() && player.canInteractWithEntity(creature,0) && player.hasLineOfSight(creature));
    }

    /** The sheet was turned to its gear or to its load: where a shift-click sends things goes by that. */
    @Override public boolean clickMenuButton(Player player, int id) {
        if (guest || !stillValid(player) || id != GEAR && (id != PACK || packRows() == 0 || !creature.opensLoad())) return false;
        shown = id;
        return true;
    }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (guest || !stillValid(player)) return;
        if (slot == ARMOR_SLOT && button == 1 && type == ClickType.PICKUP && getCarried().isEmpty() && creature.opensLoad()) {
            // once this click is over: the other menu takes the place of this one
            if (player.getServer() != null) player.getServer().execute(() -> { if (player.containerMenu == this) creature.openLoad(player); });
            return;
        }
        super.clicked(slot,button,type,player);
    }

    /** A double click gathers from what is seen, and never the chest off its back. */
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.index >= INVENTORY_START && (slot.index < PACK_START || loading());
    }
    /** A client that has lost sight of the creature has none of its load's slots; it closes at its next tick. */
    @Override public void initializeContents(int state, java.util.List<ItemStack> items, ItemStack carried) {
        super.initializeContents(state, items.subList(0, Math.min(items.size(), slots.size())), carried);
    }
    @Override public void setItem(int slot, int state, ItemStack stack) {
        if (slot < slots.size()) super.setItem(slot, state, stack);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (guest || !stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot source = slots.get(index);
        if (!source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = source.getItem(), original = stack.copy();
        if (index < INVENTORY_START || index >= PACK_START) {
            if (!moveItemStackTo(stack, INVENTORY_START, PACK_START, true)) return ItemStack.EMPTY;
        } else if (loading()) {
            if (!moveItemStackTo(stack, PACK_START, PACK_START + creature.loadRows() * 9, false)) return ItemStack.EMPTY;
        } else {
            // A second saddle goes to the other place, on a mount that has a use for one there.
            Slot equipment = getSlot(creature.isSaddleItem(stack) && !getSlot(SADDLE_SLOT).hasItem() ? SADDLE_SLOT : ARMOR_SLOT);
            if (!equipment.hasItem() && equipment.mayPlace(stack)) {
                equipment.setByPlayer(stack.split(1));
            } else if (!(index < HOTBAR_START ? moveItemStackTo(stack, HOTBAR_START, PACK_START, false)
                    : moveItemStackTo(stack, INVENTORY_START, HOTBAR_START, false))) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY);
        else source.setChanged();
        source.onTake(player,stack);
        return original;
    }
}
