package dev.zsskayr.merlins_inferno.event;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import dev.zsskayr.merlins_inferno.covenant.Covenants;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;

/** The Covenant in combat: more damage dealt to the other routes, less taken from one's own (see {@link Covenants}). */
public class CovenantCombatHandler {
    @SubscribeEvent
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker == null || attacker == event.getEntity()) return;
        // The Smite echoes blows that already carried the Covenant, both ways: it is not counted twice.
        if (dev.zsskayr.merlins_inferno.mark.prophet.ProphetMark.isSmite(event.getSource())) return;
        float amount = event.getAmount();

        if (attacker instanceof Player player) {
            Route sworn = Covenants.get(player);
            Route target = Covenants.routeOf(event.getEntity());
            if (sworn != null && target != null && target != sworn) amount *= 1 + Covenants.strength(player);
        }
        if (event.getEntity() instanceof Player victim) {
            Route sworn = Covenants.get(victim);
            if (sworn != null && Covenants.routeOf(attacker) == sworn) amount *= 1 - Covenants.strength(victim);
        }
        event.setAmount(amount);
    }
}
