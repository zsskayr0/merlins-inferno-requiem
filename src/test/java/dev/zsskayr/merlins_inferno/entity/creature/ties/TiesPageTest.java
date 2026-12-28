package dev.zsskayr.merlins_inferno.entity.creature.ties;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Manner;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The page a mount's owner is sent: it comes over whole, and those there is trouble with stand first. */
class TiesPageTest {
    @BeforeAll static void start() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    private static TiesPage.Other other(String name, Tie.Word word) { return new TiesPage.Other("hyde", Component.literal(name), word); }

    @Test void troubleComesFirstAndStrangersLast() {
        var all = TiesPage.ordered(Arrays.stream(Tie.Word.values()).map(w -> other("one", w)).toList());
        assertEquals(List.of(Tie.Word.FEUDING, Tie.Word.RIVALS, Tie.Word.STRAINED, Tie.Word.FRIENDS, Tie.Word.FAMILIAR, Tie.Word.WARY, Tie.Word.STRANGERS), all.stream().map(TiesPage.Other::word).toList());
    }
    @Test void thoseOfOneWordGoByName() {
        assertEquals(List.of("Brom", "Scarlet"), TiesPage.ordered(List.of(other("Scarlet", Tie.Word.FRIENDS), other("Brom", Tie.Word.FRIENDS))).stream().map(o -> o.name().getString()).toList());
    }
    /** As it is read: a name on its own comes back as plain text. */
    private static String read(TiesPage page) {
        return page.favourite() + " " + page.manner() + " " + page.grief() + " " + page.left() + page.others().stream().map(o -> o.symbol() + ":" + o.name().getString() + ":" + o.word() + ":" + o.mate() + ":" + o.keeper()).toList()
                + page.lately().stream().map(t -> t.day() + ":" + t.sentence().getString()).toList();
    }
    @Test void itComesOverWhole() {
        for (var page : List.of(new TiesPage(false, Optional.empty(), "", false, List.of(), List.of()),
                new TiesPage(true, Optional.of(Manner.MISCHIEF), "Scarlet", true, List.of(other("Brom", Tie.Word.FEUDING), new TiesPage.Other("krandal", Component.translatable("entity.merlins_inferno.krandal"), Tie.Word.WARY),
                                new TiesPage.Other("solstice", Component.literal("Mytra"), Tie.Word.FRIENDS, true, "Steve")),
                        List.of(new TiesPage.Told(212, Component.translatable(Life.Event.FOUGHT.key(), Component.literal("Hades"), "Mytra")))))) {
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
            TiesPage.CODEC.encode(buf, page);
            assertEquals(read(page), read(TiesPage.CODEC.decode(buf)));
            assertEquals(0, buf.readableBytes());
        }
    }
}
