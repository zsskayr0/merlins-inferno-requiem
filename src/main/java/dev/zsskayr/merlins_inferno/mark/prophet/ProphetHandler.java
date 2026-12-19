package dev.zsskayr.merlins_inferno.mark.prophet;

import javax.annotation.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import dev.zsskayr.merlins_inferno.block.LyriumRadiance;
import dev.zsskayr.merlins_inferno.entity.EliasEntity;
import dev.zsskayr.merlins_inferno.entity.SacredPriestEntity;
import dev.zsskayr.merlins_inferno.entity.celestial.CelestialBossEntity;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModTags;

/**
 * The Mark of the Prophet on its bearer: the communion with Lyrium, the Fervor and the Silence of El. The Divine Smite itself is
 * {@link DivineSmite}.
 * <ul>
 *     <li><b>Communion:</b> Sanctified never harms the bearer ({@code effect.SanctifiedEffect}); Lyrium is their relic and feeds
 *     the Fervor out of combat ({@link Fervor}); the followers of El no longer hunt them (their own targeting goals).</li>
 *     <li><b>Fervor:</b> the attachment is the truth. It is shown as Sanctified on the bearer, and that display is marked as the
 *     Mark's own (ambient, short), so taking the Mark off removes only it. While the Mark is borne no other Sanctified takes hold
 *     on the bearer: their Sanctified is their Fervor, and the +8% per level against the undead reads the Fervor directly
 *     ({@code SanctifiedCombatHandler}), so neither milk, a geode nor someone else's blade moves it.</li>
 *     <li><b>Consecration:</b> each blow (and, by default, each projectile) of the bearer raises the target's Sanctified by one, up
 *     to {@link ProphetSettings#consecrationCap}, at most once per {@link ProphetSettings#consecrationRaiseTicks}; a fresh one gives
 *     embers, once per foe until a Smite consumes it. The damage of every landed blow goes into the Echo of Punishment
 *     ({@link EchoLedger}). Thorns do neither.</li>
 *     <li><b>Aegis:</b> a heavy blow, with Fervor to pay, is cut ({@link Aegis}); never a death save.</li>
 *     <li><b>Rebuke:</b> the Smite's key held ({@link DivineSmite}, {@link Rebuke}); rebuking a follower of El weighs as a blow.</li>
 *     <li><b>Silence of El:</b> killing a follower of El ({@code merlins_inferno:sinful_kills}) in a feud the bearer started, or
 *     with no feud, unprovoked ({@link Feuds}). The bearer's pets act and kill for them. Never for the Sacred Priest guarding a
 *     sleeping altar, Elias or the named angels: the road through the Circles needs them dead.</li>
 * </ul>
 */
public class ProphetHandler {
    private static final int SECOND = 20;
    private static final int PRUNE_INTERVAL = 200;
    /** The display's length; with its ambient flag, what tells the Mark's own Sanctified from anyone else's. */
    static final int DISPLAY_TICKS = 60;
    private static final TextColor SILENCE_COLOR = TextColor.fromRgb(0xA9B8CF);

    /** Who started what between the bearers and the faithful. Server memory only. */
    static final Feuds FEUDS = new Feuds();

