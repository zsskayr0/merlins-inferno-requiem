package dev.zsskayr.merlins_inferno.block.tomb;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Lootr-style loot for a sarcophagus, used only while Lootr is installed (Lootr converts vanilla containers, not this
 * one): the loot table is kept instead of being rolled once into the shared inventory, and each player who opens the
 * sarcophagus gets their own inventory, rolled for them on their first look. Everything else (the lid, the sleeper, the
 * candles) stays shared. Saved as {@code PersonalLoot}.
 */
final class PersonalLoot {
    private final ResourceKey<LootTable> table;
    private final long seed;
    private final Map<UUID, Inventory> inventories = new HashMap<>();

    PersonalLoot(ResourceKey<LootTable> table, long seed) {
        this.table = table;
        this.seed = seed;
    }

    /** This player's inventory, rolled from the loot table the first time they open it. */
    Inventory of(Player player, SarcophagusBlockEntity owner, int size) {
        return this.inventories.computeIfAbsent(player.getUUID(), id -> {
            Inventory inventory = new Inventory(owner, NonNullList.withSize(size, ItemStack.EMPTY));
            if (owner.getLevel() instanceof ServerLevel level) {
                LootTable loot = level.getServer().reloadableRegistries().getLootTable(this.table);
                LootParams params = new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(owner.getBlockPos()))
                        .withParameter(LootContextParams.THIS_ENTITY, player)
                        .withLuck(player.getLuck())
                        .create(LootContextParamSets.CHEST);
                // a different roll per player, the same one for that player if the sarcophagus is placed again by a template
                loot.fill(inventory, params, this.seed == 0L ? level.random.nextLong() : this.seed ^ id.getLeastSignificantBits());
                owner.setChanged();
            }
            return inventory;
        });
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag out = new CompoundTag();
        out.putString("Table", this.table.location().toString());
        out.putLong("Seed", this.seed);
        ListTag players = new ListTag();
        this.inventories.forEach((id, inventory) -> {
            CompoundTag p = new CompoundTag();
            p.putUUID("Player", id);
            ContainerHelper.saveAllItems(p, inventory.items, true, registries);
            players.add(p);
        });
        out.put("Players", players);
        tag.put("PersonalLoot", out);
    }

    @Nullable
    static PersonalLoot load(CompoundTag tag, SarcophagusBlockEntity owner, int size, HolderLookup.Provider registries) {
        if (!tag.contains("PersonalLoot", Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag in = tag.getCompound("PersonalLoot");
        ResourceLocation id = ResourceLocation.tryParse(in.getString("Table"));
        if (id == null) {
            return null;
        }
        PersonalLoot loot = new PersonalLoot(ResourceKey.create(Registries.LOOT_TABLE, id), in.getLong("Seed"));
        for (Tag t : in.getList("Players", Tag.TAG_COMPOUND)) {
            CompoundTag p = (CompoundTag) t;
            Inventory inventory = new Inventory(owner, NonNullList.withSize(size, ItemStack.EMPTY));
            ContainerHelper.loadAllItems(p, inventory.items, registries);
            loot.inventories.put(p.getUUID("Player"), inventory);
        }
        return loot;
    }

    /** One player's share: a plain container that opens, closes and saves through the sarcophagus. */
    static final class Inventory implements Container {
        final SarcophagusBlockEntity owner;
        final NonNullList<ItemStack> items;

        Inventory(SarcophagusBlockEntity owner, NonNullList<ItemStack> items) {
            this.owner = owner;
            this.items = items;
        }

        @Override
        public int getContainerSize() {
            return this.items.size();
        }

        @Override
        public boolean isEmpty() {
            return this.items.stream().allMatch(ItemStack::isEmpty);
        }

        @Override
        public ItemStack getItem(int slot) {
            return this.items.get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack out = ContainerHelper.removeItem(this.items, slot, amount);
            if (!out.isEmpty()) {
                setChanged();
            }
            return out;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return ContainerHelper.takeItem(this.items, slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            this.items.set(slot, stack);
            stack.limitSize(getMaxStackSize(stack));
            setChanged();
        }

        @Override
        public void setChanged() {
            this.owner.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(this.owner, player);
        }

        @Override
        public void startOpen(Player player) {
            this.owner.startOpen(player);
        }

        @Override
        public void stopOpen(Player player) {
            this.owner.stopOpen(player);
        }

        @Override
        public void clearContent() {
            this.items.clear();
        }
    }
}
