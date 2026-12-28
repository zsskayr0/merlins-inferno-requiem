package dev.zsskayr.merlins_inferno.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What is written for each corner that goes into a buffer. */
@Mixin(BufferBuilder.class)
public interface BufferBuilderAccessor {
    @Accessor("format") VertexFormat merlins_inferno$format();
}
