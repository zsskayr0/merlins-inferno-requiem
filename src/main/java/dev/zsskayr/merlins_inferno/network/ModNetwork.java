package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Every network payload this mod sends. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class ModNetwork {
    private static final String PROTOCOL = "1";
    private ModNetwork() {}
    @SubscribeEvent static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(PROTOCOL).playToServer(ProfileRequest.TYPE, ProfileRequest.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) payload.handle(player);
                }));
        event.registrar(PROTOCOL).playToServer(HydeOrderPayload.TYPE, HydeOrderPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    var player = context.player();
                    if (player.level().getEntity(payload.entityId()) instanceof dev.zsskayr.merlins_inferno.entity.creature.CreatureMount hyde)
                        hyde.receiveOrder(player, payload.choice());
                }));
        event.registrar(PROTOCOL).playToServer(HydeFeedPayload.TYPE, HydeFeedPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    var player = context.player();
                    if (player.level().getEntity(payload.entityId()) instanceof dev.zsskayr.merlins_inferno.entity.creature.CreatureMount hyde)
                        hyde.feedFromCursor(player);
                }));
        event.registrar(PROTOCOL).playToClient(WyvernCharmPayload.TYPE, WyvernCharmPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.zsskayr.merlins_inferno.client.wyvern.WyvernCharms.seen(payload)));
        event.registrar(PROTOCOL).playToServer(WyvernEscapePayload.TYPE, WyvernEscapePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player().level().getEntity(payload.entityId()) instanceof dev.zsskayr.merlins_inferno.entity.creature.CreatureMount mount)
                        mount.requestEscape(context.player(), payload.allow());
                }));
        event.registrar(PROTOCOL).playToServer(HydeHuntingPayload.TYPE, HydeHuntingPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    var player = context.player();
                    if (player.level().getEntity(payload.entityId()) instanceof dev.zsskayr.merlins_inferno.entity.creature.CreatureMount hyde)
                        hyde.requestHunting(player, payload.allow());
                }));
        event.registrar(PROTOCOL).playToServer(BeastEditPayload.TYPE, BeastEditPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) payload.handle(player);
                }));
        event.registrar(PROTOCOL).playToClient(BeastSheetPayload.TYPE, BeastSheetPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> BeastSheetPayload.reader.accept(payload)));
        event.registrar(PROTOCOL).playToServer(WyvernTripPayload.TYPE, WyvernTripPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> payload.handle(context.player())));
        event.registrar(PROTOCOL).playToServer(WyvernHomePayload.TYPE, WyvernHomePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> payload.handle(context.player())));
        event.registrar(PROTOCOL).playToClient(WyvernListPayload.TYPE, WyvernListPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> WyvernListPayload.reader.accept(payload.all())));
        event.registrar(PROTOCOL).playToClient(WyvernComingPayload.TYPE, WyvernComingPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> WyvernComingPayload.reader.accept(payload)));
        event.registrar(PROTOCOL).playToClient(MountScenePayload.TYPE, MountScenePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> MountScenePayload.reader.accept(payload)));
        event.registrar(PROTOCOL).playToClient(OrderToldPayload.TYPE, OrderToldPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> OrderToldPayload.reader.accept(payload)));
        event.registrar(PROTOCOL).playBidirectional(MountNewsPayload.TYPE, MountNewsPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) MountNewsPayload.asked(player);
                    else payload.told();
                }));
        event.registrar(PROTOCOL).playToServer(WyvernCallPayload.TYPE, WyvernCallPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) payload.handle(player);
                }));
        event.registrar(PROTOCOL).playBidirectional(WyvernFlightPayload.TYPE, WyvernFlightPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player().level().isClientSide) payload.seen(context.player());
                    else payload.flown(context.player());
                }));
        event.registrar(PROTOCOL).playToClient(HomewardPayload.TYPE, HomewardPayload.CODEC,
                (payload, context) -> HomewardPayload.received = payload.entries());
        event.registrar(PROTOCOL).playToClient(PartyPayload.TYPE, PartyPayload.CODEC,
                (payload, context) -> PartyPayload.received = payload.entries());
        event.registrar(PROTOCOL).playToServer(HydeInputPayload.TYPE, HydeInputPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player().getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.creature.CreatureMount hyde)
                        hyde.acceptInput(context.player(), payload.intent(), payload.flags());
                }));
        event.registrar(PROTOCOL).playToServer(ForgeActionPayload.TYPE, ForgeActionPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    var player = context.player();
                    if (player.containerMenu instanceof dev.zsskayr.merlins_inferno.menu.HellForgeMenu menu
                            && menu.containerId == payload.container() && menu.stillValid(player))
                        menu.clickMenuButton(player, payload.action());
                }));
        event.registrar(PROTOCOL).playToClient(ForgeThermalPayload.TYPE, ForgeThermalPayload.CODEC,
                (payload, context) -> context.enqueueWork(() ->
                        dev.zsskayr.merlins_inferno.forge.ForgeThermalData.receive(payload.json())));
        event.registrar(PROTOCOL).playToServer(WingsBoostPayload.TYPE, WingsBoostPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (!dev.zsskayr.merlins_inferno.nest.EggCarrying.carries(context.player())) WingsItem.tryBoost(context.player());
                }));
        event.registrar(PROTOCOL).playToServer(ProphetSmitePayload.TYPE, ProphetSmitePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
                        dev.zsskayr.merlins_inferno.mark.prophet.DivineSmite.tryCast(player, payload.rebuke());
                    }
                }));
        event.registrar(PROTOCOL).playToServer(ZaeldrisBarragePayload.TYPE, ZaeldrisBarragePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
                        dev.zsskayr.merlins_inferno.item.ZaeldrisItem.setBarrage(player, payload.held());
                    }
                }));
        event.registrar(PROTOCOL).playToClient(ZaeldrisPosePayload.TYPE, ZaeldrisPosePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.zsskayr.merlins_inferno.client.ZaeldrisPose.set(payload.entityId(), payload.barraging())));
        event.registrar(PROTOCOL).playToClient(CainStatePayload.TYPE, CainStatePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.zsskayr.merlins_inferno.client.CainHud.set(payload.bearing(), payload.ticksLeft(), payload.armed(), payload.reviveLeft())));
        event.registrar(PROTOCOL).playToClient(GehennaStatePayload.TYPE, GehennaStatePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.zsskayr.merlins_inferno.client.GehennaHud.set(payload.fed(), payload.frenzyTicks())));
        event.registrar(PROTOCOL).playToClient(CirclePayload.TYPE, CirclePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> ProgressionHelper.setClientCircle(payload.circle())));
        event.registrar(PROTOCOL).playToClient(CovenantScreenPayload.TYPE, CovenantScreenPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.zsskayr.merlins_inferno.client.covenant.CovenantClient.open(payload)));
        event.registrar(PROTOCOL).playToServer(CovenantSwearPayload.TYPE, CovenantSwearPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
                        dev.zsskayr.merlins_inferno.covenant.CovenantOaths.swear(player, payload.pos());
                    }
                }));
        event.registrar(PROTOCOL).playToClient(CovenantSwornPayload.TYPE, CovenantSwornPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.zsskayr.merlins_inferno.client.covenant.CovenantClient.sworn(payload)));
        event.registrar(PROTOCOL).playToServer(CharmActionPayload.TYPE, CharmActionPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) CharmActionPayload.handle(payload, player);
                }));
        event.registrar(PROTOCOL).playToClient(VineStatePayload.TYPE, VineStatePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.zsskayr.merlins_inferno.client.wyvern.VineSwing.told(payload)));
        event.registrar(PROTOCOL).playToClient(ItemActivationPayload.TYPE, ItemActivationPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> dev.zsskayr.merlins_inferno.client.ItemActivationClient.show(payload.stack())));
    }
}
