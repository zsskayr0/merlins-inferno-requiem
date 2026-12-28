package dev.zsskayr.merlins_inferno.upgrade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.entity.hyde.FurColours;
import dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours;
import dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours;
import dev.zsskayr.merlins_inferno.registry.ModArmorMaterials;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The upgrade a piece of armour carries: what of, and in which animal's colours. No colours are those of the plainest of its kind. */
public record ArmorUpgrade(UpgradeMaterial material, List<Integer> colours) {
    public static final Codec<ArmorUpgrade> CODEC = RecordCodecBuilder.create(i -> i.group(
            UpgradeMaterial.CODEC.fieldOf("material").forGetter(ArmorUpgrade::material),
            Codec.INT.listOf().optionalFieldOf("colours", List.of()).forGetter(ArmorUpgrade::colours)).apply(i, ArmorUpgrade::new));
    public static final StreamCodec<ByteBuf, ArmorUpgrade> STREAM_CODEC = StreamCodec.composite(
            UpgradeMaterial.STREAM_CODEC, ArmorUpgrade::material, ByteBufCodecs.INT.apply(ByteBufCodecs.list(16)), ArmorUpgrade::colours, ArmorUpgrade::new);

    public ArmorUpgrade {
        colours = colours.size() == material.plain.size() ? List.copyOf(colours) : List.of();
    }

    /** What it is painted with: always as many as its material has. */
    public List<Integer> shown() { return colours.isEmpty() ? material.plain : colours; }

    /** The names of those colours, as translation keys; none for a wyvern's that kept none. */
    public List<String> names() {
        List<Integer> c = shown();
        return switch (material) {
            case KRANDAL -> new ScuteColours(c.get(0), c.get(1)).names();
            case HYDE -> List.of(new FurColours(c.get(0), c.get(1), c.get(2), c.get(3), c.get(4)).name());
            default -> colours.isEmpty() ? List.of() : new ScaleColours(c.get(0), c.get(1)).names();
        };
    }

    @Nullable public static ArmorUpgrade of(@Nullable ItemStack stack) { return stack == null ? null : stack.get(ModDataComponents.ARMOR_UPGRADE.get()); }

    /** Whether a piece takes upgrades: only those of Circle 2 do. */
    public static boolean takes(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem armor && (armor.getMaterial().is(ModArmorMaterials.LUMINITE.getKey()) || armor.getMaterial().is(ModArmorMaterials.EBONY.getKey()) || armor.getMaterial().is(ModArmorMaterials.ELDREN.getKey()));
    }

    /** How many pieces someone wears that are upgraded with it, whatever their colours and metal. */
    public static int worn(LivingEntity wearer, UpgradeMaterial material) {
        int pieces = 0;
        for (ItemStack stack : wearer.getArmorSlots()) if (takes(stack) && of(stack) instanceof ArmorUpgrade upgrade && upgrade.material == material) pieces++;
        return pieces;
    }
}
