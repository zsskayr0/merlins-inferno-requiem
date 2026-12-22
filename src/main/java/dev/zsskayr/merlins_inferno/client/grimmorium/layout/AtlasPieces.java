package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import dev.zsskayr.merlins_inferno.client.grimmorium.Known;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryBlock;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Requirement;
import java.util.List;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;

/** The pieces of a place's page: the places within it, named once the reader has stood in them. */
public final class AtlasPieces {
    private AtlasPieces() {}

    /** What a biome or structure is called: a biome by the game, a structure by the book. */
    public static String name(Requirement.Kind kind, ResourceLocation id) {
        return I18n.get(kind == Requirement.Kind.BIOME ? "biome." + id.getNamespace() + "." + id.getPath()
                : "grimmorium.atlas.place." + id.getPath());
    }

    /** The Atlas page found by this biome or structure, if one is written. */
    static Entry pageOf(Requirement.Kind kind, ResourceLocation id) {
        Entry.Discover.Kind wanted = kind == Requirement.Kind.BIOME ? Entry.Discover.Kind.BIOME : Entry.Discover.Kind.STRUCTURE;
        for (Entry e : EntryRegistry.all())
            if (e.chapter() == Entry.Chapter.ATLAS && e.discover().kind() == wanted && e.discover().ids().contains(id)) return e;
        return null;
    }

    static void places(dev.zsskayr.merlins_inferno.client.paper.PaperArt a, Entry entry, EntryBlock.Places block, List<Piece> pieces) {
        StringBuilder s = new StringBuilder();
        int unfound = 0;
        for (ResourceLocation id : block.ids()) {
            if (!Known.met(new Requirement(block.kind(), List.of(id), 0))) {
                unfound++;
                continue;
            }
            String name = name(block.kind(), id).replace("[", "(").replace("]", ")");
            if (!s.isEmpty()) s.append(" \u00b7 ");
            Entry page = pageOf(block.kind(), id);
            if (page != null && EntryRegistry.shown(page) && Known.listed(page) && !Known.sealed(page))
                s.append('[').append(name).append("](").append(page.id()).append(')');
            else s.append(name);
        }
        pieces.add(EntryPieces.heading(EntryPieces.gui("atlas.places." + block.title())));
        if (s.isEmpty()) EntryPieces.text(a, EntryPieces.gui("atlas.none", unfound), false, EntryPieces.ASIDE, pieces);
        else {
            if (unfound > 0) s.append(" \u2014 ").append(EntryPieces.gui("atlas.unfound", unfound));
            EntryPieces.text(a, s.toString(), false, EntryPieces.ASIDE, pieces);
        }
        pieces.add(Piece.gap(6));
    }
}
