package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The other mounts of a player who rides one, whatever their kind, or else the wyverns that go along with them, which may be further off than the client can see them. */
public record PartyPayload(List<Entry> entries) implements CustomPacketPayload {
    /**
     * {@code name} is empty for one without; {@code coat} as CallKind has it; {@code distance} in blocks; {@code life} of {@code most};
     * {@code member}: it was given its order as one of a pack; {@code hears}: it is near enough for one now; {@code leader}: whom it keeps to, when that is neither the player nor the one they ride.
     */
    public record Entry(UUID id, String name, String coat, Order order, float distance, float life, float most, boolean member, boolean hears, String leader) {
        private void write(FriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeUtf(name);
            buf.writeUtf(coat);
            buf.writeByte(order.ordinal());
            buf.writeFloat(distance);
            buf.writeFloat(life);
            buf.writeFloat(most);
            buf.writeByte((member ? 1 : 0) | (hears ? 2 : 0));
            buf.writeUtf(leader);
        }
        private static Entry read(FriendlyByteBuf buf) {
            UUID id = buf.readUUID();
            String name = buf.readUtf(), coat = buf.readUtf();
            Order order = Order.values()[Math.clamp(buf.readByte(), 0, Order.values().length - 1)];
            float distance = buf.readFloat(), life = buf.readFloat(), most = buf.readFloat();
            int is = buf.readByte();
            return new Entry(id, name, coat, order, distance, life, most, (is & 1) != 0, (is & 2) != 0, buf.readUtf());
        }
    }

    /** What the client last heard; only the client writes it. */
    public static volatile List<Entry> received = List.of();

    public static final Type<PartyPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "party"));
    public static final StreamCodec<FriendlyByteBuf, PartyPayload> CODEC = StreamCodec.of(
            (buf, party) -> buf.writeCollection(party.entries, (out, entry) -> entry.write(out)),
            buf -> new PartyPayload(buf.readCollection(ArrayList::new, Entry::read)));
    @Override public Type<PartyPayload> type() { return TYPE; }
}
