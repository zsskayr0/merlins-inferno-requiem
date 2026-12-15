package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The profile's Allow Hunting switch. The server checks the owner and the open profile. */
public record HydeHuntingPayload(int entityId, boolean allow) implements CustomPacketPayload {
    public static final Type<HydeHuntingPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_hunting"));
    public static final StreamCodec<ByteBuf, HydeHuntingPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HydeHuntingPayload::entityId, ByteBufCodecs.BOOL, HydeHuntingPayload::allow,
            HydeHuntingPayload::new);
    @Override public Type<HydeHuntingPayload> type() { return TYPE; }
}
