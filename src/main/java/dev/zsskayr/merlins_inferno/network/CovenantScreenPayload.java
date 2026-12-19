package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: a Covenant Stone was touched; show its oath. Everything was decided on the server: the route (a
 * {@code RouteHome.Route} ordinal), the Circle of the stone, the verdict (a {@code CovenantRules.Verdict} ordinal) and the tier
 * the oath would have. The screen only shows it, and can only ask to swear at {@code pos}.
 */
public record CovenantScreenPayload(BlockPos pos, int route, int circle, int verdict, int tier) implements CustomPacketPayload {
    public static final Type<CovenantScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "covenant_screen"));
    public static final StreamCodec<ByteBuf, CovenantScreenPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CovenantScreenPayload::pos, ByteBufCodecs.VAR_INT, CovenantScreenPayload::route,
            ByteBufCodecs.VAR_INT, CovenantScreenPayload::circle, ByteBufCodecs.VAR_INT, CovenantScreenPayload::verdict,
            ByteBufCodecs.VAR_INT, CovenantScreenPayload::tier, CovenantScreenPayload::new);
    @Override public Type<CovenantScreenPayload> type() { return TYPE; }
}
