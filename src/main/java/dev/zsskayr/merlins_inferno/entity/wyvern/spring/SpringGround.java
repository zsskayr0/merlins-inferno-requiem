package dev.zsskayr.merlins_inferno.entity.wyvern.spring;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What spring needs to know of the world it grows over, and the one way it changes it. */
public interface SpringGround {
    record Change(BlockPos at, BlockState to) {}

    BlockState at(BlockPos at);
    /** Loaded, and inside the world. */
    boolean there(BlockPos at);
    /** Nothing solid or wet in it: spring can creep through. */
    boolean open(BlockPos at, BlockState state);
    boolean is(BlockState state, TagKey<Block> tag);
    boolean sturdy(BlockPos at, BlockState state, Direction face);
    /** Whether a plant would last there. */
    boolean lives(BlockPos at, BlockState plant);
    /** Too near to something that was built. */
    boolean spared(BlockPos at);
    /** Part of what the world itself was generated with: a village, a temple. */
    boolean ruin(BlockPos at);
    int light(BlockPos at);
    boolean sky(BlockPos at);
    List<Block> flowers();
    /** All of it or none: false when whoever watches over the place will not have it. */
    boolean put(List<Change> all);
}