    // --- every second ---

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || player.tickCount % SECOND != 0) {
            return;
        }
        // The Silence runs out only while its player is in the world, Mark or not.
        int silence = player.getData(ProphetAttachments.SILENCE_TICKS);
        if (silence > 0) {
            player.setData(ProphetAttachments.SILENCE_TICKS, Math.max(0, silence - SECOND));
        }
        tickSecond(player);
    }

    /** One second of the Mark; public so the game tests can step it. */
    public static void tickSecond(Player player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!ProphetMark.bears(player)) {
            release(player);
            return;
        }
        ProphetSettings s = ProphetMark.settings();
        long now = level.getServer().overworld().getGameTime();
        Fervor fervor = ProphetMark.fervor(player);
        if (ProphetMark.silenced(player)) {
            fervor.quench();
        } else if (ProphetMark.inCombat(player, now, s)) {
            fervor.enterCombat();
        } else {
            fervor.tickOutOfCombat(now, ProphetMark.relic(player), s);
        }
        ProphetMark.save(player, fervor);
        display(player, fervor.level());
    }

    /** Whether this Sanctified is the Mark's display of the Fervor (and not anyone else's). */
    static boolean isDisplay(@Nullable MobEffectInstance instance) {
        return instance != null && instance.isAmbient() && !instance.isInfiniteDuration() && instance.getDuration() <= DISPLAY_TICKS;
    }

    /** Puts the Fervor on show as Sanctified at its level, or takes it off at 0. Any other Sanctified on the bearer gives way. */
    public static void display(Player player, int level) {
        MobEffectInstance current = player.getEffect(ModEffects.SANCTIFIED);
        if (level <= 0) {
            if (current != null) {
                player.removeEffect(ModEffects.SANCTIFIED);
            }
            return;
        }
        int amplifier = level - 1;
        if (current == null || !isDisplay(current) || current.getAmplifier() != amplifier || current.getDuration() < DISPLAY_TICKS / 2) {
            if (current != null) {
                player.removeEffect(ModEffects.SANCTIFIED);
            }
            player.addEffect(new MobEffectInstance(ModEffects.SANCTIFIED, DISPLAY_TICKS, amplifier, true, true, true));
        }
    }

    /**
     * The player bears no Prophet's Mark (never did, or a Scroll of Splitter took it): no Fervor is left behind, and the display
     * goes with it - only the display: a Sanctified from anything else stays (a geode, a blade, Lyrium in hand once the Mark is gone).
     */
    private static void release(Player player) {
        if (player.getData(ProphetAttachments.FERVOR) != 0 || player.getData(ProphetAttachments.EMBERS) != 0) {
            player.setData(ProphetAttachments.FERVOR, 0);
            player.setData(ProphetAttachments.EMBERS, 0);
        }
        if (isDisplay(player.getEffect(ModEffects.SANCTIFIED))) {
            player.removeEffect(ModEffects.SANCTIFIED);
        }
    }

    /** While the Mark is borne, only its own display of the Fervor is the bearer's Sanctified. */
    @SubscribeEvent
    public void onEffectApplicable(MobEffectEvent.Applicable event) {
        MobEffectInstance instance = event.getEffectInstance();
        if (instance != null && instance.is(ModEffects.SANCTIFIED) && !isDisplay(instance)
                && event.getEntity() instanceof Player player && !player.level().isClientSide && ProphetMark.bears(player)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    // --- blows ---

    /**
     * Every attempt to harm, landed or not (a shield, armor or a cancelled blow still started something): the feuds between the
     * bearers, their pets and the followers of El. The Smite counts as much as a blade.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onAttempt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || event.getSource().is(DamageTypes.THORNS)) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        if (attacker == null || attacker == victim) {
            return;
        }
        long now = level.getServer().overworld().getGameTime();
        ProphetSettings s = ProphetMark.settings();
        Player bearer = bearerBehind(attacker);
        if (bearer != null && isFollower(victim)) {
            FEUDS.act(victim.getUUID(), bearer.getUUID(), Feuds.Side.BEARER, now, s);
        }
        Player defender = bearerBehind(victim);
        if (defender != null && isFollower(attacker)) {
            FEUDS.act(attacker.getUUID(), defender.getUUID(), Feuds.Side.FOLLOWER, now, s);
        }
    }

    /** After every landed blow: combat, the Echo and the consecration. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        DamageSource source = event.getSource();
        Entity attackerEntity = source.getEntity();
        if (!(attackerEntity instanceof LivingEntity attacker) || attacker == victim) {
            return;
        }
        long now = level.getServer().overworld().getGameTime();
        ProphetSettings s = ProphetMark.settings();

        if (victim instanceof Player hurt && ProphetMark.bears(hurt)) {
            ProphetMark.markCombat(hurt, now);
        }
        if (!(attacker instanceof Player bearer) || !ProphetMark.bears(bearer) || ProphetMark.isSmite(source)
                || source.is(DamageTypes.THORNS)) {
            return;
        }
        ProphetMark.markCombat(bearer, now);
        // The Echo: what the blow carried after every bonus, before armor took its share.
        float landed = event.getNewDamage() + event.getReduction(DamageContainer.Reduction.ARMOR)
                + event.getReduction(DamageContainer.Reduction.ENCHANTMENTS) + event.getReduction(DamageContainer.Reduction.MOB_EFFECTS)
                + event.getReduction(DamageContainer.Reduction.ABSORPTION);
        if (landed <= 0.0F) {
            return;
        }
        ProphetMark.ECHO.record(victim.getUUID(), bearer.getUUID(), now, landed);

        Entity direct = source.getDirectEntity();
        boolean melee = direct == bearer;
        boolean shot = direct instanceof Projectile && s.consecrateWithProjectiles();
        if ((melee || shot) && victim.isAlive() && !ProphetMark.silenced(bearer)) {
            consecrate(bearer, victim, now, s);
        }
    }

    /** One raise of the target's Sanctified by the bearer; a fresh one feeds the Fervor. */
    static void consecrate(Player bearer, LivingEntity target, long now, ProphetSettings s) {
        MobEffectInstance current = target.getEffect(ModEffects.SANCTIFIED);
        int level = current == null ? 0 : current.getAmplifier() + 1;
        if (level > s.consecrationCap()) {
            return; // stronger than the bearer's blows: never lowered, never raised, no embers
        }
        EchoLedger.Raise raise = ProphetMark.ECHO.raise(target.getUUID(), bearer.getUUID(), now, current != null, s);
        if (raise == EchoLedger.Raise.TOO_SOON) {
            return;
        }
        int newLevel = Math.min(s.consecrationCap(), level + 1);
        int duration = s.consecrationTicks();
        if (current == null || newLevel > level || current.getDuration() < duration) {
            target.addEffect(new MobEffectInstance(ModEffects.SANCTIFIED, duration, newLevel - 1), bearer);
        }
        if (raise == EchoLedger.Raise.FRESH && newLevel > level) {
            Fervor fervor = ProphetMark.fervor(bearer);
            fervor.addEmbers(LyriumRadiance.isUnholy(target) ? s.embersFreshUnholy() : s.embersFresh(), s);
            ProphetMark.save(bearer, fervor);
            display(bearer, fervor.level());
        }
    }

    // --- the Aegis ---

    /** Last of all, once every reduction is known: a blow worth more than the threshold is cut, for Fervor. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onHealthDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof Player player) || !(player.level() instanceof ServerLevel level) || !ProphetMark.bears(player)
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        ProphetSettings s = ProphetMark.settings();
        long now = level.getServer().overworld().getGameTime();
        Fervor fervor = ProphetMark.fervor(player);
        float damage = event.getNewDamage();
        if (!Aegis.shields(damage, player.getMaxHealth(), fervor.level(), ProphetMark.silenced(player), now,
                player.getData(ProphetAttachments.AEGIS_READY_AT), s)) {
            return;
        }
        fervor.spend(s.aegisCost());
        ProphetMark.save(player, fervor);
        display(player, fervor.level());
        player.setData(ProphetAttachments.AEGIS_READY_AT, now + s.aegisIcdTicks());
        ProphetMark.markCombat(player, now);
        event.setNewDamage(Aegis.reduce(damage, s));
        // Provisional feedback, until the Mark's own effects: a brief golden ward and a soft metallic ring.
        level.sendParticles(ParticleTypes.WAX_ON, player.getX(), player.getY() + 1.0, player.getZ(), 10, 0.45, 0.6, 0.45, 0.4);
        level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 0.9F, 1.5F);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.6F, 1.3F);
    }

    // --- the Rebuke ---

    /** Demons and the undead learn to flee a Rebuke as they come into the world. */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof PathfinderMob mob
                && mob.getType().is(ProphetMark.REBUKE_FLEES)) {
            mob.goalSelector.addGoal(0, new RebukedFleeGoal(mob));
        }
    }

    /** Whether this mob can be sent fleeing (it was given the goal). */
    static boolean canFlee(LivingEntity entity) {
        return entity instanceof PathfinderMob && entity.getType().is(ProphetMark.REBUKE_FLEES);
    }

    /**
     * A Rebuke is a blow without a wound: against a follower of El it weighs like one, feud and all - rebuking one who struck
     * first is defence; rebuking the unprovoked is a transgression, as killing them would be.
     */
    static void rebuked(Player bearer, LivingEntity target, ServerLevel level) {
        if (!isFollower(target) || isExempt(target)) {
            return;
        }
        ProphetSettings s = ProphetMark.settings();
        long now = level.getServer().overworld().getGameTime();
        boolean hunting = target instanceof Mob mob && mob.getTarget() == bearer;
        FEUDS.act(target.getUUID(), bearer.getUUID(), Feuds.Side.BEARER, now, s);
        if (FEUDS.transgresses(target.getUUID(), bearer.getUUID(), now, hunting, s)) {
            FEUDS.markAggressor(bearer.getUUID(), now, s);
            transgress(bearer, level);
        }
    }

    // --- deaths ---

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        Player bearer = event.getSource().getEntity() == null ? null : bearerBehind(event.getSource().getEntity());
        if (bearer != null && isFollower(victim) && !isExempt(victim)) {
            long now = level.getServer().overworld().getGameTime();
            boolean hunting = victim instanceof Mob mob && mob.getTarget() == bearer;
            if (FEUDS.transgresses(victim.getUUID(), bearer.getUUID(), now, hunting, ProphetMark.settings())) {
                FEUDS.markAggressor(bearer.getUUID(), now, ProphetMark.settings());
                transgress(bearer, level);
            }
        }
        FEUDS.forgetFollower(victim.getUUID());
        ProphetMark.ECHO.forgetTarget(victim.getUUID());
    }

    static boolean isFollower(Entity entity) {
        return entity.getType().is(ModTags.EntityTypes.SINFUL_KILLS);
    }

    /** The bearer answerable for this entity's acts: the bearer themself, or the bearer who owns this pet. */
    @Nullable
    static Player bearerBehind(Entity entity) {
        if (entity instanceof Player player) {
            return ProphetMark.bears(player) ? player : null;
        }
        if (entity instanceof OwnableEntity pet && pet.getOwner() instanceof Player owner && ProphetMark.bears(owner)) {
            return owner;
        }
        return null;
    }

    /** Deaths the road through the Circles asks for: never a transgression. */
    static boolean isExempt(LivingEntity victim) {
        return victim instanceof EliasEntity || victim instanceof CelestialBossEntity
                || (victim instanceof SacredPriestEntity priest && priest.guardsSleepingAltar());
    }

    /** A transgression against El's faithful: the Silence falls, the Fervor goes out. */
    public static void transgress(Player bearer, ServerLevel level) {
        ProphetSettings s = ProphetMark.settings();
        Silence silence = ProphetMark.silence(bearer);
        silence.transgress(level.getServer().overworld().getGameTime(), s);
        ProphetMark.save(bearer, silence);
        Fervor fervor = ProphetMark.fervor(bearer);
        fervor.quench();
        ProphetMark.save(bearer, fervor);
        display(bearer, 0);
        bearer.displayClientMessage(Component.translatable("message.merlins_inferno.prophet.silenced")
                .withStyle(style -> style.withColor(SILENCE_COLOR)), true);
        level.playSound(null, bearer.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.6F, 0.5F);
    }

    // --- housekeeping ---

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % PRUNE_INTERVAL != 0) {
            return;
        }
        long now = event.getServer().overworld().getGameTime();
        ProphetSettings s = ProphetMark.settings();
        ProphetMark.ECHO.prune(now, s);
        FEUDS.prune(now, s);
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        ProphetMark.ECHO.clear();
        FEUDS.clear();
    }
}
