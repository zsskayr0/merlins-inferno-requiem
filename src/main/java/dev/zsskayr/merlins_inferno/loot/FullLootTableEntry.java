package dev.zsskayr.merlins_inferno.loot;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import dev.zsskayr.merlins_inferno.registry.ModLootEntries;

/**
 * Like {@code minecraft:loot_table}, but rolls the other table the way a chest of that table would: under its own id,
 * global loot modifiers included. A plain nested table skips them, so other mods' additions to (say) the fortress
 * chest never reach a chest that only borrows the fortress table. The roll gets a fresh context, so the outer table
 * keeps its own id for its own modifiers and nothing is modified twice.
 */
public class FullLootTableEntry extends LootPoolSingletonContainer {
    public static final MapCodec<FullLootTableEntry> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                    ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("value").forGetter(e -> e.table))
            .and(singletonFields(inst))
            .apply(inst, FullLootTableEntry::new));

    /** Stops a table that, through this entry, ends up rolling itself. */
    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final int MAX_DEPTH = 4;

    private final ResourceKey<LootTable> table;

    private FullLootTableEntry(ResourceKey<LootTable> table, int weight, int quality,
                               List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        super(weight, quality, conditions, functions);
        this.table = table;
    }

    @Override
    public LootPoolEntryType getType() {
        return ModLootEntries.FULL_TABLE.get();
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> output, LootContext context) {
        int depth = DEPTH.get();
        if (depth >= MAX_DEPTH) {
            return;
        }
        Optional<LootTable> resolved = context.getResolver().get(Registries.LOOT_TABLE, table).map(Holder::value);
        if (resolved.isEmpty()) {
            return;
        }
        LootContext own = new LootContext.Builder(context)
                .withQueriedLootTableId(table.location())
                .create(Optional.empty());
        DEPTH.set(depth + 1);
        try {
            resolved.get().getRandomItems(own, output);
        } finally {
            DEPTH.set(depth);
        }
    }

    @Override
    public void validate(ValidationContext validation) {
        if (!validation.allowsReferences()) {
            validation.reportProblem("Uses reference to " + table.location() + ", but references are not allowed");
            return;
        }
        if (validation.hasVisitedElement(table)) {
            validation.reportProblem("Table " + table.location() + " is recursively called");
            return;
        }
        super.validate(validation);
        validation.resolver().get(Registries.LOOT_TABLE, table).ifPresentOrElse(
                holder -> holder.value().validate(validation.enterElement("->{" + table.location() + "}", table)),
                () -> validation.reportProblem("Unknown loot table called " + table.location()));
    }
}
