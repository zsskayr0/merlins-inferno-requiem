package dev.zsskayr.merlins_inferno.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModTags;

/**
 * Who may open a boss's reward chest: only the players who hurt the boss (by their own blow, a projectile of theirs, or a tamed
 * animal of theirs). With Lootr each player who opens the chest rolls its loot for themselves, so without this anyone brought
 * along to open it would get their own roll - a Mark of the Prophet farmed by bringing friends. Applies to every boss of the
 * {@code merlins_inferno:reward_chest_bosses} tag ({@link BossRewardChestHandler}).
 * <ul>
 *     <li>The boss keeps its participants ({@link ModAttachments#BOSS_PARTICIPANTS}, saved with it).</li>
 *     <li>When its chest is placed, they are written down for that chest, per dimension ({@link Ledger}).</li>
 *     <li>Anyone else who tries to open it is turned away with a message, and nothing is rolled for them.</li>
 * </ul>
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class BossChestAccess {
    private BossChestAccess() {
    }

    /** The players who hurt {@code boss} so far. */
    public static Set<UUID> participants(LivingEntity boss) {
        return Set.copyOf(boss.getData(ModAttachments.BOSS_PARTICIPANTS));
    }

    /** The player behind a blow: the attacker, a projectile's owner (already resolved by the source), or a pet's owner. */
    @Nullable
    public static Player culprit(DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker instanceof Player player) {
            return player;
        }
        if (attacker instanceof OwnableEntity pet && pet.getOwner() instanceof Player owner) {
            return owner;
        }
        return null;
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity boss = event.getEntity();
        if (boss.level().isClientSide || event.getNewDamage() <= 0.0F || !boss.getType().is(ModTags.EntityTypes.REWARD_CHEST_BOSSES)) {
            return;
        }
        Player player = culprit(event.getSource());
        if (player != null && !player.isSpectator()) {
            boss.getData(ModAttachments.BOSS_PARTICIPANTS).add(player.getUUID());
        }
    }

    /** Writes down who may open the reward chest just placed at {@code chest}. */
    public static void record(ServerLevel level, BlockPos chest, Set<UUID> participants) {
        Ledger ledger = Ledger.get(level);
        ledger.chests.put(chest.asLong(), Set.copyOf(participants));
        ledger.setDirty();
    }

    @SubscribeEvent
    static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Ledger ledger = Ledger.get(level);
        long key = event.getPos().asLong();
        Set<UUID> allowed = ledger.chests.get(key);
        if (allowed == null) {
            return;
        }
        if (!(level.getBlockState(event.getPos()).getBlock() instanceof ChestBlock)) {
            ledger.chests.remove(key); // the chest is gone: forget it
            ledger.setDirty();
            return;
        }
        if (!mayOpen(allowed, event.getEntity().getUUID())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            event.getEntity().displayClientMessage(Component.translatable("message.merlins_inferno.boss_chest.not_participant"), true);
        }
    }

    /** Only a player who fought the boss opens its chest. */
    public static boolean mayOpen(Set<UUID> participants, UUID player) {
        return participants.contains(player);
    }

    /** The boss chests of one dimension and who may open each. */
    public static final class Ledger extends SavedData {
        private static final String NAME = "merlins_inferno_boss_chests";
        record Entry(long pos, Set<UUID> participants) {
            static final Codec<Entry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                    Codec.LONG.fieldOf("pos").forGetter(Entry::pos),
                    UUIDUtil.STRING_CODEC.listOf().<Set<UUID>>xmap(HashSet::new, ArrayList::new).fieldOf("participants").forGetter(Entry::participants)
            ).apply(inst, Entry::new));
        }
        static final Codec<List<Entry>> CODEC = Entry.CODEC.listOf();

        final Map<Long, Set<UUID>> chests = new HashMap<>();

        public static Ledger get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Ledger::new, Ledger::load), NAME);
        }

        /** Who may open the chest at {@code pos}, or {@code null} if it is not a boss chest. */
        @Nullable
        public Set<UUID> participants(BlockPos pos) {
            return this.chests.get(pos.asLong());
        }

        static Ledger load(CompoundTag tag, HolderLookup.Provider registries) {
            Ledger ledger = new Ledger();
            ledger.read(tag.get("chests"));
            return ledger;
        }

        void read(@Nullable Tag list) {
            if (list != null) {
                CODEC.parse(NbtOps.INSTANCE, list).result().ifPresent(entries -> entries.forEach(e -> this.chests.put(e.pos(), Set.copyOf(e.participants()))));
            }
        }

        Tag write() {
            List<Entry> entries = new ArrayList<>();
            this.chests.forEach((pos, who) -> entries.add(new Entry(pos, who)));
            return CODEC.encodeStart(NbtOps.INSTANCE, entries).getOrThrow();
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.put("chests", this.write());
            return tag;
        }
    }
}
