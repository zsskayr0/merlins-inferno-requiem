package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.block.HellForgeCoreBlock;
import dev.zsskayr.merlins_inferno.client.grimmorium.Known;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryBlock;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.forge.ForgeThermalData;
import dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure.Layout;
import dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure.Shape;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * The pieces only a lesson has: the line of its steps, a multiblock in 3D, a process on its scale of heat, an item with a
 * note, a condition ticked from what the reader has done, a warning. Facts come from the game, never from the text.
 */
public final class LessonPieces {
    private static final int GAP = 6;

    private LessonPieces() {}

    private static String gui(String key, Object... args) { return EntryPieces.gui(key, args); }

    /** Degrees Celsius, as the forge's own screen shows them, from the Kelvin the rules are written in. */
    static String celsius(double kelvin) {
        return String.valueOf(Math.round(kelvin - ForgeThermalData.KELVIN_OFFSET));
    }

    // ---- a step: a new page, the line of the lesson's steps, "Step n of m · title"

    /** The head of a step; {@link #index} is what a click on another step's mark turns to. */
    public static final class Step implements Piece {
        public final int index;
        private final List<String> titles;

        Step(int index, List<String> titles) {
            this.index = index;
            this.titles = titles;
        }

        @Override public int height() { return 62; }
        @Override public boolean keepWithNext() { return true; }
        @Override public boolean breakBefore() { return true; }

        @Override public void draw(PaperArt a, int x, int y, Hover hover) {
            int n = titles.size();
            int left = x + 18, span = Piece.WIDTH - 36;
            for (int i = 0; i < n; i++) {
                int cx = n == 1 ? x + Piece.WIDTH / 2 : left + span * i / (n - 1);
                if (i + 1 < n) {
                    int nx = left + span * (i + 1) / (n - 1);
                    a.g.fill(cx + 7, y + 6, nx - 7, y + 7, a.tint(i < index ? INK : Pen.RULE));
                }
                boolean over = a.over(cx - 22, y - 2, 44, 28);
                int ink = i == index ? RED : i < index ? INK : Pen.PENCIL;
                if (over && i != index) {
                    hover.step = i;
                    ink = 0xff6e1512;
                }
                mark(a, cx, y + 6, ink, i <= index);
                a.centered(titles.get(i), cx, y + 15, 9, ink, true, 52);
            }
            String head = gui("lesson.step", index + 1, n, titles.get(index));
            a.text(head, x, y + 32, 13, INK, false, Piece.WIDTH);
            Pen.rule(a, x, y + 49, Piece.WIDTH);
        }

        /** A step's mark: a small ring, filled once reached. */
        private static void mark(PaperArt a, int cx, int cy, int ink, boolean filled) {
            int c = a.tint(ink);
            a.g.fill(cx - 3, cy - 6, cx + 4, cy - 5, c);
            a.g.fill(cx - 3, cy + 6, cx + 4, cy + 7, c);
            a.g.fill(cx - 6, cy - 3, cx - 5, cy + 4, c);
            a.g.fill(cx + 6, cy - 3, cx + 7, cy + 4, c);
            for (int k = 0; k < 2; k++) {
                a.g.fill(cx - 5 + k, cy - 5 + (1 - k), cx - 4 + k, cy - 4 + (1 - k), c);
                a.g.fill(cx + 4 + (1 - k), cy - 5 + k, cx + 5 + (1 - k), cy - 4 + k, c);
                a.g.fill(cx - 5 + k, cy + 5 - (1 - k), cx - 4 + k, cy + 6 - (1 - k), c);
                a.g.fill(cx + 4 + (1 - k), cy + 5 - k, cx + 5 + (1 - k), cy + 6 - k, c);
            }
            if (filled) a.g.fill(cx - 2, cy - 2, cx + 3, cy + 3, c);
        }
    }

    public static List<String> stepTitles(Entry entry) {
        List<String> titles = new ArrayList<>();
        for (EntryBlock b : entry.blocks()) if (b instanceof EntryBlock.Step s) titles.add(I18n.get(entry.key(s.key())));
        return titles;
    }

    // ---- a fact written from the forge's rules: what heat a core reaches and where it works best

