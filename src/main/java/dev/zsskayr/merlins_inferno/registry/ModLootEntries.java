package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.loot.FullLootTableEntry;

public final class ModLootEntries {
    public static final DeferredRegister<LootPoolEntryType> ENTRIES =
            DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, Merlins_inferno.MODID);

    public static final DeferredHolder<LootPoolEntryType, LootPoolEntryType> FULL_TABLE =
            ENTRIES.register("full_loot_table", () -> new LootPoolEntryType(FullLootTableEntry.CODEC));

    private ModLootEntries() {
    }

    public static void register(IEventBus bus) {
        ENTRIES.register(bus);
    }
}
