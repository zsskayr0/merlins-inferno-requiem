package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import dev.zsskayr.merlins_inferno.ecology.TerritoryRegistry;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import java.util.Comparator;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Opt-in overlay for one operator: territory rings (green occupied, yellow vacant, red abandoned), a column over each den's
 * resting spot, and the state of the closest wild Hyde on the action bar. Particles go to that player only.
 */
final class HydeEcologyDebug {
    private HydeEcologyDebug() {}

    static void draw(ServerLevel level, ServerPlayer player) {
        var registry = TerritoryRegistry.get(level);
        for (var t : registry.near(player.blockPosition(), 64, t -> t.species().equals(HydeEcology.SPECIES))) {
            var colour = HydeEcology.colour(t);
            int points = Math.max(24, t.radius() * 3);
            double y = t.anchor().getY() + .2;
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2 * i / points;
                level.sendParticles(player, colour, false, t.anchor().getX() + .5 + Math.cos(a) * t.radius(), y,
                        t.anchor().getZ() + .5 + Math.sin(a) * t.radius(), 1, 0, 0, 0, 0);
            }
            for (int k = 0; k < 4; k++) level.sendParticles(player, ParticleTypes.END_ROD, false, t.anchor().getX() + .5,
                    t.anchor().getY() + .5 + k * .6, t.anchor().getZ() + .5, 1, 0, 0, 0, 0);
            for (var r : t.residents()) {
                var p = net.minecraft.core.BlockPos.of(r.lastPos);
                level.sendParticles(player, ParticleTypes.SOUL_FIRE_FLAME, false, p.getX() + .5, p.getY() + 2.2, p.getZ() + .5, 1, 0, 0, 0, 0);
            }
        }
        level.getEntitiesOfClass(HydeEntity.class, player.getBoundingBox().inflate(32), h -> h.isAlive() && !h.owned()).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr)).ifPresent(h -> {
                    var target = h.getNavigation().getTargetPos();
                    if (target != null) level.sendParticles(player, ParticleTypes.HAPPY_VILLAGER, false, target.getX() + .5,
                            target.getY() + .5, target.getZ() + .5, 2, .1, .1, .1, 0);
                    player.displayClientMessage(Component.literal("Hyde " + h.getUUID().toString().substring(0, 8) + " "
                            + h.ecologyStatus()), true);
                });
    }
}
