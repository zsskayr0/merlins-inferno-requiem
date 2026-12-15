package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.network.HydePackPayload;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** An order given from the saddle reaches the owner's other Hydes nearby, which then keep to the ridden one. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HydePack {
    public static final int RANGE = 30;

    private HydePack() {}

    private static List<HydeEntity> others(ServerPlayer owner, HydeEntity leader) {
        return HydeFollow.loaded().stream().filter(mob -> mob != leader && mob.isAlive() && mob.level() == leader.level()
                && mob.owned() && owner.getUUID().equals(mob.getOwnerUUID())).toList();
    }

    public static void order(ServerPlayer owner, HydeEntity leader, HydeBehaviour.Order order) {
        leader.takeLead();
        for (HydeEntity mob : others(owner, leader)) {
            if (!mob.isVehicle() && mob.distanceTo(leader) <= RANGE) mob.packOrder(order, leader);
        }
        send(owner, leader);
    }

    @SubscribeEvent static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) return;
        for (ServerPlayer owner : event.getServer().getPlayerList().getPlayers()) {
            if (owner.getVehicle() instanceof HydeEntity leader && leader.owned() && leader.mayRide(owner))
                send(owner, leader);
        }
    }

    private static void send(ServerPlayer owner, HydeEntity leader) {
        var entries = others(owner, leader).stream()
                .filter(mob -> mob.inPack() || mob.followsOwner() || mob.distanceTo(leader) <= RANGE)
                .sorted(Comparator.comparingDouble(leader::distanceToSqr))
                .map(mob -> {
                    HydeEntity head = mob.packLeader();
                    return new HydePackPayload.Entry(mob.hasCustomName() ? mob.getCustomName().getString() : "",
                            mob.phenotype().ordinal(), mob.activeOrder().ordinal(),
                            (int)Math.ceil(mob.distanceTo(leader)), mob.inPack(),
                            head == null ? "" : head.getDisplayName().getString());
                })
                .toList();
        PacketDistributor.sendToPlayer(owner, new HydePackPayload(entries));
    }
}
