package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePack;
import dev.zsskayr.merlins_inferno.network.HydePackPayload;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Hyde's pack (HydePack) for the Krandal: an order given from the saddle reaches the owner's other Krandals nearby,
 * which then keep to the ridden one. The same payload carries them to the same cards on the rider's screen; a Krandal's
 * coat is told from a Hyde's by {@link #COAT}.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class KrandalPack {
    /** Added to a variant's ordinal in the payload's coat, so the client knows the card is a Krandal's. */
    public static final int COAT = 100;
    /** How far round the ridden one its owner's others are looked for; an order carries {@link HydePack#RANGE}. */
    private static final double LISTED = 96;

    private KrandalPack() {}

    private static List<KrandalEntity> others(ServerPlayer owner, KrandalEntity leader) {
        return leader.level().getEntitiesOfClass(KrandalEntity.class, leader.getBoundingBox().inflate(LISTED),
                mob -> mob != leader && mob.isAlive() && mob.owned() && owner.getUUID().equals(mob.getOwnerUUID()));
    }

    public static void order(ServerPlayer owner, KrandalEntity leader, HydeBehaviour.Order order) {
        leader.behaviour().takeLead();
        for (KrandalEntity mob : others(owner, leader))
            if (!mob.isVehicle() && mob.distanceTo(leader) <= HydePack.RANGE) mob.behaviour().packCommand(order, leader);
        send(owner, leader);
    }

    @SubscribeEvent static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0) return;
        for (ServerPlayer owner : event.getServer().getPlayerList().getPlayers())
            if (owner.getVehicle() instanceof KrandalEntity leader && leader.getFirstPassenger() == owner && leader.owned()
                    && leader.mayRide(owner)) send(owner, leader);
    }

    private static void send(ServerPlayer owner, KrandalEntity leader) {
        var entries = others(owner, leader).stream()
                .filter(mob -> mob.behaviour().inPack() || mob.activeOrder() == HydeBehaviour.Order.FOLLOW
                        || mob.distanceTo(leader) <= HydePack.RANGE)
                .sorted(Comparator.comparingDouble(leader::distanceToSqr))
                .map(mob -> {
                    KrandalEntity head = mob.behaviour().packLeader();
                    return new HydePackPayload.Entry(mob.hasCustomName() ? mob.getCustomName().getString() : "",
                            COAT + mob.variant().ordinal(), mob.activeOrder().ordinal(), (int) Math.ceil(mob.distanceTo(leader)),
                            mob.behaviour().inPack(), head == null ? "" : head.getDisplayName().getString());
                })
                .toList();
        PacketDistributor.sendToPlayer(owner, new HydePackPayload(entries));
    }
}
