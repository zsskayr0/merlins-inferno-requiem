package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Intent only. The handler selects the sender's actual mount, never a client-supplied entity ID. */
public record HydeInputPayload(float forward, float strafe, float yaw, int flags) implements CustomPacketPayload {
    public static final Type<HydeInputPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_input"));
    public static final StreamCodec<ByteBuf, HydeInputPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, HydeInputPayload::forward, ByteBufCodecs.FLOAT, HydeInputPayload::strafe,
            ByteBufCodecs.FLOAT, HydeInputPayload::yaw, ByteBufCodecs.VAR_INT, HydeInputPayload::flags, HydeInputPayload::new);
    public HydeLocomotion.Intent intent() {
        return new HydeLocomotion.Intent(forward, strafe, yaw, (flags & 1) != 0, (flags & 2) != 0,
                (flags & 4) != 0, (flags & 8) != 0, (flags & 16) != 0, (flags & 256) != 0);
    }
    @Override public Type<HydeInputPayload> type() { return TYPE; }
}
