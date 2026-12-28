package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.menu.EggMenu;
import dev.zsskayr.merlins_inferno.nest.EggPage;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** How the egg somebody looks at stands by now. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public record EggPagePayload(int menu, EggPage page) implements CustomPacketPayload {
    public static final Type<EggPagePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "egg_page"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EggPagePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EggPagePayload::menu, EggPage.CODEC, EggPagePayload::page, EggPagePayload::new);
    @Override public Type<EggPagePayload> type() { return TYPE; }

    @SubscribeEvent static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (told, context) -> context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof EggMenu egg && egg.containerId == told.menu) egg.page(told.page);
        }));
    }
}
