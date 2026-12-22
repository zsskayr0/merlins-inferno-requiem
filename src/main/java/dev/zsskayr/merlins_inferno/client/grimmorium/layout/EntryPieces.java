package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.grimmorium.Known;
import dev.zsskayr.merlins_inferno.client.grimmorium.LostScript;
import dev.zsskayr.merlins_inferno.client.grimmorium.TornPage;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryBlock;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryFormat;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumFacts;
import dev.zsskayr.merlins_inferno.recipe.HellForgeRecipe;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** Turns an entry's blocks into pieces for the paginator, measured with the font they will be drawn in. */
public final class EntryPieces {
    private static final int CAPITAL = 34, RUBRIC = 11, RUBRIC_LEADING = 13, GAP = 8;
    /** How text is written: size, italic, colour and line height. */
    record Style(float size, boolean italic, int color, int leading) {}
    static final Style PROSE = new Style(Pen.PROSE, false, INK, Pen.LEADING), ASIDE = new Style(10, true, MUTED, 13);

    private EntryPieces() {}

    static String gui(String key, Object... args) { return I18n.get("gui.merlins_inferno.grimmorium." + key, args); }

    public static List<Piece> of(Entry entry, PaperArt a) {
        return of(entry, a, Known.torn(entry) ? TornPage.page(entry, Known.notes(entry)) : null, true);
    }

    /**
     * The pieces of an entry with some of its blocks lost ({@code losses}, block by block; null for none): words struck
     * through in the route's hand, the rest torn away. {@code book} is false for a Torn Note read on its own, which leaves
     * out the creature's layers and the pencilled gates.
     */
    public static List<Piece> of(Entry entry, PaperArt a, TornPage.Loss[] losses, boolean book) {
        List<Piece> pieces = new ArrayList<>();
        boolean capital = true;
        List<String> steps = LessonPieces.stepTitles(entry);
        int step = 0, level = Known.pageLevel(entry);
        LostScript hand = LostScript.of(entry.route());
        if (book && entry.chapter() == Entry.Chapter.BESTIARY) pieces.add(CreaturePieces.layers(entry));
        // Past a gate the reader has not reached, only what is always shown (rewards, links) is written.
        boolean held = false;
        // Torn blocks one after another are torn away together.
        List<Piece> hole = new ArrayList<>();
        for (int i = 0; i < entry.blocks().size(); i++) {
            EntryBlock block = entry.blocks().get(i);
            TornPage.Loss loss = losses == null ? TornPage.Loss.NONE : losses[i];
            if (loss == TornPage.Loss.HIDDEN) continue;
            if (block instanceof EntryBlock.Gate gate) {
                if (!held && level < gate.level()) {
                    held = true;
                    if (book) pieces.add(CreaturePieces.gate(gate.level()));
                }
                continue;
            }
            if (held && !(block instanceof EntryBlock.Rewards || block instanceof EntryBlock.Related)) continue;
            if (loss != TornPage.Loss.TORN) Lost.tearAway(hole, pieces);
            if (loss == TornPage.Loss.STRUCK) {
                switch (block) {
                    case EntryBlock.Prose p -> {
                        Lost.struck(a, "", I18n.get(entry.key(p.key())), PROSE.size(), PROSE.leading(), hand, false, pieces);
                        pieces.add(Piece.gap(GAP));
                    }
                    case EntryBlock.Rubric r -> Lost.struck(a, r.titleKey().isEmpty() ? "" : I18n.get(entry.key(r.titleKey())),
                            I18n.get(entry.key(r.key())), RUBRIC, RUBRIC_LEADING, hand, true, pieces);
                    default -> {}
                }
                capital = false;
                continue;
            }
            List<Piece> out = loss == TornPage.Loss.TORN ? hole : pieces;
            switch (block) {
                case EntryBlock.Prose p -> {
                    text(a, I18n.get(entry.key(p.key())), capital, PROSE, out);
                    out.add(Piece.gap(GAP));
                    capital = false;
                }
                case EntryBlock.Rubric r -> out.add(rubric(a, r.titleKey().isEmpty() ? "" : I18n.get(entry.key(r.titleKey())),
                        LinkedText.plainText(I18n.get(entry.key(r.key())))));
                case EntryBlock.Fact f -> out.add(f.provider().equals("forge_core") ? LessonPieces.forgeCore(a, f.of()) : fact(a, entry, f.provider()));
                case EntryBlock.Step s -> {
                    out.add(new LessonPieces.Step(step++, steps));
                    capital = true;
                }
                case EntryBlock.Build b -> LessonPieces.build(a, entry, b, out);
                case EntryBlock.Process pr -> LessonPieces.process(a, entry, pr, out);
                case EntryBlock.Note n -> LessonPieces.note(a, entry, n, out);
                case EntryBlock.Condition c -> LessonPieces.condition(a, entry, c, out);
                case EntryBlock.Warning w -> LessonPieces.warning(a, entry, w, out);
                case EntryBlock.Gate g -> {}
                case EntryBlock.Places pl -> AtlasPieces.places(a, entry, pl, out);
                case EntryBlock.Nature n -> CreaturePieces.nature(entry, n, out);
                case EntryBlock.Rumour r -> CreaturePieces.rumour(a, entry, r, out);
                case EntryBlock.Rewards r -> CreaturePieces.rewards(a, entry, r, out);
                case EntryBlock.Heading h -> out.add(heading(I18n.get(h.key().contains(".") ? h.key() : entry.key(h.key()))));
                case EntryBlock.Items it -> items(it, out);
                case EntryBlock.Obtain o -> obtain(a, entry, o, out);
                case EntryBlock.UsedIn u -> usedIn(entry, out);
                case EntryBlock.Recipe r -> recipe(r.id(), out);
                case EntryBlock.Tools t -> tools(entry, t, out);
                case EntryBlock.Armour ar -> armour(a, entry, ar, out);
                case EntryBlock.Related r -> related(a, r.entries(), out);
            }
        }
        Lost.tearAway(hole, pieces);
        return pieces;
    }

