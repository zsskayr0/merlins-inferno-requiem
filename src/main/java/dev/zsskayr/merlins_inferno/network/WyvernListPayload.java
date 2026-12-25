package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** The mounts that answer a player, the last one of use first, as they are known at this moment. */
public record WyvernListPayload(List<Card> all) implements CustomPacketPayload {
    /** {@code x} and {@code z}: where it is, or how far it has come when it is on its way; {@code order}: what it is at, or null while that is not known;
     *  {@code hears}: it does from where it is; {@code stays}: the land around it may be kept loaded;
     *  {@code homed}: it has a home in the dimension it is in; {@code leaves}: it was sent there and is on its way. */
    public record Card(UUID id, String name, String coat, boolean female, ResourceKey<Level> dimension, double x, double z, boolean called, boolean keeps, Order order,
                       boolean hears, boolean stays, boolean homed, boolean leaves) {
        public Card with(Order given) { return new Card(id, name, coat, female, dimension, x, z, called, keeps, given, hears, stays, homed, leaves); }
        private void write(FriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeUtf(name);
            buf.writeUtf(coat);
            buf.writeByte((female ? 1 : 0) | (called ? 2 : 0) | (keeps ? 4 : 0) | (hears ? 8 : 0) | (stays ? 16 : 0) | (homed ? 32 : 0) | (leaves ? 64 : 0));
            buf.writeResourceKey(dimension);
            buf.writeDouble(x);
            buf.writeDouble(z);
            buf.writeByte(order == null ? -1 : order.ordinal());
        }
        private static Card read(FriendlyByteBuf buf) {
            UUID id = buf.readUUID();
            String name = buf.readUtf(), coat = buf.readUtf();
            int is = buf.readByte();
            var dimension = buf.readResourceKey(Registries.DIMENSION);
            double x = buf.readDouble(), z = buf.readDouble();
            int order = buf.readByte();
            return new Card(id, name, coat, (is & 1) != 0, dimension, x, z, (is & 2) != 0, (is & 4) != 0, order < 0 || order >= Order.values().length ? null : Order.values()[order],
                    (is & 8) != 0, (is & 16) != 0, (is & 32) != 0, (is & 64) != 0);
        }
    }
    public static final Type<WyvernListPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_list"));
    public static final StreamCodec<FriendlyByteBuf, WyvernListPayload> CODEC = StreamCodec.of(
            (buf, list) -> buf.writeCollection(list.all, (out, card) -> card.write(out)),
            buf -> new WyvernListPayload(buf.readCollection(ArrayList::new, Card::read)));
    @Override public Type<WyvernListPayload> type() { return TYPE; }

    /** Client: the sheet that asked. */
    public static Consumer<List<Card>> reader = all -> {};
}
