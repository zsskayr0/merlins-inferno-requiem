package dev.zsskayr.merlins_inferno.item;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Looks into the blood of one mount, anybody's or nobody's, and is spent by it: whoever used it may open that one's page from then on. See
 * {@link dev.zsskayr.merlins_inferno.event.MountLookHandler} for the click.
 */
public final class CollectorsLensItem extends Item {
    public CollectorsLensItem(Properties properties) { super(properties); }

    /** Opens the page of that one; the lens is kept when its blood could be read without. */
    public static void look(ServerPlayer player, CreatureMount mount, ItemStack lens) {
        if (player.isSpectator() || !mount.isAlive() || player.containerMenu != player.inventoryMenu) return;
        if (mount.company.reader(player) == null && mount.company.reads(player)) {
            lens.consume(1, player);
            player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.LENS_LOOK.get(), SoundSource.PLAYERS, .5F, 1);
        }
        CreatureProfileMenu.look(player, mount);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.DARK_GRAY));
    }
}
