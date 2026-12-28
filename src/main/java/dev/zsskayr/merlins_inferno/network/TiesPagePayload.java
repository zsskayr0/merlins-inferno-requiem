package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.ties.TiesPage;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The open profile's page of ties, sent to whoever has it open, and again when it changes. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public record TiesPagePayload(int menu, TiesPage page) implements CustomPacketPayload {
    public static final Type<TiesPagePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "ties_page"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TiesPagePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TiesPagePayload::menu, TiesPage.CODEC, TiesPagePayload::page, TiesPagePayload::new);
    @Override public Type<TiesPagePayload> type() { return TYPE; }

    @SubscribeEvent static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (told, context) -> context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof CreatureProfileMenu profile && profile.containerId == told.menu) profile.ties(told.page);
        }));
    }
}
