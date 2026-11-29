package dev.zsskayr.merlins_inferno.worldgen.feature;

import javax.annotation.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModStructureProcessorTypes;

/**
 * While a Rowanwood tree is pasted, turns a share of its trunk blocks (Rowanwood Log and Wood) into Ymir-Touched Log
 * and Wood, keeping the axis. Each block rolls on its own, from a hash of its world position and the world seed: no
 * state, so every chunk that pastes a slice of the same tree agrees on which blocks changed.
 */
public class YmirTouchedProcessor extends StructureProcessor {
    public static final MapCodec<YmirTouchedProcessor> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0, 1).fieldOf("chance").forGetter(processor -> processor.chance)
    ).apply(instance, YmirTouchedProcessor::new));

    private final float chance;
    /** The chance as a threshold on a 32-bit hash, so the roll is an integer compare. */
    private final long threshold;

    public YmirTouchedProcessor(float chance) {
        this.chance = chance;
        this.threshold = (long) (chance * 4294967296.0);
    }

    @Nullable
    @Override
    public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos offset, BlockPos pos,
            StructureTemplate.StructureBlockInfo blockInfo, StructureTemplate.StructureBlockInfo relativeBlockInfo, StructurePlaceSettings settings) {
        BlockState old = relativeBlockInfo.state();
        boolean log = old.is(ModBlocks.ROWANWOOD_LOG.get());
        if (!log && !old.is(ModBlocks.ROWANWOOD_WOOD.get())) {
            return relativeBlockInfo;
        }
        // a template is processed whole for every chunk its piece touches; only the slice being placed needs a roll
        var box = settings.getBoundingBox();
        if (box != null && !box.isInside(relativeBlockInfo.pos())) {
            return relativeBlockInfo;
        }
        // the Evergarden's alone, whichever generator pasted the tree
        if (!(level instanceof WorldGenLevel world) || world.getLevel().dimension() != dev.zsskayr.merlins_inferno.portal.EvergardenDimension.LEVEL) {
            return relativeBlockInfo;
        }
        long seed = world.getSeed();
        if (YmirTouchedRoll.roll(seed, relativeBlockInfo.pos().getX(), relativeBlockInfo.pos().getY(), relativeBlockInfo.pos().getZ()) >= threshold) {
            return relativeBlockInfo;
        }
        BlockState touched = (log ? ModBlocks.YMIR_TOUCHED_LOG : ModBlocks.YMIR_TOUCHED_WOOD).get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, old.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS));
        return new StructureTemplate.StructureBlockInfo(relativeBlockInfo.pos(), touched, relativeBlockInfo.nbt());
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return ModStructureProcessorTypes.YMIR_TOUCHED.get();
    }
}
