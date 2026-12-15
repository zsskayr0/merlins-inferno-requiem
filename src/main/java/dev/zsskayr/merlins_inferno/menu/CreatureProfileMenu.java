package dev.zsskayr.merlins_inferno.menu;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeEffort.Build;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeResolve.Temper;
import dev.zsskayr.merlins_inferno.registry.ModMenuTypes;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;

public final class CreatureProfileMenu extends AbstractContainerMenu {
    public static final int ARMOR_SLOT = 0;
    public static final int SADDLE_SLOT = 1;
    private static final int INVENTORY_START = 2;
    private static final int HOTBAR_START = INVENTORY_START + 27;

    public final HydeEntity creature;
    public final Temper temper;
    public final Build build;
    private final DataSlot youth;
    private final DataSlot shared = DataSlot.standalone(), required = DataSlot.standalone();
    public String bondProgress() { return shared.get()+" / "+required.get()+" shared experiences"; }
    private final DataSlot female = DataSlot.standalone();
    public String sex() { return female.get()==1 ? "Female" : "Male"; }

    public CreatureProfileMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, resolve(inv, buf), buf.readEnum(Temper.class), buf.readEnum(Build.class));
    }

    private static HydeEntity resolve(Inventory inv, RegistryFriendlyByteBuf buf) {
        var entity = inv.player.level().getEntity(buf.readVarInt());
        var uuid = buf.readUUID();
        return entity instanceof HydeEntity h && uuid.equals(h.getUUID()) ? h : null;
    }

    public CreatureProfileMenu(int id, Inventory inv, HydeEntity h) {
        this(id, inv, h, h.temperament(), h.physique());
    }

    private CreatureProfileMenu(int id, Inventory inv, HydeEntity h, Temper temper, Build build) {
        super(ModMenuTypes.PROFILE.get(), id);
        creature = h;
        this.temper = temper;
        this.build = build;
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
        addSlot(new Slot(body,0,198,39) {
            @Override public int getMaxStackSize() { return 1; }
            @Override public boolean mayPlace(ItemStack stack) {
                return creature != null && youthSeconds() == 0 && creature.isBodyArmorItem(stack);
            }
            @Override public boolean mayPickup(Player player) {
                return !hasItem() || player.getInventory().contains(new ItemStack(Items.SHEARS));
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
        addSlot(new Slot(saddle, 0, 169, 39) {
            @Override public int getMaxStackSize() { return 1; }
            @Override public boolean mayPlace(ItemStack stack) {
                return creature != null && youthSeconds() == 0 && stack.is(ModItems.HYDE_SADDLE.get());
            }
        });
        for (int row=0; row<4; row++) for (int col=0; col<9; col++)
            addSlot(new Slot(inv, (row==3?0:row+1)*9+col, 39+col*20, 180+row*20+(row==3?6:0)));
        youth = addDataSlot(DataSlot.standalone());
        addDataSlot(female);
        addDataSlot(shared);
        addDataSlot(required);
        if (h != null && !h.level().isClientSide) {
            female.set(h.kin().sex(h.getUUID()) == dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex.FEMALE ? 1 : 0);
            youth.set(h.youthSeconds());
        }
    }

    public int youthSeconds() { return youth.get(); }

    @Override public void broadcastChanges() {
        if (creature != null && !creature.level().isClientSide) {
            youth.set(creature.youthSeconds());
            shared.set(creature.sharedExperiences());
            required.set(creature.requiredExperiences());
        }
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return creature != null && !creature.isRemoved() && player.level() == creature.level()
                && creature.isAlive() && creature.mayRide(player) && !creature.isVehicle()
                && player.canInteractWithEntity(creature,0) && player.hasLineOfSight(creature);
    }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (stillValid(player)) super.clicked(slot,button,type,player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot source = slots.get(index);
        if (!source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = source.getItem(), original = stack.copy();
        if (index < INVENTORY_START) {
            if (!moveItemStackTo(stack, INVENTORY_START, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            Slot equipment = getSlot(stack.is(ModItems.HYDE_SADDLE.get()) ? SADDLE_SLOT : ARMOR_SLOT);
            if (!equipment.hasItem() && equipment.mayPlace(stack)) {
                equipment.setByPlayer(stack.split(1));
            } else if (!(index < HOTBAR_START ? moveItemStackTo(stack, HOTBAR_START, slots.size(), false)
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
