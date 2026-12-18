package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.network.chat.Component;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import net.minecraft.commands.SharedSuggestionProvider;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator-only bypass and telemetry. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HydeCommands {
    private HydeCommands() {}
    @SubscribeEvent static void register(RegisterCommandsEvent event) {
        var spawn = Commands.literal("devspawn").executes(ctx -> spawn(ctx.getSource(), HydePhenotype.BASALT));
        for (HydePhenotype phenotype : HydePhenotype.values()) {
            spawn.then(Commands.literal(phenotype.id()).executes(ctx -> spawn(ctx.getSource(), phenotype)));
        }
        var traitIds = CreatureTraits.forSpecies(CreatureTraits.HYDE).stream().map(Trait::id).toList();
        var personalityIds = java.util.Arrays.stream(Personality.values()).map(Personality::id).toList();
        var trait2 = Commands.argument("second", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(traitIds, b))
                .executes(ctx -> set(ctx, StringArgumentType.getString(ctx, "first"), StringArgumentType.getString(ctx, "second")));
        var trait1 = Commands.argument("first", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(traitIds, b))
                .executes(ctx -> set(ctx, StringArgumentType.getString(ctx, "first"), null)).then(trait2);
        var individuality = Commands.literal("individuality").executes(ctx -> show(ctx.getSource()))
                .then(Commands.literal("set").then(Commands.argument("personality", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(personalityIds, b))
                        .executes(ctx -> set(ctx, null, null)).then(trait1)))
                .then(Commands.literal("reroll").executes(ctx -> reroll(ctx.getSource())));
        var vitals = Commands.literal("vitals").executes(ctx -> vitals(ctx.getSource()))
                .then(Commands.literal("hunger").then(Commands.argument("value", DoubleArgumentType.doubleArg(0, HydeVitals.MAX_HUNGER))
                        .executes(ctx -> adjust(ctx.getSource(), h -> h.vitals().hunger(DoubleArgumentType.getDouble(ctx, "value"))))))
                .then(Commands.literal("health").then(Commands.argument("value", FloatArgumentType.floatArg(0))
                        .executes(ctx -> adjust(ctx.getSource(), h -> h.setHealth(Math.min(h.getMaxHealth(), Math.max(1, FloatArgumentType.getFloat(ctx, "value"))))))))
                .then(Commands.literal("hunting").then(Commands.argument("allow", BoolArgumentType.bool())
                        .executes(ctx -> adjust(ctx.getSource(), h -> h.allowHunting(BoolArgumentType.getBool(ctx, "allow"))))))
                .then(Commands.literal("calm").executes(ctx -> adjust(ctx.getSource(), h -> h.vitals().load(calmed(h)))))
                .then(Commands.literal("thirsty").executes(ctx -> adjust(ctx.getSource(), h -> h.drinking().thirsty())));
        var animation = Commands.literal("animation").executes(ctx -> animation(ctx.getSource()))
                .then(Commands.literal("play").then(Commands.argument("clip", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(HydeLibrary.clips(), b))
                        .executes(ctx -> play(ctx.getSource(), StringArgumentType.getString(ctx, "clip")))))
                .then(Commands.literal("next").executes(ctx -> step(ctx.getSource(), 1)))
                .then(Commands.literal("previous").executes(ctx -> step(ctx.getSource(), -1)))
                .then(Commands.literal("stop").executes(ctx -> play(ctx.getSource(), "")));
        event.getDispatcher().register(Commands.literal("hyde").requires(source -> source.hasPermission(2))
                .then(spawn)
                .then(individuality)
                .then(vitals)
                .then(animation)
                .then(Commands.literal("status").executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    if (!(player.getVehicle() instanceof HydeEntity hyde)) {
                        ctx.getSource().sendFailure(Component.translatable("command.merlins_inferno.hyde_not_mounted"));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT,
                            "Hyde %s | %s | %.2f b/s | traction %.2f | glide %d ticks | membrane %.2f | bond %s | HP %.1f/%.1f",
                            hyde.phenotype().id(), hyde.movementState(), hyde.groundSpeed() * 20, hyde.traction(), hyde.glideTicks(),
                            hyde.getPatagiumOpen(1), hyde.friendship(), hyde.getHealth(), hyde.getMaxHealth())
                            + " | " + hyde.debugStatus()), false);
                    return 1;
                })));
    }

    /** The Hyde ridden, or else the nearest one within eight blocks. */
    private static HydeEntity target(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (player.getVehicle() instanceof HydeEntity ridden) return ridden;
        return source.getLevel().getEntitiesOfClass(HydeEntity.class, player.getBoundingBox().inflate(8)).stream()
                .min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    /** What it is playing on command, and everything there is to play. */
    private static int animation(CommandSourceStack source) throws CommandSyntaxException {
        var hyde = target(source);
        String on = hyde == null || hyde.staged().isEmpty() ? "none" : hyde.staged();
        source.sendSuccess(() -> Component.literal("Playing: " + on + " | " + HydeLibrary.clips().size() + " clips: "
                + String.join(", ", HydeLibrary.clips())), false);
        return HydeLibrary.clips().size();
    }

    /** Holds one clip on the nearest Hyde, over anything it does; empty lets it go. It keeps moving as it would. */
    private static int play(CommandSourceStack source, String clip) throws CommandSyntaxException {
        var hyde = target(source);
        if (hyde == null) {
            source.sendFailure(Component.literal("No Hyde ridden or within 8 blocks."));
            return 0;
        }
        if (!clip.isEmpty() && !HydeLibrary.has(clip)) {
            source.sendFailure(Component.literal("No such clip: " + clip));
            return 0;
        }
        hyde.stage(clip);
        source.sendSuccess(() -> Component.literal(clip.isEmpty() ? "Back to its own animations" : String.format(java.util.Locale.ROOT,
                "%s | %.2f s%s", clip, HydeLibrary.ticks(clip) / 20.0, HydeLibrary.loops(clip) ? " | loop" : "")), false);
        return 1;
    }

    private static int step(CommandSourceStack source, int by) throws CommandSyntaxException {
        var hyde = target(source);
        var clips = java.util.List.copyOf(HydeLibrary.clips());
        int at = hyde == null ? -1 : clips.indexOf(hyde.staged());
        return play(source, clips.get(at < 0 ? 0 : Math.floorMod(at + by, clips.size())));
    }

    /** Personality, traits and every stat they change, as the game applies them. */
    private static int show(CommandSourceStack source) throws CommandSyntaxException {
        var hyde = target(source);
        if (hyde == null) {
            source.sendFailure(Component.literal("No Hyde ridden or within 8 blocks."));
            return 0;
        }
        var t = hyde.tuning();
        StringBuilder line = new StringBuilder(hyde.individuality().encode());
        for (CreatureStat stat : CreatureStat.values()) if (t.sheet().modifies(stat))
            line.append(" | ").append(stat.id()).append(' ').append(stat.flat
                    ? String.format(java.util.Locale.ROOT, "%+.1f", t.sheet().flat(stat))
                    : String.format(java.util.Locale.ROOT, "x%.3f", t.sheet().multiplier(stat)));
        line.append(String.format(java.util.Locale.ROOT, " | sprint %.2f b/s | HP %.1f/%.1f | SP %d/%d | jump %d | charge %d",
                t.sprintSpeed() * 20, hyde.getHealth(), hyde.getMaxHealth(), hyde.stamina(), hyde.mountMaxStamina(),
                t.jumpCost(), t.chargeCost()));
        source.sendSuccess(() -> Component.literal(line.toString()), false);
        return 1;
    }

    /** Hunger, its condition, the hunting switch, the healing clock and rate where it stands, and what it is foraging. */
    private static int vitals(CommandSourceStack source) throws CommandSyntaxException {
        var hyde = target(source);
        if (hyde == null) {
            source.sendFailure(Component.literal("No Hyde ridden or within 8 blocks."));
            return 0;
        }
        var v = hyde.vitals();
        var ground = hyde.ground();
        double perMinute = HydeVitals.perSecond(ground, hyde.getMaxHealth()) * 60 * hyde.tuning().healing();
        source.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT,
                "hunger %.1f (%s) | hunting %s | HP %.1f/%.1f | calm %d/%d | %s: %.2f HP/min | forage %s | drink %s (in %ds, %d drunk)",
                v.hunger(), v.condition().name().toLowerCase(java.util.Locale.ROOT), hyde.owned() ? v.allowHunting() : "wild",
                hyde.getHealth(), hyde.getMaxHealth(), v.calmTicks(), HydeVitals.REGEN_DELAY, ground.id(), perMinute,
                hyde.foraging().phase(), hyde.drinking().phase(), Math.max(0, hyde.drinking().due()) / 20, hyde.drinking().drinks())), false);
        return 1;
    }

    /** Skips the twenty quiet seconds, so healing can be watched at once. */
    private static net.minecraft.nbt.CompoundTag calmed(HydeEntity hyde) {
        var tag = hyde.vitals().save();
        tag.putInt("Calm", HydeVitals.REGEN_DELAY);
        return tag;
    }

    private static int adjust(CommandSourceStack source, java.util.function.Consumer<HydeEntity> change) throws CommandSyntaxException {
        var hyde = target(source);
        if (hyde == null) {
            source.sendFailure(Component.literal("No Hyde ridden or within 8 blocks."));
            return 0;
        }
        change.accept(hyde);
        return vitals(source);
    }

    /** For comparing individuals: any personality and any valid set of traits, refused if contradictory. */
    private static int set(CommandContext<CommandSourceStack> ctx, String first, String second) throws CommandSyntaxException {
        var source = ctx.getSource();
        var hyde = target(source);
        Personality personality = Personality.fromId(StringArgumentType.getString(ctx, "personality"));
        if (hyde == null || personality == null) {
            source.sendFailure(Component.literal(hyde == null ? "No Hyde ridden or within 8 blocks." : "Unknown personality."));
            return 0;
        }
        var traits = new java.util.ArrayList<Trait>();
        for (String id : new String[] {first, second}) {
            if (id == null) continue;
            Trait trait = CreatureTraits.byId(id);
            if (trait == null || !CreatureTraits.compatible(traits, trait, CreatureTraits.HYDE)) {
                source.sendFailure(Component.literal(trait == null ? "Unknown trait " + id + "." : id + " cannot go with " + traits.getFirst().id() + "."));
                return 0;
            }
            traits.add(trait);
        }
        hyde.setIndividuality(new Individuality(personality, traits));
        return show(source);
    }

    private static int reroll(CommandSourceStack source) throws CommandSyntaxException {
        var hyde = target(source);
        if (hyde == null) {
            source.sendFailure(Component.literal("No Hyde ridden or within 8 blocks."));
            return 0;
        }
        hyde.setIndividuality(dev.zsskayr.merlins_inferno.entity.creature.individuality.IndividualityWeights
                .of(CreatureTraits.HYDE).roll(CreatureTraits.HYDE, hyde.getRandom()));
        return show(source);
    }

    private static int spawn(CommandSourceStack source, HydePhenotype phenotype) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var level = source.getLevel();
        var mount = ModEntityTypes.HYDE.get().create(level);
        if (mount == null) return 0;
        var pos = player.position().add(player.getLookAngle().multiply(2.5, 0, 2.5));
        mount.moveTo(pos.x, pos.y, pos.z, player.getYRot(), 0);
        if (!level.noCollision(mount)) {
            source.sendFailure(Component.translatable("command.merlins_inferno.hyde_no_space"));
            return 0;
        }
        mount.setPhenotype(phenotype);
        mount.configureDevelopmentMount(player);
        if (!level.addFreshEntity(mount)) return 0;
        source.sendSuccess(() -> Component.translatable("command.merlins_inferno.hyde_spawned"), false);
        return 1;
    }
}
