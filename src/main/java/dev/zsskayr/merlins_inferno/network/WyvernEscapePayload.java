package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The profile's Quick Escape switch. The server checks the owner, the open profile and the bond. */
public record WyvernEscapePayload(int entityId, boolean allow) implements CustomPacketPayload {
    public static final Type<WyvernEscapePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_escape"));
    public static final StreamCodec<ByteBuf, WyvernEscapePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WyvernEscapePayload::entityId, ByteBufCodecs.BOOL, WyvernEscapePayload::allow, WyvernEscapePayload::new);
    @Override public Type<WyvernEscapePayload> type() { return TYPE; }
}
