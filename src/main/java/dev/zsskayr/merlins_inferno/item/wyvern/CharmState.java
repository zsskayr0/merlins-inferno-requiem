package dev.zsskayr.merlins_inferno.item.wyvern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a thing made of a wyvern holds just now, each from 0 to 100: {@code fill} is what it spends (ember, breath, sap, cold,
 * vigor), {@code heat} what using it piles up (the flask's heat, the orb's chill). {@code at} is the game time it was true:
 * what it gained or lost since is worked out when it is next looked at, so it goes on changing in a chest.
 */
public record CharmState(float fill, float heat, long at) {
    public static final float MOST = 100;
    public static final Codec<CharmState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.fieldOf("fill").forGetter(CharmState::fill),
            Codec.FLOAT.fieldOf("heat").forGetter(CharmState::heat),
            Codec.LONG.fieldOf("at").forGetter(CharmState::at)).apply(i, CharmState::new));
    public static final StreamCodec<ByteBuf, CharmState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, CharmState::fill, ByteBufCodecs.FLOAT, CharmState::heat, ByteBufCodecs.VAR_LONG, CharmState::at, CharmState::new);

    public CharmState with(float fill, float heat) {
        return new CharmState(Math.clamp(fill, 0, MOST), Math.clamp(heat, 0, MOST), at);
    }
}
