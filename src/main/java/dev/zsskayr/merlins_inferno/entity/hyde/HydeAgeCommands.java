package dev.zsskayr.merlins_inferno.entity.hyde;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operator tools for age: read it, set it, add days, line up every stage side by side, print the curves and speed the
 * clock up. Under {@code /hyde age}, permission level 2. Without targets they act on the Hyde ridden, else the one
 * looked at within 12 blocks.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HydeAgeCommands {
    private HydeAgeCommands() {}

    /** Ticks of age per tick lived, for testing. Not saved: a restart puts it back to 1. */
    private static int rate = 1;
    public static int rate() { return rate; }

    @SubscribeEvent static void register(RegisterCommandsEvent event) {
        var stage = Commands.literal("stage");
        for (HydeAge.Stage s : HydeAge.Stage.values())
            stage.then(withTargets(Commands.literal(s.id()), (ctx, hydes) -> set(ctx, hydes, s.fromTicks())));
        var spawn = Commands.literal("lineup").executes(ctx -> lineup(ctx.getSource(), false))
                .then(Commands.literal("transitions").executes(ctx -> lineup(ctx.getSource(), true)));
        event.getDispatcher().register(Commands.literal("hyde").requires(source -> source.hasPermission(2))
                .then(Commands.literal("age")
                        .then(withTargets(Commands.literal("get"), HydeAgeCommands::get))
                        .then(Commands.literal("set").then(withTargets(
                                Commands.argument("days", DoubleArgumentType.doubleArg(0, 100_000)),
                                (ctx, hydes) -> set(ctx, hydes, days(DoubleArgumentType.getDouble(ctx, "days"))))))
                        .then(Commands.literal("add").then(withTargets(
                                Commands.argument("days", DoubleArgumentType.doubleArg(-100_000, 100_000)),
                                (ctx, hydes) -> add(ctx, hydes, days(DoubleArgumentType.getDouble(ctx, "days"))))))
                        .then(stage)
                        .then(spawn)
                        .then(Commands.literal("table").executes(ctx -> table(ctx.getSource())))
                        .then(Commands.literal("rate").executes(ctx -> say(ctx.getSource(), "Growth rate x" + rate))
                                .then(Commands.argument("multiplier", IntegerArgumentType.integer(1, 2400)).executes(ctx -> {
                                    rate = IntegerArgumentType.getInteger(ctx, "multiplier");
                                    return say(ctx.getSource(), String.format(Locale.ROOT,
                                            "Growth rate x%d: one day of growth every %.1f s", rate, 1200.0 / rate));
                                })))));
    }

    private interface Action { int run(CommandContext<CommandSourceStack> ctx, List<HydeEntity> hydes) throws CommandSyntaxException; }

    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T withTargets(T node, Action action) {
        return node.executes(ctx -> action.run(ctx, near(ctx.getSource())))
                .then(Commands.argument("targets", EntityArgument.entities()).executes(ctx -> {
                    List<HydeEntity> hydes = new ArrayList<>();
                    for (var e : EntityArgument.getEntities(ctx, "targets")) if (e instanceof HydeEntity h) hydes.add(h);
                    return action.run(ctx, hydes);
                }));
    }

    private static List<HydeEntity> near(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (player.getVehicle() instanceof HydeEntity ridden) return List.of(ridden);
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        HydeEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (HydeEntity h : player.level().getEntitiesOfClass(HydeEntity.class, player.getBoundingBox().inflate(12))) {
            Vec3 to = h.getBoundingBox().getCenter().subtract(eye);
            double along = to.dot(look);
            if (along <= 0) continue;
            double off = to.subtract(look.scale(along)).length();
            double score = off + along * .05;
            if (off < Math.max(1.5, h.getBbWidth()) && score < bestScore) { best = h; bestScore = score; }
        }
        return best == null ? List.of() : List.of(best);
    }

    private static long days(double days) { return Math.round(days * HydeAge.DAY); }

    private static int get(CommandContext<CommandSourceStack> ctx, List<HydeEntity> hydes) {
        if (hydes.isEmpty()) return none(ctx.getSource());
        for (HydeEntity h : hydes) say(ctx.getSource(), describe(h));
        return hydes.size();
    }

    private static int set(CommandContext<CommandSourceStack> ctx, List<HydeEntity> hydes, long ticks) {
        if (hydes.isEmpty()) return none(ctx.getSource());
        for (HydeEntity h : hydes) {
            h.setAge(ticks);
            say(ctx.getSource(), describe(h));
        }
        return hydes.size();
    }

    private static int add(CommandContext<CommandSourceStack> ctx, List<HydeEntity> hydes, long ticks) {
        if (hydes.isEmpty()) return none(ctx.getSource());
        for (HydeEntity h : hydes) {
            h.setAge(h.growth().age() + ticks);
            say(ctx.getSource(), describe(h));
        }
        return hydes.size();
    }

    public static String describe(HydeEntity h) {
        long age = h.growth().age();
        return String.format(Locale.ROOT,
                "%s %s: %s, %.2f days (%d ticks), %.0f%% grown | scale %.3f (age wants %.3f%s) | box %.2fx%.2f eye %.2f"
                        + " | HP %.1f/%.1f (age x%.2f) | stamina %d/%d (age x%.2f) | bite %.1f (x%.2f) | knockback res %.2f"
                        + " | speed %.3f (x%.2f) | step %.2f | reach x%.2f | bound x%.2f | ride %s, tame %s, climb %s, glide %s",
                h.getName().getString(), h.getStringUUID().substring(0, 8), h.ageStage().id(), HydeAge.days(age), age,
                HydeAge.growthProgress(age) * 100, h.getScale(), h.growth().targetScale(), h.growth().cramped() ? ", cramped" : "",
                h.getBbWidth(), h.getBbHeight(), h.getEyeHeight(),
                h.getHealth(), h.getMaxHealth(), HydeAge.health(age),
                h.stamina(), h.mountMaxStamina(), HydeAge.stamina(age),
                h.getAttributeValue(Attributes.ATTACK_DAMAGE), HydeAge.bite(age),
                h.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),
                h.getAttributeValue(Attributes.MOVEMENT_SPEED), HydeAge.pace(age),
                h.getAttributeValue(Attributes.STEP_HEIGHT), HydeAge.reach(age), HydeAge.bound(age),
                yes(HydeAge.rideable(age)), yes(HydeAge.tameable(age)), yes(HydeAge.climbs(age)), yes(HydeAge.glides(age)));
    }

    private static String yes(boolean b) { return b ? "yes" : "no"; }

    /** Every stage at its first day (and the 90-day cap), or the days either side of each boundary, to the player's right. */
    private static int lineup(CommandSourceStack source, boolean transitions) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        var level = source.getLevel();
        List<Double> ages = new ArrayList<>();
        if (transitions) {
            for (HydeAge.Stage s : HydeAge.Stage.values()) {
                if (s.fromDay == 0) { ages.add(0.0); continue; }
                ages.add(s.fromDay - .05);
                ages.add((double) s.fromDay);
            }
            ages.add(90.0);
        } else {
            for (HydeAge.Stage s : HydeAge.Stage.values()) ages.add((double) s.fromDay);
            ages.add(90.0);
        }
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 start = player.position().add(forward.scale(5));
        double offset = 0;
        int made = 0;
        for (double day : ages) {
            HydeEntity hyde = ModEntityTypes.HYDE.get().create(level);
            if (hyde == null) continue;
            double width = 1.35 * HydeAge.scale(days(day));
            offset += width / 2;
            Vec3 at = start.add(right.scale(offset));
            offset += width / 2 + .8;
            hyde.moveTo(at.x, at.y, at.z, player.getYRot() + 90, 0);
            hyde.finalizeSpawn(level, level.getCurrentDifficultyAt(hyde.blockPosition()), MobSpawnType.COMMAND, null);
            hyde.setPhenotype(HydePhenotype.BASALT);
            hyde.setNoAi(true);
            hyde.setPersistenceRequired();
            hyde.setAge(days(day));
            hyde.setCustomName(Component.literal(String.format(Locale.ROOT, "%s · %.2f d", hyde.ageStage().id(), day)));
            if (level.addFreshEntity(hyde)) made++;
        }
        int count = made;
        return say(source, count + " Basalt Hydes lined up, NoAI, named by stage and age.");
    }

    private static int table(CommandSourceStack source) {
        say(source, "day  stage        scale  health stamina bite  steady pace  bound");
        double[] days = {0, 1, 2, 3, 5, 8, 11, 15, 20, 25, 32, 45, 60, 75, 90, 120};
        for (double d : days) {
            long t = days(d);
            say(source, String.format(Locale.ROOT, "%4.0f %-12s %.3f  %.2f   %.2f    %.2f  %.2f   %.2f  %.2f",
                    d, HydeAge.Stage.of(t).id(), HydeAge.scale(t), HydeAge.health(t), HydeAge.stamina(t), HydeAge.bite(t),
                    HydeAge.steadiness(t), HydeAge.pace(t), HydeAge.bound(t)));
        }
        return days.length;
    }

    private static int none(CommandSourceStack source) {
        source.sendFailure(Component.literal("No Hyde: ride one, look at one within 12 blocks, or name targets."));
        return 0;
    }

    private static int say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
