package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: the oath was sworn (route ordinal, new tier), so the screen sets its seal and the title is shown. */
public record CovenantSwornPayload(int route, int tier, boolean deepened) implements CustomPacketPayload {
    public static final Type<CovenantSwornPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "covenant_sworn"));
    public static final StreamCodec<ByteBuf, CovenantSwornPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CovenantSwornPayload::route, ByteBufCodecs.VAR_INT, CovenantSwornPayload::tier,
            ByteBufCodecs.BOOL, CovenantSwornPayload::deepened, CovenantSwornPayload::new);
    @Override public Type<CovenantSwornPayload> type() { return TYPE; }
}
