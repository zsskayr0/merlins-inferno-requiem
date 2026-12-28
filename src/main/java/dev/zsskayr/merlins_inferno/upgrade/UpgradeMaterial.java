package dev.zsskayr.merlins_inferno.upgrade;

import com.mojang.serialization.Codec;
import dev.zsskayr.merlins_inferno.entity.hyde.FurColours;
import dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** What a piece of Circle 2 armour can be upgraded with. The rules and the art: merlins_inferno_docs/docs/armor_upgrades/spec.md. */
public enum UpgradeMaterial implements StringRepresentable {
    SOLSTICE(0x3B373D, 0x8A231D), BOREAL(0x34476A, 0x2C4270), TEMPEST(0x7A3420, 0xB8682E), VERDANT(0x2D4F41, 0x8B4D4B),
    KRANDAL(ScuteColours.PLAIN.hide(), ScuteColours.PLAIN.plates()), HYDE(FurColours.PLAIN.list());

    public static final Codec<UpgradeMaterial> CODEC = StringRepresentable.fromEnum(UpgradeMaterial::values);
    public static final StreamCodec<ByteBuf, UpgradeMaterial> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[Math.floorMod(i, values().length)], UpgradeMaterial::ordinal);

    /** Its colours when what it was made of kept none: a wyvern's body and wings, a Krandal's hide and plates, a Hyde's {@link FurColours}. */
    public final List<Integer> plain;

    UpgradeMaterial(int first, int second) { this(List.of(first, second)); }
    UpgradeMaterial(List<Integer> plain) { this.plain = plain; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    @Override public String getSerializedName() { return id(); }
    /** A bone of the upgraded models that is of an upgrade and not of the metal: they are named after their material. */
    public static boolean isPart(String bone) {
        for (UpgradeMaterial material : values()) if (bone.startsWith(material.id() + "_")) return true;
        return false;
    }
    public Component title() { return Component.translatable("upgrade.merlins_inferno." + id()); }
}
