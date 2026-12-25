package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** Its owner makes where a mount stands its home ({@code mark} -1), or says how far from it it may go. */
public record WyvernHomePayload(int entityId, int mark) implements CustomPacketPayload {
    public static final int HERE = -1;
    public static final Type<WyvernHomePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_home"));
    public static final StreamCodec<ByteBuf, WyvernHomePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WyvernHomePayload::entityId, ByteBufCodecs.VAR_INT, WyvernHomePayload::mark, WyvernHomePayload::new);
    @Override public Type<WyvernHomePayload> type() { return TYPE; }

    void handle(Player player) {
        if (!(player.level().getEntity(entityId) instanceof CreatureMount mount)) return;
        if (mark == HERE) mount.requestHome(player);
        else mount.requestRange(player, mark);
    }
}
