package dev.zsskayr.merlins_inferno.vessel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/**
 * What a filled vessel carries: which record it opens, and a picture of the creature for the tooltip. The creature
 * itself is never here, so copying the item copies nothing.
 */
public record SoulContents(UUID creature, UUID ticket, Component species, Optional<Component> name, Component variant,
                           int health, int maxHealth, int stamina, int maxStamina,
                           List<Component> profile) {
    public static final Codec<SoulContents> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("creature").forGetter(SoulContents::creature),
            UUIDUtil.CODEC.fieldOf("ticket").forGetter(SoulContents::ticket),
            ComponentSerialization.CODEC.fieldOf("species").forGetter(SoulContents::species),
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(SoulContents::name),
            ComponentSerialization.CODEC.fieldOf("variant").forGetter(SoulContents::variant),
            Codec.INT.fieldOf("health").forGetter(SoulContents::health),
            Codec.INT.fieldOf("max_health").forGetter(SoulContents::maxHealth),
            Codec.INT.fieldOf("stamina").forGetter(SoulContents::stamina),
            Codec.INT.fieldOf("max_stamina").forGetter(SoulContents::maxStamina),
            ComponentSerialization.CODEC.listOf().optionalFieldOf("profile", List.of()).forGetter(SoulContents::profile)
    ).apply(i, SoulContents::new));

    /** The same picture opening the record with another ticket. */
    public SoulContents withTicket(UUID fresh) {
        return new SoulContents(creature, fresh, species, name, variant, health, maxHealth, stamina, maxStamina,
                profile);
    }
}
