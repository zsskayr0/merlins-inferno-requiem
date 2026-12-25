package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.editor.BeastEdits;
import dev.zsskayr.merlins_inferno.entity.creature.editor.BeastSheet;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** The Beast Editor's changes: these parts of this sheet. With no parts it only asks how the creature is now. */
public record BeastEditPayload(UUID target, int serial, int parts, BeastSheet sheet) implements CustomPacketPayload {
    public static final Type<BeastEditPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "beast_edit"));
    public static final StreamCodec<FriendlyByteBuf, BeastEditPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeUUID(p.target);
        buf.writeVarInt(p.serial);
        buf.writeInt(p.parts);
        p.sheet.write(buf);
    }, buf -> new BeastEditPayload(buf.readUUID(), buf.readVarInt(), buf.readInt(), BeastSheet.read(buf)));
    @Override public Type<BeastEditPayload> type() { return TYPE; }

    void handle(ServerPlayer player) {
        if (serial < 0 || !(player.serverLevel().getEntity(target) instanceof CreatureMount beast) || !BeastEdits.may(player, beast)) return;
        if (parts != 0) BeastEdits.apply(beast, sheet, parts, player);
        PacketDistributor.sendToPlayer(player, BeastSheetPayload.of(beast, serial, player));
    }
}
