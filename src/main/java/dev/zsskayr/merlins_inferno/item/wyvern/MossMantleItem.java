package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.network.WyvernCharmPayload;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** A Verdant's way of not being there, for whoever draws it round them: whatever hunted them loses them, until they strike. */
public class MossMantleItem extends Item {
    public static final int LASTS = 200, WAIT = 1200;
    /** Until when they are out of sight, in game time; on both sides. */
    private static final String UNTIL = "merlins_inferno_mantle_until";

    public MossMantleItem(Properties properties) { super(properties); }

    public static boolean hides(Entity one) { return left(one) > 0; }
    static int left(Entity one) {
        if (!(one instanceof Player) || !one.getPersistentData().contains(UNTIL)) return 0;
        long left = one.getPersistentData().getLong(UNTIL) - one.level().getGameTime();
        return left > LASTS ? 0 : (int) Math.max(0, left); // a clock set back does not hide them for ever
    }
    /** For so many ticks from now; none, and they are seen again. */
    public static void hide(Entity one, int ticks) {
        if (ticks > 0) one.getPersistentData().putLong(UNTIL, one.level().getGameTime() + ticks);
        else one.getPersistentData().remove(UNTIL);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.getCooldowns().addCooldown(this, WAIT);
        player.awardStat(Stats.ITEM_USED.get(this));
        if (!level.isClientSide) {
            hide(player, LASTS);
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, LASTS, 0, false, false, true));
            WyvernEntity.lost(level, player.getBoundingBox());
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.VERDANT_VANISH.get(), SoundSource.PLAYERS, .8F, 1.25F);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, WyvernCharmPayload.mantle(player, LASTS));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
    /** Server: they struck somebody. */
    static void reveal(Player player) {
        if (!hides(player)) return;
        hide(player, 0);
        var unseen = player.getEffect(MobEffects.INVISIBILITY);
        if (unseen != null && unseen.getDuration() <= LASTS && !unseen.isInfiniteDuration()) player.removeEffect(MobEffects.INVISIBILITY); // not a potion's
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.VERDANT_APPEAR.get(), SoundSource.PLAYERS, .7F, 1.25F);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, WyvernCharmPayload.mantle(player, 0));
    }
}
