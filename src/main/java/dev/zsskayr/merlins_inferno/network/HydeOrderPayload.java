package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Only a direct selection from the command wheel sends an order. */
public record HydeOrderPayload(int entityId, int choice) implements CustomPacketPayload {
    public static final Type<HydeOrderPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_order"));
    public static final StreamCodec<ByteBuf, HydeOrderPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HydeOrderPayload::entityId, ByteBufCodecs.VAR_INT, HydeOrderPayload::choice,
            HydeOrderPayload::new);
    @Override public Type<HydeOrderPayload> type() { return TYPE; }
}
