package dev.zsskayr.merlins_inferno.upgrade;

import static dev.zsskayr.merlins_inferno.upgrade.UpgradeMaterial.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.item.wyvern.Foes;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModParticles;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.entity.projectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerFlyableFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What upgraded armour does for the player in it, by how many pieces are alike. Counted anew each time, on the server; what waits is
 * kept on the player and not on the piece, so changing armour hurries nothing. The numbers are {@link UpgradeRules}'.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class UpgradeEffects {
    private UpgradeEffects() {}

    public static final ResourceKey<DamageType> CLAWS = damage("hyde_claws"), DISCHARGE = damage("tempest_discharge");
    private static final String KEPT = "merlins_inferno_upgrades", ABLAZE = "ablaze", FELL = "fell", STRUCK = "struck", STRUCK_AT = "struck_at", COUNTED = "counted", RUN_ON = "run_on", RUN = "run", RUN_AT = "run_at";

    private static ResourceKey<DamageType> damage(String name) { return ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, name)); }
    private static int strength(Player player, UpgradeMaterial material) { return UpgradeRules.strength(ArmorUpgrade.worn(player, material)); }
    private static CompoundTag kept(Player player) {
        CompoundTag all = player.getPersistentData();
        if (!all.contains(KEPT)) all.put(KEPT, new CompoundTag());
        return all.getCompound(KEPT);
    }
    private static boolean ready(Player player, UpgradeMaterial material) { return player.level().getGameTime() >= kept(player).getLong("ready_" + material.id()); }
    private static void spend(Player player, UpgradeMaterial material, int strength) {
        kept(player).putLong("ready_" + material.id(), player.level().getGameTime() + UpgradeRules.wait(material, strength == UpgradeRules.FULL));
    }

    /** A blow dealt by hand, claw or tooth, and not what follows from one: thorns, roots, blood and lightning are none. */
    static boolean blow(DamageSource source) {
        return source.getEntity() instanceof LivingEntity by && source.getDirectEntity() == by && !source.is(DamageTypes.THORNS) && !source.is(RootedEffect.DAMAGE_TYPE)
                && !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_EXPLOSION) && !source.is(DamageTypeTags.IS_FIRE)
                && !source.is(DamageTypes.MAGIC) && !source.is(DamageTypes.INDIRECT_MAGIC) && !source.is(DamageTypes.SONIC_BOOM);
    }
    /** Harm that follows from a blow. It comes from nobody's hand, so no weapon adds to it, and it takes nothing from the next blow. */
    static void wound(ServerLevel world, LivingEntity victim, Player by, ResourceKey<DamageType> type, float amount) {
        int spared = victim.invulnerableTime;
        victim.hurt(new DamageSource(world.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), null, by), amount);
        victim.invulnerableTime = spared;
    }

    // Solstice: whether they are ablaze is known before the blow, and shown as it begins
    @SubscribeEvent static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int strength = strength(player, SOLSTICE);
        CompoundTag kept = player.getPersistentData().getCompound(KEPT);
        boolean was = kept.getBoolean(ABLAZE), is = strength > 0 && player.isAlive() && UpgradeRules.ablaze(was, player.getHealth() / player.getMaxHealth(), strength == UpgradeRules.FULL);
        if (was != is) kept(player).putBoolean(ABLAZE, is);
        if (is && !was) sign(player, strength, ParticleTypes.LAVA, 8, SoundEvents.FIRECHARGE_USE, .8F);
        else if (is && player.tickCount % 12 == 0) sign(player, strength, ParticleTypes.SMALL_FLAME, 2, null, 1);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true) static void aimed(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !blow(event.getSource()) || event.getEntity() == player) return;
        // the first one struck in a tick is whom they aimed at: the rest are swept
        CompoundTag kept = kept(player);
        long now = player.level().getGameTime();
        if (kept.getLong(STRUCK_AT) == now) return;
        kept.putLong(STRUCK_AT, now);
        kept.putInt(STRUCK, event.getEntity().getId());
    }
    @SubscribeEvent static void deals(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !blow(event.getSource()) || !event.getEntity().isOnFire() || !kept(player).getBoolean(ABLAZE)) return;
        int strength = strength(player, SOLSTICE);
        if (strength > 0) event.setAmount(event.getAmount() * UpgradeRules.onBurning(strength == UpgradeRules.FULL));
    }
    /** Blood and lightning are shares of a blow that had all it was due: nothing adds to them again. */
    @SubscribeEvent(priority = EventPriority.LOWEST) static void share(LivingIncomingDamageEvent event) {
        if (event.getSource().is(CLAWS) || event.getSource().is(DISCHARGE)) event.setAmount(event.getOriginalAmount());
    }

    @SubscribeEvent static void struck(LivingDamageEvent.Post event) {
        if (!blow(event.getSource()) || !(event.getSource().getEntity() instanceof LivingEntity by) || by == event.getEntity() || by.level().isClientSide) return;
        if (by instanceof ServerPlayer player && event.getNewDamage() > 0) dealt(player, event.getEntity(), event.getNewDamage());
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive()) taken(player, by, event.getNewDamage(), event.getReduction(DamageContainer.Reduction.ABSORPTION));
    }

    private static void dealt(ServerPlayer player, LivingEntity victim, float damage) {
        CompoundTag kept = kept(player);
        int solstice = kept.getBoolean(ABLAZE) ? strength(player, SOLSTICE) : 0;
        if (solstice > 0 && !victim.fireImmune()) victim.igniteForTicks(UpgradeRules.fire(solstice == UpgradeRules.FULL));

        long now = player.level().getGameTime();
        if (kept.getLong(STRUCK_AT) != now || kept.getInt(STRUCK) != victim.getId() || kept.getLong(COUNTED) == now) return;
        kept.putLong(COUNTED, now);
        claws(player, victim, damage, kept, now);
        discharge(player, victim, damage, kept, now);
    }

    private static void claws(ServerPlayer player, LivingEntity victim, float damage, CompoundTag kept, long now) {
        int strength = strength(player, HYDE);
        if (strength == 0) return;
        int run = UpgradeRules.run(kept.getInt(RUN), kept.getInt(RUN_ON) == victim.getId(), now - kept.getLong(RUN_AT));
        kept.putInt(RUN, run);
        kept.putInt(RUN_ON, victim.getId());
        kept.putLong(RUN_AT, now);
        if (run < 3) return;
        boolean full = strength == UpgradeRules.FULL;
        Bleeding.open(victim, player, UpgradeRules.bleed(damage, full), UpgradeRules.bleeds(full));
        sign(player, strength, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), 12, ModSounds.HYDE_BITE.get(), .5F);
    }

    // Tempest. A fall counts even where it hurts nobody
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void fell(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) fell(player, event.getDistance());
    }
    @SubscribeEvent static void fell(PlayerFlyableFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) fell(player, event.getDistance());
    }
    private static void fell(ServerPlayer player, float distance) {
        if (distance >= UpgradeRules.DROP && !player.isPassenger() && strength(player, TEMPEST) > 0) kept(player).putLong(FELL, player.level().getGameTime() + UpgradeRules.CHARGED);
    }
    private static void discharge(ServerPlayer player, LivingEntity victim, float damage, CompoundTag kept, long now) {
        int strength = kept.getLong(FELL) >= now && ready(player, TEMPEST) ? strength(player, TEMPEST) : 0;
        if (strength == 0) return;
        boolean full = strength == UpgradeRules.FULL;
        List<LivingEntity> near = player.serverLevel().getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(UpgradeRules.REACH),
                one -> one != victim && Foes.hostile(player, one) && !tame(one) && one.distanceToSqr(victim) <= UpgradeRules.REACH * UpgradeRules.REACH && victim.hasLineOfSight(one));
        if (near.isEmpty()) return; // it stays in the armour for the next blow
        near.sort(Comparator.comparingDouble(victim::distanceToSqr));
        kept.remove(FELL);
        spend(player, TEMPEST, strength);
        var spark = ColorParticleOption.create(ModParticles.WYVERN_ARC.get(), 0xFF8FD8FF);
        Vec3 from = victim.getBoundingBox().getCenter();
        for (LivingEntity one : near.subList(0, Math.min(near.size(), UpgradeRules.struck(full)))) {
            Vec3 way = one.getBoundingBox().getCenter().subtract(from);
            player.serverLevel().sendParticles(spark, from.x, from.y, from.z, 0, way.x, way.y, way.z, 1); // none of them: one, at that very speed
            wound(player.serverLevel(), one, player, DISCHARGE, UpgradeRules.discharge(damage, full));
        }
        sign(player, strength, ParticleTypes.ELECTRIC_SPARK, 10, SoundEvents.TRIDENT_THUNDER.value(), .35F);
    }

    /** Somebody's animal, whoever's. */
    private static boolean tame(LivingEntity one) { return one instanceof OwnableEntity pet && pet.getOwnerUUID() != null; }

    // Boreal and Verdant answer whoever struck them
    private static void taken(ServerPlayer player, LivingEntity by, float damage, float absorbed) {
        if (!Foes.fair(player, by)) return;
        int boreal = UpgradeRules.hard(damage, player.getMaxHealth()) && ready(player, BOREAL) ? strength(player, BOREAL) : 0;
        if (boreal > 0) {
            boolean great = RootedEffect.great(by);
            if (by.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, great ? UpgradeRules.BOSS_SLOWED : UpgradeRules.SLOWED, boreal == UpgradeRules.FULL && !great ? 1 : 0), player)) {
                spend(player, BOREAL, boreal);
                sign(player, boreal, ParticleTypes.SNOWFLAKE, 16, ModSounds.ORB_HIT.get(), .8F);
            }
        }
        int verdant = damage + absorbed > 0 && !tame(by) && ready(player, VERDANT) ? strength(player, VERDANT) : 0;
        if (verdant > 0 && RootedEffect.root(by, UpgradeRules.HOLD, player)) {
            spend(player, VERDANT, verdant);
            sign(player, verdant, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSS_BLOCK.defaultBlockState()), 14, null, 1); // the roots have their own sound
        }
    }

    // Krandal
    @SubscribeEvent(priority = EventPriority.LOW) static void flew(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer player) || player.getAbilities().invulnerable) return;
        Projectile thrown = event.getProjectile();
        Vec3 way = thrown.getDeltaMovement();
        if (harmless(thrown) || thrown.getOwner() == player || way.dot(player.getBoundingBox().getCenter().subtract(thrown.position())) <= 0) return;
        if (thrown.getOwner() instanceof LivingEntity by && (RootedEffect.great(by) || !Foes.fair(player, by))) return;
        if (player.isBlocking() && way.dot(player.getLookAngle()) < 0) return; // the shield has it
        int strength = ready(player, KRANDAL) ? strength(player, KRANDAL) : 0;
        if (strength == 0) return;
        event.setCanceled(true);
        thrown.deflect(ProjectileDeflection.REVERSE, player, thrown.getOwner(), false);
        thrown.hurtMarked = true;
        spend(player, KRANDAL, strength);
        sign(player, strength, new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.KRANDAL_SCUTE.get())), 10, SoundEvents.SHIELD_BLOCK, .9F);
    }
    private static boolean harmless(Projectile thrown) {
        return thrown instanceof FishingHook || thrown instanceof Snowball || thrown instanceof ThrownEgg || thrown instanceof ThrownEnderpearl || thrown instanceof ThrownExperienceBottle;
    }

    /** The short sign on the armour that it has answered; half of it when it is weak. */
    private static void sign(ServerPlayer player, int strength, ParticleOptions what, int many, SoundEvent sound, float loud) {
        boolean full = strength == UpgradeRules.FULL;
        player.serverLevel().sendParticles(what, player.getX(), player.getY(.65), player.getZ(), full ? many : Math.max(1, many / 2), .3, .35, .3, .03);
        if (sound != null) player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, full ? loud : loud * .6F, .94F + player.getRandom().nextFloat() * .12F);
    }
}
