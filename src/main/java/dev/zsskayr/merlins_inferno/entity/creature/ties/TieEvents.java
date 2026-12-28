package dev.zsskayr.merlins_inferno.entity.creature.ties;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.BondCommands;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Scene;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Where the ties of the mounts meet the game's own fights, and for testing /mountties: get, days and friction with the nearest
 * other one, neglected, and scene with one of the things two of them do together; on the mount ridden or else the nearest tamed one within 16 blocks.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
final class TieEvents {
    private TieEvents() {}

    @SubscribeEvent static void strikes(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide) return;
        CreatureMount by = event.getSource().getEntity() instanceof CreatureMount one && one.owned() ? one : null;
        CreatureMount victim = event.getEntity() instanceof CreatureMount one && one.owned() ? one : null;
        if (by == null && victim == null) return;
        float amount = event.getAmount();
        if (by != null) amount *= (float) by.company.spirit();
        if (victim != null) {
            amount *= (float) victim.company.shielded();
            if (by != null && by.company.fights(victim)) amount = victim.company.held(amount);
        }
        if (amount <= 0) event.setCanceled(true);
        else event.setAmount(amount);
    }
    @SubscribeEvent static void struck(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide || event.getNewDamage() <= 0 || !(event.getEntity() instanceof CreatureMount victim) || !victim.owned()) return;
        victim.company.sore();
        victim.company.hurt(event.getSource().getEntity() instanceof LivingEntity by && by != victim ? by : null);
    }
    @SubscribeEvent static void felled(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || victim instanceof Player || victim instanceof CreatureMount) return;
        var by = event.getSource().getEntity();
        CreatureMount mount = by instanceof CreatureMount one ? one : by instanceof Player player && player.getVehicle() instanceof CreatureMount ridden ? ridden : null;
        if (mount != null && mount.owned()) Company.felled(victim, mount);
    }

    @SubscribeEvent static void comes(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) return;
        var missed = Ties.of(player.server).missed(player.getUUID());
        if (!missed.isEmpty()) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new dev.zsskayr.merlins_inferno.network.MountNewsPayload(true, missed.stream().map(what -> new TiesPage.Told(0, what)).toList()));
    }

    @SubscribeEvent static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mountties").requires(source -> source.hasPermission(2))
                .then(Commands.literal("get").executes(ctx -> get(ctx.getSource())))
                .then(Commands.literal("days").then(Commands.argument("days", DoubleArgumentType.doubleArg(-20, 20))
                        .executes(ctx -> put(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "days"), 0))))
                .then(Commands.literal("friction").then(Commands.argument("points", DoubleArgumentType.doubleArg(-100, 100))
                        .executes(ctx -> put(ctx.getSource(), 0, DoubleArgumentType.getDouble(ctx, "points")))))
                .then(scenes())
                .then(Commands.literal("pair").executes(ctx -> young(ctx.getSource(), Company::pairs, "Takes a grown male and female of one kind within 32 blocks of each other.")))
                .then(Commands.literal("expect").executes(ctx -> young(ctx.getSource(), Company::carries, "Takes the female of a couple that carries none, with her mate within 32 blocks. For Hydes, use the Beast Editor.")))
                .then(Commands.literal("due").executes(ctx -> young(ctx.getSource(), Company::isDue, "It carries none.")))
                .then(Commands.literal("blood").executes(ctx -> young(ctx.getSource(), company -> ctx.getSource().getPlayer() != null && company.reads(ctx.getSource().getPlayer()), "You read its blood already.")))
                .then(Commands.literal("neglected").then(Commands.argument("days", DoubleArgumentType.doubleArg(0, 20))
                        .executes(ctx -> {
                            CreatureMount one = one(ctx.getSource());
                            if (one == null) return 0;
                            one.company.neglected(DoubleArgumentType.getDouble(ctx, "days"), CreatureMount.played(one.keeper()));
                            return get(ctx.getSource());
                        }))));
    }
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> scenes() {
        var all = Commands.literal("scene");
        for (Scene scene : Scene.values()) all.then(Commands.literal(scene.name().toLowerCase(Locale.ROOT)).executes(ctx -> {
            CreatureMount one = one(ctx.getSource());
            if (one == null) return 0;
            if (one.together() != null && one.together().tries(scene)) return 1;
            ctx.getSource().sendFailure(Component.literal(scene.lava() ? switch (scene) {
                case SWIM, RIDE, LEAP, BED -> "Takes a grown Krandal and one under 8 days old, within 24 blocks of each other, both in the lava and with nothing else to do.";
                default -> "Takes two Krandals " + (scene == Scene.TAG ? "under 8 days old, or two grown ones, " : "that are grown ") + "within 24 blocks of each other, both in the lava and with nothing else to do.";
            } : scene.nursery() ? "Takes a grown mount and a young one of its kind (a wyvern under 15 days old, a Hyde under 8, a Courser under 15, a Krandal from 8 to 29), within 24 blocks of each other, on dry ground and with nothing else to do." : "Takes two grown mounts within 24 blocks of each other, on dry ground and with nothing else to do."));
            return 0;
        }));
        return all;
    }
    private static int young(CommandSourceStack source, java.util.function.Predicate<Company> does, String fails) {
        CreatureMount one = one(source);
        if (one == null) return 0;
        if (does.test(one.company)) return get(source);
        source.sendFailure(Component.literal(fails));
        return 0;
    }
    private static CreatureMount one(CommandSourceStack source) {
        CreatureMount one = BondCommands.meant(source);
        if (one != null && one.keeper() != null) return one;
        source.sendFailure(Component.literal("No tamed mount ridden or within 16 blocks, or its owner is away."));
        return null;
    }
    private static int put(CommandSourceStack source, double days, double friction) {
        CreatureMount one = one(source);
        if (one == null) return 0;
        if (one.company.put(days, friction)) return get(source);
        source.sendFailure(Component.literal("No other tamed mount within 32 blocks of it."));
        return 0;
    }
    private static int get(CommandSourceStack source) {
        CreatureMount one = one(source);
        if (one == null) return 0;
        Ties ties = Ties.of(source.getServer());
        Life life = one.company.remembered();
        MutableComponent all = one.getDisplayName().copy().append(String.format(Locale.ROOT, " | spirit %.2f%s%s", one.company.spirit(), life.left() ? " | left out" : "",
                life.mourning == null ? "" : " | mourns " + life.mourning.name + " (" + life.mourning.kind() + ")"));
        if (life.due >= 0) all.append(" | expects " + life.litter.size() + " in " + Math.max(0, life.due - source.getServer().overworld().getGameTime()) / 20 + " s");
        ties.each(one.getUUID(), (id, tie) -> {
            var entry = dev.zsskayr.merlins_inferno.entity.wyvern.WyvernRoster.get(source.getServer()).of(id);
            all.append(String.format(Locale.ROOT, "\n  %s: %s | closeness %.2f of 1 | friction %.0f of 100", entry == null ? id.toString().substring(0, 8)
                    : entry.name.isEmpty() ? entry.coat : entry.name, tie.word() + (tie.mates() ? ", couple" : ""), tie.closeness(), tie.friction()));
        });
        LineagePage from = LineagePage.of(one, Blood.Reader.GLASSES);
        String[] who = {"mother", "father", "mother's mother", "mother's father", "father's mother", "father's father"};
        for (int i = 0; i < who.length; i++) if (from.parents().get(i).isPresent()) all.append("\n  " + who[i] + ": ").append(from.parents().get(i).get().name());
        if (!from.siblings().isEmpty() || !from.young().isEmpty()) all.append("\n  siblings " + from.siblings().size() + " | young " + from.young().size());
        from.blood().ifPresent(blood -> {
            all.append("\n  blood: " + blood.marks().stream().map(mark -> mark.gift() + " " + mark.word() + " " + mark.percent()).toList() + " flaws " + blood.flaws() + " hidden " + blood.hidden());
            for (var pigment : blood.pigments()) all.append(" | carries ").append(Component.translatable(pigment.translationKey()));
            for (var hue : blood.colours()) all.append("\n    ").append(Component.translatable(hue.part())).append(": ").append(Component.translatable(hue.colour()));
        });
        for (Life.Line line : life.lines()) all.append("\n  Day " + (line.day() + 1) + ": ").append(one.company.sentence(line));
        source.sendSuccess(() -> all, false);
        return 1;
    }
}
