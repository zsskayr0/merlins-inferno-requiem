package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.zsskayr.merlins_inferno.entity.creature.ties.Tie;
import dev.zsskayr.merlins_inferno.entity.creature.ties.TiesPage;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class TiesSheetTest {
    private static TiesPage.Other of(String name, String keeper) {
        return new TiesPage.Other("hyde", Component.literal(name), Tie.Word.FRIENDS, false, keeper);
    }
    private static List<String> names(TiesPage.Other... others) {
        return TiesSheet.byKeeper(List.of(others)).stream().map(o -> o.name().getString()).toList();
    }

    @Test
    void theOwnersOwnComeFirstAndEachPlayersStandTogether() {
        assertEquals(List.of("b", "e", "a", "d", "c"), names(of("a", "Alex"), of("b", ""), of("c", "Sam"), of("d", "Alex"), of("e", "")));
    }
    @Test
    void aloneNothingMoves() {
        assertEquals(List.of("a", "b", "c"), names(of("a", ""), of("b", ""), of("c", "")));
    }
}
