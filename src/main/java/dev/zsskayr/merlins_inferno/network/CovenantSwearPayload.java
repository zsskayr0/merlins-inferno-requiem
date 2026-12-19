package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client to server: the player confirmed the oath of the Covenant Stone at {@code pos}. The server checks it all again ({@code covenant.CovenantOaths}). */
public record CovenantSwearPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<CovenantSwearPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "covenant_swear"));
    public static final StreamCodec<ByteBuf, CovenantSwearPayload> CODEC = BlockPos.STREAM_CODEC.map(CovenantSwearPayload::new, CovenantSwearPayload::pos);
    @Override public Type<CovenantSwearPayload> type() { return TYPE; }
}
