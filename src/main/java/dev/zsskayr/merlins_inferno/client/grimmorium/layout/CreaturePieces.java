package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.grimmorium.Known;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryBlock;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.ItemStack;

/**
 * The pieces of a creature's page: how far it is known, its nature in lozenges, the old author's rumours struck through
 * once the truth is known, what it leaves behind. Numbers are its base attributes, read from the game.
 */
public final class CreaturePieces {
    /** The reader's second ink, for what they write over the old author. */
    public static final int READER = 0xff2f4a7a;
    private static final int GAP = 6;
    private static final String[] LAYERS = {"seen", "faced", "mastered"};

    private CreaturePieces() {}

    private static String gui(String key, Object... args) { return EntryPieces.gui(key, args); }

    /** The creature an entry is about: the first it is found by. */
    @SuppressWarnings("unchecked")
    public static EntityType<? extends LivingEntity> creature(Entry e) {
        if (e.discover().kind() != Entry.Discover.Kind.ENTITY || e.discover().ids().isEmpty()) return null;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(e.discover().ids().getFirst()).orElse(null);
        return type != null && DefaultAttributes.hasSupplier(type) ? (EntityType<? extends LivingEntity>) type : null;
    }

    // ---- how far it is known: seen, faced, mastered

    static Piece layers(Entry entry) {
        int level = Known.level(entry);
        return new Piece() {
            // Room under the rule for the red capital that opens the prose, which rises above its line.
            @Override public int height() { return 26; }
            @Override public void draw(PaperArt a, int x, int y, Hover hover) {
                for (int i = 0; i < 3; i++) {
                    boolean reached = level >= i + 1;
                    int at = x + i * 90, ink = reached ? INK : Pen.PENCIL;
                    ring(a, at + 4, y + 5, ink, reached);
                    a.text(gui("bestiary.layer." + LAYERS[i]), at + 13, y, 10, ink, true, 76);
                }
                Pen.rule(a, x, y + 15, Piece.WIDTH);
            }
        };
    }

    private static void ring(PaperArt a, int cx, int cy, int ink, boolean filled) {
        int c = a.tint(ink);
        a.g.fill(cx - 2, cy - 4, cx + 3, cy - 3, c);
        a.g.fill(cx - 2, cy + 4, cx + 3, cy + 5, c);
        a.g.fill(cx - 4, cy - 2, cx - 3, cy + 3, c);
        a.g.fill(cx + 4, cy - 2, cx + 5, cy + 3, c);
        a.g.fill(cx - 3, cy - 3, cx - 2, cy - 2, c);
        a.g.fill(cx + 3, cy - 3, cx + 4, cy - 2, c);
        a.g.fill(cx - 3, cy + 3, cx - 2, cy + 4, c);
        a.g.fill(cx + 3, cy + 3, cx + 4, cy + 4, c);
        if (filled) a.g.fill(cx - 1, cy - 1, cx + 2, cy + 2, a.tint(RED));
    }

    /** One pencilled line where a gate holds the rest back. */
    static Piece gate(int level) {
        return new Piece() {
            @Override public int height() { return 16; }
            @Override public void draw(PaperArt a, int x, int y, Hover hover) {
                a.text(gui("bestiary.gate." + level), x, y + 2, 10, Pen.PENCIL, true, Piece.WIDTH);
            }
        };
    }

    // ---- its nature: lozenges against the mod's weakest and strongest, the number beside

    private static double[][] range;

