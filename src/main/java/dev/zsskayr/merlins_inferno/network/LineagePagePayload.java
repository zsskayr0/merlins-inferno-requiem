package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Where the one in the open profile comes from, sent to whoever has it open, and again when it changes. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public record LineagePagePayload(int menu, LineagePage page) implements CustomPacketPayload {
    public static final Type<LineagePagePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "lineage_page"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LineagePagePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LineagePagePayload::menu, LineagePage.CODEC, LineagePagePayload::page, LineagePagePayload::new);
    @Override public Type<LineagePagePayload> type() { return TYPE; }

    @SubscribeEvent static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (told, context) -> context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof CreatureProfileMenu profile && profile.containerId == told.menu) profile.lineage(told.page);
        }));
    }
}
