package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

/** One of the mod's own trees, about the foot of its trunk: {x, y, z, axis} of each log, the axis 0 for y, 1 for x, 2 for z; {x, y, z} of each leaf. */
public record Tree(int[][] wood, int[][] leaves) {}
