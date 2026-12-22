package dev.zsskayr.merlins_inferno.client.grimmorium.content;

import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * One block of an entry, as the JSON writes it: the closed list of format 1. Each names its words by the part of the
 * entry's lang key ({@code prose} for {@code grimmorium.entry.<name>.prose}).
 */
public sealed interface EntryBlock {
    /**
     * Running text. The first prose of an entry opens with the red capital. A link to another page is written in the
     * text itself, {@code [the Flesh Golem](bestiary:flesh_golem)}; one to a page not written yet is plain text.
     */
    record Prose(String key) implements EntryBlock {}

    /** A fact set apart by the red thread in the margin, in italics, under an optional red title. */
    record Rubric(String titleKey, String key) implements EntryBlock {}

    /**
     * A rubric written from the game: {@code route_home}, the road's home ground and what it gives there;
     * {@code forge_core}, what heat the core {@code of} reaches and where it works best.
     */
    record Fact(String provider, ResourceLocation of) implements EntryBlock {}

    // ---- a lesson's own blocks (Teachings), usable anywhere

    /**
     * The start of a lesson's step: a new page, headed by the line of the lesson's steps with this one marked and
     * "Step n of m · title".
     */
    record Step(String key) implements EntryBlock {}

    /**
     * A multiblock shown in 3D, built by the rules of the game itself, with the pieces it takes beside it and short
     * notes under them. {@code structure} names which rules ({@code hell_forge}); {@code core} which core it is built round.
     */
    record Build(String structure, ResourceLocation core, List<String> notes) implements EntryBlock {}

    /**
     * A process drawn as a flow: what goes in, the band of heat it wants on the machine's scale, what comes out.
     * {@code machine} names the machine ({@code hell_forge}), {@code core} the core that sets the scale.
     */
    record Process(String machine, ResourceLocation core, ResourceLocation input, String inputLabel, String outputLabel) implements EntryBlock {}

    /** One item in its slot and a line or two beside it. */
    record Note(ResourceLocation item, String key) implements EntryBlock {}

    /** Something the reader must have done or be: ticked or crossed from what the server knows of them. */
    record Condition(String key, Requirement requirement) implements EntryBlock {}

    /** A short warning in red, with its mark in the margin. */
    record Warning(String key) implements EntryBlock {}

    // ---- a creature's own blocks (Bestiary)

    /**
     * What follows is only written once the reader knows the creature this well: 2 faced (one killed, a boss hurt),
     * 3 mastered. Until then one pencilled line says what it takes, and the page goes on at the next gate.
     */
    record Gate(int level) implements EntryBlock {}

    /**
     * The creature's nature in lozenges, read from its attributes against the mod's weakest and strongest:
     * {@code rows} of {@code health}, {@code damage}, {@code armour}, {@code speed}, {@code danger} (written, 1 to 5),
     * each with an optional note part beside it.
     */
    record Nature(List<String> rows, int danger, Map<String, String> notes) implements EntryBlock {}

    /** What the old author believed, struck through and corrected in the reader's ink once it is known this well. */
    record Rumour(String key, String truth, int level) implements EntryBlock {}

    /**
     * A place's own places: the biomes or structures of a dimension, named once visited (a link where they have a page),
     * the rest only counted.
     */
    record Places(String title, Requirement.Kind kind, List<ResourceLocation> ids) implements EntryBlock {}

    /** What it leaves, in slots, once mastered; a boss adds the chest of one's own. Before that, empty slots. */
    record Rewards(List<ResourceLocation> items, boolean chest, String also) implements EntryBlock {}

    /** A small heading with a rule after it. */
    record Heading(String key) implements EntryBlock {}

    /** A row of items in pen-drawn slots, each named beside it when {@code named}. */
    record Items(List<ResourceLocation> items, boolean named) implements EntryBlock {}

    /** Where it comes from: items in slots with a short label each, then a sentence (with links) for the rest. */
    record Obtain(List<Slot> slots, String also) implements EntryBlock {
        /** An item shown, and the part of the lang key that labels it, or empty for the item's own name. */
        public record Slot(ResourceLocation item, String label) {}
    }

    /** What the entry's items go into, read from the game's recipes. */
    record UsedIn() implements EntryBlock {}

    /** One recipe drawn small: the crafting grid, or what goes in and what comes out. */
    record Recipe(ResourceLocation id) implements EntryBlock {}

    /** Weapons and tools in rows, each with its damage and speed (or a note), under a heading that gives their uses. */
    record Tools(String titleKey, List<ResourceLocation> items, Map<ResourceLocation, String> notes) implements EntryBlock {}

    /** Armour pieces with their protection, then what the set adds up to. */
    record Armour(String titleKey, List<ResourceLocation> items) implements EntryBlock {}

    /** Links to other entries, by id ({@code codex:ebony} or {@code <namespace>:codex/ebony}). */
    record Related(List<ResourceLocation> entries) implements EntryBlock {}
}
