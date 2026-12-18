package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Role;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * What a Hyde knows about where it comes from and where it lives: sex, parents, mate and home. Lineage survives taming;
 * the home does not. Server data only, saved with the entity under {@code HydeKin}.
 */
public final class HydeKin {
    private Sex sex;
    private UUID mother, father, mate;
    private UUID territory;
    private Role role = Role.WANDERER;
    /** Where its territory is, so the record can be rebuilt if the registry ever lost it. */
    private BlockPos anchor;
    private int radius;
    private String site = "range", social = HydeSocial.SOLITARY_ADULT.id();
    /** True once the territory has counted it: a member it no longer lists has been let go, not forgotten. */
    private boolean registered;
    /** Ticks lived while loaded, as a wild youngster. */
    private int growth;
    /** Ticks left of a pregnancy; 0 when not expecting. */
    private int gestation;
    /** A tamed mother's litter on the way: who sired it and the coat it will have (see HydeBreeding). */
    private UUID sire;
    private String litterCoat = "";
    /** Ticks a tamed mother still rests after a birth before she can carry again. */
    private long recovery;
    /** Game time before which it does not go hunting again. */
    private long satedUntil;

    public Sex sex(UUID self) {
        // Older saves have no sex: derive one that stays the same every load.
        if (sex == null) sex = (self.getLeastSignificantBits() & 1) == 0 ? Sex.FEMALE : Sex.MALE;
        return sex;
    }
    public void sex(Sex sex) { this.sex = sex; }
    public UUID mother() { return mother; }
    public UUID father() { return father; }
    public UUID mate() { return mate; }
    public void parents(UUID mother, UUID father) { this.mother = mother; this.father = father; }
    public void mate(UUID mate) { this.mate = mate; }
    public UUID territory() { return territory; }
    public Role role() { return role; }
    public void role(Role role) { this.role = role; }
    public BlockPos anchor() { return anchor; }
    public int radius() { return radius; }
    public String site() { return site; }
    public String social() { return social; }
    public boolean registered() { return registered; }
    public void registered(boolean value) { registered = value; }
    public int growth() { return growth; }
    public void grow() { if (growth < Integer.MAX_VALUE) growth++; }
    public int gestation() { return gestation; }
    public void gestation(int ticks) { gestation = Math.max(0, ticks); }
    public UUID sire() { return sire; }
    public String litterCoat() { return litterCoat; }
    public void litter(UUID sire, String coat) { this.sire = sire; this.litterCoat = coat == null ? "" : coat; }
    public long recovery() { return recovery; }
    public void recovery(long ticks) { recovery = Math.max(0, ticks); }
    public long satedUntil() { return satedUntil; }
    public void satedUntil(long tick) { satedUntil = tick; }
    public boolean resident() { return territory != null; }

    public void settle(UUID territory, Role role, BlockPos anchor, int radius, String site, String social) {
        this.territory = territory;
        this.role = role;
        this.anchor = anchor.immutable();
        this.radius = radius;
        this.site = site;
        this.social = social;
        this.registered = false;
    }

    /** Leaves home for good: tamed, grown up and gone, or dropped by its territory. Parents and mate are kept. */
    public void unsettle() {
        territory = null;
        anchor = null;
        registered = false;
        if (role != Role.CUB && role != Role.JUVENILE) role = Role.WANDERER;
        else role = Role.JUVENILE;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (sex != null) tag.putString("Sex", sex.name());
        if (mother != null) tag.putUUID("Mother", mother);
        if (father != null) tag.putUUID("Father", father);
        if (mate != null) tag.putUUID("Mate", mate);
        tag.putString("Role", role.id());
        if (territory != null && anchor != null) {
            tag.putUUID("Territory", territory);
            tag.putLong("Anchor", anchor.asLong());
            tag.putInt("Radius", radius);
            tag.putString("Site", site);
            tag.putString("Social", social);
            tag.putBoolean("Registered", registered);
        }
        tag.putInt("Growth", growth);
        tag.putInt("Gestation", gestation);
        if (sire != null) tag.putUUID("Sire", sire);
        if (!litterCoat.isEmpty()) tag.putString("LitterCoat", litterCoat);
        if (recovery > 0) tag.putLong("Recovery", recovery);
        tag.putLong("SatedUntil", satedUntil);
        return tag;
    }

    public void load(CompoundTag tag) {
        try { sex = tag.contains("Sex") ? Sex.valueOf(tag.getString("Sex")) : null; }
        catch (IllegalArgumentException e) { sex = null; }
        mother = tag.hasUUID("Mother") ? tag.getUUID("Mother") : null;
        father = tag.hasUUID("Father") ? tag.getUUID("Father") : null;
        mate = tag.hasUUID("Mate") ? tag.getUUID("Mate") : null;
        role = tag.contains("Role") ? Role.of(tag.getString("Role")) : Role.WANDERER;
        if (tag.hasUUID("Territory")) {
            territory = tag.getUUID("Territory");
            anchor = BlockPos.of(tag.getLong("Anchor"));
            radius = tag.getInt("Radius");
            site = tag.getString("Site");
            social = tag.getString("Social");
            registered = tag.getBoolean("Registered");
        } else {
            territory = null;
            anchor = null;
            registered = false;
        }
        growth = Math.max(0, tag.getInt("Growth"));
        gestation = Math.max(0, tag.getInt("Gestation"));
        sire = tag.hasUUID("Sire") ? tag.getUUID("Sire") : null;
        litterCoat = tag.getString("LitterCoat");
        recovery = Math.max(0, tag.getLong("Recovery"));
        satedUntil = tag.getLong("SatedUntil");
    }
}
