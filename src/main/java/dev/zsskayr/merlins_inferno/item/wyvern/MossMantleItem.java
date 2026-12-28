package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.compat.OptionalCurios;
import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.network.WyvernCharmPayload;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Verdant's cloak, worn: on the back with Curios, on the chest without. Among green things it hides, mends and lets its
 * wearer through; it has a way of not being there, anywhere, and with a bonded Verdant it calls up roots. It runs on sap.
 */
public class MossMantleItem extends CharmItem implements Equipable {
    public static final int LASTS = 200;
    private static final float VANISH = 35, ROOTS = 50;
    private static final double ROOTS_REACH = 5;
    /** Until when they are out of sight, in game time; on both sides. */
    private static final String UNTIL = "merlins_inferno_mantle_until";

    public MossMantleItem(Properties properties) { super(properties); }

    @Override public WyvernSpecies species() { return WyvernSpecies.VERDANT; }

    /** The tempered mantle they have on, or nothing. */
    public static ItemStack worn(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof MossMantleItem && tempered(chest)) return chest;
        for (ItemStack stack : OptionalCurios.equipped(player)) if (stack.getItem() instanceof MossMantleItem && tempered(stack)) return stack;
        return ItemStack.EMPTY;
    }

    @Override protected void passes(ItemStack stack, Level level, Entity bearer, long ticks) {
        var at = bearer.blockPosition();
        float rate = 0;
        if (!CharmEnv.hot(level) && level.dimension() != Level.END) {
            boolean green = CharmEnv.amidGreen(level, at) || CharmEnv.onSoil(level, at);
            boolean sky = level.canSeeSky(at.above()) && (level.isDay() || level.isRaining());
            rate = green && sky ? .2F : green ? .1F : .015F;
        }
        set(stack, state(stack).fill() + rate * ticks, 0);
    }

    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.CHEST; }
    @Override public boolean canEquip(ItemStack stack, EquipmentSlot slot, LivingEntity entity) { return slot == EquipmentSlot.CHEST && !ModList.get().isLoaded("curios"); }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ModList.get().isLoaded("curios") ? InteractionResultHolder.pass(player.getItemInHand(hand)) : swapWithEquipmentSlot(this, level, player, hand);
    }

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
    /** Server: out of sight for so long, told to whoever sees them. */
    static void vanish(Player player, int ticks) {
        hide(player, ticks);
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, false, false));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, WyvernCharmPayload.mantle(player, ticks));
    }

    /** Server: the key for being gone. */
    public static void vanishKey(Player player) {
        ItemStack stack = worn(player);
        if (stack.isEmpty() || player.isSpectator() || left(player) > 20 || !spend(player, stack, VANISH)) return;
        vanish(player, LASTS);
        WyvernEntity.lost(player.level(), player.getBoundingBox());
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.MANTLE_VANISH.get(), SoundSource.PLAYERS, .8F, 1);
    }
    /** Server: the key for the roots. */
    public static void rootsKey(Player player) {
        ItemStack stack = worn(player);
        if (stack.isEmpty() || !upgraded(stack) || player.isSpectator() || !spend(player, stack, ROOTS)) return;
        ServerLevel level = (ServerLevel) player.level();
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(ROOTS_REACH, 2, ROOTS_REACH))) {
            if (one.distanceToSqr(player) > ROOTS_REACH * ROOTS_REACH) continue;
            if (Foes.hostile(player, one)) RootedEffect.root(one, 80, player);
            else if (one == player || one.isAlliedTo(player) || one instanceof net.minecraft.world.entity.OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID()))
                one.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1), player);
        }
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24;
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX() + Math.cos(a) * ROOTS_REACH, player.getY() + .2, player.getZ() + Math.sin(a) * ROOTS_REACH, 2, .1, .1, .1, 0);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.MANTLE_ROOTS.get(), SoundSource.PLAYERS, 1, 1);
    }
    /** Server: they struck somebody. */
    static void reveal(Player player) {
        player.getPersistentData().remove(MantleHandler.STILL);
        if (!hides(player)) return;
        hide(player, 0);
        var unseen = player.getEffect(MobEffects.INVISIBILITY);
        if (unseen != null && unseen.getDuration() <= LASTS && !unseen.isInfiniteDuration()) player.removeEffect(MobEffects.INVISIBILITY); // not a potion's
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.MANTLE_APPEAR.get(), SoundSource.PLAYERS, .7F, 1);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, WyvernCharmPayload.mantle(player, 0));
    }
}