    /** The lowest and highest of each attribute over every creature of the mod, worked out once. */
    private static double[] range(Holder<Attribute> attribute, int row) {
        if (range == null) {
            List<Holder<Attribute>> attributes = List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.MOVEMENT_SPEED);
            range = new double[attributes.size()][];
            for (int i = 0; i < attributes.size(); i++) {
                double lo = Double.MAX_VALUE, hi = 0;
                for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                    if (!BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(Merlins_inferno.MODID)) continue;
                    double v = base(type, attributes.get(i));
                    if (v <= 0) continue;
                    lo = Math.min(lo, v);
                    hi = Math.max(hi, v);
                }
                range[i] = new double[] {lo == Double.MAX_VALUE ? 1 : lo, Math.max(hi, 1)};
            }
        }
        return range[row];
    }

    @SuppressWarnings("unchecked")
    static double base(EntityType<?> type, Holder<Attribute> attribute) {
        if (!DefaultAttributes.hasSupplier(type)) return 0;
        var supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
        return supplier.hasAttribute(attribute) ? supplier.getBaseValue(attribute) : 0;
    }

    /** How many of five lozenges a value earns between the lowest and the highest, on a log scale. */
    public static int lozenges(double value, double lo, double hi) {
        if (value <= 0) return 0;
        if (hi <= lo) return 3;
        double t = (Math.log(value) - Math.log(lo)) / (Math.log(hi) - Math.log(lo));
        return 1 + (int) Math.round(Math.clamp(t, 0, 1) * 4);
    }

    static void nature(Entry entry, EntryBlock.Nature block, List<Piece> pieces) {
        EntityType<?> type = creature(entry);
        if (type == null) return;
        pieces.add(EntryPieces.heading(gui("bestiary.nature")));
        for (String row : block.rows()) {
            int lit;
            String number = "";
            switch (row) {
                case "danger" -> lit = block.danger();
                default -> {
                    int i = List.of("health", "damage", "armour", "speed").indexOf(row);
                    Holder<Attribute> attr = List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.MOVEMENT_SPEED).get(i);
                    double v = base(type, attr);
                    double[] r = range(attr, i);
                    lit = lozenges(v, r[0], r[1]);
                    if (!row.equals("speed") && v > 0) number = EntryPieces.number(v);
                }
            }
            String note = block.notes().containsKey(row) ? I18n.get(entry.key(block.notes().get(row))) : "";
            String beside = number.isEmpty() ? note : note.isEmpty() ? number : number + " \u00b7 " + note;
            int shown = lit;
            pieces.add(new Piece() {
                @Override public int height() { return 13; }
                @Override public void draw(PaperArt a, int x, int y, Hover hover) {
                    a.text(gui("bestiary.nature." + row), x, y, 11, INK, true, 60);
                    for (int k = 0; k < 5; k++) lozenge(a, x + 70 + k * 13, y + 5, k < shown);
                    a.text(beside, x + 140, y + 1, 10, MUTED, true, Piece.WIDTH - 140);
                }
            });
        }
        pieces.add(Piece.gap(GAP));
    }

    /** A lozenge, red when lit, as the Self page marks a Mark's fervour. */
    static void lozenge(PaperArt a, int cx, int cy, boolean on) {
        for (int d = -4; d <= 4; d++) {
            int w = 4 - Math.abs(d);
            a.g.fill(cx - w, cy + d, cx + w + 1, cy + d + 1, a.tint(on ? 0xff7c1f1c : 0xff9c8a76));
            if (w > 0) a.g.fill(cx - w + 1, cy + d, cx + w, cy + d + 1, a.tint(on ? d < 0 ? 0xffd0443c : 0xffb0332e : 0xffdccba8));
        }
    }

    // ---- a rumour: the author's words, struck through and corrected once the reader knows better

    static void rumour(PaperArt a, Entry entry, EntryBlock.Rumour block, List<Piece> pieces) {
        boolean known = Known.level(entry) >= block.level();
        String said = I18n.get(entry.key(block.key()));
        List<String> lines = Pen.wrap(a, said, Pen.PROSE, false, i -> Piece.WIDTH);
        for (String line : lines) {
            pieces.add(new Piece() {
                @Override public int height() { return Pen.LEADING; }
                @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                    p.text(line, x, y, Pen.PROSE, known ? MUTED : INK, false, 400);
                    if (known) p.g.fill(x, y + 5, x + p.width(line, Pen.PROSE, false), y + 6, p.tint(0xcc38271f));
                }
            });
        }
        if (known) {
            List<String> truth = Pen.wrap(a, "\u2014 " + I18n.get(entry.key(block.truth())), 10, true, i -> Piece.WIDTH - 10);
            for (String line : truth) {
                pieces.add(new Piece() {
                    @Override public int height() { return 11; }
                    @Override public void draw(PaperArt p, int x, int y, Hover hover) { p.text(line, x + 10, y, 10, READER, true, 400); }
                });
            }
        }
        pieces.add(Piece.gap(GAP));
    }

    // ---- what it leaves

    static void rewards(PaperArt a, Entry entry, EntryBlock.Rewards block, List<Piece> pieces) {
        boolean mastered = Known.level(entry) >= Known.MASTERED;
        List<ItemStack> stacks = new ArrayList<>();
        for (ResourceLocation id : block.items()) BuiltInRegistries.ITEM.getOptional(id).ifPresent(i -> stacks.add(new ItemStack(i)));
        pieces.add(EntryPieces.heading(gui("bestiary.rewards")));
        int perRow = mastered ? 7 : 4;
        String aside = mastered ? block.chest() ? gui("bestiary.rewards.chest") : "" : gui("bestiary.rewards.unknown");
        for (int start = 0; start < Math.max(1, stacks.size()); start += perRow) {
            int from = start, to = Math.min(stacks.size(), start + perRow);
            boolean first = start == 0;
            pieces.add(new Piece() {
                @Override public int height() { return 24; }
                @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                    if (!mastered) {
                        for (int k = 0; k < 4; k++) Pen.slot(p, x + k * 22, y, 18, Pen.PENCIL);
                    } else for (int k = from; k < to; k++) EntryPieces.slot(p, stacks.get(k), x + (k - from) * 22, y, hover, entry);
                    if (first && !aside.isEmpty()) p.text(aside, x + (mastered ? Math.min(stacks.size(), perRow) : 4) * 22 + 6, y + 5, 9, MUTED, true, 130);
                }
            });
            if (!mastered) break;
        }
        if (mastered && !block.also().isEmpty()) EntryPieces.text(a, I18n.get(entry.key(block.also())), false, EntryPieces.ASIDE, pieces);
        pieces.add(Piece.gap(GAP));
    }
}
