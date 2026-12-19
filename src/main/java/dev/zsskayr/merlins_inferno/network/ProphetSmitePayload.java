package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client to server: the Divine Smite key was tapped, or held long enough for the Rebuke. It carries nothing else - no target, no
 * amount: the server finds the target with its own ray and checks everything itself ({@code mark.prophet.DivineSmite}).
 */
public record ProphetSmitePayload(boolean rebuke) implements CustomPacketPayload {
    public static final ProphetSmitePayload SMITE = new ProphetSmitePayload(false);
    public static final ProphetSmitePayload REBUKE = new ProphetSmitePayload(true);
    public static final Type<ProphetSmitePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "prophet_smite"));
    public static final StreamCodec<ByteBuf, ProphetSmitePayload> CODEC = ByteBufCodecs.BOOL.map(ProphetSmitePayload::new, ProphetSmitePayload::rebuke);
    @Override public Type<ProphetSmitePayload> type() { return TYPE; }
}
