package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.editor.BeastEdits;
import dev.zsskayr.merlins_inferno.entity.creature.editor.BeastSheet;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * A creature as it is, for the Beast Editor. {@code serial} is the last change it already shows, or -1 to open the editor.
 * {@code litterMost}: how long a litter takes where it is, in ticks.
 */
public record BeastSheetPayload(int entityId, int serial, BeastSheet sheet, float maxHealth, int maxStamina, int litterMost, String ownerName,
                                List<Line> lines) implements CustomPacketPayload {
    /** A reading; {@code better} is 1 when more of it is good, -1 when less is. The pattern "yes" is for what it can or cannot do. */
    public record Line(String label, float value, String pattern, int better) {}

    public static final Type<BeastSheetPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "beast_sheet"));
    public static final StreamCodec<FriendlyByteBuf, BeastSheetPayload> CODEC = StreamCodec.of(BeastSheetPayload::write, BeastSheetPayload::read);
    @Override public Type<BeastSheetPayload> type() { return TYPE; }

    /** Client: the open editor, or what opens one. */
    public static Consumer<BeastSheetPayload> reader = sheet -> {};

    public static BeastSheetPayload of(CreatureMount beast, int serial, ServerPlayer to) {
        BeastSheet sheet = BeastEdits.read(beast, to);
        String owner = "";
        if (sheet.owner != null) {
            var here = to.server.getPlayerList().getPlayer(sheet.owner);
            var cache = to.server.getProfileCache();
            owner = here != null ? here.getGameProfile().getName() : cache == null ? "?" : cache.get(sheet.owner).map(p -> p.getName()).orElse("?");
        }
        return new BeastSheetPayload(beast.getId(), serial, sheet, beast.getMaxHealth(), beast.mountMaxStamina(), BeastEdits.litterMost(beast), owner,
                BeastEdits.readings(beast).stream().map(r -> new Line(r.label(), (float) r.total(), r.pattern(),
                        r.stat() == null || r.stat().favourable(1) ? 1 : -1)).toList());
    }

    private static void write(FriendlyByteBuf buf, BeastSheetPayload p) {
        buf.writeVarInt(p.entityId);
        buf.writeVarInt(p.serial);
        p.sheet.write(buf);
        buf.writeFloat(p.maxHealth);
        buf.writeVarInt(p.maxStamina);
        buf.writeVarInt(p.litterMost);
        buf.writeUtf(p.ownerName);
        buf.writeCollection(p.lines, (out, line) -> {
            out.writeUtf(line.label);
            out.writeFloat(line.value);
            out.writeUtf(line.pattern);
            out.writeByte(line.better);
        });
    }
    private static BeastSheetPayload read(FriendlyByteBuf buf) {
        return new BeastSheetPayload(buf.readVarInt(), buf.readVarInt(), BeastSheet.read(buf), buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(),
                buf.readCollection(ArrayList::new, in -> new Line(in.readUtf(), in.readFloat(), in.readUtf(), in.readByte())));
    }
}
