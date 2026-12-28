package dev.zsskayr.merlins_inferno.menu;

import dev.zsskayr.merlins_inferno.nest.EggPage;
import dev.zsskayr.merlins_inferno.nest.NestContent;
import dev.zsskayr.merlins_inferno.nest.WyvernEggBlockEntity;
import dev.zsskayr.merlins_inferno.network.EggPagePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** A look at an egg in a Nest. It has no slots; what it tells is sent again whenever it changes, and it is over once the egg hatches or is gone. */
public class EggMenu extends AbstractContainerMenu {
    /** How much further than their arm one may stand. */
    private static final double SPARE = 4;
    public final BlockPos pos;
    private final Player player;
    private EggPage page;

    public EggMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) { this(id, inventory, data.readBlockPos(), EggPage.CODEC.decode(data)); }
    private EggMenu(int id, Inventory inventory, BlockPos pos, EggPage page) {
        super(NestContent.EGG_MENU.get(), id);
        player = inventory.player;
        this.pos = pos;
        this.page = page;
    }
    public static void open(ServerPlayer player, WyvernEggBlockEntity egg) {
        EggPage page = egg.page(player);
        BlockPos pos = egg.getBlockPos();
        player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> new EggMenu(id, inventory, pos, page), egg.getBlockState().getBlock().getName()), to -> {
            to.writeBlockPos(pos);
            EggPage.CODEC.encode(to, page);
        });
    }

    public EggPage page() { return page; }
    public void page(EggPage told) { page = told; }
    public WyvernEggBlockEntity egg() { return player.level().getBlockEntity(pos) instanceof WyvernEggBlockEntity egg ? egg : null; }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (!(player instanceof ServerPlayer to) || to.tickCount % 10 != 0 || egg() == null) return;
        EggPage now = egg().page(to);
        if (!now.equals(page)) PacketDistributor.sendToPlayer(to, new EggPagePayload(containerId, page = now));
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) {
        WyvernEggBlockEntity egg = egg();
        return egg != null && !egg.hatches() && player.canInteractWithBlock(pos, SPARE);
    }
}
