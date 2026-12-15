package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * One den template and what worldgen needs to know about it, all in template-local coordinates: its size, the floor
 * layer a Hyde lies on, the layer that meets the outside ground ({@code base}: the foot of a cliff, the ground at a
 * cavern's mouth, the rim of an exposed bowl; the floor itself for a rock shelter), where a Hyde lies down, where the way
 * out leaves the den and which way that mouth faces. {@code relief} is the most the ground may rise across the footprint
 * of a den that sits on the surface; {@code drop} is how far the ground must rise behind a cliffside den.
 */
public record HydeDenTemplate(String id, HydeDenCategory category, HydeDenKind kind, int weight, BlockPos size, int floor, int base,
                              BlockPos rest, BlockPos mouth, Direction facing, int relief, int drop) {
    public static final Codec<HydeDenTemplate> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(HydeDenTemplate::id),
            Codec.STRING.xmap(HydeDenCategory::of, HydeDenCategory::id).optionalFieldOf("category", HydeDenCategory.ROCK_SHELTER)
                    .forGetter(HydeDenTemplate::category),
            Codec.STRING.xmap(HydeDenKind::of, HydeDenKind::id).fieldOf("size_class").forGetter(HydeDenTemplate::kind),
            Codec.INT.optionalFieldOf("weight", 1).forGetter(HydeDenTemplate::weight),
            BlockPos.CODEC.fieldOf("size").forGetter(HydeDenTemplate::size),
            Codec.INT.fieldOf("floor").forGetter(HydeDenTemplate::floor),
            Codec.INT.optionalFieldOf("base", -1).forGetter(HydeDenTemplate::base),
            BlockPos.CODEC.fieldOf("rest").forGetter(HydeDenTemplate::rest),
            BlockPos.CODEC.fieldOf("mouth").forGetter(HydeDenTemplate::mouth),
            Direction.CODEC.fieldOf("facing").forGetter(HydeDenTemplate::facing),
            Codec.INT.optionalFieldOf("relief", 8).forGetter(HydeDenTemplate::relief),
            Codec.INT.optionalFieldOf("drop", 0).forGetter(HydeDenTemplate::drop)
    ).apply(i, HydeDenTemplate::new));

    /** The template layer laid on the outside ground. */
    public int ground() { return base < 0 ? floor : base; }

    /** The short name after the folder: {@code cliffside_small} for {@code merlins_inferno:hyde_den/cliffside_small}. */
    public String name() { return id.substring(id.lastIndexOf('/') + 1); }

    /** What a territory built on this den records as its site. */
    public String siteId() { return category.id() + "_" + kind.id(); }

    /** The column the template turns around: its middle, so the footprint stays centred on the site whatever the rotation. */
    public BlockPos pivot() { return new BlockPos(size.getX() / 2, 0, size.getZ() / 2); }

    /** Half the longer side, rounded up: how far the footprint reaches from its middle in any rotation. */
    public int reach() { return (Math.max(size.getX(), size.getZ()) + 1) / 2; }
}