    static Piece forgeCore(PaperArt a, ResourceLocation coreId) {
        var level = Minecraft.getInstance().level;
        Block block = BuiltInRegistries.BLOCK.get(coreId);
        if (level == null || !(block instanceof HellForgeCoreBlock core)) return Piece.gap(0);
        var profile = ForgeThermalData.core(level, core);
        var shell = ForgeThermalData.shell(level, core.shellBlock());
        return EntryPieces.rubric(a, block.getName().getString() + ".", I18n.get("grimmorium.fact.forge_core",
                celsius(profile.min()), celsius(Math.min(profile.max(), shell.max())), celsius(profile.efficient())));
    }

    // ---- an item and a line beside it

    static void note(PaperArt a, Entry entry, EntryBlock.Note block, List<Piece> pieces) {
        var item = BuiltInRegistries.ITEM.getOptional(block.item());
        if (item.isEmpty()) return;
        ItemStack stack = new ItemStack(item.get());
        List<String> lines = Pen.wrap(a, I18n.get(entry.key(block.key())), 10, true, i -> Piece.WIDTH - 26);
        int height = Math.max(22, lines.size() * 11 + 4);
        pieces.add(new Piece() {
            @Override public int height() { return height + 4; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                EntryPieces.slot(p, stack, x, y, hover, entry);
                int top = y + (lines.size() == 1 ? 5 : 1);
                for (int k = 0; k < lines.size(); k++) p.text(lines.get(k), x + 25, top + k * 11, 10, INK, true, 400);
            }
        });
    }

    // ---- a condition: ticked or crossed from what the server knows

    static void condition(PaperArt a, Entry entry, EntryBlock.Condition block, List<Piece> pieces) {
        List<String> lines = Pen.wrap(a, I18n.get(entry.key(block.key())), 10, true, i -> Piece.WIDTH - 16);
        pieces.add(new Piece() {
            @Override public int height() { return lines.size() * 11 + GAP; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                boolean met = Known.met(block.requirement());
                if (met) tick(p, x + 1, y + 1, GREEN);
                else cross(p, x + 1, y + 1, RED);
                if (p.over(x, y, Piece.WIDTH, lines.size() * 11)) hover.tip = gui(met ? "lesson.met" : "lesson.unmet");
                for (int k = 0; k < lines.size(); k++) p.text(lines.get(k), x + 14, y + k * 11, 10, met ? INK : MUTED, true, 400);
            }
        });
    }

    private static void tick(PaperArt a, int x, int y, int color) {
        int c = a.tint(color);
        for (int k = 0; k < 3; k++) a.g.fill(x + k, y + 4 + k, x + k + 2, y + 5 + k, c);
        for (int k = 0; k < 6; k++) a.g.fill(x + 3 + k, y + 6 - k, x + 5 + k, y + 7 - k, c);
    }

    private static void cross(PaperArt a, int x, int y, int color) {
        int c = a.tint(color);
        for (int k = 0; k < 8; k++) {
            a.g.fill(x + k, y + k, x + k + 1, y + k + 1, c);
            a.g.fill(x + 7 - k, y + k, x + 8 - k, y + k + 1, c);
        }
    }

    // ---- a warning: red, with its mark in the margin

    static void warning(PaperArt a, Entry entry, EntryBlock.Warning block, List<Piece> pieces) {
        List<String> lines = Pen.wrap(a, I18n.get(entry.key(block.key())), 10, true, i -> Piece.WIDTH - 14);
        int height = lines.size() * 11;
        pieces.add(new Piece() {
            @Override public int height() { return height + GAP; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                p.text("!", x + 2, y - 3, 16, RED, false, 10);
                for (int k = 0; k < lines.size(); k++) p.text(lines.get(k), x + 12, y + k * 11, 10, RED, true, 400);
            }
        });
    }

    // ---- a process: what goes in, its band on the core's scale of heat, what comes out

