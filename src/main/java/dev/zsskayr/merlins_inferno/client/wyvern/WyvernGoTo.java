package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Places a mount is told of in words. In the saddle, a line of {@code /locate} and a waypoint somebody shares get a word at their
 * end that sends it there; and what the player copied can be written into the page of its trips. One such place is kept at a time,
 * until it has been reached.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WyvernGoTo {
    private static final String COMMAND = "wyvern_goto", KEY = "told:";
    private static final int COLOR = 0xff7a3a32;
    private static TripPlace told;

    private WyvernGoTo() {}

    // ---- the place it was told of

    public static TripPlace told() { return told; }
    public static boolean told(TripPlace place) { return place.key().startsWith(KEY); }
    /** Over with: reached, or not wanted any more. */
    public static void drop(TripPlace place) { if (told != null && place != null && told.key().equals(place.key())) told = null; }
    static void forget() { told = null; }

    private static TripPlace place(String name, ResourceKey<Level> dimension, int x, int z) {
        return new TripPlace(KEY + dimension.location() + ":" + x + ":" + z, TripPlace.plain(name), COLOR, dimension, x + .5, z + .5, false, 0, "");
    }
    /** As a place in one of this world's dimensions, the one the player is in when the words do not say; null when there is none like it. */
    private static TripPlace place(WrittenPlace written) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (written == null || player == null) return null;
        ResourceKey<Level> in = player.level().dimension();
        if (!written.dimension().isEmpty() && !written.in(in.location().toString()))
            in = player.connection.levels().stream().filter(l -> written.in(l.location().toString())).findFirst().orElse(null);
        return in == null ? null : place(written.called(), in, written.x(), written.z());
    }
    /** Takes the coordinates the player copied, or null when those are none. */
    public static TripPlace paste() {
        TripPlace place = place(WrittenPlace.read(Minecraft.getInstance().keyboardHandler.getClipboard()));
        if (place != null) told = place;
        return place;
    }

    // ---- in the chat

    /** The mount of their own that finds its way, and that the player holds the reins of, or null. */
    private static CreatureMount ridden() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return null;
        if (player.getVehicle() instanceof WyvernEntity mob) return mob.steeredBy(player) ? mob : null;
        return player.getVehicle() instanceof CreatureMount mob && runs(mob) && mob.getFirstPassenger() == player ? mob : null;
    }
    /** It goes over the ground. */
    static boolean runs(net.minecraft.world.entity.Entity mob) { return mob instanceof HydeEntity || mob instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity; }
    private static boolean may(CreatureMount mob) { return mob != null && mob.mayTravel() && !shut(mob); }
    /** It flies, and there is no sky to fly in. */
    private static boolean shut(CreatureMount mob) { return mob instanceof WyvernEntity && mob.level().dimensionType().hasCeiling(); }

    /** A line of the chat, with a word at its end that sends the mount there if it tells of a place it could go to now. */
    public static Component with(Component said) {
        CreatureMount mob = ridden();
        if (!may(mob)) return said;
        TripPlace place = place(find(said, 0));
        if (place == null || !place.dimension().equals(mob.level().dimension())) return said;
        String command = "/" + COMMAND + " " + (int) Math.floor(place.x()) + " " + (int) Math.floor(place.z()) + " " + place.dimension().location() + " " + place.name();
        Component hint = Component.translatable("chat.merlins_inferno.go_to.hint" + (runs(mob) ? "_run" : "")).append("\n")
                .append(MutableComponent.create(new Way(place, mob)).withStyle(ChatFormatting.GRAY));
        return said.copy().append(" ").append(Component.translatable("chat.merlins_inferno.go_to").withStyle(Style.EMPTY.withColor(ChatFormatting.GOLD).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hint))));
    }
    /** What a line tells of: what {@code /locate} found, or a waypoint, which the maps leave in what a click on it does. */
    static WrittenPlace find(Component said, int deep) {
        if (deep > 8) return null;
        ClickEvent click = said.getStyle().getClickEvent();
        if (click != null && click.getAction() == ClickEvent.Action.RUN_COMMAND) {
            if (click.getValue().startsWith("/" + COMMAND)) return null;
            if (click.getValue().startsWith("/xaero_waypoint_add:") || click.getValue().startsWith("/jmc wpshare ")) return WrittenPlace.read(click.getValue());
        }
        List<Component> parts = new ArrayList<>(said.getSiblings());
        if (said.getContents() instanceof TranslatableContents words) {
            Object[] args = words.getArgs();
            if (words.getKey().matches("commands\\.locate\\.\\w+\\.success") && args.length > 1) return located(args[0], args[1]);
            for (Object arg : args) if (arg instanceof Component part) parts.add(part);
        }
        for (Component part : parts) {
            WrittenPlace found = find(part, deep + 1);
            if (found != null) return found;
        }
        // with neither map here, theirs is only a string of signs
        String text = deep == 0 ? said.getString() : "";
        if (text.length() > 1000) return null;
        return text.contains("xaero-waypoint:") || text.matches("(?s).*\\[[^\\]]*\\bx:-?\\d+,[^\\]]*\\bz:-?\\d+.*") ? WrittenPlace.read(text) : null;
    }
    private static WrittenPlace located(Object thing, Object where) {
        ClickEvent click = where instanceof Component c ? c.getStyle().getClickEvent() : null;
        String at = click != null ? click.getValue() : where instanceof Component c ? c.getString() : String.valueOf(where), name = thing instanceof Component c ? c.getString() : String.valueOf(thing);
        // of a tag, the one that was found stands in brackets behind it
        int open = name.indexOf('(');
        return WrittenPlace.read((open < 0 ? name.replace("#", "") : name.substring(open + 1).replace(")", "")) + " " + at);
    }
    /** How far it is and how long it takes, from wherever the player is as it is read. */
    private record Way(TripPlace place, CreatureMount mob) implements PlainTextContents {
        @Override public String text() {
            LocalPlayer player = Minecraft.getInstance().player;
            double far = player == null ? 0 : place.far(player.getX(), player.getZ());
            return TripPlace.told(far, WyvernTrip.takes(mob, far));
        }
        @Override public <T> java.util.Optional<T> visit(FormattedText.ContentConsumer<T> to) { return to.accept(text()); }
        @Override public <T> java.util.Optional<T> visit(FormattedText.StyledContentConsumer<T> to, Style style) { return to.accept(style, text()); }
    }

    @SubscribeEvent static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(COMMAND).then(Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("z", IntegerArgumentType.integer())
                .executes(c -> go(c, null, null)).then(Commands.argument("dimension", ResourceLocationArgument.id()).then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(c -> go(c, c.getArgument("dimension", ResourceLocation.class), StringArgumentType.getString(c, "name"))))))));
    }
    private static int go(CommandContext<CommandSourceStack> said, ResourceLocation dimension, String name) {
        Minecraft mc = Minecraft.getInstance();
        CreatureMount mob = ridden();
        String no = mob == null ? "saddle" : !mob.mayTravel() ? "friends" : shut(mob) ? "sky"
                : dimension != null && !dimension.equals(mob.level().dimension().location()) ? "dimension" : null;
        if (no != null) {
            if (mc.player != null) mc.player.displayClientMessage(Component.translatable("message.merlins_inferno.wyvern.go_to." + no), true);
            return 0;
        }
        int x = IntegerArgumentType.getInteger(said, "x"), z = IntegerArgumentType.getInteger(said, "z");
        told = place(name == null ? x + ", " + z : name, mob.level().dimension(), x, z);
        WyvernTrip.start(mob, told);
        if (mc.screen instanceof ChatScreen) mc.setScreen(null);
        return 1;
    }
}
