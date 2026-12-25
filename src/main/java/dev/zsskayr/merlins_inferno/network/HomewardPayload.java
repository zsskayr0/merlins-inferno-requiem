package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Those of a player's mounts that were sent home and are still on their way, wherever they are. */
public record HomewardPayload(List<Entry> entries) implements CustomPacketPayload {
    /** {@code name} is empty for one without; {@code coat} as CallKind has it; {@code left}: blocks to its home. */
    public record Entry(UUID id, String name, String coat, float left) {
        private void write(FriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeUtf(name);
            buf.writeUtf(coat);
            buf.writeFloat(left);
        }
        private static Entry read(FriendlyByteBuf buf) { return new Entry(buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readFloat()); }
    }

    /** What the client last heard; only the client writes it. */
    public static volatile List<Entry> received = List.of();

    public static final Type<HomewardPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "homeward"));
    public static final StreamCodec<FriendlyByteBuf, HomewardPayload> CODEC = StreamCodec.of(
            (buf, all) -> buf.writeCollection(all.entries, (out, entry) -> entry.write(out)),
            buf -> new HomewardPayload(buf.readCollection(ArrayList::new, Entry::read)));
    @Override public Type<HomewardPayload> type() { return TYPE; }
}
