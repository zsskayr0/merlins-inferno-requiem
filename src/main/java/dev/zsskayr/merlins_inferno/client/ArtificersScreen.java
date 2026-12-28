package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.menu.ArtificersMenu.*;

import dev.zsskayr.merlins_inferno.client.inspection.InspectionCamera;
import dev.zsskayr.merlins_inferno.client.paper.Ink;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt.Mark;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.menu.ArtificersMenu;
import dev.zsskayr.merlins_inferno.recipe.ArmorUpgradeRecipe;
import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeGoods;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeMaterial;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeRules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * The Artificer's Table: the player stands before it between the sheet of what they wear and their inventory, already dressed in what
 * is about to be put on. The drawing agreed on is merlins_inferno_docs/docs/armor_upgrades/screen_v01/2_States_of_A.png.
 */
public final class ArtificersScreen extends AbstractContainerScreen<ArtificersMenu> {
    private static final int INK = ProfileArt.INK, MUTED = ProfileArt.MUTED, RED = ProfileArt.RED, PALE = 0xffa8967e, CREAM = 0xfff3e6c8, BODY = 0xffdccba8, RIM = 0xffb4a794, LIT = 0xfff8eed4,
            GREEN = 0xff3e6234, SCALE = 0xff704a2c, RULE = 0xff8f7a64;
    private static final float SHEETS_AT = 60, SHEET_MS = 280, CLOSE_MS = 200;
    private static final int ROWS_Y = 42, ROW = 27, WORK_Y = ROWS_Y + 4 * ROW + 11, BUTTON_X = SHEET_W / 2 - 45, BUTTON_Y = WORK_Y + 43, BUTTON_W = 90, BUTTON_H = 18, SETS_Y = ROWS_Y + 4 * ROW + 78;
    private static final int[] CLOSE = {BAG_W - 30, 12, 17, 17};
    private static final String[] NAMES = {"helmet", "chestplate", "leggings", "boots"};
    /** How high on the body each piece is seen, and where one ends and the next begins, in blocks. */
    private static final double[] AT = {1.72, 1.15, .6, .12}, FROM = {1.42, .75, .28};

    private final long opened = Util.getMillis();
    private int piece, chosen = -1;
    private float fit = 1, left, top;
    private int apart;
    private long closing;
    private boolean inspecting, rotating, turned;
    private double pressedX, pressedY;
    private ItemStack tip = ItemStack.EMPTY;
    private List<RecipeHolder<ArmorUpgradeRecipe>> recipes = List.of();

    public ArtificersScreen(ArtificersMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        for (int i = 3; i >= 0; i--) if (ArmorUpgrade.takes(menu.worn(i))) piece = i;
    }

    private static String word(String key, Object... with) { return Component.translatable("gui.merlins_inferno.artificer." + key, with).getString(); }

    @Override protected void init() {
        super.init();
        fit = Math.min(1, Math.min(width / (WIDTH + 20F), height / (HEIGHT + 20F)));
        int span = Mth.clamp(Mth.floor(width / fit) - 20, WIDTH, WIDEST);
        apart = span - WIDTH;
        left = (width - span * fit) / 2;
        top = (height - HEIGHT * fit) / 2;
        // the whole window is ours, so recipe viewers find no room to draw over the world
        leftPos = topPos = 0;
        imageWidth = width;
        imageHeight = height;
        if (!inspecting) {
            inspecting = true;
            // with their back to the table, so that it is seen behind them
            var state = minecraft.level.getBlockState(menu.table);
            Vec3 middle = menu.table.getCenter();
            if (state.getBlock() instanceof dev.zsskayr.merlins_inferno.block.ArtificersTableBlock) middle = dev.zsskayr.merlins_inferno.block.ArtificersTableBlock.middle(state, menu.table);
            Vec3 away = minecraft.player.position().subtract(middle);
            InspectionCamera.openOnSelf(this, minecraft.player, PaperMotion.weight(), (float) Math.toDegrees(Math.atan2(-away.x, away.z)));
        }
        InspectionCamera.frame(this, (BAG_X + apart - SHEET_W - 16) * fit / width);
    }

    @Override protected void containerTick() {
        super.containerTick();
        if (closing != 0 && Util.getMillis() - closing >= CLOSE_MS) super.onClose();
    }
    @Override public void onClose() {
        InspectionCamera.leave(this);
        if (PaperMotion.weight() == 0) super.onClose();
        else if (closing == 0) closing = Util.getMillis();
    }
    @Override public void removed() {
        UpgradePreview.show(null, null);
        super.removed();
    }

    // ---- what is chosen

