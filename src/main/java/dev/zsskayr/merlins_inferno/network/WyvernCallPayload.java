package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Its owner calls a mount from afar ({@code which} empty: the last one of use), takes the call back, says whether the land around it stays loaded, gives it an order, sends it home ({@code which} empty: all that follow them), or asks how they all are. */
public record WyvernCallPayload(byte act, Optional<UUID> which) implements CustomPacketPayload {
    public static final byte CALL = 0, KEEP = 1, LET = 2, CANCEL = 3, LIST = 4, HOME = 5;
    /** From here on, an order: this and its place among them. */
    private static final byte ORDER = 6;
    public static final Type<WyvernCallPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_call"));
    public static final StreamCodec<ByteBuf, WyvernCallPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, WyvernCallPayload::act, ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), WyvernCallPayload::which, WyvernCallPayload::new);
    @Override public Type<WyvernCallPayload> type() { return TYPE; }

    public static byte order(Order order) { return (byte) (ORDER + order.ordinal()); }
    public static WyvernCallPayload home(UUID which) { return new WyvernCallPayload(HOME, Optional.ofNullable(which)); }
    public static WyvernCallPayload latest() { return new WyvernCallPayload(CALL, Optional.empty()); }

    void handle(ServerPlayer player) {
        if (act == CALL) WyvernCalls.call(player, which.orElse(null));
        else if (act == KEEP || act == LET) which.ifPresent(id -> WyvernCalls.keep(player, id, act == KEEP));
        else if (act == CANCEL) which.ifPresent(id -> WyvernCalls.cancel(player, id));
        else if (act == HOME) WyvernCalls.home(player, which.orElse(null));
        else if (act >= ORDER) which.ifPresent(id -> WyvernCalls.order(player, id, act - ORDER));
        if (act != CALL) PacketDistributor.sendToPlayer(player, new WyvernListPayload(WyvernCalls.cards(player)));
    }
}
