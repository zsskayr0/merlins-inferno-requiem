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

    /**
     * Client to server: a Loose Page in that hand was read, and fills in this entry. The entries are the client's, so the
     * server only checks there is a page to read; the page is used up unless the reader is in creative. The book then opens
     * on the page that was written.
     */
    public record ReadPage(String entry, net.minecraft.world.InteractionHand hand) implements CustomPacketPayload {
        public static final Type<ReadPage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "grimmorium_read_page"));
        public static final StreamCodec<ByteBuf, ReadPage> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(256), ReadPage::entry,
                ByteBufCodecs.BOOL.map(main -> main ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND,
                        h -> h == net.minecraft.world.InteractionHand.MAIN_HAND), ReadPage::hand, ReadPage::new);
        @Override public Type<ReadPage> type() { return TYPE; }
    }

    private static void readPage(ServerPlayer player, ReadPage payload) {
        var stack = player.getItemInHand(payload.hand());
        if (!stack.is(dev.zsskayr.merlins_inferno.registry.ModItems.LOOSE_PAGE.get())) return;
        if (ResourceLocation.tryParse(payload.entry()) == null) return;
        if (!dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeData.add(player,
                dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeData.Kind.PAGES, payload.entry())) return;
        stack.consume(1, player);
        player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,
                net.minecraft.sounds.SoundSource.PLAYERS, 1, 1);
        open(player);
    }

    /**
     * Client to server: a Torn Note in that hand was read, and gives part of this entry. As with a page, the client chose;
     * the server counts the note, and the last of {@link dev.zsskayr.merlins_inferno.item.TornNoteItem#NOTES} makes the page
     * whole, as a Loose Page would. The note is used up unless the reader is in creative.
     */
    public record ReadNote(String entry, net.minecraft.world.InteractionHand hand) implements CustomPacketPayload {
        public static final Type<ReadNote> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "grimmorium_read_note"));
        public static final StreamCodec<ByteBuf, ReadNote> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(256), ReadNote::entry,
                ByteBufCodecs.BOOL.map(main -> main ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND,
                        h -> h == net.minecraft.world.InteractionHand.MAIN_HAND), ReadNote::hand, ReadNote::new);
        @Override public Type<ReadNote> type() { return TYPE; }
    }

    private static void readNote(ServerPlayer player, ReadNote payload) {
        var stack = player.getItemInHand(payload.hand());
        if (!stack.is(dev.zsskayr.merlins_inferno.registry.ModItems.TORN_NOTE.get())) return;
        if (ResourceLocation.tryParse(payload.entry()) == null) return;
        int notes = dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeData.note(player, payload.entry(),
                dev.zsskayr.merlins_inferno.item.TornNoteItem.NOTES);
        if (notes == 0) return;
        if (notes >= dev.zsskayr.merlins_inferno.item.TornNoteItem.NOTES)
            dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeData.add(player,
                    dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeData.Kind.PAGES, payload.entry());
        stack.consume(1, player);
        player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,
                net.minecraft.sounds.SoundSource.PLAYERS, 1, .8F);
        dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeTracker.send(player);
    }

    /** Opens the book for {@code player} with their sheet. */
    public static void open(ServerPlayer player) {
        dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeTracker.send(player);
        PacketDistributor.sendToPlayer(player, new Sheet(GrimmoriumSheet.of(player, true), true));
    }

    @SubscribeEvent static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL);
        registrar.playToClient(Sheet.TYPE, Sheet.CODEC, (payload, context) -> context.enqueueWork(() ->
                dev.zsskayr.merlins_inferno.client.grimmorium.GrimmoriumScreen.receive(payload.sheet(), payload.open())));
        registrar.playToClient(CircleOpened.TYPE, CircleOpened.CODEC, (payload, context) -> context.enqueueWork(() ->
                dev.zsskayr.merlins_inferno.client.grimmorium.CircleTitle.show(payload.circle())));
        registrar.playToServer(ReadPage.TYPE, ReadPage.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) readPage(player, payload);
        }));
        registrar.playToServer(ReadNote.TYPE, ReadNote.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) readNote(player, payload);
        }));
        registrar.playToServer(Refresh.TYPE, Refresh.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            int now = player.server.getTickCount();
            Integer last = ASKED.put(player.getUUID(), now);
            if (last != null && now - last < MIN_TICKS && last <= now) return;
            PacketDistributor.sendToPlayer(player, new Sheet(GrimmoriumSheet.of(player, false), false));
        }));
    }
}
