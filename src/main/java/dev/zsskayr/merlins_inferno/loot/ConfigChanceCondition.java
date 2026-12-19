package dev.zsskayr.merlins_inferno.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

import dev.zsskayr.merlins_inferno.mark.prophet.ProphetConfig;
import dev.zsskayr.merlins_inferno.registry.ModLootConditions;

/**
 * A random chance whose value lives in the mod's config instead of the loot table, so it can be tuned for playtesting without a
 * data pack. {@code "key"} names the value; an unknown key never passes.
 * <ul>
 *     <li>{@code prophet_mark_pursuit}: the Mark of the Prophet from the hunting Mîkha'el.</li>
 *     <li>{@code prophet_mark_altar}: the Mark of the Prophet from the Mîkha'el called at the altar (for when it exists).</li>
 * </ul>
 */
public record ConfigChanceCondition(String key) implements LootItemCondition {
    public static final MapCodec<ConfigChanceCondition> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.STRING.fieldOf("key").forGetter(ConfigChanceCondition::key)
    ).apply(inst, ConfigChanceCondition::new));

    public static double chance(String key) {
        return switch (key) {
            case "prophet_mark_pursuit" -> ProphetConfig.settings().dropChancePursuit();
            case "prophet_mark_altar" -> ProphetConfig.settings().dropChanceAltar();
            default -> 0.0;
        };
    }

    @Override
    public boolean test(LootContext context) {
        return context.getRandom().nextDouble() < chance(this.key);
    }

    @Override
    public LootItemConditionType getType() {
        return ModLootConditions.CONFIG_CHANCE.get();
    }
}
