package dev.zsskayr.merlins_inferno.grimmorium.knowledge;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.event.BossChestAccess;
import dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumConfig;
import dev.zsskayr.merlins_inferno.grimmorium.knowledge.KnowledgeData.Kind;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The server side of what each player knows. Most of it is read from the vanilla statistics (items picked up or crafted,
 * creatures killed), so it is there for worlds that began before the book did. The rest is noted as it happens: the
 * mod's items in the inventory, the mod's creatures in sight, bosses hurt and beaten, and the dimension, biome and
 * structures underfoot. Whatever changed is sent to the player a moment later, and never anyone else's.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class KnowledgeTracker {
    private static final String MOD = Merlins_inferno.MODID;
    /** How often, in ticks, the inventory and the creatures in sight are looked at, and where the player stands. */
    private static final int LOOK_TICKS = 20, PLACE_TICKS = 60;
    /** How near a creature must be, in blocks, to count as seen. */
    private static final double SIGHT = 16;
    /** What each player was last sent, to send only when it changes. Not worth saving: a login sends it again. */
    private static final Map<UUID, Knowledge> SENT = new ConcurrentHashMap<>();
    private static final Set<UUID> DIRTY = ConcurrentHashMap.newKeySet();

    private KnowledgeTracker() {}

    /** All the player knows, now. */
    public static Knowledge of(ServerPlayer player) {
        KnowledgeData data = KnowledgeData.of(player);
        var stats = player.getStats();
        Set<String> items = new HashSet<>(data.items());
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(MOD) || items.contains(id.toString())) continue;
            if (stats.getValue(Stats.ITEM_PICKED_UP.get(item)) > 0 || stats.getValue(Stats.ITEM_CRAFTED.get(item)) > 0)
                items.add(id.toString());
        }
        Map<String, Integer> kills = new HashMap<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!id.getNamespace().equals(MOD)) continue;
            int n = stats.getValue(Stats.ENTITY_KILLED.get(type));
            if (n > 0) kills.put(id.toString(), n);
        }
        return new Knowledge(ProgressionHelper.circle(player.server), data.revealed() || GrimmoriumConfig.revealAll(),
                Set.copyOf(items), Map.copyOf(kills), data.seen(), data.faced(), data.mastered(), data.places(), data.pages(),
                data.notes());
    }

    /** Sends the whole of it, as when the book is opened or the player joins. */
    public static void send(ServerPlayer player) {
        Knowledge k = of(player);
        SENT.put(player.getUUID(), k);
        PacketDistributor.sendToPlayer(player, new KnowledgeNetwork.Sync(k, false));
    }

    /** Something may have been learned: it is looked at on the player's next tick. */
    public static void touch(ServerPlayer player) { DIRTY.add(player.getUUID()); }

    // ---- what happens

    @SubscribeEvent static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player);
    }

    @SubscribeEvent static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
        DIRTY.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent static void pickedUp(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer player && ours(event.getOriginalStack())) touch(player);
    }

    @SubscribeEvent static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ours(event.getCrafting())) touch(player);
    }

    @SubscribeEvent static void smelted(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ours(event.getSmelting())) touch(player);
    }

    /** A boss hurt by a player is one they have faced. */
    @SubscribeEvent static void hurt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!boss(victim.getType()) || !(BossChestAccess.culprit(event.getSource()) instanceof ServerPlayer player)) return;
        if (KnowledgeData.add(player, Kind.FACED, id(victim.getType()))) touch(player);
    }

    /** A boss beaten counts for everyone who hurt it, as its chest does; any kill of the mod's creatures is counted. */
    @SubscribeEvent static void died(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).getNamespace().equals(MOD)) return;
        if (boss(dead.getType())) {
            Set<UUID> who = new HashSet<>(BossChestAccess.participants(dead));
            if (BossChestAccess.culprit(event.getSource()) instanceof ServerPlayer killer) who.add(killer.getUUID());
            for (UUID uuid : who)
                if (level.getServer().getPlayerList().getPlayer(uuid) instanceof ServerPlayer player
                        && KnowledgeData.add(player, Kind.MASTERED, id(dead.getType()))) touch(player);
        }
        if (BossChestAccess.culprit(event.getSource()) instanceof ServerPlayer killer) touch(killer);
    }

    @SubscribeEvent static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        int age = player.tickCount;
        if (age % LOOK_TICKS == 0) {
            look(player, level);
            inventory(player);
        }
        if (age % PLACE_TICKS == 0) place(player, level);
        if (DIRTY.remove(player.getUUID())) update(player);
    }

    // ---- looking about

    private static void inventory(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (ours(stack) && KnowledgeData.add(player, Kind.ITEMS, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()))
                touch(player);
        }
    }

    private static void look(ServerPlayer player, ServerLevel level) {
        Set<String> seen = KnowledgeData.of(player).seen();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SIGHT),
                e -> e != player && e.isAlive() && !e.isInvisible())) {
            String id = id(e.getType());
            // nobody has to kill one of their own to know it
            if (e instanceof CreatureMount mount && mount.owned() && mount.isOwnedBy(player) && KnowledgeData.add(player, Kind.FACED, id)) touch(player);
            if (!id.startsWith(MOD + ":") || seen.contains(id) || !player.hasLineOfSight(e)) continue;
            if (KnowledgeData.add(player, Kind.SEEN, id)) touch(player);
        }
    }

    private static void place(ServerPlayer player, ServerLevel level) {
        BlockPos pos = player.blockPosition();
        boolean learned = KnowledgeData.add(player, Kind.PLACES, "dimension:" + level.dimension().location());
        var biome = level.getBiome(pos).unwrapKey();
        // The mod's own biomes anywhere, and vanilla ones only inside the mod's dimensions, as the Oblivion's Nether lands.
        if (biome.isPresent() && (biome.get().location().getNamespace().equals(MOD)
                || level.dimension().location().getNamespace().equals(MOD)))
            learned |= KnowledgeData.add(player, Kind.PLACES, "biome:" + biome.get().location());
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            ResourceLocation id = structures.getKey(structure);
            if (id == null || !id.getNamespace().equals(MOD)) continue;
            if (!level.structureManager().getStructureWithPieceAt(pos, structure).isValid()) continue;
            learned |= KnowledgeData.add(player, Kind.PLACES, "structure:" + id);
        }
        if (learned) touch(player);
    }

    /** Sends what changed since the last send, if anything did. */
    private static void update(ServerPlayer player) {
        Knowledge now = of(player), before = SENT.get(player.getUUID());
        if (before != null && !now.differs(before)) return;
        SENT.put(player.getUUID(), now);
        PacketDistributor.sendToPlayer(player, new KnowledgeNetwork.Sync(now, before != null && now.addsTo(before)));
    }

    // ---- helpers

    private static boolean ours(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(MOD);
    }

    public static boolean boss(EntityType<?> type) {
        return type.is(ModTags.EntityTypes.REWARD_CHEST_BOSSES) || type.is(ModTags.EntityTypes.BOSS_COMPASS_TARGETS);
    }

    private static String id(EntityType<?> type) { return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(); }
}
