package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** To whoever sees somebody hang by a vine: where it has caught, or that it has let go. */
public record VineStatePayload(int entityId, boolean latched, double x, double y, double z) implements CustomPacketPayload {
    public static final Type<VineStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "vine_state"));
    public static final StreamCodec<ByteBuf, VineStatePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, VineStatePayload::entityId,
            ByteBufCodecs.BOOL, VineStatePayload::latched, ByteBufCodecs.DOUBLE, VineStatePayload::x, ByteBufCodecs.DOUBLE, VineStatePayload::y,
            ByteBufCodecs.DOUBLE, VineStatePayload::z, VineStatePayload::new);
    @Override public Type<VineStatePayload> type() { return TYPE; }
}
