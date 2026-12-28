package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A wyvern's breath over something made of its kind, held in the hand: tempers it, fills the flask, and wakes what the bond gives. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CharmTemper {
    /** How bonded one's own wyvern has to be for its breath to wake the upgrade. */
    public static final CreatureBond.Friendship UPGRADES_AT = CreatureBond.Friendship.LOYAL;
    private static final double NEAR = 48, WIDE = Math.cos(Math.toRadians(35));
    private CharmTemper() {}

    @SubscribeEvent static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || player.tickCount % 10 != 0 || player.isSpectator()) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof CharmItem charm) || !wanting(stack, charm)) continue;
            List<WyvernEntity> about = level.getEntitiesOfClass(WyvernEntity.class, player.getBoundingBox().inflate(NEAR), w -> w.kind() == charm.species() && w.breathing());
            for (WyvernEntity wyvern : about) {
                if (!over(wyvern, player)) continue;
                breathedOn(level, player, stack, charm, wyvern);
                break;
            }
        }
    }
    private static boolean wanting(ItemStack stack, CharmItem charm) {
        if (!CharmItem.tempered(stack)) return true;
        if (charm.upgrades() && !CharmItem.upgraded(stack)) return true;
        return charm instanceof EmberFlaskItem && CharmItem.state(stack).fill() < CharmState.MOST;
    }
    private static boolean over(WyvernEntity wyvern, Player player) {
        Vec3 from = wyvern.mouth() != null ? wyvern.mouth() : wyvern.getEyePosition(), to = player.getBoundingBox().getCenter().subtract(from);
        double far = to.length();
        if (far > wyvern.kind().breath.reach() + 2) return false;
        // a Verdant's spring goes all round it
        return wyvern.kind() == WyvernSpecies.VERDANT || far < 4 || to.scale(1 / far).dot(wyvern.aim(1)) > WIDE;
    }
    private static void breathedOn(ServerLevel level, Player player, ItemStack stack, CharmItem charm, WyvernEntity wyvern) {
        boolean woke = false;
        if (!CharmItem.tempered(stack)) {
            CharmItem.temper(stack, level.getGameTime());
            woke = true;
        } else if (charm.upgrades() && !CharmItem.upgraded(stack) && wyvern.isOwnedBy(player) && wyvern.friendship().ordinal() >= UPGRADES_AT.ordinal()) {
            stack.set(ModDataComponents.UPGRADED.get(), true);
            woke = true;
        }
        if (charm instanceof EmberFlaskItem) CharmItem.set(stack, CharmState.MOST, CharmItem.state(stack).heat());
        if (!woke) return;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.CHARM_TEMPER.get(), SoundSource.PLAYERS, 1, 1);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(.6), player.getZ(), 20, .3, .4, .3, .06);
    }
}
