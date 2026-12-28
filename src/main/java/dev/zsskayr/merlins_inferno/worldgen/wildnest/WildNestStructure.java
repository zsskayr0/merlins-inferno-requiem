package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenChunkGenerator;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSite;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests.Kind;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** A wild nest of one kind of wyvern, in one size. Which stands where is {@link WildNestPlacement}'s; one is only built where that says so, in the Evergarden. */
public class WildNestStructure extends Structure {
    private static final Codec<Integer> SIZE = Codec.STRING.comapFlatMap(s -> WildNests.SIZES.contains(s) ? DataResult.success(WildNests.SIZES.indexOf(s)) : DataResult.error(() -> "There is no " + s), WildNests.SIZES::get);
    public static final MapCodec<WildNestStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(settingsCodec(i),
            WildNestPlacement.named(Kind.values(), k -> k.name().toLowerCase(Locale.ROOT)).fieldOf("kind").forGetter(s -> s.kind),
            SIZE.fieldOf("size").forGetter(s -> s.size)).apply(i, WildNestStructure::new));

    private final Kind kind;
    private final int size;

    public WildNestStructure(StructureSettings settings, Kind kind, int size) {
        super(settings);
        this.kind = kind;
        this.size = size;
    }

    @Override public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!(context.chunkGenerator() instanceof EvergardenChunkGenerator)) return Optional.empty();
        WildNestPlacement placement = WildNestPlacement.of(context.registryAccess());
        NestSite site = placement == null ? null : placement.starts(context.seed(), context.chunkPos());
        if (site == null || site.kind() != kind || site.size() != size) return Optional.empty();
        return Optional.of(new GenerationStub(new BlockPos(site.x(), site.y() + 5, site.z()), builder -> builder.addPiece(new WildNestPiece(site))));
    }

    @Override public StructureType<?> type() { return WildNestContent.STRUCTURE.get(); }
}
