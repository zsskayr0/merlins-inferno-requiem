package dev.zsskayr.merlins_inferno.portal;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** The arrival portals built in Oblivion (the lower-left interior block of each), so later arrivals reuse the nearest. */
public class OblivionPortals extends SavedData {
    private static final String KEY = "merlins_inferno_oblivion_portals";
    private static final SavedData.Factory<OblivionPortals> FACTORY = new SavedData.Factory<>(OblivionPortals::new, OblivionPortals::load, null);

    private final List<BlockPos> portals = new ArrayList<>();
    private final List<Link> links = new ArrayList<>();

    /** An Oblivion sword raised for an Ancient Battlefield: its portal (lower-left interior block) and where the island's own portal stands in the Nether, with the spot to come out at. */
    public record Link(BlockPos portal, BlockPos nether, BlockPos exit) {
    }

    public static OblivionPortals get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    private static OblivionPortals load(CompoundTag tag, HolderLookup.Provider registries) {
        OblivionPortals data = new OblivionPortals();
        for (long packed : tag.getLongArray("portals")) {
            data.portals.add(BlockPos.of(packed));
        }
        for (Tag t : tag.getList("links", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            data.links.add(new Link(BlockPos.of(c.getLong("portal")), BlockPos.of(c.getLong("nether")), BlockPos.of(c.getLong("exit"))));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("portals", portals.stream().mapToLong(BlockPos::asLong).toArray());
        ListTag list = new ListTag();
        for (Link link : links) {
            CompoundTag c = new CompoundTag();
            c.putLong("portal", link.portal().asLong());
            c.putLong("nether", link.nether().asLong());
            c.putLong("exit", link.exit().asLong());
            list.add(c);
        }
        tag.put("links", list);
        return tag;
    }

    public List<Link> links() {
        return links;
    }

    public void addLink(Link link) {
        links.removeIf(l -> l.portal().equals(link.portal()));
        links.add(link);
        setDirty();
    }

    /** The link of the sword whose portal contains {@code pos} (a block of its opening, up to 21 tall and 21 wide), or null. */
    public Link linkAt(BlockPos pos) {
        for (Link link : links) {
            BlockPos p = link.portal();
            if (Math.abs(pos.getX() - p.getX()) <= 22 && Math.abs(pos.getZ() - p.getZ()) <= 1
                    && pos.getY() >= p.getY() - 1 && pos.getY() <= p.getY() + 22) {
                return link;
            }
        }
        return null;
    }

    public List<BlockPos> all() {
        return portals;
    }

    public void add(BlockPos pos) {
        portals.add(pos);
        setDirty();
    }

    public void remove(BlockPos pos) {
        if (portals.remove(pos)) {
            setDirty();
        }
    }
}
