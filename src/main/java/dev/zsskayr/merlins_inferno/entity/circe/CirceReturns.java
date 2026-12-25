package dev.zsskayr.merlins_inferno.entity.circe;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The houses whose mistress is dead, and since when. At the dawn of the {@value #DAYS}rd day she and her beasts are back:
 * if nobody is near then, as soon as somebody is.
 */
public final class CirceReturns extends SavedData {
    public static final int DAYS = 3;
    private static final long DAY = 24000;
    private static final String NAME = "merlins_inferno_circe_returns";
    private static final SavedData.Factory<CirceReturns> FACTORY = new SavedData.Factory<>(CirceReturns::new, CirceReturns::load, null);

    /** The day she fell, and the world's age then. */
    record Fall(long day, long age) {}

    private final Map<CirceHouse, Fall> fallen = new HashMap<>();

    public static CirceReturns get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /**
     * Nights slept through count, as they bring the dawn. The world's age decides alone where the sun stands still or was
     * set back, or she would never return.
     */
    static boolean due(long fellOn, long fellAt, long time, long age) {
        return time / DAY - fellOn >= DAYS || age - fellAt >= DAYS * DAY;
    }

    void fell(CirceHouse house, ServerLevel level) {
        this.fallen.put(house, new Fall(level.getDayTime() / DAY, level.getGameTime()));
        setDirty();
    }

    /** Asked now and then: brings home whoever is due. */
    public void tick(ServerLevel level) {
        for (Iterator<Map.Entry<CirceHouse, Fall>> all = this.fallen.entrySet().iterator(); all.hasNext();) {
            Map.Entry<CirceHouse, Fall> one = all.next();
            if (!due(one.getValue().day(), one.getValue().age(), level.getDayTime(), level.getGameTime()) || !one.getKey().loaded(level)) continue;
            all.remove();
            setDirty();
            one.getKey().comeHome(level);
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        this.fallen.forEach((house, fall) -> {
            CompoundTag one = house.save();
            one.putLong("Day", fall.day());
            one.putLong("Age", fall.age());
            list.add(one);
        });
        tag.put("Fallen", list);
        return tag;
    }

    static CirceReturns load(CompoundTag tag, HolderLookup.Provider registries) {
        CirceReturns returns = new CirceReturns();
        for (Tag one : tag.getList("Fallen", Tag.TAG_COMPOUND)) {
            CompoundTag fall = (CompoundTag) one;
            returns.fallen.put(CirceHouse.load(fall), new Fall(fall.getLong("Day"), fall.getLong("Age")));
        }
        return returns;
    }
}
