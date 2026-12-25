package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * What became of a call: the mount is on its way and has this far to go, told again and again until it is there, or it
 * does not come. {@code entity}: the animal itself once it is in the loaded land, or -1; {@code x} and {@code z}: how far it has come; {@code life} of {@code most}: 0 of 0 while that is not known.
 */
public record WyvernComingPayload(Said said, UUID id, String name, String coat, int entity, double x, double z, float left, float life, float most) implements CustomPacketPayload {
    public enum Said {
        COMING,
        /** It lies where it fell. Its {@code life} is then the seconds it still has, of {@code most}, and {@code left} less than 0 when it is in another dimension. */
        DOWN,
        OVER, NONE, ELSEWHERE, NO_SKY, NO_GROUND, LOST, FAR, FALLEN,
        /** Not about a call: it missed its owner and is near them now, or they are gone from its sight. */
        LONELY, STRAYED;
        public boolean refusal() { return ordinal() > OVER.ordinal(); }
        /** Told in a sentence of its own, with its name in it. */
        public boolean named() { return this == LONELY || this == STRAYED; }
    }
    private static final UUID NOBODY = new UUID(0, 0);
    public static final Type<WyvernComingPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_coming"));
    public static final StreamCodec<FriendlyByteBuf, WyvernComingPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeEnum(p.said);
        buf.writeUUID(p.id);
        buf.writeUtf(p.name);
        buf.writeUtf(p.coat);
        buf.writeVarInt(p.entity + 1);
        buf.writeDouble(p.x);
        buf.writeDouble(p.z);
        buf.writeFloat(p.left);
        buf.writeFloat(p.life);
        buf.writeFloat(p.most);
    }, buf -> new WyvernComingPayload(buf.readEnum(Said.class), buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readVarInt() - 1, buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readFloat()));
    @Override public Type<WyvernComingPayload> type() { return TYPE; }

    /** Anything but that one is coming; {@code id} may be null when it is about none, {@code entity} is the animal that has come. */
    public static WyvernComingPayload of(Said said, UUID id, String name, String coat, int entity) { return new WyvernComingPayload(said, id == null ? NOBODY : id, name, coat, entity, 0, 0, 0, 0, 0); }

    /** Client: the notice on the screen. */
    public static Consumer<WyvernComingPayload> reader = told -> {};
}
