package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public record ProfileRequest(UUID target, int session, String name) implements CustomPacketPayload {
    public static final Type<ProfileRequest> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "creature_profile"));
    public static final StreamCodec<ByteBuf, ProfileRequest> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ProfileRequest::target, ByteBufCodecs.VAR_INT, ProfileRequest::session,
            ByteBufCodecs.stringUtf8(32), ProfileRequest::name, ProfileRequest::new);
    @Override public Type<ProfileRequest> type() { return TYPE; }

    void handle(ServerPlayer owner) {
        if (!(owner.serverLevel().getEntity(target) instanceof CreatureMount h)) return;
        if (session == 0 && h.canReceiveOrder(owner)) {
            h.openProfile(owner);
        } else if (owner.containerMenu instanceof CreatureProfileMenu menu && menu.containerId == session
                && menu.creature == h && !menu.guest && menu.stillValid(owner) && !name.isBlank()
                && name.codePoints().noneMatch(c -> Character.isISOControl(c) || c == 167 || Character.getType(c) == Character.FORMAT)) {
            h.setCustomName(Component.literal(name.strip()));
        }
    }
}
