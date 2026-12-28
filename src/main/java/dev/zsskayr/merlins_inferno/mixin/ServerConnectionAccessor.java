package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Somebody hanging by a Verdant Vine is not to be put out for flying. */
@Mixin(ServerGamePacketListenerImpl.class)
public interface ServerConnectionAccessor {
    @Accessor("aboveGroundTickCount") void merlins_inferno$setAboveGroundTicks(int ticks);
}
