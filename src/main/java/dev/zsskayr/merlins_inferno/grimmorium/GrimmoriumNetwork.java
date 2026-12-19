package dev.zsskayr.merlins_inferno.grimmorium;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Grimmorium's messages, and the Circle's title, which shares its paper. Using the book makes the server send the reader's sheet, which opens it; while it is
 * open the book asks again now and then, so the sheet follows the world (a sin, the Circle rising, an oath).
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class GrimmoriumNetwork {
    private static final String PROTOCOL = "1";
    /** Asking more often than this is not answered. */
    private static final int MIN_TICKS = 10;
    /** When each reader last asked, by server tick; not worth saving. */
    private static final java.util.Map<java.util.UUID, Integer> ASKED = new java.util.concurrent.ConcurrentHashMap<>();

    private GrimmoriumNetwork() {}

    /** Server to client: the sheet; {@code open} opens the book, otherwise an open book is updated. */
    public record Sheet(GrimmoriumSheet sheet, boolean open) implements CustomPacketPayload {
        public static final Type<Sheet> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "grimmorium_sheet"));
        public static final StreamCodec<ByteBuf, Sheet> CODEC = StreamCodec.composite(GrimmoriumSheet.CODEC, Sheet::sheet,
                ByteBufCodecs.BOOL, Sheet::open, Sheet::new);
        @Override public Type<Sheet> type() { return TYPE; }
    }

    /** Client to server: an open book asks for its reader's sheet again. */
    public record Refresh() implements CustomPacketPayload {
        public static final Type<Refresh> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "grimmorium_refresh"));
        public static final StreamCodec<ByteBuf, Refresh> CODEC = StreamCodec.unit(new Refresh());
        @Override public Type<Refresh> type() { return TYPE; }
    }

    /** Server to client: a Circle has opened for this player; its title goes up on their screen. */
    public record CircleOpened(int circle) implements CustomPacketPayload {
        public static final Type<CircleOpened> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "circle_opened"));
        public static final StreamCodec<ByteBuf, CircleOpened> CODEC = ByteBufCodecs.VAR_INT.map(CircleOpened::new, CircleOpened::circle);
        @Override public Type<CircleOpened> type() { return TYPE; }
    }

    /** Opens the book for {@code player} with their sheet. */
    public static void open(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new Sheet(GrimmoriumSheet.of(player, true), true));
    }

    @SubscribeEvent static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL);
        registrar.playToClient(Sheet.TYPE, Sheet.CODEC, (payload, context) -> context.enqueueWork(() ->
                dev.zsskayr.merlins_inferno.client.grimmorium.GrimmoriumScreen.receive(payload.sheet(), payload.open())));
        registrar.playToClient(CircleOpened.TYPE, CircleOpened.CODEC, (payload, context) -> context.enqueueWork(() ->
                dev.zsskayr.merlins_inferno.client.grimmorium.CircleTitle.show(payload.circle())));
        registrar.playToServer(Refresh.TYPE, Refresh.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            int now = player.server.getTickCount();
            Integer last = ASKED.put(player.getUUID(), now);
            if (last != null && now - last < MIN_TICKS && last <= now) return;
            PacketDistributor.sendToPlayer(player, new Sheet(GrimmoriumSheet.of(player, false), false));
        }));
    }
}
