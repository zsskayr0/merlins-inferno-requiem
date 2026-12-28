package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.BondHistory;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The open profile's line of the bond, sent to whoever has it open, and again when it changes. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public record BondLinePayload(int menu, Line line) implements CustomPacketPayload {
    /** {@code lately}: points gained or lost in the last day. */
    public record Line(List<Dot> dots, int lately) {
        static final StreamCodec<ByteBuf, Line> CODEC = StreamCodec.composite(Dot.CODEC.apply(ByteBufCodecs.list()), Line::dots, ByteBufCodecs.VAR_INT, Line::lately, Line::new);
        public static Line of(BondHistory all) {
            var days = all.days();
            return new Line(days.stream().map(m -> new Dot(Math.round((m.at() - days.getFirst().at()) * 100F / CreatureBond.DAY) / 100F, BondHistory.height(m.points()))).toList(), all.lately());
        }
    }
    /** Days since the first of them, and how high it stood: see {@link BondHistory#height}. */
    public record Dot(float day, float height) {
        static final StreamCodec<ByteBuf, Dot> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Dot::day, ByteBufCodecs.FLOAT, Dot::height, Dot::new);
    }
    public static final Type<BondLinePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "bond_line"));
    public static final StreamCodec<ByteBuf, BondLinePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, BondLinePayload::menu, Line.CODEC, BondLinePayload::line, BondLinePayload::new);
    @Override public Type<BondLinePayload> type() { return TYPE; }

    @SubscribeEvent static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (told, context) -> context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof CreatureProfileMenu profile && profile.containerId == told.menu) profile.bondLine(told.line);
        }));
    }
}
