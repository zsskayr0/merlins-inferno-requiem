package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.BorealSpikes;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.phys.AABB;

/** The blocks about a Boreal's ice as they are now, to be asked for aside while the world goes on. */
final class IceAround implements IceCarving.Around {
    private final Map<SectionPos, PalettedContainer<BlockState>> sections = new HashMap<>();
    private final Long2ByteOpenHashMap known = new Long2ByteOpenHashMap();
    private final BlockPos from;

    IceAround(Level level, BlockPos from, AABB room) {
        this.from = from;
        for (int x = (int) Math.floor(room.minX) >> 4; x <= (int) Math.floor(room.maxX) >> 4; x++) for (int z = (int) Math.floor(room.minZ) >> 4; z <= (int) Math.floor(room.maxZ) >> 4; z++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (int y = (int) Math.floor(room.minY) - 1 >> 4; y <= (int) Math.floor(room.maxY) >> 4; y++) {
                int i = level.getSectionIndexFromSectionY(y);
                if (i < 0 || i >= chunk.getSectionsCount()) continue;
                LevelChunkSection section = chunk.getSection(i);
                if (!section.hasOnlyAir()) sections.put(SectionPos.of(x, y, z), section.getStates().copy());
            }
        }
    }
    /** 1: nothing keeps it out, 2: something does, 3: and hides what is behind it. */
    private int at(int x, int y, int z) {
        int X = from.getX() + x, Y = from.getY() + y, Z = from.getZ() + z;
        long key = BlockPos.asLong(X, Y, Z);
        byte was = known.get(key);
        if (was != 0) return was;
        var section = sections.get(SectionPos.of(X >> 4, Y >> 4, Z >> 4));
        BlockState state = section == null ? null : section.get(X & 15, Y & 15, Z & 15);
        byte is = (byte) (state == null || !BorealSpikes.firm(state) ? 1 : state.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) ? 3 : 2);
        known.put(key, is);
        return is;
    }
    @Override public boolean firm(int x, int y, int z) { return at(x, y, z) > 1; }
    @Override public boolean hides(int x, int y, int z) { return at(x, y, z) > 2; }
}
