package dev.zsskayr.merlins_inferno.entity.creature.editor;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

/**
 * All that the Beast Editor can change of a creature, at one moment. The server writes it from the creature; the editor
 * sends one back with what it wants changed, and says which parts of it count ({@code *} bits). Undoing everything and
 * pasting are no more than that with several parts at once.
 */
public final class BeastSheet {
    public static final int NAME = 1, COAT = 1 << 1, SEX = 1 << 2, AGE = 1 << 3, NATURE = 1 << 4, HEALTH = 1 << 5, STAMINA = 1 << 6,
            HUNGER = 1 << 7, SHIELD = 1 << 8, LITTER = 1 << 9, ROUNDS = 1 << 10, OWNER = 1 << 11, BOND = 1 << 12, ORDER = 1 << 13,
            HUNTING = 1 << 14, STAYS = 1 << 15;
    /** Not a part: asks for a new coat, sex, age and nature, whatever the sheet says. */
    public static final int RANDOM = 1 << 16;
    public static final int NAME_LENGTH = 32;

    /** Empty when it has none of its own. */
    public String name = "";
    /** Its colours: {@code WyvernCoat#id}, {@code HydeCoat#id} or {@code KrandalCoat#id}. */
    public String dyes = "";
    public boolean female;
    /** Ticks lived, or -1 for a species that does not age yet. */
    public long age = -1;
    /** {@code Individuality#encode}. */
    public String nature = "";
    /** Shares of what it can hold, so they mean the same whatever its age and traits come to. */
    public float health, stamina;
    /** 0 to 100. */
    public float hunger;
    public boolean shielded;
    /** Ticks to the birth, 0 when none is on its way, -1 for a species that does not bear young. */
    public int litter = -1;
    /** Rounds of its taming already won by the one editing it, or -1 for a species tamed otherwise. */
    public int rounds = -1;
    /** Null in the wild. */
    public UUID owner;
    public int bond, order;
    public boolean hunting, stays;

    public BeastSheet copy() {
        BeastSheet s = new BeastSheet();
        s.take(this, -1);
        return s;
    }

    /** Takes these parts from another. */
    public void take(BeastSheet from, int parts) {
        if ((parts & NAME) != 0) name = from.name;
        if ((parts & COAT) != 0) dyes = from.dyes;
        if ((parts & SEX) != 0) female = from.female;
        if ((parts & AGE) != 0) age = from.age;
        if ((parts & NATURE) != 0) nature = from.nature;
        if ((parts & HEALTH) != 0) health = from.health;
        if ((parts & STAMINA) != 0) stamina = from.stamina;
        if ((parts & HUNGER) != 0) hunger = from.hunger;
        if ((parts & SHIELD) != 0) shielded = from.shielded;
        if ((parts & LITTER) != 0) litter = from.litter;
        if ((parts & ROUNDS) != 0) rounds = from.rounds;
        if ((parts & OWNER) != 0) owner = from.owner;
        if ((parts & BOND) != 0) bond = from.bond;
        if ((parts & ORDER) != 0) order = from.order;
        if ((parts & HUNTING) != 0) hunting = from.hunting;
        if ((parts & STAYS) != 0) stays = from.stays;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(name, 256);
        buf.writeUtf(dyes, 256);
        buf.writeLong(age);
        buf.writeUtf(nature, 256);
        buf.writeFloat(health);
        buf.writeFloat(stamina);
        buf.writeFloat(hunger);
        buf.writeInt(litter);
        buf.writeByte(rounds);
        buf.writeBoolean(owner != null);
        if (owner != null) buf.writeUUID(owner);
        buf.writeByte(bond);
        buf.writeByte(order);
        buf.writeByte((female ? 1 : 0) | (shielded ? 2 : 0) | (hunting ? 4 : 0) | (stays ? 8 : 0));
    }

    public static BeastSheet read(FriendlyByteBuf buf) {
        BeastSheet s = new BeastSheet();
        s.name = buf.readUtf(256);
        s.dyes = buf.readUtf(256);
        s.age = buf.readLong();
        s.nature = buf.readUtf(256);
        s.health = buf.readFloat();
        s.stamina = buf.readFloat();
        s.hunger = buf.readFloat();
        s.litter = buf.readInt();
        s.rounds = buf.readByte();
        s.owner = buf.readBoolean() ? buf.readUUID() : null;
        s.bond = buf.readByte();
        s.order = buf.readByte();
        int is = buf.readByte();
        s.female = (is & 1) != 0;
        s.shielded = (is & 2) != 0;
        s.hunting = (is & 4) != 0;
        s.stays = (is & 8) != 0;
        return s;
    }

    /** The name as it may be kept, or null when it may not. An empty one takes the name away. */
    public static String properName(String name) {
        String s = name.strip();
        return s.length() <= NAME_LENGTH && s.codePoints().noneMatch(c -> !writable(c)) ? s : null;
    }
    public static boolean writable(int c) { return !Character.isISOControl(c) && c != 167 && Character.getType(c) != Character.FORMAT; }

    /** A number off the wire: held to its range, and its lowest when it is none at all. */
    static double held(double value, double least, double most) { return Double.isNaN(value) ? least : Math.clamp(value, least, most); }
}
