package dev.zsskayr.merlins_inferno.entity.wyvern;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToLongFunction;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operator tools for a wyvern's age, as the Hyde has them: under {@code /wyvern age}, permission level 2, and {@code /wyvern egg} for one not hatched yet. Without targets they
 * act on the wyvern ridden, else on the one looked at within 24 blocks.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WyvernAgeCommands {
    private WyvernAgeCommands() {}

    /** Ticks of age per tick lived, for testing. Not saved: a restart puts it back to 1. */
    private static int rate = 1;
    public static int rate() { return rate; }

    @SubscribeEvent static void register(RegisterCommandsEvent event) {
        var stage = Commands.literal("stage");
        for (WyvernAge.Stage s : WyvernAge.Stage.values()) stage.then(on(Commands.literal(s.id()), w -> s.fromDay * WyvernAge.DAY));
        var lineup = Commands.literal("lineup");
        for (WyvernSpecies kind : WyvernSpecies.values()) lineup.then(Commands.literal(kind.id()).executes(ctx -> lineup(ctx.getSource(), kind)));
        event.getDispatcher().register(Commands.literal("wyvern").requires(source -> source.hasPermission(2)).then(Commands.literal("age")
                .then(on(Commands.literal("get"), WyvernEntity::ageTicks)).then(stage).then(lineup)
                .then(Commands.literal("set").then(Commands.argument("days", DoubleArgumentType.doubleArg(0, WyvernAge.OLDEST)).executes(ctx -> age(ctx.getSource(), near(ctx.getSource()),
                        w -> days(DoubleArgumentType.getDouble(ctx, "days")))).then(Commands.argument("targets", EntityArgument.entities()).executes(ctx -> age(ctx.getSource(),
                        wyverns(EntityArgument.getEntities(ctx, "targets")), w -> days(DoubleArgumentType.getDouble(ctx, "days")))))))
                .then(Commands.literal("add").then(Commands.argument("days", DoubleArgumentType.doubleArg(-WyvernAge.OLDEST, WyvernAge.OLDEST)).executes(ctx -> age(ctx.getSource(),
                        near(ctx.getSource()), w -> w.ageTicks() + days(DoubleArgumentType.getDouble(ctx, "days"))))))
                .then(Commands.literal("rate").then(Commands.argument("multiplier", IntegerArgumentType.integer(1, 24_000)).executes(ctx -> {
                    rate = IntegerArgumentType.getInteger(ctx, "multiplier");
                    return say(ctx.getSource(), String.format(Locale.ROOT, "Growth rate x%d: one day of growth every %.1f s", rate, 1200.0 / rate));
                })))).then(Commands.literal("egg")
                .then(Commands.literal("day").then(Commands.argument("days", DoubleArgumentType.doubleArg(0, 3)).executes(ctx -> egg(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "days")))))
                .then(Commands.literal("hatch").executes(ctx -> egg(ctx.getSource(), -1)))));
    }
    /** The planted egg looked at, put at that day, or hatching when that is less than nothing. */
    private static int egg(CommandSourceStack source, double days) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (!(player.pick(24, 1, false) instanceof net.minecraft.world.phys.BlockHitResult hit) || !(player.level().getBlockEntity(hit.getBlockPos()) instanceof dev.zsskayr.merlins_inferno.nest.WyvernEggBlockEntity egg)) {
            source.sendFailure(Component.literal("No planted egg: look at one within 24 blocks."));
            return 0;
        }
        if (days < 0) egg.hatchNow();
        else egg.put(days);
        return say(source, days < 0 ? "It hatches" : String.format(Locale.ROOT, "Day %.2f of 3", days));
    }
    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T on(T node, ToLongFunction<WyvernEntity> to) {
        return node.executes(ctx -> age(ctx.getSource(), near(ctx.getSource()), to)).then(Commands.argument("targets", EntityArgument.entities())
                .executes(ctx -> age(ctx.getSource(), wyverns(EntityArgument.getEntities(ctx, "targets")), to)));
    }
    private static long days(double days) { return Math.round(days * WyvernAge.DAY); }
    private static List<WyvernEntity> wyverns(Iterable<? extends net.minecraft.world.entity.Entity> all) {
        List<WyvernEntity> out = new ArrayList<>();
        for (var e : all) if (e instanceof WyvernEntity w) out.add(w);
        return out;
    }
    private static List<WyvernEntity> near(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (player.getVehicle() instanceof WyvernEntity ridden) return List.of(ridden);
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        WyvernEntity best = null;
        double least = Double.MAX_VALUE;
        for (WyvernEntity w : player.level().getEntitiesOfClass(WyvernEntity.class, player.getBoundingBox().inflate(24))) {
            Vec3 to = w.getBoundingBox().getCenter().subtract(eye);
            double along = to.dot(look), off = to.subtract(look.scale(along)).length(), score = off + along * .05;
            if (along > 0 && off < Math.max(1.5, 2 * w.getBbWidth()) && score < least) {
                best = w;
                least = score;
            }
        }
        return best == null ? List.of() : List.of(best);
    }
    private static int age(CommandSourceStack source, List<WyvernEntity> all, ToLongFunction<WyvernEntity> to) {
        if (all.isEmpty()) source.sendFailure(Component.literal("No wyvern: ride one, look at one within 24 blocks, or name targets."));
        for (WyvernEntity w : all) {
            if (to.applyAsLong(w) != w.ageTicks()) w.setAge(to.applyAsLong(w));
            say(source, describe(w));
        }
        return all.size();
    }
    private static String describe(WyvernEntity w) {
        double days = w.ageDays();
        return String.format(Locale.ROOT, "%s: %s, %.2f days | %.1f m long, body %.2f x %.2f m | health %.0f/%.0f | bite %.1f | stamina %d | %s",
                w.getName().getString(), WyvernAge.Stage.of(days).id(), days, w.bodyLength(), w.getBbWidth(), w.getBbHeight(), w.getHealth(), w.getMaxHealth(),
                w.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), w.mountMaxStamina(),
                WyvernAge.grown(days) ? "all its powers" : WyvernAge.fights(days) ? "flies and fights" : WyvernAge.flies(days) ? "flies and carries" : WyvernAge.leaps(days) ? "leaps and glides" : "cannot fly");
    }
    /** One of every stage, side by side to the right of whoever asks. */
    private static int lineup(CommandSourceStack source, WyvernSpecies kind) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var level = source.getLevel();
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot()), right = new Vec3(-ahead.z, 0, ahead.x), from = player.position().add(ahead.scale(10));
        double off = 0;
        for (WyvernAge.Stage s : WyvernAge.Stage.values()) {
            var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, kind.id() + "_wyvern"));
            if (!(type.create(level) instanceof WyvernEntity w)) continue;
            double room = 4.5 * WyvernAge.size(s.fromDay) + .6;
            off += room;
            Vec3 at = from.add(right.scale(off));
            off += room;
            w.moveTo(at.x, at.y, at.z, player.getYRot() + 180, 0);
            w.finalizeSpawn(level, level.getCurrentDifficultyAt(w.blockPosition()), MobSpawnType.COMMAND, null);
            w.setFemale(false);
            w.setCoat(WyvernCoat.of(kind));
            w.setAge(s.fromDay * WyvernAge.DAY);
            w.setNoAi(true);
            w.setPersistenceRequired();
            w.setCustomName(Component.literal(s.id() + " \u00b7 " + s.fromDay + " d"));
            level.addFreshEntity(w);
        }
        return say(source, "One " + kind.id() + " of every stage lined up, without a mind of its own.");
    }
    private static int say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