    static void process(PaperArt a, Entry entry, EntryBlock.Process block, List<Piece> pieces) {
        var level = Minecraft.getInstance().level;
        var inputItem = BuiltInRegistries.ITEM.getOptional(block.input());
        Block coreBlock = BuiltInRegistries.BLOCK.get(block.core());
        if (level == null || inputItem.isEmpty() || !(coreBlock instanceof HellForgeCoreBlock core)) return;
        ItemStack input = new ItemStack(inputItem.get());
        var recipe = ForgeThermalData.recipe(level, input);
        if (recipe.isEmpty()) return;
        ItemStack output = recipe.get().value().getResultItem(level.registryAccess());
        var material = ForgeThermalData.material(level, input, recipe.get().id());
        var profile = ForgeThermalData.core(level, core);
        double low = profile.min(), high = Math.min(profile.max(), ForgeThermalData.shell(level, core.shellBlock()).max());
        List<String> inLabel = Pen.wrap(a, block.inputLabel().isEmpty() ? input.getHoverName().getString() : I18n.get(entry.key(block.inputLabel())),
                9, true, i -> 62);
        List<String> outLabel = Pen.wrap(a, block.outputLabel().isEmpty() ? output.getHoverName().getString() : I18n.get(entry.key(block.outputLabel())),
                9, true, i -> 62);
        String band = celsius(material.min()) + " \u2013 " + celsius(material.max()) + " \u00b0C";
        pieces.add(new Piece() {
            @Override public int height() { return 56; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                int sy = y + 12;
                EntryPieces.slot(p, input, x + 4, sy, hover, entry);
                for (int k = 0; k < inLabel.size() && k < 2; k++) p.centered(inLabel.get(k), x + 13, sy + 21 + k * 9, 9, MUTED, true, 66);
                int bx = x + 44, bw = 178, by = sy + 7;
                p.g.fill(bx, by, bx + bw, by + 5, p.tint(0xffdccba8));
                p.g.fill(bx, by + 5, bx + bw, by + 6, p.tint(0x60000000));
                int from = bx + at(material.min(), low, high, bw), to = bx + at(material.max(), low, high, bw);
                p.g.fill(from, by, Math.max(from + 1, to), by + 5, p.tint(0xffc0463c));
                p.centered(band, (from + to) / 2, by - 13, 10, RED, true, 120);
                if (material.critical() <= high) {
                    int c = bx + at(material.critical(), low, high, bw);
                    p.g.fill(c, by - 4, c + 1, by + 9, p.tint(INK));
                    p.centered(gui("lesson.critical"), c, by + 11, 8, INK, true, 60);
                    if (p.over(c - 4, by - 4, 9, 14)) hover.tip = celsius(material.critical()) + " \u00b0C";
                }
                p.text(celsius(low), bx, by + 11, 8, MUTED, true, 30);
                p.right(celsius(high), bx + bw, by + 11, 8, MUTED, true, 30);
                p.text("\u203a", bx + bw + 7, by - 3, 12, MUTED, false, 10);
                EntryPieces.slot(p, output, x + Piece.WIDTH - 22, sy, hover, entry);
                for (int k = 0; k < outLabel.size() && k < 2; k++)
                    p.centered(outLabel.get(k), x + Piece.WIDTH - 13, sy + 21 + k * 9, 9, MUTED, true, 66);
            }
        });
    }

    private static int at(double k, double low, double high, int width) {
        return (int) Math.round(Math.clamp((k - low) / Math.max(1, high - low), 0, 1) * width);
    }

    // ---- a multiblock: the forge in 3D on the left, its pieces and notes on the right

    private static final int VIEW = 132, RIGHT = 146;

    static void build(PaperArt a, Entry entry, EntryBlock.Build block, List<Piece> pieces) {
        Block coreBlock = BuiltInRegistries.BLOCK.get(block.core());
        if (!(coreBlock instanceof HellForgeCoreBlock core)) return;
        List<List<String>> notes = new ArrayList<>();
        int notesHeight = 0;
        for (String key : block.notes()) {
            List<String> lines = Pen.wrap(a, I18n.get(entry.key(key)), 10, true, i -> Piece.WIDTH - RIGHT - 8);
            notes.add(lines);
            notesHeight += lines.size() * 11 + 8;
        }
        ForgeView view = new ForgeView(core);
        int right = 16 + 6 * 21 + 26 + notesHeight;
        int height = Math.max(VIEW + 12 + 4 * 13, right);
        pieces.add(new Piece() {
            @Override public int height() { return height + GAP; }
            @Override public void draw(PaperArt p, int x, int y, Hover hover) {
                view.draw(p, x, y, hover, notes);
            }
        });
    }

    /** One forge on the page: its width, height, roof and layer chosen by the reader, turned by dragging. */
    private static final class ForgeView implements Hover.Widget {
        private final HellForgeCoreBlock core;
        private final List<Layout> sizes = new ArrayList<>();
        private Layout layout = Layout.CUBE_3;
        private int height = 3, layer = -1;
        private boolean roof = true;
        private float yaw = 45, pitch = 30, zoom = 1;
        private String over;
        private boolean dragging;
        private Shape shape;
        private Map<BlockPos, ForgeModel.Part> parts;

