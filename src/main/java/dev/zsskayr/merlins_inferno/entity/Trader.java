package dev.zsskayr.merlins_inferno.entity;

import dev.zsskayr.merlins_inferno.menu.TraderMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.Merchant;

/** One of the mod's own creatures that trades, on the mod's own screen: the Druid and the Sacred Priest. */
public interface Trader extends Merchant {
    /** How long the hand is held out on a trade, in ticks; another trade meanwhile does not start it anew. */
    int GIVE_TICKS = 38;

    int tradeLevel();
    int topLevel();
    /** Told under its name: how far it is to its next offers, from its level and {@link #getVillagerXp()}. */
    Component progress(int level, int count);

    /** Server: opens the trades for a player, who holds them until the screen is closed. */
    static void open(Trader trader, Player customer) {
        if (!(customer instanceof ServerPlayer player)) return;
        Entity self = (Entity) trader;
        trader.setTradingPlayer(player);
        var opened = player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new TraderMenu(id, inventory, trader), self.getDisplayName()),
                buf -> buf.writeVarInt(self.getId()));
        if (opened.isPresent() && player.containerMenu instanceof TraderMenu menu) menu.tell();
        else trader.setTradingPlayer(null);
    }
}