    // ---- text, with links written into it; the first prose of an entry opens with a red capital two lines tall

    static void text(PaperArt a, String text, boolean capital, Style style, List<Piece> pieces) {
        if (text.isBlank()) return;
        String first = capital ? text.substring(0, text.offsetByCodePoints(0, 1)) : "";
        List<LinkedText.Word> words = LinkedText.parse(capital ? text.substring(first.length()) : text);
        int indent = capital ? a.width(first, CAPITAL, false) + 4 : 0;
        List<List<LinkedText.Word>> lines = LinkedText.lines(words, i -> i < 2 && capital ? Piece.WIDTH - indent : Piece.WIDTH,
                s -> a.width(s, style.size, style.italic));
        int i = 0;
        if (capital) {
            List<List<LinkedText.Word>> head = lines.subList(0, Math.min(2, lines.size()));
            pieces.add(new Piece() {
                @Override public int height() { return 2 * style.leading; }
                @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                    p.text(first, x, y - 4, CAPITAL, RED, false, 60);
                    for (int k = 0; k < head.size(); k++) line(p, head.get(k), x + indent, y + k * style.leading, style, hover);
                }
            });
            i = head.size();
        }
        for (; i < lines.size(); i++) {
            List<LinkedText.Word> line = lines.get(i);
            pieces.add(new Piece() {
                @Override public int height() { return style.leading; }
                @Override public void draw(PaperArt p, int x, int y, Hover hover) { line(p, line, x, y, style, hover); }
            });
        }
    }

    /** One line of words; a link that leads somewhere open is red and underlined, the rest plain. */
    private static void line(PaperArt a, List<LinkedText.Word> words, int x, int y, Style style, Hover hover) {
        // Each word stands where the line measured whole puts it: widths rounded word by word would add up past the margin.
        StringBuilder before = new StringBuilder();
        String lastLink = null;
        for (int k = 0; k < words.size(); k++) {
            LinkedText.Word w = words.get(k);
            int at = x + a.width(before.toString(), style.size, style.italic);
            if (k > 0 && !LinkedText.glued(w.text())) before.append(' ');
            int space = x + a.width(before.toString(), style.size, style.italic) - at;
            before.append(w.text());
            Entry to = w.link() == null ? null : target(w.link());
            int width = a.width(w.text(), style.size, style.italic);
            if (to == null) {
                a.text(w.text(), at + space, y, style.size, style.color, style.italic, 400);
            } else {
                boolean over = a.over(at + space, y - 1, width, Math.round(style.size) + 2);
                if (over) hover.link = to.id();
                int ink = over ? 0xff6e1512 : RED, base = y + Math.round(style.size);
                a.text(w.text(), at + space, y, style.size, ink, style.italic, 400);
                int from = w.link().equals(lastLink) ? at : at + space;
                a.g.fill(from, base, at + space + width, base + 1, a.tint(over ? 0xff6e1512 : 0x99a32a25));
            }
            lastLink = to == null ? null : w.link();
        }
    }

    /** The page a link names, if it is one the reader may open. */
    private static Entry target(String link) {
        ResourceLocation id;
        try {
            id = EntryFormat.link(link, Merlins_inferno.MODID, "inline");
        } catch (IllegalArgumentException e) {
            return null;
        }
        Entry e = EntryRegistry.get(id);
        return e != null && EntryRegistry.shown(e) && Known.listed(e) && !Known.sealed(e) ? e : null;
    }

    // ---- a rubric: the red thread in the margin, a red title, the fact in italics

    static Piece rubric(PaperArt a, String title, String text) {
        // Its text may carry links, as prose does.
        Style style = new Style(RUBRIC, true, INK, RUBRIC_LEADING);
        List<List<LinkedText.Word>> lines = LinkedText.lines(LinkedText.parse(text), i -> Piece.WIDTH - 8,
                s -> a.width(s, RUBRIC, true));
        int top = title.isEmpty() ? 0 : RUBRIC_LEADING;
        int height = top + lines.size() * RUBRIC_LEADING;
        return new Piece() {
            @Override public int height() { return height + GAP; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                p.g.fill(x, y, x + 1, y + height - 1, p.tint(RED));
                p.g.fill(x + 2, y + 2, x + 3, y + height - 3, p.tint(0x5aa32a25));
                if (!title.isEmpty()) p.text(title, x + 7, y, RUBRIC, RED, true, Piece.WIDTH - 8);
                for (int k = 0; k < lines.size(); k++) line(p, lines.get(k), x + 7, y + top + k * RUBRIC_LEADING, style, hover);
            }
        };
    }

    /** A rubric written from the game itself. */
    private static Piece fact(PaperArt a, Entry entry, String provider) {
        return switch (provider) {
            case "route_home" -> {
                if (entry.route().isEmpty()) yield Piece.gap(0);
                yield rubric(a, gui("road.short." + entry.route()) + ".", I18n.get("grimmorium.fact.route_home",
                        I18n.get("grimmorium.fact.home." + entry.route()), I18n.get(entry.titleKey()),
                        Math.round(GrimmoriumFacts.homeWear() * 100), Math.round(GrimmoriumFacts.homeSpeed() * 100)));
            }
            default -> Piece.gap(0);
        };
    }

    // ---- a heading, kept with what follows, with an aside on the right if any

    public static Piece heading(String text) { return heading(text, ""); }

    public static Piece heading(String text, String aside) {
        return new Piece() {
            @Override public int height() { return 17; }
            @Override public boolean keepWithNext() { return true; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                p.text(text, x, y, 13, INK, false, Piece.WIDTH);
                int after = x + p.width(text, 13, false) + 6, end = x + Piece.WIDTH;
                if (!aside.isEmpty()) {
                    p.right(aside, end, y + 3, 9, MUTED, true, 120);
                    end -= p.width(aside, 9, true) + 6;
                }
                Pen.rule(p, after, y + 8, end - after);
            }
        };
    }

    // ---- items in slots, named or in a plain row

    private static void items(EntryBlock.Items block, List<Piece> pieces) {
        List<ItemStack> stacks = stacks(block.items());
        int perRow = block.named() ? 3 : Piece.WIDTH / 22, cell = block.named() ? Piece.WIDTH / 3 : 22;
        for (int start = 0; start < stacks.size(); start += perRow) {
            List<ItemStack> row = stacks.subList(start, Math.min(stacks.size(), start + perRow));
            pieces.add(new Piece() {
                @Override public int height() { return 24; }
                @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                    for (int k = 0; k < row.size(); k++) {
                        int at = x + k * cell;
                        slot(p, row.get(k), at, y, hover, null);
                        if (block.named()) p.lines(row.get(k).getHoverName().getString(), at + 22, y + 3, cell - 26, INK);
                    }
                }
            });
        }
        pieces.add(Piece.gap(2));
    }

    private static List<ItemStack> stacks(List<ResourceLocation> ids) {
        List<ItemStack> out = new ArrayList<>();
        for (ResourceLocation id : ids) BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> out.add(new ItemStack(item)));
        return out;
    }

    /** An item in its slot; under the pointer its tooltip, and a click opens the page covering it (other than {@code from}). */
    static void slot(PaperArt a, ItemStack stack, int x, int y, Hover hover, Entry from) {
        Pen.item(a, stack, x, y, hover);
        if (a.over(x, y, 18, 18)) {
            Entry e = EntryRegistry.of(stack.getItem());
            if (e != null && e != from && EntryRegistry.shown(e) && Known.listed(e) && !Known.sealed(e)) hover.link = e.id();
        }
    }

    // ---- where to find it

    private static void obtain(PaperArt a, Entry entry, EntryBlock.Obtain block, List<Piece> pieces) {
        pieces.add(heading(gui("block.obtain")));
        List<ItemStack> stacks = new ArrayList<>();
        List<List<String>> labels = new ArrayList<>();
        for (EntryBlock.Obtain.Slot s : block.slots()) {
            var item = BuiltInRegistries.ITEM.getOptional(s.item());
            if (item.isEmpty()) continue;
            ItemStack stack = new ItemStack(item.get());
            stacks.add(stack);
            String label = s.label().isEmpty() ? stack.getHoverName().getString() : I18n.get(entry.key(s.label()));
            labels.add(Pen.wrap(a, label, 10, false, i -> 68));
        }
        for (int start = 0; start < stacks.size(); start += 3) {
            int from = start, to = Math.min(stacks.size(), start + 3);
            pieces.add(new Piece() {
                @Override public int height() { return 24; }
                @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                    for (int k = from; k < to; k++) {
                        int at = x + (k - from) * 92;
                        slot(p, stacks.get(k), at, y, hover, entry);
                        List<String> l = labels.get(k);
                        int top = l.size() > 1 ? y : y + 4;
                        for (int n = 0; n < l.size() && n < 2; n++) p.text(l.get(n), at + 21, top + n * 9, 10, INK, false, 70);
                    }
                }
            });
        }
        if (!block.also().isEmpty()) text(a, I18n.get(entry.key(block.also())), false, ASIDE, pieces);
        pieces.add(Piece.gap(GAP));
    }

    // ---- what it goes into, read from the recipes the client knows

    private static final int USED_ROW = Piece.WIDTH / 22;

    private static void usedIn(Entry entry, List<Piece> pieces) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        List<ItemStack> mine = stacks(entry.items());
        Set<Item> own = new LinkedHashSet<>();
        mine.forEach(s -> own.add(s.getItem()));
        Set<Item> found = new LinkedHashSet<>();
        for (var holder : level.getRecipeManager().getRecipes()) {
            var recipe = holder.value();
            ItemStack result;
            try {
                result = recipe.getResultItem(level.registryAccess());
            } catch (RuntimeException e) {
                continue;
            }
            if (result.isEmpty() || own.contains(result.getItem()) || found.contains(result.getItem())) continue;
            for (Ingredient ing : recipe.getIngredients()) {
                if (mine.stream().anyMatch(ing)) {
                    found.add(result.getItem());
                    break;
                }
            }
        }
        if (found.isEmpty()) return;
        List<Item> sorted = new ArrayList<>(found);
        sorted.sort((x, y) -> BuiltInRegistries.ITEM.getKey(x).compareTo(BuiltInRegistries.ITEM.getKey(y)));
        boolean more = sorted.size() > USED_ROW;
        List<ItemStack> shown = sorted.subList(0, more ? USED_ROW - 2 : sorted.size()).stream().map(ItemStack::new).toList();
        pieces.add(heading(gui("block.used_in")));
        pieces.add(new Piece() {
            @Override public int height() { return 24; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                for (int k = 0; k < shown.size(); k++) slot(p, shown.get(k), x + k * 22, y, hover, entry);
                if (more) p.text(gui("block.used_in.more"), x + shown.size() * 22 + 3, y + 5, 10, MUTED, true, 60);
            }
        });
        pieces.add(Piece.gap(GAP));
    }

    // ---- one recipe, drawn small

    private static void recipe(ResourceLocation id, List<Piece> pieces) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var holder = level.getRecipeManager().byKey(id);
        if (holder.isEmpty()) return;
        var recipe = holder.get().value();
        ItemStack result = recipe.getResultItem(level.registryAccess());
        List<Ingredient> ingredients = recipe.getIngredients();
        if (recipe instanceof AbstractCookingRecipe) {
            String where = gui(recipe instanceof HellForgeRecipe ? "recipe.hell_forge"
                    : "recipe." + BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()).getPath());
            pieces.add(new Piece() {
                @Override public int height() { return 26; }
                @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                    slot(p, cycle(ingredients.getFirst()), x, y + 2, hover, null);
                    p.text("\u2192", x + 25, y + 5, 12, MUTED, false, 20);
                    slot(p, result, x + 42, y + 2, hover, null);
                    p.text(where, x + 66, y + 7, 10, MUTED, true, Piece.WIDTH - 70);
                }
            });
            return;
        }
        int w = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        int rows = (ingredients.size() + w - 1) / Math.max(1, w);
        pieces.add(new Piece() {
            @Override public int height() { return rows * 19 + 6; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                for (int k = 0; k < ingredients.size(); k++) {
                    int sx = x + (k % w) * 19, sy = y + (k / w) * 19;
                    ItemStack shown = cycle(ingredients.get(k));
                    if (shown.isEmpty()) Pen.slot(p, sx, sy, 18, MUTED);
                    else slot(p, shown, sx, sy, hover, null);
                }
                int mid = y + rows * 19 / 2 - 9;
                p.text("\u2192", x + w * 19 + 6, mid + 3, 12, MUTED, false, 20);
                slot(p, result, x + w * 19 + 24, mid, hover, null);
                if (result.getCount() > 1) p.text("\u00d7" + result.getCount(), x + w * 19 + 46, mid + 5, 10, MUTED, true, 30);
            }
        });
    }

    /** An ingredient that takes several items shows each in turn. */
    private static ItemStack cycle(Ingredient ingredient) {
        ItemStack[] items = ingredient.getItems();
        if (items.length == 0) return ItemStack.EMPTY;
        return items[(int) (Util.getMillis() / 1000 % items.length)];
    }

    // ---- weapons and tools: damage and speed, from the item itself

    private static void tools(Entry entry, EntryBlock.Tools block, List<Piece> pieces) {
        List<ItemStack> stacks = stacks(block.items());
        if (stacks.isEmpty()) return;
        int uses = stacks.getFirst().getMaxDamage();
        pieces.add(heading(block.titleKey().isEmpty() ? gui("block.tools") : I18n.get(entry.key(block.titleKey())),
                uses > 0 ? gui("block.tools.uses", number(uses)) : ""));
        for (ItemStack stack : stacks) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            String note = block.notes().containsKey(id) ? I18n.get(entry.key(block.notes().get(id))) : stats(stack);
            pieces.add(new Piece() {
                @Override public int height() { return 19; }
                @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                    slot(p, stack, x, y, hover, entry);
                    p.text(stack.getHoverName().getString(), x + 23, y + 4, 11, INK, false, 120);
                    p.right(note, x + Piece.WIDTH, y + 5, 10, MUTED, true, 160);
                }
            });
        }
        pieces.add(Piece.gap(GAP));
    }

    /** "31 damage · 1.4 attacks/s", as the item's own tooltip would add them up. */
    private static String stats(ItemStack stack) {
        double damage = sum(stack, Attributes.ATTACK_DAMAGE, EquipmentSlotGroup.MAINHAND);
        double speed = sum(stack, Attributes.ATTACK_SPEED, EquipmentSlotGroup.MAINHAND);
        if (damage == 0 && speed == 0) return "";
        return gui("block.tools.stats", number(1 + damage), number(4 + speed));
    }

    private static double sum(ItemStack stack, Holder<Attribute> attribute, EquipmentSlotGroup group) {
        double[] total = {0};
        stack.getAttributeModifiers().forEach(group, (attr, mod) -> {
            if (attr.equals(attribute) && mod.operation() == AttributeModifier.Operation.ADD_VALUE) total[0] += mod.amount();
        });
        return total[0];
    }

    static String number(double n) {
        String code = Minecraft.getInstance().options.languageCode;
        NumberFormat f = NumberFormat.getNumberInstance(Locale.forLanguageTag(code.replace('_', '-')));
        f.setMaximumFractionDigits(1);
        return f.format(Math.round(n * 10) / 10.0);
    }

    // ---- armour: each piece's protection, then the set

    private static void armour(PaperArt a, Entry entry, EntryBlock.Armour block, List<Piece> pieces) {
        List<ItemStack> stacks = stacks(block.items());
        if (stacks.isEmpty()) return;
        pieces.add(heading(block.titleKey().isEmpty() ? gui("block.armour") : I18n.get(entry.key(block.titleKey()))));
        int total = 0;
        double toughness = 0, knockback = 0;
        List<Integer> points = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (ItemStack stack : stacks) {
            EquipmentSlot slot = stack.getItem() instanceof ArmorItem armor ? armor.getEquipmentSlot() : EquipmentSlot.CHEST;
            EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot);
            int pts = (int) Math.round(sum(stack, Attributes.ARMOR, group));
            points.add(pts);
            total += pts;
            toughness = Math.max(toughness, sum(stack, Attributes.ARMOR_TOUGHNESS, group));
            knockback += sum(stack, Attributes.KNOCKBACK_RESISTANCE, group);
            names.add(gui("piece." + slot.getName()));
        }
        pieces.add(new Piece() {
            @Override public int height() { return 24; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                for (int k = 0; k < stacks.size() && k < 4; k++) {
                    int at = x + k * 68;
                    slot(p, stacks.get(k), at, y, hover, entry);
                    p.text(String.valueOf(points.get(k)), at + 22, y + 1, 12, INK, false, 40);
                    p.text(names.get(k), at + 22, y + 12, 8, MUTED, true, 44);
                }
            }
        });
        List<String> parts = new ArrayList<>();
        parts.add(gui("block.armour.protection", total));
        if (toughness > 0) parts.add(gui("block.armour.toughness", number(toughness)));
        if (knockback >= 1 - 1e-6) parts.add(gui("block.armour.unmoved", stacks.size()));
        else if (knockback > 0) parts.add(gui("block.armour.knockback", Math.round(knockback * 100)));
        text(a, String.join(" \u00b7 ", parts), false, new Style(9, true, MUTED, 11), pieces);
        pieces.add(Piece.gap(GAP));
    }

    // ---- links to other entries, flowing like words

    private static void related(PaperArt a, List<ResourceLocation> ids, List<Piece> pieces) {
        StringBuilder s = new StringBuilder();
        for (ResourceLocation id : ids) {
            Entry e = EntryRegistry.get(id);
            if (e == null || !EntryRegistry.shown(e) || !Known.listed(e) || Known.sealed(e)) continue;
            String title = I18n.get(e.titleKey()).replace("[", "(").replace("]", ")");
            if (!s.isEmpty()) s.append(" \u00b7 ");
            s.append('[').append(title).append("](").append(id).append(')');
        }
        if (s.isEmpty()) return;
        pieces.add(heading(gui("block.related")));
        text(a, s.toString(), false, ASIDE, pieces);
        pieces.add(Piece.gap(GAP));
    }
}
