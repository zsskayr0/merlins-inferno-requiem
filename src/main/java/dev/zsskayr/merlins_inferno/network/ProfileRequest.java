package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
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
import net.minecraft.world.SimpleMenuProvider;

public record ProfileRequest(UUID target, int session, String name) implements CustomPacketPayload {
    public static final Type<ProfileRequest> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "creature_profile"));
    public static final StreamCodec<ByteBuf, ProfileRequest> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ProfileRequest::target, ByteBufCodecs.VAR_INT, ProfileRequest::session,
            ByteBufCodecs.stringUtf8(32), ProfileRequest::name, ProfileRequest::new);
    @Override public Type<ProfileRequest> type() { return TYPE; }

    void handle(ServerPlayer owner) {
        if (!(owner.serverLevel().getEntity(target) instanceof HydeEntity h)) return;
        if (session == 0 && h.canReceiveOrder(owner) && owner.containerMenu == owner.inventoryMenu) {
            owner.openMenu(new SimpleMenuProvider((id, inv, p) -> new CreatureProfileMenu(id, inv, h),
                    h.getDisplayName()), buf -> {
                buf.writeVarInt(h.getId());
                buf.writeUUID(target);
                buf.writeEnum(h.temperament());
                buf.writeEnum(h.physique());
            });
        } else if (owner.containerMenu instanceof CreatureProfileMenu menu && menu.containerId == session
                && menu.creature == h && menu.stillValid(owner) && !name.isBlank()
                && name.codePoints().noneMatch(c -> Character.isISOControl(c) || c == 167 || Character.getType(c) == Character.FORMAT)) {
            h.setCustomName(Component.literal(name.strip()));
        }
    }
}