        ForgeView(HellForgeCoreBlock core) {
            this.core = core;
            for (Layout l : Layout.values()) if (core.supports(l)) sizes.add(l);
            rebuild();
        }

        private void rebuild() {
            shape = ForgeModel.shape(layout, height, roof);
            height = shape.height();
            parts = ForgeModel.build(layout, shape, core.getTier() == 1);
            if (layer >= shape.height()) layer = -1;
        }

        @Override public boolean click() {
            if (over == null) return false;
            String[] o = over.split(":");
            switch (o[0]) {
                case "view" -> dragging = true;
                case "size" -> {
                    layout = sizes.get(Integer.parseInt(o[1]));
                    height = 2 * layout.radius() + 1;
                    layer = -1;
                }
                case "layer" -> layer = Integer.parseInt(o[1]);
                case "height" -> height = Integer.parseInt(o[1]);
                case "roof" -> roof = o[1].equals("1");
                default -> { return false; }
            }
            if (!o[0].equals("view")) {
                rebuild();
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1.5F, 0.5F));
            }
            return true;
        }

        @Override public void drag(double dx, double dy) {
            if (!dragging) return;
            yaw += (float) dx * 1.2F;
            pitch = Math.clamp(pitch + (float) dy * 0.8F, -10, 80);
        }

        @Override public boolean scroll(double by) {
            if (!"view".equals(over)) return false;
            zoom = Math.clamp(zoom * (by > 0 ? 1.12F : 1 / 1.12F), 0.6F, 2.6F);
            return true;
        }

        void draw(PaperArt p, int x, int y, Hover hover, List<List<String>> notes) {
            if (org.lwjgl.glfw.GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(), 0)
                    != org.lwjgl.glfw.GLFW.GLFW_PRESS) dragging = false;
            over = null;
            if (p.over(x, y, VIEW, VIEW)) {
                over = "view";
                hover.widget = this;
            }
            render(p, x + VIEW / 2, y + VIEW / 2);
            int cy = y + VIEW + 2;
            p.centered(gui("build.turn"), x + VIEW / 2, cy, 8, MUTED, true, VIEW);
            cy += 12;
            List<String> sizeNames = new ArrayList<>();
            for (Layout l : sizes) sizeNames.add(String.valueOf(2 * l.radius() + 1));
            choices(p, hover, gui("build.size"), sizeNames, sizes.indexOf(layout), "size", x, cy, 0);
            cy += 13;
            List<String> layers = new ArrayList<>();
            for (int i = 1; i <= shape.height(); i++) layers.add(String.valueOf(i));
            layers.add(gui("build.all"));
            choices(p, hover, gui("build.layer"), layers, layer < 0 ? layers.size() - 1 : layer, "layer", x, cy, 0);
            cy += 13;
            if (layout.tower()) {
                List<String> heights = new ArrayList<>();
                int first = 2 * layout.radius() + 1;
                for (int h = first; h <= dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure.MAX_HEIGHT; h += 2) heights.add(String.valueOf(h));
                choices(p, hover, gui("build.height"), heights, (height - first) / 2, "height", x, cy, first);
                cy += 13;
                choices(p, hover, gui("build.roof"), List.of(gui("build.roof.yes"), gui("build.roof.no")), roof ? 0 : 1, "roof", x, cy, -1);
            }
            pieces(p, x + RIGHT, y, hover, notes);
        }

        /** A row of choices, the chosen one red and underlined; {@code base} turns the index into the value clicked. */
        private void choices(PaperArt p, Hover hover, String label, List<String> names, int chosen, String key, int x, int y, int base) {
            p.text(label, x, y, 9, MUTED, true, 34);
            int at = x + 36;
            for (int i = 0; i < names.size(); i++) {
                String n = names.get(i);
                int w = Math.max(6, p.width(n, 9, false));
                boolean on = i == chosen, over = p.over(at - 2, y - 2, w + 4, 12);
                if (over) {
                    String value = switch (key) {
                        case "layer" -> i == names.size() - 1 ? "-1" : String.valueOf(i);
                        case "height" -> String.valueOf(base + 2 * i);
                        case "roof" -> i == 0 ? "1" : "0";
                        default -> String.valueOf(i);
                    };
                    this.over = key + ":" + value;
                    hover.widget = this;
                }
                p.text(n, at, y, 9, on || over ? RED : INK, false, 40);
                if (on) p.g.fill(at, y + 10, at + w, y + 11, p.tint(0x99a32a25));
                at += w + 7;
            }
        }

        private BlockState state(ForgeModel.Part part) {
            return switch (part) {
                case SHELL -> core.shellBlock().defaultBlockState();
                case CORE -> core.defaultBlockState();
                case CONTROLLER -> {
                    BlockState s = core.controllerBlock().defaultBlockState();
                    yield s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH) : s;
                }
                case SPEED -> ModBlocks.HELL_FORGE_SPEED_CATALYST.get().defaultBlockState();
                case YIELD -> ModBlocks.HELL_FORGE_YIELD_CATALYST.get().defaultBlockState();
            };
        }

        private void render(PaperArt p, int cx, int cy) {
            var mc = Minecraft.getInstance();
            var dispatcher = mc.getBlockRenderer();
            int side = 2 * shape.radius() + 1;
            float fit = VIEW / Math.max(side * 1.75F, shape.height() * 1.15F + side * 0.55F) * zoom;
            var pose = p.g.pose();
            p.g.flush();
            pose.pushPose();
            pose.translate(cx, cy, 160);
            pose.scale(fit, -fit, fit);
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.translate(-0.5F, -(shape.yMin() + shape.yMax()) / 2F - 0.5F, -0.5F);
            Lighting.setupFor3DItems();
            var buffers = p.g.bufferSource();
            int shownY = layer < 0 ? Integer.MIN_VALUE : shape.yMin() + layer;
            for (var e : parts.entrySet()) {
                BlockPos pos = e.getKey();
                if (layer >= 0 && pos.getY() != shownY) continue;
                pose.pushPose();
                pose.translate(pos.getX(), pos.getY(), pos.getZ());
                dispatcher.renderSingleBlock(state(e.getValue()), pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        ModelData.EMPTY, null);
                pose.popPose();
            }
            p.g.flush();
            pose.popPose();
        }

        /** The pieces it takes, with how many, then what it holds, then the notes. */
        private void pieces(PaperArt p, int x, int y, Hover hover, List<List<String>> notes) {
            int w = Piece.WIDTH - RIGHT;
            p.text(gui("build.pieces"), x, y, 12, INK, false, w);
            int ry = y + 16;
            ry = row(p, hover, x, ry, w, new ItemStack(core.shellBlock()), "\u00d7" + ForgeModel.count(parts, ForgeModel.Part.SHELL));
            ry = row(p, hover, x, ry, w, new ItemStack(core.controllerBlock()), "\u00d71");
            ry = row(p, hover, x, ry, w, new ItemStack(core), "\u00d71");
            int cap = Math.max(0, layout.radius() - 1);
            if (layout.tower() && core.getTier() == 1) {
                ry = row(p, hover, x, ry, w, new ItemStack(ModBlocks.HELL_FORGE_SPEED_CATALYST.get()), gui("build.up_to", cap));
                ry = row(p, hover, x, ry, w, new ItemStack(ModBlocks.HELL_FORGE_YIELD_CATALYST.get()), gui("build.up_to", cap));
            }
            ry = row(p, hover, x, ry, w, new ItemStack(ModBlocks.HELL_FORGE_VAULT.get()), gui("build.optional"));
            ry += 2;
            p.text(gui("build.capacity", shape.lanes(layout), shape.fuelBuckets(layout)), x, ry, 9, MUTED, true, w);
            ry += 12;
            if (layout.tower() && Known.circle() < 2) {
                int n = p.lines(gui("build.second_circle"), x, ry, w, RED);
                ry += n * 10 + 2;
            }
            ry += 4;
            for (List<String> lines : notes) {
                int h = lines.size() * 11;
                p.g.fill(x, ry, x + 1, ry + h - 1, p.tint(RED));
                for (int k = 0; k < lines.size(); k++) p.text(lines.get(k), x + 6, ry + k * 11, 10, INK, true, 400);
                ry += h + 8;
            }
        }

        private static int row(PaperArt p, Hover hover, int x, int y, int w, ItemStack stack, String count) {
            Pen.item(p, stack, x, y, hover);
            p.text(stack.getHoverName().getString(), x + 22, y + 5, 10, INK, true, w - 50);
            p.right(count, x + w, y + 6, 9, MUTED, true, 40);
            return y + 21;
        }
    }
}
