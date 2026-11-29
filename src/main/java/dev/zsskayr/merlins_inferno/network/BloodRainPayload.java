package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: the Circle opened, the Overworld rain runs red for this many ticks (see client.BloodRain). */
public record BloodRainPayload(int ticks) implements CustomPacketPayload {
    public static final Type<BloodRainPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "blood_rain"));
    public static final StreamCodec<ByteBuf, BloodRainPayload> CODEC = ByteBufCodecs.VAR_INT.map(BloodRainPayload::new, BloodRainPayload::ticks);
    @Override public Type<BloodRainPayload> type() { return TYPE; }
}
