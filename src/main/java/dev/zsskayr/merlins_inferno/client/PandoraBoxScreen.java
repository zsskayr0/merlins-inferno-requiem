package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.PandoraOpening.part;
import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.Ink;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.menu.PandoraBoxMenu;
import dev.zsskayr.merlins_inferno.menu.PandoraDisplayRecipes;
import dev.zsskayr.merlins_inferno.menu.PandoraPlaces;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Ingredient;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Recipe;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Pandora's Box itself, opened: a sheet stands in it with the ritual in ink, and the inventory lies beside.
 * One that stands in the world stays there: the look goes to it ({@link PandoraView}) and it opens where it is. From the
 * hand it comes out of its slot to the middle of the screen. The Box keeps to the middle; once it is open the inventory comes out from behind the sheet. Closed, all
 * goes back the same way. A click or a key goes past either.
 *
 * <p>All of it is drawn on a canvas of {@link PandoraPlaces#WIDTH} by {@link PandoraPlaces#HEIGHT}, at the size the player has
 * set for everything on the screen, and smaller only where the window has no room for it.
 */
public final class PandoraBoxScreen extends AbstractContainerScreen<PandoraBoxMenu> {
    private static final int WIDTH = PandoraPlaces.WIDTH, HEIGHT = PandoraPlaces.HEIGHT;
    /** The middle of the Box when open, its front rim, and units a pixel of its model. */
    private static final float BOX_X = WIDTH / 2F, RIM = 318, SIZE = 8.7F, HALF = 20 * SIZE;
    /** Of the one in the world: units a pixel of its lid once the look is at rest, and seconds until that lid is up. */
    private static final float LID_SIZE = 8.2F, LID_UP = .72F;
    private static final float PITCH = 20;
    private static final Quaternionf FACING = new Quaternionf().rotateX(Mth.DEG_TO_RAD * PITCH).rotateY(Mth.PI);
    /** The sheet, its own middle, and the rings of the circle. */
    private static final int SHEET_W = 256, SHEET_H = 300, CX = SHEET_W / 2, CY = 145, RADIUS = 98, RUNE = 36;
    private static final int BAG_W = 194, HEAD = 37, FOOT = 37, BAG_H = PandoraPlaces.HOTBAR_Y + 24 + FOOT;
    private static final int[] CLOSE = {BAG_W - 30, 12, 17, 17}, BUTTON = {BAG_W / 2 - 45, BAG_H - 29, 90, 18};
    private static final int PALE = 0xffa8967e, CREAM = 0xfff3e6c8, BODY = 0xffdccba8, RIM_LINE = 0xffb4a794, LIT = 0xffeee0be, EYE = 0xb02cd6;
    private static final int MUNDANE = 0xff3f6b3a, INFERNAL = 0xff8c2a22, ANGELIC = 0xff3b5a8a;
    private static final ResourceLocation[] RUNES = new ResourceLocation[RUNE];
    static {
        for (int i = 0; i < RUNE; i++) RUNES[i] = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/particle/rune/rune_" + (char) ('a' + i * 7 % 26) + ".png");
    }

    /** Where the Box is on the canvas, and how it is turned. */
    private record Place(float x, float foot, float size, Quaternionf turn, float light) {}

    private final PandoraAnimation craft = new PandoraAnimation();
    private final ItemStack[] confirmed = new ItemStack[4];
    /** Keys that were down already: they repeat, and are no wish to go past the opening. */
    private final Set<Integer> held = new HashSet<>();
    private int confirmTicks;
    /** How far the inventory lies right of its slots' own places, clear of the lid where the window has room for that. */
    private int apart;
    private boolean armed, hurried;
    private float time, passed, closing = -1, fit = 1, left, top;
    private long lastFrame;
    private PandoraOpening moment;

    public PandoraBoxScreen(PandoraBoxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        moment = PandoraOpening.at(stands() != null, 0);
        for (var key : Minecraft.getInstance().options.keyMappings) if (key.isDown()) held.add(key.getKey().getValue());
    }

    private static Component text(String key) { return Component.translatable("gui.merlins_inferno.pandora_box." + key); }

    @Override protected void init() {
        super.init();
        fit = Math.min(1, Math.min(width / (float) WIDTH, height / (float) HEIGHT));
        left = (width - WIDTH * fit) / 2;
        top = (height - HEIGHT * fit) / 2;
        apart = Mth.clamp(Mth.floor(left / fit), 0, Mth.ceil(BOX_X + HALF + 6) - PandoraPlaces.BAG_X);
        // the whole window is taken, so recipe viewers keep out of it
        leftPos = topPos = 0;
        imageWidth = width;
        imageHeight = height;
        PandoraView.open(this);
    }
    @Override public void removed() {
        super.removed();
        PandoraView.close(this);
    }

    // ---- what the world asks

    @Nullable BlockPos stands() { return menu.getBoxPos(); }
    float nearness() { return closing < 0 && PaperMotion.weight() == 0 ? 1 : moment.rise(); }
    /** How far its rim is to be under the middle of the window, and how large a block is there. */
    float below() { return (RIM - HEIGHT / 2F) * fit; }
    float unit() { return LID_SIZE * 32 * fit; }

    // ---- opening and closing

    private float length() { return PandoraOpening.length(stands() != null); }
    private boolean resting() { return closing < 0 && time >= length(); }

    @Override public void onClose() {
        if (closing >= 0 || !resting() || PaperMotion.weight() == 0) {
            leave();
            return;
        }
        // the server has done with it from here on: what lay on the sheet goes back at once
        minecraft.getConnection().send(new ServerboundContainerClosePacket(menu.containerId));
        closing = 0;
        armed = false;
        hoveredSlot = null;
    }
    private void leave() {
        if (closing >= 0) minecraft.player.clientSideCloseContainer();
        else super.onClose();
    }

    @Override protected void containerTick() {
        super.containerTick();
        if (closing >= PandoraOpening.CLOSING) leave();
        else if (armed && (--confirmTicks <= 0 || menu.getMatchedRecipe() != Recipe.AWAKENING || !menu.canForge() || !sameAsConfirmed())) armed = false;
    }

    // ---- what lies there

    private Ingredient lying(int slot) { return PandoraBoxMenu.ingredient(menu.getSlot(slot).getItem()); }
    private Ingredient[] offerings() { return new Ingredient[]{lying(0), lying(1), lying(2)}; }
    /** The rite on the sheet: the one that runs or has just been done, or the only one this can still become. */
    private Recipe rite() {
        if (menu.hasResult()) return menu.getLastRecipe();
        if (menu.getDisplayedRecipe() != Recipe.NONE) return menu.getDisplayedRecipe();
        List<Recipe> possible = PandoraRecipeRules.possible(menu.getCircle(), lying(3), offerings());
        return possible.size() == 1 ? possible.getFirst() : Recipe.NONE;
    }
    private boolean bare() {
        for (int i = 0; i < 4; i++) if (menu.getSlot(i).hasItem()) return false;
        return true;
    }
    private Component label(Recipe rite) {
        if (armed) return text(minecraft.player.isCreative() || minecraft.level.getLevelData().isHardcore() ? "warning_spared" : "warning");
        if (rite == Recipe.AWAKENING) return text("second_circle");
        if (rite != Recipe.NONE) return PandoraBoxMenu.result(rite).getHoverName();
        return bare() || !PandoraRecipeRules.possible(menu.getCircle(), lying(3), offerings()).isEmpty() ? Component.empty() : text("no_recipe");
    }
    static int route(Ingredient offering) {
        return switch (offering) {
            case BOOK, INFERNAL, DEMONBLOOD_SCRAP, EBONY_SCRAP, WRATH, DAEDRIC -> INFERNAL;
            case FLAME, ANGELIC, LUMINITE, CELESTIAL, SERAPHIUM_SCRAP -> ANGELIC;
            default -> MUNDANE;
        };
    }
    /** What is still to be laid into an empty place, once it is clear what this is to be. */
    private ItemStack wanting(int slot, Recipe rite) {
        if (rite == Recipe.NONE || menu.hasResult() || menu.getSlot(slot).hasItem()) return ItemStack.EMPTY;
        if (slot == 3) return PandoraDisplayRecipes.stack(PandoraRecipeRules.catalyst(rite));
        int before = 0;
        for (int i = 0; i < slot; i++) if (!menu.getSlot(i).hasItem()) before++;
        List<Ingredient> missing = PandoraRecipeRules.missing(rite, offerings());
        return before < missing.size() ? PandoraDisplayRecipes.stack(missing.get(before)) : ItemStack.EMPTY;
    }

    // ---- drawing

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        long now = Util.getMillis();
        float weight = PaperMotion.weight(), step = weight == 0 ? 99 : lastFrame == 0 ? 0 : Math.min(100, now - lastFrame) / 1000F / weight;
        if (lastFrame != 0) passed += (now - lastFrame) / 1000F;
        lastFrame = now;
        boolean stands = stands() != null;
        if (closing >= 0) closing = Math.min(PandoraOpening.CLOSING, closing + step);
        else {
            time = hurried ? length() : Math.min(length(), time + step);
            // the lid in the world keeps its own time, and nothing comes out before it is up
            if (stands && passed < LID_UP) time = Math.min(time, passed);
        }
        moment = closing >= 0 ? PandoraOpening.closing(stands, closing) : PandoraOpening.at(stands, time);
        craft.update(now, menu.isCrafting(), menu.getCraftProgress(), menu.getCompletionSerial());

        if (stands) Paper.vignette(g, width, height, moment.dusk());
        else ScreenDusk.draw(g, width, height, moment.dusk(), partial);
        int mx = Mth.floor(canvasX(mouseX)), my = Mth.floor(canvasY(mouseY));
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(fit, fit, 1);
        if (resting()) super.render(g, mx, my, partial);
        else renderBg(g, partial, mx, my);
        g.pose().popPose();
        if (resting()) tips(g, mouseX, mouseY, mx, my);
    }
    private double canvasX(double x) { return (x - left) / fit; }
    private double canvasY(double y) { return (y - top) / fit; }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float partial) { renderBg(g, partial, x, y); }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}

    /** Everything but what lies in the slots; that too while the Box is on its way. */
    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        if (stands() != null) {
            inTheWorld(g, mx, my);
            return;
        }
        Place box = place();
        over(g);
        float eyes = moment.rise() * (1 - part(moment.clip(), .38F, .5F));
        PandoraBoxShape.draw(g, box.x, box.foot, box.size, box.turn, moment.clip(), box.light, 1, eyes * .8F);
        over(g);
        if (eyes > 0) for (int side = -1; side <= 1; side += 2) {
            Vector3f at = box.turn.transform(new Vector3f(6 * side, 24, -14));
            new Ink(g, 1).glow(box.x + at.x * box.size, box.foot - at.y * box.size, 9 * box.size, 6 * box.size, Math.round(120 * eyes) << 24 | 0xd63cff);
        }
        float rim = box.foot - box.turn.transform(new Vector3f(0, 20, -14)).y * box.size;
        inventory(g, mx, my);
        opened(g, box.x, rim, box.size);
        if (closing < 0 && !resting()) motes(g, box, rim);
    }

    /** What comes out of the Box: a glow, and the sheet behind its front rim. */
    private void opened(GuiGraphics g, float x, float rim, float size) {
        if (moment.light() <= 0) return;
        above(g, rim, () -> new Ink(g, 1).glow(x, rim - 4 * size, 20 * size, 6 * size, Math.round(120 * moment.light() * (1 - .4F * moment.sheet())) << 24 | EYE));
        if (moment.sheet() > 0) above(g, rim - .65F * size, () -> sheet(g, x, rim, size));
    }

    /** Out from behind the sheet, over what is seen of the Box beside it. */
    private void inventory(GuiGraphics g, int mx, int my) {
        if (moment.aside() <= 0) return;
        float edge = BOX_X + SHEET_W / 2F, x = Mth.lerp(moment.aside(), edge - BAG_W - 6, PandoraPlaces.BAG_X + apart);
        boolean coming = moment.aside() < 1;
        over(g);
        if (coming) g.enableScissor(Mth.floor(left + edge * fit), 0, width, height);
        g.pose().pushPose();
        g.pose().translate(x, PandoraPlaces.BAG_Y, 0);
        bag(new ProfileArt(g, font, mx - x, my - PandoraPlaces.BAG_Y, 1));
        g.pose().popPose();
        if (coming) g.disableScissor();
    }

    /** The Box is the one that stands there; only what comes out of it is drawn here, where the world shows it. */
    private void inTheWorld(GuiGraphics g, int mx, int my) {
        var seen = PandoraView.seen(width, height);
        if (seen == null) return;
        inventory(g, mx, my);
        over(g);
        // at rest exactly where the slots are
        if (resting()) opened(g, PandoraPlaces.CENTER_X, RIM, SIZE);
        else opened(g, (float) canvasX(seen.x()), (float) canvasY(seen.rim()), SIZE * seen.size());
    }

    private Place place() {
        float rest = RIM + FACING.transform(new Vector3f(0, 20, -14)).y * SIZE, rise = moment.rise();
        Place from = inTheHand();
        float grow = moment.grow(), foot = Mth.lerp(rise, from.foot, 252) - 34 * Mth.sin(Mth.PI * rise) * (1 - rise);
        Quaternionf turn = new Quaternionf().rotateX(Mth.DEG_TO_RAD * Mth.lerp(rise, 30, PITCH)).rotateY(Mth.DEG_TO_RAD * Mth.lerp(rise, 225, 180));
        return new Place(Mth.lerp(rise, from.x, BOX_X), Mth.lerp(grow, foot, rest), Mth.lerp(grow, Mth.lerp(rise, from.size, 4.1F), SIZE), turn, Mth.lerp(moment.dusk(), 1, .88F));
    }
    /** In its slot at the hand, as the item is drawn there. */
    private Place inTheHand() {
        var player = minecraft.player;
        float x;
        if (player.getMainHandItem().is(ModItems.PANDORA_BOX.get())) x = width / 2F - 80 + 20 * player.getInventory().selected;
        else x = width / 2F + (player.getMainArm() == HumanoidArm.RIGHT ? -109 : 109);
        return new Place((x - 3 - left) / fit, (height - 11 + 1.5F - top) / fit, .3F / fit, FACING, 1);
    }

    /** What is drawn from here on lies over all there is, however far forward that stood. */
    private static void over(GuiGraphics g) {
        g.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);
    }
    /** Only what is higher on the canvas than {@code y}: the rest is hidden by the Box's front. */
    private void above(GuiGraphics g, float y, Runnable what) {
        var window = minecraft.getWindow();
        int rows = Mth.clamp(Math.round((top + y * fit) * window.getHeight() / height), 0, window.getHeight());
        g.flush();
        RenderSystem.enableScissor(0, window.getHeight() - rows, window.getWidth(), rows);
        what.run();
        g.flush();
        RenderSystem.disableScissor();
    }
    private static void item(GuiGraphics g, ItemStack stack, float x, float y, float size) {
        if (stack.isEmpty() || size <= 0) return;
        g.pose().pushPose();
        g.pose().translate(x - size / 2, y - size / 2, 0);
        g.pose().scale(size / 16, size / 16, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }
    static void rune(GuiGraphics g, int which, float x, float y, float size, float turn, int color) {
        if (color >>> 24 < 4) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotation(turn));
        g.pose().scale(size / 8, size / 8, 1);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, (color >>> 24) / 255F);
        g.blit(RUNES[which], -4, -4, 0, 0, 8, 8, 8, 8);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.pose().popPose();
    }
    private static int with(int color, float alpha) { return color & 0xffffff | Math.round((color >>> 24) * alpha) << 24; }

    /** The runes it breathes out in the world as well, a flurry of them as it opens. */
    private void motes(GuiGraphics g, Place box, float rim) {
        Random random = new Random(8);
        float t = time - (length() - PandoraOpening.length(true));
        for (int i = 0; i < 22; i++) {
            float born = .45F + .6F * random.nextFloat(), side = 2 * random.nextFloat() - 1, sway = Mth.TWO_PI * random.nextFloat(), size = 5 + 4 * random.nextFloat(), v = (t - born) / .8F;
            if (v <= 0 || v >= 1) continue;
            rune(g, i, box.x + side * box.size * (15.6F + 7.2F * v) + 4 * Mth.sin(sway + v * 5), rim - v * 18 * box.size, size * (1 - .3F * v), 0, with(0xffce60fa, Math.min(1, v * 6) * (1 - v)));
        }
    }

    // ---- the sheet

    /** How far what lies there has been drawn into the middle. */
    private float pull() { return PandoraOpening.ease(part(craft.progress(), .25F, 1)); }

    private void sheet(GuiGraphics g, float x, float rim, float of) {
        float size = of / SIZE, dark = 1 - moment.sheet(), foot = rim + 14 * size + SHEET_H * size * dark;
        g.pose().pushPose();
        g.pose().translate(x - CX * size, foot - SHEET_H * size, 0);
        g.pose().scale(size, size, 1);
        PaperPiece.SHEET.drawCut(g, 0, 0, SHEET_W, SHEET_H, 1 - .35F * dark, 1 - .4F * dark, 1 - .32F * dark);
        circle(g, PandoraOpening.ease(part(moment.ink(), 0, .35F)), PandoraOpening.ease(part(moment.ink(), .05F, .7F)),
                PandoraOpening.ease(part(moment.ink(), .35F, .85F)), PandoraOpening.ease(part(moment.ink(), .6F, 1)));
        // the Box shines on the foot of the paper
        int edge = Math.round((rim - foot) / size) + SHEET_H;
        g.fillGradient(5, edge - 38, SHEET_W - 5, edge, EYE, 0x12000000 | EYE);
        g.pose().popPose();
    }

    private void circle(GuiGraphics g, float words, float rings, float lines, float pop) {
        Recipe rite = rite();
        float work = craft.progress();
        var a = new ProfileArt(g, font, 0, 0, words);
        a.centered(title.getString(), CX, 13, 17, INK, false, 200);
        a.rule(44, 32, 168, 0xff8f7a64);
        a.centered(label(rite).getString(), CX, 260, 13, armed ? RED : MUTED, true, 226);

        Ink pen = new Ink(g, 1);
        pen.ring(CX, CY, RADIUS + 8, 1.6F, rings, with(INK, .9F));
        pen.ring(CX, CY, RADIUS + 5, .6F, rings, with(INK, .78F));
        pen.ring(CX, CY, RADIUS - 11, .8F, rings, with(INK, .82F));
        pen.ring(CX, CY, 28, 1.2F, rings, with(INK, .9F));
        pen.ring(CX, CY, 24, .5F, rings, with(INK, .7F));
        pen.ring(CX, CY, RADIUS + 8, 2.4F, work, RED);
        pen.ring(CX, CY, RADIUS - 11, 1.4F, work, RED);
        pen.ring(CX, CY, 28, 1.8F, work, RED);
        for (int i = 0; i < 3; i++) {
            float x = x(i), y = y(i), nx = x((i + 1) % 3), ny = y((i + 1) % 3);
            pen.strip(x, y, Mth.lerp(lines, x, nx), Mth.lerp(lines, y, ny), .35F, .2F, with(INK, .59F));
            float to = pop * (1 - 28F / PandoraPlaces.ARM);
            if (given(i, rite) && pop > 0) pen.strip(x, y, Mth.lerp(to, x, CX), Mth.lerp(to, y, CY), 1, .2F, route(lying(i)));
        }
        for (int i = 0; i < 3 && pop > 0; i++) {
            pen.disc(x(i), y(i), 15 * pop, Paper.SHEET);
            pen.ring(x(i), y(i), 15 * pop, 1.5F * pop, 1, given(i, rite) ? route(lying(i)) : hoveredSlot != null && hoveredSlot.index == i ? RED : PALE);
        }
        float shine = Math.max(menu.hasResult() ? .6F * pop : 0, craft.flash());
        if (shine > 0) pen.glow(CX, CY, 24 + 30 * craft.flash(), 24 + 30 * craft.flash(), with(0xffffc85a, shine));

        for (int i = 0; i < RUNE; i++) {
            float turn = i * Mth.TWO_PI / RUNE - Mth.HALF_PI, written = part(rings * (RUNE + 1), i, i + 1.5F);
            rune(g, i, CX + (RADIUS - 3) * Mth.cos(turn), CY + (RADIUS - 3) * Mth.sin(turn), 10, turn + Mth.HALF_PI, with(work > 0 && work * RUNE >= i ? RED : INK, written));
        }
        if (pop <= 0) return;
        for (int i = 0; i < 4; i++) {
            ItemStack wanting = wanting(i, rite);
            if (!wanting.isEmpty()) {
                item(g, wanting, x(i), y(i), size(i) * pop);
                g.pose().pushPose();
                g.pose().translate(0, 0, 250);
                new Ink(g, .62F).disc(x(i), y(i), i == 3 ? 21 : 13 * pop, Paper.SHEET);
                g.pose().popPose();
            } else if (!resting()) item(g, menu.getSlot(i == 3 && menu.hasResult() ? PandoraBoxMenu.RESULT_SLOT : i).getItem(), x(i), y(i), size(i) * pop);
            if (i < 3 && work == 0) count(new ProfileArt(g, font, 0, 0, pop), i, rite);
        }
    }
    private static int x(int i) { return PandoraPlaces.x(i) - PandoraPlaces.CENTER_X + CX; }
    private static int y(int i) { return PandoraPlaces.y(i) - PandoraPlaces.CENTER_Y + CY; }
    private float size(int i) { return i < 3 ? 20 : menu.hasResult() ? 32 : 30; }
    private int needed(int i, Recipe rite) { return PandoraRecipeRules.required(rite, lying(i)); }
    private boolean given(int i, Recipe rite) {
        ItemStack stack = menu.getSlot(i).getItem();
        return !stack.isEmpty() && rite != Recipe.NONE && stack.getCount() >= needed(i, rite);
    }
    /** How many lie there, and of how many when that is not enough. */
    private void count(ProfileArt a, int i, Recipe rite) {
        int many = menu.getSlot(i).getItem().getCount();
        if (many == 0) return;
        boolean few = rite != Recipe.NONE && !menu.hasResult() && many < needed(i, rite);
        if (many == 1 && !few) return;
        String s = few ? many + " / " + needed(i, rite) : String.valueOf(many);
        if (i == 0) a.text(s, x(i) + 18, y(i) - 4, 11, few ? RED : INK, false, 60);
        else a.centered(s, x(i), y(i) + 17, 11, few ? RED : INK, false, 60);
    }

    // ---- the inventory

    private void bag(ProfileArt a) {
        var g = a.g;
        Paper.stub(g, 2, 3, BAG_W, BAG_H, HEAD, FOOT, true);
        Paper.stub(g, 0, 0, BAG_W, BAG_H, HEAD, FOOT, false);
        a.centered(playerInventoryTitle.getString(), BAG_W / 2, 15, 14, INK, false, 120);
        boolean still = resting();
        a.icon(Mark.CLOSE, BAG_W - 22, 20, 14, still && over(a, CLOSE) ? INK : MUTED);
        for (int i = PandoraBoxMenu.INVENTORY_START; i < PandoraBoxMenu.INVENTORY_END; i++) {
            Slot slot = menu.getSlot(i);
            int x = slot.x - PandoraPlaces.BAG_X, y = slot.y - PandoraPlaces.BAG_Y;
            g.fill(x - 1, y - 1, x + 17, y + 17, still && slot == hoveredSlot ? RED : RIM_LINE);
            g.fill(x, y, x + 16, y + 16, useful(slot.getItem()) ? LIT : BODY);
            if (still) continue;
            g.renderItem(slot.getItem(), x, y);
            g.renderItemDecorations(font, slot.getItem(), x, y);
            faint(g, slot, x, y);
        }
        boolean live = still && menu.canForge(), hover = live && over(a, BUTTON);
        int x = BUTTON[0], y = BUTTON[1], w = BUTTON[2];
        g.fill(x, y, x + w, y + 18, live ? 0xff6e1c1a : RIM_LINE);
        g.fill(x + 1, y + 1, x + w - 1, y + 17, live ? hover ? 0xffb93830 : RED : 0xffcebea0);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, live ? 0xffc4483e : 0xffdcceb2);
        a.centered(text(armed ? "confirm" : rite() == Recipe.AWAKENING ? "open" : "forge_short").getString(), BAG_W / 2, y + 4, 12, live ? CREAM : MUTED, false, w - 6);
    }
    private static boolean over(ProfileArt a, int[] r) { return a.over(r[0], r[1], r[2], r[3]); }
    private boolean useful(ItemStack stack) { return PandoraRecipeRules.wanted(menu.getCircle(), PandoraBoxMenu.ingredient(stack)); }
    /** What the Box has no use for steps back. */
    private void faint(GuiGraphics g, Slot slot, int x, int y) {
        if (slot.hasItem() && !useful(slot.getItem())) g.fill(x, y, x + 16, y + 16, 300, 0xa0dccba8);
    }

    // ---- the slots, drawn by the game once the Box is at rest

    @Override protected void renderSlot(GuiGraphics g, Slot slot) {
        if (slot.index >= PandoraBoxMenu.INVENTORY_START) {
            g.pose().pushPose();
            g.pose().translate(apart, 0, 0);
            super.renderSlot(g, slot);
            faint(g, slot, slot.x, slot.y);
            g.pose().popPose();
            return;
        }
        int i = Math.min(slot.index, 3);
        float x = slot.x + 8, y = slot.y + 8, size = size(i) / 16;
        if (i < 3) {
            x = Mth.lerp(pull(), x, PandoraPlaces.CENTER_X);
            y = Mth.lerp(pull(), y, PandoraPlaces.CENTER_Y);
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 10 * i);
        g.pose().scale(size, size, 1);
        g.pose().translate(-slot.x - 8, -slot.y - 8, 0);
        super.renderSlot(g, slot);
        g.pose().popPose();
    }
    @Override protected void renderSlotContents(GuiGraphics g, ItemStack stack, Slot slot, @Nullable String count) {
        // on the sheet their number is written beside them
        if (slot.index < PandoraBoxMenu.INVENTORY_START) g.renderItem(stack, slot.x, slot.y);
        else super.renderSlotContents(g, stack, slot, count);
    }
    @Override protected void renderSlotHighlight(GuiGraphics g, Slot slot, int x, int y, float partial) {}

    private void tips(GuiGraphics g, int mouseX, int mouseY, int mx, int my) {
        renderTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || menu.isCrafting()) return;
        if (hoveredSlot != null && hoveredSlot.index < 4 && !hoveredSlot.hasItem()) {
            ItemStack wanting = wanting(hoveredSlot.index, rite());
            g.renderTooltip(font, wanting.isEmpty() ? text(hoveredSlot.index == 3 ? "catalyst" : "offering") : wanting.getHoverName(), mouseX, mouseY);
        } else if (menu.hasResult() && inBag(BUTTON, mx, my)) g.renderTooltip(font, text("take_result"), mouseX, mouseY);
    }

    // ---- input

    private boolean inBag(int[] r, double x, double y) {
        x -= PandoraPlaces.BAG_X + apart + r[0];
        y -= PandoraPlaces.BAG_Y + r[1];
        return x >= 0 && y >= 0 && x < r[2] && y < r[3];
    }
    /** Goes past the opening or the closing; false when there is none to go past. */
    private boolean skip() {
        if (resting()) return false;
        if (closing >= 0) leave();
        else hurried = true;
        return true;
    }

    private void forge() {
        if (!menu.canForge()) return;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, .85F, .7F));
        if (menu.getMatchedRecipe() == Recipe.AWAKENING && !(armed && sameAsConfirmed())) {
            armed = true;
            confirmTicks = 100;
            Arrays.setAll(confirmed, i -> menu.getSlot(i).getItem().copy());
            return;
        }
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PandoraBoxMenu.BUTTON_FORGE);
        armed = false;
    }
    private boolean sameAsConfirmed() {
        for (int i = 0; i < 4; i++) if (!ItemStack.matches(confirmed[i], menu.getSlot(i).getItem())) return false;
        return true;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (skip()) return true;
        double cx = canvasX(x), cy = canvasY(y);
        if (button == 0 && inBag(CLOSE, cx, cy)) onClose();
        else if (button == 0 && inBag(BUTTON, cx, cy)) forge();
        else return super.mouseClicked(cx, cy, button);
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) { return !resting() || super.mouseReleased(canvasX(x), canvasY(y), button); }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return !resting() || super.mouseDragged(canvasX(x), canvasY(y), button, dx / fit, dy / fit);
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        boolean again = !held.add(key);
        if (resting()) return super.keyPressed(key, scan, modifiers);
        if (again) return true;
        boolean out = key == InputConstants.KEY_ESCAPE || minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key, scan));
        if (out) leave();
        else skip();
        return true;
    }
    @Override public boolean keyReleased(int key, int scan, int modifiers) {
        held.remove(key);
        return super.keyReleased(key, scan, modifiers);
    }

    /** The places on the sheet are round. */
    @Override protected boolean isHovering(int x, int y, int w, int h, double mx, double my) {
        for (int i = 0; i < 4 && w == 16 && h == 16; i++) {
            Slot slot = menu.getSlot(i);
            if (x == slot.x && y == slot.y) return Math.hypot(mx - x - 8, my - y - 8) < (i == 3 ? 22 : 16);
        }
        return super.isHovering(x, y, w, h, x >= PandoraPlaces.BAG_X ? mx - apart : mx, my);
    }
    @Override protected boolean hasClickedOutside(double x, double y, int guiLeft, int guiTop, int button) {
        boolean onBox = Math.abs(x - PandoraPlaces.CENTER_X) < HALF;
        return !onBox && !inBag(new int[]{0, 0, BAG_W, BAG_H}, x, y);
    }
    /** The Box that is open cannot be moved about: without it on the player the screen would close. */
    @Override protected void slotClicked(@Nullable Slot slot, int id, int button, ClickType type) {
        if (stands() == null) {
            boolean box = slot != null && slot.getItem().is(ModItems.PANDORA_BOX.get());
            if (type == ClickType.SWAP) box |= minecraft.player.getInventory().getItem(button).is(ModItems.PANDORA_BOX.get());
            if (box) return;
        }
        super.slotClicked(slot, id, button, type);
    }
}
