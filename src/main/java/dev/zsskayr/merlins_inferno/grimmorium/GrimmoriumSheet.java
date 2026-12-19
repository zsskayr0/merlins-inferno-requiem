package dev.zsskayr.merlins_inferno.grimmorium;

import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.celestial.CelestialPursuit;
import dev.zsskayr.merlins_inferno.celestial.CelestialStage;
import dev.zsskayr.merlins_inferno.celestial.SinCounterData;
import dev.zsskayr.merlins_inferno.covenant.Covenants;
import dev.zsskayr.merlins_inferno.event.MarkOfCainHandler;
import dev.zsskayr.merlins_inferno.mark.prophet.ProphetAttachments;
import dev.zsskayr.merlins_inferno.mark.prophet.ProphetMark;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

/**
 * What the Grimmorium's first chapter shows about its reader, as the server knows it: the book computes none of it. Only the
 * reader's own share of the world's sins is sent, never anyone else's.
 *
 * @param circle         the world's Circle, 1-3
 * @param covenant       the route sworn ("infernal", "mundane", "angelical") or empty
 * @param strength       the oath's share against the other routes, and off what its own deals (0 when unsworn)
 * @param sins           the reader's own sins
 * @param watched        heaven has taken notice: the world's pursuit is switched on
 * @param stage          who is sent next: 0 Gevri'el, 1 Mîkha'el, 2 no one
 * @param descended      bit 0 Gevri'el, bit 1 Mîkha'el: has come down at least once
 * @param fallen         bit 0 Gevri'el, bit 1 Mîkha'el: has been defeated
 * @param mark           the Mark borne, as an item id, or empty
 * @param markLevel      the Mark's own measure: Fervor for the Prophet; for the Damned, 1 when it would refuse death now
 * @param markMax        the top of that measure
 * @param markWait       ticks until the Damned may refuse death again; 0 when it may
 * @param sanctified     the Sanctified level now on the reader, 0 when none
 * @param freshCircle    the Circle rose since the reader last opened the book: it is stamped again
 */
public record GrimmoriumSheet(int circle, String covenant, float strength, int sins, boolean watched, int stage, int descended,
        int fallen, String mark, int markLevel, int markMax, int markWait, int sanctified, boolean freshCircle) {

    public static final GrimmoriumSheet EMPTY = new GrimmoriumSheet(1, "", 0, 0, false, 0, 0, 0, "", 0, 0, 0, 0, false);

    /** The Circle the reader last saw in the book, kept with the player. */
    private static final String SEEN = "merlins_inferno.grimmorium_circle";

    public static final StreamCodec<ByteBuf, GrimmoriumSheet> CODEC = StreamCodec.of((raw, s) -> {
        var buf = new FriendlyByteBuf(raw);
        buf.writeVarInt(s.circle).writeUtf(s.covenant).writeFloat(s.strength).writeVarInt(s.sins).writeBoolean(s.watched);
        buf.writeVarInt(s.stage).writeByte(s.descended).writeByte(s.fallen).writeUtf(s.mark).writeVarInt(s.markLevel);
        buf.writeVarInt(s.markMax).writeVarInt(s.markWait).writeVarInt(s.sanctified).writeBoolean(s.freshCircle);
    }, raw -> {
        var buf = new FriendlyByteBuf(raw);
        return new GrimmoriumSheet(buf.readVarInt(), buf.readUtf(), buf.readFloat(), buf.readVarInt(), buf.readBoolean(),
                buf.readVarInt(), buf.readByte(), buf.readByte(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readBoolean());
    });

    /** The part of a player's own data that outlives death, where the book keeps what it has already shown them. */
    static net.minecraft.nbt.CompoundTag kept(ServerPlayer player) {
        var all = player.getPersistentData();
        if (!all.contains(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG))
            all.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, new net.minecraft.nbt.CompoundTag());
        return all.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
    }

    public boolean sworn() { return !covenant.isEmpty(); }
    public boolean hasDescended(int stage) { return (descended >> stage & 1) != 0; }
    public boolean hasFallen(int stage) { return (fallen >> stage & 1) != 0; }

    /**
     * The reader's sheet. {@code opening} records the Circle as seen, so the stamp falls only on the first opening after
     * the Circle rises.
     */
    public static GrimmoriumSheet of(ServerPlayer player, boolean opening) {
        int circle = ProgressionHelper.circle(player.server);
        var route = Covenants.get(player);
        // Sins are Circle 2 matter; in the first Circle the book does not know them.
        boolean second = circle >= ProgressionHelper.SECOND_CIRCLE;
        CelestialPursuit pursuit = second ? SinCounterData.get(player.server).pursuit() : new CelestialPursuit();
        int descended = (pursuit.hasDescended(CelestialStage.GEVRIEL) ? 1 : 0) | (pursuit.hasDescended(CelestialStage.MIKHAEL) ? 2 : 0);
        int fallen = (pursuit.gevrielDefeated() ? 1 : 0) | (pursuit.mikhaelDefeated() ? 2 : 0);

        String mark = player.getData(ModAttachments.EQUIPPED_MARK);
        int level = 0, max = 0, wait = 0;
        long now = player.level().getGameTime();
        if (mark.equals(ModItems.MARK_OF_THE_PROPHET.getId().toString())) {
            level = player.getData(ProphetAttachments.FERVOR);
            max = ProphetMark.settings().maxFervor();
        } else if (mark.equals(ModItems.MARK_OF_THE_DAMNED.getId().toString())) {
            boolean ready = MarkOfCainHandler.canRevive(player, now);
            long last = player.getData(ModAttachments.CAIN_REVIVE_AT);
            level = ready ? 1 : 0;
            max = 1;
            wait = ready || last == 0 ? 0 : (int) Math.max(0, last + MarkOfCainHandler.REVIVE_COOLDOWN - now);
        }
        var sanctified = player.getEffect(ModEffects.SANCTIFIED);

        var data = kept(player);
        int seen = data.contains(SEEN) ? data.getInt(SEEN) : ProgressionHelper.FIRST_CIRCLE;
        boolean fresh = circle > seen;
        if (opening && circle != seen) data.putInt(SEEN, circle);

        return new GrimmoriumSheet(circle, route == null ? "" : route.id, route == null ? 0 : Covenants.strength(player),
                second ? pursuit.sinsOf(player.getUUID()) : 0, second && pursuit.enabled(), pursuit.stage().ordinal(), descended, fallen,
                mark, level, max, wait, sanctified == null ? 0 : sanctified.getAmplifier() + 1, fresh);
    }
}
