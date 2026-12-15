package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** A mounted owner's other Hydes, which may be further off than the client can see them. */
public record HydePackPayload(List<Entry> entries) implements CustomPacketPayload {
    /**
     * {@code name} is empty for an unnamed Hyde; {@code distance} is in blocks from the ridden one; {@code leader}
     * is empty when it keeps to the player rather than to another Hyde.
     */
    public record Entry(String name, int coat, int order, int distance, boolean member, String leader) {
        static final StreamCodec<ByteBuf, Entry> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Entry::name, ByteBufCodecs.VAR_INT, Entry::coat,
                ByteBufCodecs.VAR_INT, Entry::order, ByteBufCodecs.VAR_INT, Entry::distance,
                ByteBufCodecs.BOOL, Entry::member,
                ByteBufCodecs.STRING_UTF8, Entry::leader, Entry::new);
    }

    /** What the client last heard; only the client writes it. */
    public static volatile List<Entry> received = List.of();

    public static final Type<HydePackPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_pack"));
    public static final StreamCodec<ByteBuf, HydePackPayload> CODEC =
            Entry.CODEC.apply(ByteBufCodecs.list()).map(HydePackPayload::new, HydePackPayload::entries);
    @Override public Type<HydePackPayload> type() { return TYPE; }
}
