package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.ties.TiesPage.Told;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** What a player is told of their mounts: {@code away}, what they missed, the oldest first and of no day; or else all that is kept for them, the newest first. A client asks for that with an empty one. */
public record MountNewsPayload(boolean away, List<Told> lines) implements CustomPacketPayload {
    public static final Type<MountNewsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "mount_news"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Told> LINE = StreamCodec.composite(ByteBufCodecs.VAR_INT, Told::day, ComponentSerialization.STREAM_CODEC, Told::sentence, Told::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, MountNewsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, MountNewsPayload::away, LINE.apply(ByteBufCodecs.list(64)), MountNewsPayload::lines, MountNewsPayload::new);
    @Override public Type<MountNewsPayload> type() { return TYPE; }

    public static MountNewsPayload ask() { return new MountNewsPayload(false, List.of()); }
    static void asked(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new MountNewsPayload(false, dev.zsskayr.merlins_inferno.entity.creature.MountNews.of(player.server).of(player.getUUID())));
    }

    /** Client: the letter on joining, and the sheet that is open. */
    public static Consumer<List<Told>> letter = lines -> {}, reader = lines -> {};
    void told() { (away ? letter : reader).accept(lines); }
}