    private ArmorUpgrade put() { return menu.offered(piece, chosen); }
    private ArmorUpgrade worn(int i) { return ArmorUpgrade.takes(menu.worn(i)) ? ArmorUpgrade.of(menu.worn(i)) : null; }
    private void pick(int i) {
        if (i == piece) return;
        piece = i;
        click(SoundEvents.BOOK_PAGE_TURN, 1.4F, .35F);
    }
    private void click(net.minecraft.sounds.SoundEvent sound, float pitch, float loud) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, loud)); }
    private void apply() {
        if (put() == null || menu.cost(chosen) == null) return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button(piece, chosen));
        chosen = -1;
    }
    /** What may be laid on the piece looked at. */
    private boolean useful(ItemStack stack) { return ArmorUpgrade.takes(menu.worn(piece)) && (UpgradeGoods.of(recipes, stack) != null || UpgradeGoods.binds(recipes, stack)); }

    // ---- drawing

    /** How far off its place a sheet still is, 1 being out of the window. */
    private float away() {
        float leaving = closing == 0 ? 0 : PaperMotion.unit((Util.getMillis() - closing) / CLOSE_MS);
        return Math.max(1 - PaperMotion.out(PaperMotion.since(Util.getMillis(), opened, SHEETS_AT, SHEET_MS)), leaving * leaving);
    }
    private double canvasX(double x) { return (x - left) / fit; }
    private double canvasY(double y) { return (y - top) / fit; }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float partial) {}
    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {}
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}
    @Override protected void renderSlotHighlight(GuiGraphics g, Slot slot, int x, int y, float partial) {}

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        recipes = menu.recipes();
        if (chosen >= 0 && put() == null) chosen = -1;
        ArmorUpgrade put = put();
        UpgradePreview.show(closing == 0 ? menu.worn(piece) : null, closing == 0 ? put : null);
        tip = ItemStack.EMPTY;
        float away = away();

        Paper.vignette(g, width, height, InspectionCamera.amount());
        if (InspectionCamera.cut() > 0) g.fill(0, 0, width, height, Math.round(235 * InspectionCamera.cut()) << 24 | 0x06050a);
        int mx = Mth.floor(canvasX(mouseX)), my = Mth.floor(canvasY(mouseY));
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(fit, fit, 1);
        light(g, partial, (1 - away) * InspectionCamera.amount() * (1 - InspectionCamera.cut()), put != null);

        g.pose().pushPose();
        g.pose().translate(-(left / fit + SHEET_W + 10) * away, 0, 0);
        Paper.sheet(g, 3, 4, SHEET_W, HEIGHT, true);
        Paper.sheet(g, 0, 0, SHEET_W, HEIGHT, false);
        var a = new ProfileArt(g, font, mx, my, 1);
        a.centered(title.getString(), SHEET_W / 2, 15, 17, INK, false, SHEET_W - 30);
        a.rule(13, 36, SHEET_W - 26, RULE);
        for (int i = 0; i < 4; i++) piece(a, i, put);
        a.rule(13, ROWS_Y + 4 * ROW + 3, SHEET_W - 26, RULE);
        work(a, put);
        a.rule(13, SETS_Y, SHEET_W - 26, RULE);
        sets(a, put);
        g.pose().popPose();

        g.pose().pushPose();
        g.pose().translate(BAG_X + apart + (left / fit + BAG_W + 10) * away, BAG_Y, 0);
        bag(new ProfileArt(g, font, mx - BAG_X - apart, my - BAG_Y, 1));
        g.pose().popPose();

        if (closing == 0) new ProfileArt(g, font, mx, my, PaperMotion.since(Util.getMillis(), opened, 280, 300))
                .centered(Component.translatable("gui.merlins_inferno.trade.view").getString(), (SHEET_W + BAG_X + apart) / 2, HEIGHT + 2, 11, 0xffd9cfc0, true, 170);
        // the slots are the game's own to draw, once their sheet lies still
        if (away <= .001F) super.render(g, mx, my, partial);
        else hoveredSlot = null;
        g.pose().popPose();

        if (closing != 0 || !menu.getCarried().isEmpty()) return;
        if (hoveredSlot != null && hoveredSlot.hasItem()) renderTooltip(g, mouseX, mouseY);
        else if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
    }

    /** A soft light on the piece looked at, golden once something is about to be put on it. */
    private void light(GuiGraphics g, float partial, float strength, boolean golden) {
        if (strength <= .02F) return;
        double[] at = InspectionCamera.window(minecraft.player.getPosition(partial).add(0, AT[piece] * minecraft.player.getScale(), 0));
        double[] feet = InspectionCamera.window(minecraft.player.getPosition(partial)), head = InspectionCamera.window(minecraft.player.getPosition(partial).add(0, 1.8 * minecraft.player.getScale(), 0));
        if (at == null || feet == null || head == null) return;
        float tall = (float) (Math.abs(head[1] - feet[1]) * height / 2 / fit);
        g.flush();
        new Ink(g, 1).glow((float) canvasX((at[0] + 1) * width / 2), (float) canvasY((1 - at[1]) * height / 2), tall * .3F, tall * (piece == 3 ? .11F : .19F),
                Math.round(255 * strength * (golden ? .3F : .2F)) << 24 | (golden ? 0xffdb8c : 0xf3e6c8));
        g.flush();
    }

    private void piece(ProfileArt a, int i, ArmorUpgrade put) {
        ItemStack worn = menu.worn(i);
        int y = ROWS_Y + ROW * i;
        boolean on = i == piece, off = !ArmorUpgrade.takes(worn), fresh = on && put != null;
        if (on) {
            a.g.fill(11, y, SHEET_W - 11, y + 26, LIT);
            a.g.fill(11, y, 13, y + 26, RED);
        } else if (a.over(11, y, SHEET_W - 22, 26)) a.g.fill(11, y, SHEET_W - 11, y + 26, 0x60f8eed4);
        cell(a.g, 18, y + 4, 18, on ? LIT : BODY);
        if (!worn.isEmpty()) {
            a.g.renderItem(worn, 19, y + 5);
            if (off) a.g.fill(19, y + 5, 35, y + 21, 300, 0xa8ecddc0);
            if (a.over(18, y + 4, 18, 18)) tip = worn;
        }
        ArmorUpgrade shown = fresh ? put : worn(i);
        a.text(word(NAMES[i]), 43, y + 4, 13, off ? PALE : INK, false, 90);
        String said = worn.isEmpty() ? word("bare") : off ? word("refused") : shown == null ? word("none") : shown.material().title().getString();
        a.text(said, 43, y + 15, 11, fresh ? GREEN : shown != null ? MUTED : PALE, true, 92);
        if (shown != null) symbol(a, shown.material(), SHEET_W - 23, y + 13, 16, fresh ? GREEN : INK);
    }

    private void work(ProfileArt a, ArmorUpgrade put) {
        int first = SHEET_W / 2 - 37, second = SHEET_W / 2 + 17, y = WORK_Y;
        boolean shut = !ArmorUpgrade.takes(menu.worn(piece));
        int[] cost = put == null ? null : menu.cost(chosen);
        // before anything is chosen, the first of them hints at what goes there
        ArmorUpgradeRecipe recipe = put != null ? menu.recipe(chosen) : recipes.isEmpty() ? null : recipes.getFirst().value();
        if (recipe == null) return;
        SizedIngredient binding = recipe.binding().orElse(null);
        if (binding == null) first = SHEET_W / 2 - 10;
        int own = 0, bound = 0;
        if (put != null) for (int i = 0; i < PACK; i++) {
            ItemStack stack = menu.getSlot(i).getItem();
            if (recipe.material().ingredient().test(stack)) own += stack.getCount();
            if (binding != null && binding.ingredient().test(stack)) bound += stack.getCount();
        }
        wanted(a, put != null ? menu.getSlot(chosen).getItem() : any(recipe.material()), first, y, shut, put != null, own, recipe.material().count());
        if (binding != null) wanted(a, any(binding), second, y, shut, put != null, bound, binding.count());
        int plus = shut ? PALE : MUTED, middle = SHEET_W / 2;
        if (binding != null) {
            a.g.fill(middle - 3, y + 9, middle + 4, y + 10, plus);
            a.g.fill(middle, y + 6, middle + 1, y + 13, plus);
        }
        ArmorUpgrade lost = put == null ? null : worn(piece);
        if (lost != null) a.centered(word("lost", lost.material().title()), middle, y + 27, 11.5F, RED, true, SHEET_W - 24);
        boolean ready = cost != null, over = ready && a.over(BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H);
        a.g.fill(BUTTON_X, BUTTON_Y, BUTTON_X + BUTTON_W, BUTTON_Y + BUTTON_H, ready ? 0xff7d1f1c : RIM);
        a.g.fill(BUTTON_X + 1, BUTTON_Y + 1, BUTTON_X + BUTTON_W - 1, BUTTON_Y + BUTTON_H - 1, ready ? over ? 0xffb93a33 : RED : 0xffcfbf9d);
        a.centered(word(lost != null ? "replace" : "apply"), middle, BUTTON_Y + 4, 13, ready ? CREAM : MUTED, false, BUTTON_W - 8);
    }
    private static ItemStack any(SizedIngredient of) {
        ItemStack[] items = of.ingredient().getItems();
        return items.length == 0 ? ItemStack.EMPTY : items[0];
    }
    private void wanted(ProfileArt a, ItemStack stack, int x, int y, boolean shut, boolean chosen, int has, int many) {
        boolean there = chosen && has >= many, wanting = chosen && !there;
        cell(a.g, x, y, 20, there ? LIT : BODY);
        if (shut) return;
        a.g.renderItem(stack, x + 2, y + 2);
        if (!there) a.g.fill(x + 2, y + 2, x + 18, y + 18, 300, BODY & 0xffffff | (wanting ? 0x70000000 : 0xb0000000));
        a.g.pose().pushPose();
        a.g.pose().translate(0, 0, 310);
        if (many > 1 || wanting) a.right(String.valueOf(many), x + 20, y + 12, 9.5F, wanting ? RED : there ? INK : MUTED, false, 12);
        a.g.pose().popPose();
    }

    /** Each kind worn, or about to be: how many pieces have it, and what that comes to. */
    private void sets(ProfileArt a, ArmorUpgrade put) {
        int[] now = new int[UpgradeMaterial.values().length], then = new int[now.length];
        for (int i = 0; i < 4; i++) {
            ArmorUpgrade is = worn(i), to = i == piece && put != null ? put : is;
            if (is != null) now[is.material().ordinal()]++;
            if (to != null) then[to.material().ordinal()]++;
        }
        List<UpgradeMaterial> kinds = new ArrayList<>();
        for (UpgradeMaterial m : UpgradeMaterial.values()) if (now[m.ordinal()] + then[m.ordinal()] > 0) kinds.add(m);
        if (kinds.isEmpty()) {
            a.centered(word("empty"), SHEET_W / 2, SETS_Y + 9, 11.5F, PALE, true, SHEET_W - 30);
            return;
        }
        kinds.sort(Comparator.comparingInt(m -> -then[m.ordinal()]));
        int y = SETS_Y + 7;
        for (UpgradeMaterial kind : kinds) {
            int is = now[kind.ordinal()], to = then[kind.ordinal()], ink = to > 0 ? INK : PALE;
            symbol(a, kind, 21, y + 6, 13, ink);
            a.text(word(kind.id()), 32, y + 1, 12.5F, ink, false, 50);
            for (int i = 0; i < 4; i++) scale(a.g, 85 + 9 * i, y + 2, i < Math.min(is, to) ? SCALE : i < to ? GREEN : i < is ? RED : PALE, i < Math.min(is, to));
            int strength = UpgradeRules.strength(to);
            String said = to == 0 ? word("gone") : strength == UpgradeRules.FULL ? word("full") : strength == UpgradeRules.WEAK ? word("weak") : "";
            a.right(said, SHEET_W - 14, y + 1, 11.5F, to > is ? GREEN : to < is ? RED : INK, true, 30);
            y += 16;
        }
    }
    /** A small scale, inked for a piece that has it and outlined for one that will, will no longer or does not. */
    private static void scale(GuiGraphics g, int x, int y, int color, boolean full) {
        int[] wide = {3, 5, 7, 7, 7, 5, 3, 1};
        for (int i = 0; i < wide.length; i++) {
            int in = (7 - wide[i]) / 2;
            g.fill(x + in, y + i, x + 7 - in, y + i + 1, color);
            if (!full && i > 0 && i < 7 && wide[i] > 2) g.fill(x + in + 1, y + i, x + 6 - in, y + i + 1, Paper.SHEET);
        }
    }
    /** The emblem the animal has on its banner. */
    private static void symbol(ProfileArt a, UpgradeMaterial of, int cx, int cy, int size, int color) { a.icon(LineageSheet.symbol(of.id()), cx, cy, size, color); }
    private static void cell(GuiGraphics g, int x, int y, int size, int body) {
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, RIM);
        g.fill(x, y, x + size, y + size, body);
    }

    private void bag(ProfileArt a) {
        Paper.sheet(a.g, 3, 4, BAG_W, BAG_H, true);
        Paper.sheet(a.g, 0, 0, BAG_W, BAG_H, false);
        a.centered(playerInventoryTitle.getString(), BAG_W / 2, 15, 14, INK, false, 120);
        a.icon(Mark.CLOSE, BAG_W - 22, 20, 14, a.over(CLOSE[0], CLOSE[1], CLOSE[2], CLOSE[3]) ? INK : MUTED);
        for (int i = 0; i < PACK; i++) {
            Slot slot = menu.getSlot(i);
            int x = slot.x - BAG_X, y = slot.y - BAG_Y;
            a.g.fill(x - 1, y - 1, x + 17, y + 17, slot == hoveredSlot || i == chosen ? RED : RIM);
            a.g.fill(x, y, x + 16, y + 16, slot.hasItem() && useful(slot.getItem()) ? LIT : BODY);
        }
    }
    /** What is of no use here is faded; what is about to be spent is already counted off. */
    @Override protected void renderSlot(GuiGraphics g, Slot slot) {
        int[] cost = put() == null ? null : menu.cost(chosen);
        g.pose().pushPose();
        g.pose().translate(apart, 0, 0);
        if (cost != null && slot.index < PACK && cost[slot.index] > 0) {
            ItemStack left = slot.getItem().copyWithCount(slot.getItem().getCount() - cost[slot.index]);
            if (!left.isEmpty()) {
                g.renderItem(left, slot.x, slot.y);
                g.renderItemDecorations(font, left, slot.x, slot.y);
            }
        } else {
            super.renderSlot(g, slot);
            if (slot.hasItem() && slot != hoveredSlot && !useful(slot.getItem())) g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 300, BODY & 0xffffff | 0x90000000);
        }
        g.pose().popPose();
    }

    // ---- input

    @Override protected boolean isHovering(int x, int y, int w, int h, double mx, double my) { return super.isHovering(x, y, w, h, x >= BAG_X ? mx - apart : mx, my); }
    /** Told in canvas measure, like everything the container is told. */
    @Override protected boolean hasClickedOutside(double x, double y, int guiLeft, int guiTop, int button) { return !onSheet(x, y); }
    private boolean onSheet(double x, double y) {
        double u = x - BAG_X - apart, v = y - BAG_Y;
        return x >= 0 && x < SHEET_W && y >= 0 && y < HEIGHT || u >= 0 && u < BAG_W && v >= 0 && v < BAG_H;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (closing != 0 || away() > .001F) return true;
        double cx = canvasX(x), cy = canvasY(y);
        if (!menu.getCarried().isEmpty()) return super.mouseClicked(cx, cy, button);
        var bag = new ProfileArt(null, font, cx - BAG_X - apart, cy - BAG_Y, 1);
        if (!onSheet(cx, cy)) {
            rotating = button == 0 || button == 1;
            turned = false;
            pressedX = x;
            pressedY = y;
        } else if (bag.over(CLOSE[0], CLOSE[1], CLOSE[2], CLOSE[3])) onClose();
        else if (cx < SHEET_W) {
            int row = Mth.floor((cy - ROWS_Y) / ROW);
            if (row >= 0 && row < 4) pick(row);
            else if (cx >= BUTTON_X && cx < BUTTON_X + BUTTON_W && cy >= BUTTON_Y && cy < BUTTON_Y + BUTTON_H) apply();
            else if (cy >= WORK_Y && cy < WORK_Y + 20) chosen = -1;
        } else {
            // a click lays it on the piece, or takes it back
            for (int i = 0; i < PACK; i++) {
                Slot slot = menu.getSlot(i);
                if (button != 0 || hasShiftDown() || !isHovering(slot.x, slot.y, 16, 16, cx, cy) || menu.offered(piece, i) == null) continue;
                chosen = i == chosen ? -1 : i;
                click(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.2F, .5F);
                return true;
            }
            return super.mouseClicked(cx, cy, button);
        }
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (!rotating) return super.mouseReleased(canvasX(x), canvasY(y), button);
        rotating = false;
        if (turned) InspectionCamera.settle();
        else touched(x, y);
        return true;
    }
    /** A click on the body itself: the piece there is the one looked at. */
    private void touched(double x, double y) {
        if (!InspectionCamera.over(x / width * 2 - 1, 1 - y / height * 2)) return;
        int at = 3;
        for (int i = 2; i >= 0; i--) {
            double[] line = InspectionCamera.window(minecraft.player.position().add(0, FROM[i] * minecraft.player.getScale(), 0));
            if (line != null && 1 - y / height * 2 > line[1]) at = i;
        }
        pick(at);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!rotating) return super.mouseDragged(canvasX(x), canvasY(y), button, dx / fit, dy / fit);
        if (!turned && Math.hypot(x - pressedX, y - pressedY) < 3) return true;
        turned = true;
        InspectionCamera.orbit((float) (dx * 400 / width), (float) (dy * 160 / height));
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (!onSheet(canvasX(x), canvasY(y))) InspectionCamera.zoom((float) Math.pow(1.13, dy));
        return true;
    }
}
