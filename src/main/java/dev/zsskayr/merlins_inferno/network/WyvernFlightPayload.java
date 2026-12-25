package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * A moment of a wyvern's flight. To the server from the machine of whoever rides it, once a tick; from the server to everyone
 * who sees it ({@link #MOMENT}), and to its rider alone when their flight is moved ({@link #RESET}) or struck ({@link #SHOVE}).
 */
public record WyvernFlightPayload(int entityId, byte kind, int flight, FlightState state) implements CustomPacketPayload {
    public static final byte MOMENT = 0, RESET = 1, SHOVE = 2, LANDED = 3;
    /** It feels like rolling. {@code flight} is then the figure, doubled, and 1 more for one to its right. */
    public static final byte PLAY = 5;
    /** It has just taken its rider out of their own flight, and goes on with them the way they went. */
    public static final byte CARRY = 4;
    /** To the server, from its owner on foot or on their own wings: they reach for its back as it flies. */
    public static final byte BOARD = 6;
    public static final Type<WyvernFlightPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_flight"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WyvernFlightPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.entityId);
                buf.writeByte(payload.kind);
                buf.writeVarInt(payload.flight);
                payload.state.write(buf);
            },
            buf -> new WyvernFlightPayload(buf.readVarInt(), buf.readByte(), buf.readVarInt(), FlightState.read(buf)));
    @Override public Type<WyvernFlightPayload> type() { return TYPE; }

    public void seen(Player player) {
        if (player.level().getEntity(entityId) instanceof WyvernEntity wyvern) wyvern.receive(this);
    }
    public void flown(Player rider) {
        if (kind == BOARD) {
            if (rider.level().getEntity(entityId) instanceof WyvernEntity wyvern) wyvern.board(rider);
        } else if (ridden(rider) instanceof WyvernEntity wyvern) wyvern.flown(rider, this);
    }
    private net.minecraft.world.entity.Entity ridden(Player rider) {
        var vehicle = rider.getVehicle();
        return vehicle != null && vehicle.getId() == entityId ? vehicle : null;
    }
}
