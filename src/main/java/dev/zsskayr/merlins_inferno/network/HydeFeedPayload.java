package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The profile: meat on the cursor let go over the Hyde. The server feeds it from the open menu's carried stack. */
public record HydeFeedPayload(int entityId) implements CustomPacketPayload {
    public static final Type<HydeFeedPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_feed"));
    public static final StreamCodec<ByteBuf, HydeFeedPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HydeFeedPayload::entityId, HydeFeedPayload::new);
    @Override public Type<HydeFeedPayload> type() { return TYPE; }
}
