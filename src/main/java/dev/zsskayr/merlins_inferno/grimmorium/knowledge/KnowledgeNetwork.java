package dev.zsskayr.merlins_inferno.grimmorium.knowledge;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Carries a player's {@link Knowledge} to them. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class KnowledgeNetwork {
    private KnowledgeNetwork() {}

    /** Server to client: all the player knows; {@code learned} when it grew by something worth announcing. */
    public record Sync(Knowledge knowledge, boolean learned) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "grimmorium_knowledge"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(Knowledge.CODEC, Sync::knowledge,
                ByteBufCodecs.BOOL, Sync::learned, Sync::new);
        @Override public Type<Sync> type() { return TYPE; }
    }

    @SubscribeEvent static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Sync.TYPE, Sync.CODEC, (payload, context) -> context.enqueueWork(() ->
                dev.zsskayr.merlins_inferno.client.grimmorium.Known.receive(payload.knowledge(), payload.learned())));
    }
}
