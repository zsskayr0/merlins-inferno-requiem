package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** To whoever sees somebody use a thing made of a wyvern: a stroke of their Gale Fan, or the ticks their Moss Mantle still hides them for. */
public record WyvernCharmPayload(int entityId, int ticks) implements CustomPacketPayload {
    private static final int FAN = -1;
    public static final Type<WyvernCharmPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_charm"));
    public static final StreamCodec<ByteBuf, WyvernCharmPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WyvernCharmPayload::entityId, ByteBufCodecs.VAR_INT, WyvernCharmPayload::ticks, WyvernCharmPayload::new);
    @Override public Type<WyvernCharmPayload> type() { return TYPE; }

    public static WyvernCharmPayload fan(Entity by) { return new WyvernCharmPayload(by.getId(), FAN); }
    public static WyvernCharmPayload mantle(Entity by, int ticks) { return new WyvernCharmPayload(by.getId(), ticks); }
    public boolean isFan() { return ticks == FAN; }
}
