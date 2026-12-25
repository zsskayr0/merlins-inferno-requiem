package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** An order one of theirs has taken, or not: {@code order} is null when it does not trust them enough. {@code entity}: the animal, or -1 when it is out of sight, then at {@code x}, {@code z}. */
public record OrderToldPayload(Order order, String name, String coat, int entity, double x, double z) implements CustomPacketPayload {
    public static final Type<OrderToldPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "order_told"));
    public static final StreamCodec<FriendlyByteBuf, OrderToldPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeNullable(p.order, FriendlyByteBuf::writeEnum);
        buf.writeUtf(p.name);
        buf.writeUtf(p.coat);
        buf.writeVarInt(p.entity + 1);
        buf.writeDouble(p.x);
        buf.writeDouble(p.z);
    }, buf -> new OrderToldPayload(buf.readNullable(b -> b.readEnum(Order.class)), buf.readUtf(), buf.readUtf(), buf.readVarInt() - 1, buf.readDouble(), buf.readDouble()));
    @Override public Type<OrderToldPayload> type() { return TYPE; }

    /** Client: the notice on the screen. */
    public static Consumer<OrderToldPayload> reader = told -> {};
}
