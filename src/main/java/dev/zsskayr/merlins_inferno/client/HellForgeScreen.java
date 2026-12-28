package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.PandoraOpening.part;
import static dev.zsskayr.merlins_inferno.client.paper.Basalt.*;
import static dev.zsskayr.merlins_inferno.menu.ForgePlaces.*;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.HellForgeVaultBlock;
import dev.zsskayr.merlins_inferno.blockentity.HellForgeBlockEntity;
import dev.zsskayr.merlins_inferno.client.paper.Basalt;
import dev.zsskayr.merlins_inferno.client.paper.BurningSheet;
import dev.zsskayr.merlins_inferno.client.paper.Ink;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.forge.ForgeClientConfig;
import dev.zsskayr.merlins_inferno.forge.ForgeThermalData;
import dev.zsskayr.merlins_inferno.menu.HellForgeMenu;
import dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure;
import dev.zsskayr.merlins_inferno.network.ForgeActionPayload;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * The Hell Forge on basalt paper: every channel is a box on one scale of heat, which the fire climbs. Ribbons at the left
 * turn between that and the vaults; the forge itself and the inventory are at the right. Fire writes the sheets as they
 * open and takes them back as they close; a click or a key goes past either.
 *
 * <p>All of it is drawn on the canvas of {@link dev.zsskayr.merlins_inferno.menu.ForgePlaces}, fitted to the window.
 */
public final class HellForgeScreen extends AbstractContainerScreen<HellForgeMenu> {
    private static final int WARN = 0xfff07460, COLD_BOX = 0xff3a282c, TAG = 0xffa82820, TAG_RIM = 0xff781c18, RIBBON = 0xffdec4a0;
    private static final int PORTS = HellForgeBlockEntity.MAX_PORTS;
    private static final int[] SORT = {X + 22, Y + 56, 18, 18}, DUMP = {FUEL_X - 16, ROW_Y + 2, 13, 13}, AXIS = {X + 14, TOP - 6, LEFT - X - 14, FOOT - TOP + 12};
    /** The forge's own place, where it is turned. */
    private static final int[] STAGE = {SIDE_X, 16, SIDE_W, 150};
    private static final int RIBBONS_Y = Y + 42, RIBBON_STEP = 25;
    private static final int ROWS = 4, ROW_TOP = Y + 48, ROW_STEP = 57, ROW_H = 52, MODES_X = X + 130, AUTO_END = X + W - 26;

    private static final Basalt SHEET_ART = new Basalt("forge", W, H, true), BAG_ART = new Basalt("forge_bag", SIDE_W, BAG_H, false);
    private static final BurningSheet SHEET_FIRE = new BurningSheet(W, H, 3), BAG_FIRE = new BurningSheet(SIDE_W, BAG_H, 7);

    /** What a channel's input asks for, in degrees Celsius; without a most heat it only has to be hot enough. */
    private record Need(double least, double most, int gives, Component name) {}
    private record Note(String text, float from, float to, float y, int color, int last) {}

    private final ItemStack[] asked = new ItemStack[9];
    private final Need[] needs = new Need[9];
    private boolean askedMagmatic;
    private final Set<Integer> held = new HashSet<>();
    private final float[] ribbons = new float[2];
    private float time, closing = -1, fit = 1, left, top, guiFill = -1, high;
    private long lastFrame;
    private ForgeOpening moment = ForgeOpening.at(0);
    private boolean vaultPage, settingCap, turning;
    private int chosen = -1, first;
    private ForgeThermalData.Fuel lastFuel;

    // how the forge stands
    private float rotation, pitch = 25, panX, panY, zoom = 1;
    private boolean oriented;
    private BlockPos previewCentre;
    private final float[][] portPositions = new float[PORTS][3];
    private ForgeRoom room = ForgeRoom.of(WIDTH, HEIGHT);
    /** How much of the forge stands there: none while a recipe viewer's list has its place. */
    private float stands = 1;

    public HellForgeScreen(HellForgeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        for (var key : Minecraft.getInstance().options.keyMappings) if (key.isDown()) held.add(key.getKey().getValue());
    }

    private static Component text(String key, Object... args) { return Component.translatable("gui.merlins_inferno.forge." + key, args); }
    private static String word(String key, Object... args) { return text(key, args).getString(); }
    private static ResourceLocation at(String path) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/" + path + ".png"); }
    private void action(int id) { PacketDistributor.sendToServer(new ForgeActionPayload(menu.containerId, id)); }
    private static double celsius(double kelvin) { return kelvin - ForgeThermalData.KELVIN_OFFSET; }
    private static String degrees(double celsius) { return ForgeClientConfig.temperature(celsius + ForgeThermalData.KELVIN_OFFSET); }

    @Override protected void init() {
        super.init();
        room = ForgeRoom.of(width, height);
        fit = room.fit();
        left = leftPos = room.left();
        top = topPos = room.top();
        imageWidth = Math.round(WIDTH * fit);
        imageHeight = Math.round(HEIGHT * fit);
    }

    // ---- the room for a recipe viewer's list

    /** The list may have the forge's place: beside all of it there is no room, and only the vaults need it to be seen. */
    public boolean sharesRoom() { return room.narrow() && !vaultPage; }
    private boolean listed() { return sharesRoom() && RecipeViewers.shown(); }
    /** What a list has to stay beside of, in the window. */
    public Rect2i taken() { return room.taken(sharesRoom()); }
    /** How far down a list may go, in the window. */
    public int listFoot() { return sharesRoom() ? room.listFoot() : height; }
    /** What more it has to stay off. */
    public List<Rect2i> underList() { return sharesRoom() ? room.under() : List.of(); }

    // ---- opening and closing

    private boolean resting() { return closing < 0 && time >= ForgeOpening.LENGTH; }

    @Override public void onClose() {
        if (closing >= 0 || !resting() || PaperMotion.weight() == 0) {
            leave();
            return;
        }
        // the server has done with it from here on
        minecraft.getConnection().send(new ServerboundContainerClosePacket(menu.containerId));
        closing = 0;
        settingCap = turning = false;
        hoveredSlot = null;
    }
    private void leave() {
        if (closing >= 0) minecraft.player.clientSideCloseContainer();
        else super.onClose();
    }
    @Override protected void containerTick() {
        super.containerTick();
        menu.arrange();
        if (closing >= ForgeOpening.CLOSING) leave();
    }

    // ---- the fuel and its colours

    /** The fuel that burns, or the last one while its liquid drains away, or else lava, which is what is wanted first. */
    private ForgeThermalData.Fuel fuel() {
        var fuels = ForgeThermalData.fuels(minecraft.level);
        int index = menu.value(7);
        if (index >= 0 && index < fuels.size()) lastFuel = fuels.get(index);
        else if (guiFill <= .004F) lastFuel = null;
        return lastFuel != null ? lastFuel : ForgeThermalData.fuel(minecraft.level, new ItemStack(Items.LAVA_BUCKET));
    }
    private static double least(ForgeThermalData.Fuel fuel) { return fuel == null ? 600 : celsius(fuel.min()); }
    private static double most(ForgeThermalData.Fuel fuel) { return fuel == null ? 1680 : celsius(fuel.max()); }
    /** The heat so much of it aims at. */
    private static double aim(ForgeThermalData.Fuel fuel, double share) { return least(fuel) + (most(fuel) - least(fuel)) * share; }

    /** A fuel's fire from its embers to its core, the line of its heat and the light it gives. */
    record Fire(int[] ramp, int line, int glow) {
        static final Fire LAVA = new Fire(new int[]{0x701612, 0xce361c, 0xf89230, 0xffe28c}, 0xffffd682, 0xff7828);
        private static final Fire SOUL = new Fire(new int[]{0x0c223e, 0x145c8a, 0x36bee2, 0xbef6ff}, 0xffb0f4ff, 0x32b4e6);

        static Fire of(ForgeThermalData.Fuel fuel) {
            if (fuel == null || fuel.fluid().equals("minecraft:lava")) return LAVA;
            if (fuel.fluid().equals("merlins_inferno:soul_lava")) return SOUL;
            int c = fuel.uiColor();
            float[] hsv = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
            float h = hsv[0], s = hsv[1];
            int bright = Mth.hsvToRgb(h, s * .8F, .85F), core = Mth.hsvToRgb(h, s * .3F, 1);
            return new Fire(new int[]{Mth.hsvToRgb(h, Math.min(1, s * 1.1F), .22F), Mth.hsvToRgb(h, s, .5F), bright & 0xffffff, core & 0xffffff}, 0xff000000 | core, bright & 0xffffff);
        }
        int at(float t) {
            float f = Math.clamp(t, 0, .9999F) * 3;
            int i = (int) f;
            return mix(ramp[i], ramp[i + 1], f - i);
        }
    }
    private static int mix(int a, int b, float k) {
        int c = 0xff000000;
        for (int s = 0; s <= 16; s += 8) c |= Math.round(Mth.lerp(k, a >> s & 255, b >> s & 255)) << s;
        return c;
    }
    private static int with(int color, float alpha) { return color & 0xffffff | Math.round(255 * Math.clamp(alpha, 0, 1)) << 24; }

    /** Fuel pours in and drains out, and the scale stretches with it, instead of jumping. */
    private void settle(float seconds) {
        float to = menu.getFuelCapacity() > 0 ? Math.min(1, (float) menu.getStoredFuel() / menu.getFuelCapacity()) : 0;
        boolean at = guiFill < 0 || seconds >= 1;
        guiFill = at ? to : guiFill + (to - guiFill) * (1 - (float) Math.exp(-2.5F * seconds));
        float most = HeatScale.of(most(fuel())).high();
        high = at || Math.abs(most - high) < 1 ? most : high + (most - high) * (1 - (float) Math.exp(-6 * seconds));
    }

    private Need need(int lane) {
        ItemStack stack = menu.getSlot(HellForgeBlockEntity.inputSlot(lane)).getItem();
        if (askedMagmatic != menu.magmatic()) {
            java.util.Arrays.fill(asked, null);
            askedMagmatic = menu.magmatic();
        }
        if (asked[lane] != null && ItemStack.isSameItemSameComponents(asked[lane], stack)) return needs[lane];
        asked[lane] = stack.copyWithCount(1);
        if (stack.isEmpty()) return needs[lane] = null;
        if (askedMagmatic) {
            var melting = ForgeThermalData.melting(minecraft.level, stack);
            return needs[lane] = melting == null ? null : new Need(celsius(melting.min()), 0, melting.amount(), stack.getHoverName());
        }
        var recipe = ForgeThermalData.recipe(minecraft.level, stack);
        if (recipe.isEmpty()) return needs[lane] = null;
        var material = ForgeThermalData.material(minecraft.level, stack, recipe.get().id());
        return needs[lane] = new Need(celsius(material.min()), celsius(material.max()), 0, recipe.get().value().getResultItem(minecraft.level.registryAccess()).getHoverName());
    }

    // ---- drawing

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        long now = Util.getMillis();
        float weight = PaperMotion.weight(), real = lastFrame == 0 ? 0 : Math.min(1000, now - lastFrame) / 1000F, step = weight == 0 ? 99 : Math.min(.1F, real) / weight;
        lastFrame = now;
        if (closing >= 0) closing = Math.min(ForgeOpening.CLOSING, closing + step);
        else time = Math.min(ForgeOpening.RISEN, time + step);
        moment = closing >= 0 ? ForgeOpening.closing(closing, ForgeOpening.at(time).rise()) : ForgeOpening.at(time);
        settle(real);
        menu.showForge(!vaultPage);
        if (chosen >= 0 && mode(chosen) < 0) chosen = -1;
        for (int i = 0; i < 2; i++) {
            float to = (i == 1) == vaultPage ? 1 : 0;
            ribbons[i] = weight == 0 ? to : ribbons[i] + (to - ribbons[i]) * (1 - (float) Math.exp(-14 * real / weight));
        }

        ScreenDusk.draw(g, width, height, moment.dusk(), partial);
        int mx = Mth.floor(canvasX(mouseX)), my = Mth.floor(canvasY(mouseY));
        // a list is there at once, so the forge makes way at once; it comes back growing
        stands = listed() ? 0 : weight == 0 ? 1 : Math.min(1, stands + real / (.18F * weight));
        if (resting()) super.render(g, mouseX, mouseY, partial);
        else renderBg(g, partial, mouseX, mouseY);
        if (resting()) tips(g, mouseX, mouseY, mx, my);
    }
    private double canvasX(double x) { return (x - left) / fit; }
    private double canvasY(double y) { return (y - top) / fit; }
    @Override public void renderTransparentBackground(GuiGraphics g) {}
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}
    @Override protected void renderSlotHighlight(GuiGraphics g, Slot slot, int x, int y, float partial) {}

    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(fit, fit, 1);
        paint(g, Mth.floor(canvasX(x)), Mth.floor(canvasY(y)));
        g.pose().popPose();
    }
    /** The game puts slots at the canvas's corner; as large as the canvas they are only here. */
    @Override protected void renderSlot(GuiGraphics g, Slot slot) {
        g.pose().pushPose();
        g.pose().scale(fit, fit, 1);
        super.renderSlot(g, slot);
        g.pose().popPose();
    }
    @Override protected boolean isHovering(int x, int y, int w, int h, double mouseX, double mouseY) {
        double cx = canvasX(mouseX), cy = canvasY(mouseY);
        return cx >= x - 1 && cx < x + w + 1 && cy >= y - 1 && cy < y + h + 1;
    }
    private void paint(GuiGraphics g, int mx, int my) {
        var a = new ProfileArt(g, font, mx, my, 1);
        // heat is one colour whatever burns; only the fuel in its column and the forge itself have the fuel's
        Fire fire = Fire.LAVA;
        if (moment.ribbons() > 0) ribbons(a);
        if (moment.forge() > 0) stage(a, Fire.of(fuel()));
        over(g);
        int ember = fire.at(.33F), flame = fire.at(.67F), core = fire.at(1), charred = mix(SHEET, 0x100c0c, .7F);
        SHEET_FIRE.draw(g, X, Y, moment.sheet(), ember, flame, core, charred, () -> sheet(a, fire));
        over(g);
        BAG_FIRE.draw(g, SIDE_X, BAG_Y, moment.bag(), ember, flame, core, charred, () -> bag(a));
        over(g);
        if (closing < 0 && !resting()) sparks(g, fire);
    }
    /** What is drawn from here on lies over all there is, however far forward that stood. */
    private static void over(GuiGraphics g) {
        g.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);
    }
    private static void box(GuiGraphics g, float x, float y, float w, float h, int color) { new Ink(g, 1).box(x, y, w, h, color); }
    private static void image(GuiGraphics g, ResourceLocation texture, float x, float y, int w, int h, int color) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, (color >>> 24) / 255F);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.blit(texture, 0, 0, 0, 0, w, h, w, h);
        g.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    private boolean over(ProfileArt a, int[] r) { return resting() && a.over(r[0], r[1], r[2], r[3]); }

    private void ribbons(ProfileArt a) {
        var g = a.g;
        int on = resting() ? ribbonAt(a.mx, a.my) : -1;
        g.pose().pushPose();
        g.pose().translate(X, 0, 0);
        for (int i = 0; i < 2; i++) {
            String name = word(i == 0 ? "tab_forge" : "tab_vaults");
            boolean open = (i == 1) == vaultPage;
            int full = a.ribbonOpen(name), y = RIBBONS_Y + RIBBON_STEP * i, length = Math.round(Mth.lerp(ribbons[i], on == i ? 44 : 38, full) * moment.ribbons());
            g.flush();
            a.ribbonLeft(open, length, y);
            if (length > 30) image(g, at("gui/hellforge/" + (i == 0 ? "tab_forge" : "tab_vaults")), 22 - length, y + 3, 14, 14, open || on == i ? CREAM : RIBBON);
            if (open && length > full - 6) a.text(name, 40 - length, y + 6, 11, CREAM, false, 99);
        }
        g.pose().popPose();
        g.flush();
    }
    private int ribbonAt(double x, double y) {
        for (int i = 0; i < 2; i++) {
            int length = (i == 1) == vaultPage ? new ProfileArt(null, font, 0, 0, 1).ribbonOpen(word(i == 0 ? "tab_forge" : "tab_vaults")) : 44;
            if (x >= X - length && x < X && y >= RIBBONS_Y + RIBBON_STEP * i && y < RIBBONS_Y + RIBBON_STEP * i + 21) return i;
        }
        return -1;
    }

    /** Embers fly from where the fire writes. */
    private void sparks(GuiGraphics g, Fire fire) {
        Random random = new Random(11);
        for (int i = 0; i < 46; i++) {
            float born = random.nextFloat() * .4F, turn = random.nextFloat() * Mth.TWO_PI, d = random.nextFloat(), size = 1 + random.nextInt(2);
            float sway = random.nextFloat() * Mth.TWO_PI, rise = 40 + random.nextFloat() * 70, v = (time - born) / .3F;
            if (v <= 0 || v >= 1) continue;
            float k = PandoraOpening.ease(part(born, 0, .4F));
            float x = X + W / 2F + Mth.cos(turn) * (20 + k * W * .5F) * (.6F + .4F * d) + 5 * Mth.sin(sway + v * 6);
            float y = Y + H / 2F + Mth.sin(turn) * (14 + k * H * .5F) * (.6F + .4F * d) - rise * v;
            box(g, x, y, size, size, with(fire.at(.95F - .6F * v), 1 - v));
        }
        g.flush();
    }

    // ---- the slots

    /** A slot's well, what lies in it while the game does not draw that itself, or a faint picture of what belongs there. */
    private void slot(GuiGraphics g, int index, ResourceLocation ghost) {
        Slot slot = menu.getSlot(index);
        box(g, slot.x - 1, slot.y - 1, 18, 18, slot == hoveredSlot && resting() ? RED : LINE);
        box(g, slot.x, slot.y, 16, 16, WELL);
        if (!slot.hasItem()) {
            if (ghost != null) image(g, ghost, slot.x, slot.y, 16, 16, 0x50beb8ba);
        } else if (!resting()) {
            g.renderItem(slot.getItem(), slot.x, slot.y);
            g.renderItemDecorations(font, slot.getItem(), slot.x, slot.y);
        }
    }
    private static ResourceLocation vanilla(String item) { return ResourceLocation.withDefaultNamespace("textures/item/" + item + ".png"); }

    private void bag(ProfileArt a) {
        BAG_ART.draw(a.g, SIDE_X, BAG_Y);
        a.centered(playerInventoryTitle.getString(), SIDE_X + SIDE_W / 2, BAG_Y + 14, 14, LIGHT, false, 150);
        for (int i = HellForgeBlockEntity.SLOT_COUNT; i < menu.slots.size(); i++) slot(a.g, i, null);
        a.g.flush();
    }

    // ---- the sheet

    private void sheet(ProfileArt a, Fire fire) {
        var g = a.g;
        SHEET_ART.draw(g, X, Y);
        a.centered(word((menu.value(19) & 15) >= 2 && !menu.magmatic() ? "title_blighted" : "title_netherrack"), X + W / 2, Y + 15, 16, LIGHT, false, W - 80);
        image(g, at("gui/hellforge/cross"), X + SHEET_ART.crossX() - 4, Y + SHEET_ART.crossY() - 4, 9, 9, over(a, cross()) ? LIGHT : RED);
        for (int i = 0; i < 24; i++) box(g, X + 30 + (W - 60) * i / 24F, Y + 37, (W - 60) / 24F, 1, with(ORNAMENT, 1 - Math.abs(i - 11.5F) / 12));
        for (int i = 0; i < 5; i++) {
            int wide = 5 - 2 * Math.abs(i - 2);
            box(g, X + W / 2F - wide / 2F, Y + 35 + i, wide, 1, RED);
        }
        if (vaultPage) vaults(a);
        else scale(a, fire);
        g.flush();
    }
    private static int[] cross() { return new int[]{X + SHEET_ART.crossX() - 9, Y + SHEET_ART.crossY() - 9, 19, 19}; }

    private static float y(HeatScale scale, double heat) { return FOOT - (FOOT - TOP) * (float) scale.at(heat); }

    private void scale(ProfileArt a, Fire fire) {
        var g = a.g;
        var fuel = fuel();
        boolean magmatic = menu.magmatic();
        HeatScale scale = new HeatScale(Math.max(HeatScale.WORKED + 1, Math.round(high)));
        double heat = HeatScale.LOW + (Math.max(HeatScale.LOW, celsius(menu.value(2))) - HeatScale.LOW) * moment.rise();
        double read = moment.rise() < 1 ? heat : celsius(menu.value(2)), capHeat = aim(fuel, menu.fillLimit());
        float now = y(scale, heat), cap = y(scale, capHeat);

        // the heat, and the scale it stands on
        for (int i = 0; now + i < FOOT; i++) {
            float deep = 1 - i / (FOOT - now);
            box(g, LEFT, now + i, RIGHT - LEFT, Math.min(1, FOOT - now - i), with(fire.at(.55F * (1 - i / (float) (FOOT - TOP))), (24 + 70 * deep * deep) / 255));
        }
        mark(a, scale, 200, true, now, cap);
        mark(a, scale, 500, false, now, cap);
        for (int i = 0, small = scale.jump() / 4; HeatScale.WORKED + i * small <= scale.high(); i++) mark(a, scale, HeatScale.WORKED + i * small, i % 4 == 0, now, cap);
        box(g, LEFT, TOP, 1, FOOT - TOP, ORNAMENT);

        int channels = menu.channels();
        List<Note> notes = new ArrayList<>();
        if (magmatic) channel(g, fire, scale, channels);
        for (int lane = 0; lane < channels; lane++) column(a, fire, scale, lane, channels, notes);

        for (float x = LEFT; x < RIGHT + 12; x += 7) box(g, x, cap, 4, 1, with(CREAM, .75F));
        if (heat > HeatScale.LOW) new Ink(g, 1).glow((LEFT + RIGHT) / 2F, now, (RIGHT - LEFT) / 2F + 8, 12, with(fire.glow, .4F));
        box(g, LEFT - 3, now - .5F, RIGHT - LEFT + 6, 1.4F, fire.line);
        for (Note n : notes) {
            int wide = a.width(n.text, 11, false);
            float x = (n.from + n.to - wide) / 2;
            box(g, x - 2, n.y - .7F, wide + 4, 9, with(SHEET, .8F));
            at(a, x, n.y, () -> a.text(n.text, 0, 0, 11, n.color, false, 120));
        }
        if (Math.abs(cap - now) > 13) tag(a, cap, degrees(capHeat), WELL, LINE);
        tag(a, now, degrees(read), TAG, TAG_RIM);
        fuelColumn(a, fire, scale, fuel, cap);

        boolean sorting = menu.value(12) == 1;
        box(g, SORT[0], SORT[1], 18, 18, over(a, SORT) ? RED : LINE);
        box(g, SORT[0] + 1, SORT[1] + 1, 16, 16, sorting ? TAG_RIM : WELL);
        image(g, at("gui/hellforge/sort"), SORT[0] + 3.5F, SORT[1] + 4, 11, 10, sorting ? CREAM : MUTED);
        lowerRow(g, fire, magmatic);
    }
    private static void at(ProfileArt a, float x, float y, Runnable what) {
        a.g.pose().pushPose();
        a.g.pose().translate(x, y, 0);
        what.run();
        a.g.pose().popPose();
    }
    private void mark(ProfileArt a, HeatScale scale, int heat, boolean big, float now, float cap) {
        float y = y(scale, heat);
        box(a.g, LEFT - (big ? 7 : 4), y, big ? 7 : 4, 1, ORNAMENT);
        if (!big) return;
        for (int x = LEFT; x < RIGHT; x += 7) box(a.g, x, y, 3, 1, LINE);
        if (Math.min(Math.abs(y - now), Math.abs(y - cap)) > 11) at(a, 0, y - 3, () -> a.right(degrees(heat), LEFT - 11, 0, 11, MUTED, false, 46));
    }
    private void tag(ProfileArt a, float y, String text, int fill, int rim) {
        int wide = 43, x = LEFT - wide - 6;
        box(a.g, x, y - 7, wide, 14, rim);
        box(a.g, x + 1, y - 6, wide - 2, 12, fill);
        for (int i = 0; i < 7; i++) box(a.g, x + wide + i - 1, y - 6 + i, 1, 13 - 2 * i, fill);
        at(a, x + wide / 2F, y - 3, () -> a.centered(text, 0, 0, 11, CREAM, false, wide - 4));
    }

    /** The box between the least and the most heat of what lies in a channel; the lower edge alone when there is no most. */
    private float boxTop(HeatScale scale, Need need) { return need.most > 0 ? y(scale, need.most) : y(scale, need.least) - 34; }

    private void column(ProfileArt a, Fire fire, HeatScale scale, int lane, int channels, List<Note> notes) {
        var g = a.g;
        boolean magmatic = menu.magmatic();
        float x = middle(lane, channels), step = step(channels);
        int status = menu.status(lane);
        boolean works = status == 2, hot = status == 3 || status == 4;
        at(a, x, Y + 46, () -> a.centered(String.valueOf(lane + 1), 0, 0, 11, works ? fire.line : PALE, false, 20));
        slot(g, HellForgeBlockEntity.inputSlot(lane), null);
        if (!magmatic) slot(g, HellForgeBlockEntity.outputSlot(lane), null);
        for (int y = TOP - 4; y < FOOT + (magmatic ? 3 : 10); y += 5) box(g, x - .5F, y, 1, 2, LINE);
        Need need = need(lane);
        float up = Math.clamp(moment.boxes() * 1.6F - lane * .6F / Math.max(1, channels - 1), 0, 1);
        if (need == null || up <= 0) return;

        float foot = y(scale, need.least), head = foot - (foot - boxTop(scale, need)) * up, tall = foot - head;
        int rim = works ? fire.at(.62F) : ORNAMENT, back = works ? mix(SHEET, fire.at(.1F), .8F) : COLD_BOX;
        if (need.most > 0) {
            box(g, x - 10, head - 1, 20, tall + 2, rim);
            box(g, x - 9, head, 18, tall, back);
        } else {
            for (int i = 0; i < (int) tall; i++) {
                box(g, x - 10, foot - 1 - i, 20, 1, with(rim, 1 - i / tall));
                box(g, x - 9, foot - 1 - i, 18, 1, with(back, 1 - i / tall));
            }
            box(g, x - 10, foot, 20, 1, rim);
        }
        float done = tall * menu.progress(lane);
        if (done > 0) {
            for (float i = 0; i < done; i++) {
                float h = Math.min(1, done - i);
                box(g, x - 9, foot - i - h, 18, h, with(fire.at(.35F + .5F * i / tall), works ? 1 : .55F));
            }
            box(g, x - 9, foot - done, 18, 1, with(0xfff6d6, works ? 1 : .55F));
        }
        if (works) new Ink(g, 1).glow(x, (head + foot) / 2, 24, tall / 2 + 14, with(fire.glow, .16F));
        if (up < 1) return;

        double heat = celsius(menu.value(2));
        String note = null;
        float y = foot + 4;
        int color = WARN;
        if (hot) note = word("too_hot");
        else if (status == 5) note = word("full");
        else if (status == 8) note = word("weak_core");
        else if (heat < need.least && !works) {
            note = degrees(need.least);
            if (!magmatic) y = head - 10.3F;
        } else if (magmatic && works && step > 38) {
            note = "+" + need.gives + " mB";
            color = LIGHT;
        }
        if (note != null) {
            Note last = notes.isEmpty() ? null : notes.getLast();
            // neighbours that say the same share one label
            if (last != null && last.last == lane - 1 && last.text.equals(note) && last.y == y) notes.set(notes.size() - 1, new Note(note, last.from, x, y, color, lane));
            else notes.add(new Note(note, x, x, y, color, lane));
        }
        if (channels == 1) {
            int room = Math.round(RIGHT - x - 20);
            at(a, x + 18, head + 3, () -> a.text(need.name.getString(), 0, 0, 12, LIGHT, false, room));
            String range = need.most > 0 ? degrees(need.least) + " – " + degrees(need.most) : degrees(need.least);
            at(a, x + 18, Math.max(head + 17, foot - 9), () -> a.text(range, 0, 0, 11, MUTED, true, room));
        }
    }

    /** What melts runs down its column and along here into the fuel. */
    private void channel(GuiGraphics g, Fire fire, HeatScale scale, int channels) {
        int pipe = FOOT + 5;
        float start = middle(0, channels) - 1, from = -1;
        box(g, start, pipe, FUEL_X + 1 - start, 3, LINE);
        box(g, start, pipe + 1, FUEL_X + 1 - start, 1, WELL);
        if (moment.boxes() < 1) return;
        for (int lane = 0; lane < channels; lane++) {
            Need need = need(lane);
            if (need == null || menu.status(lane) != 2) continue;
            float x = middle(lane, channels), foot = y(scale, need.least) + 1;
            if (from < 0) from = x;
            box(g, x - 1, foot, 2, pipe + 1 - foot, fire.at(.7F));
            new Ink(g, 1).glow(x, FOOT - 8, 7, 18, with(fire.glow, .3F));
        }
        if (from < 0) return;
        box(g, from - 1, pipe, FUEL_X + 1 - from, 3, fire.at(.55F));
        box(g, from, pipe + 1, FUEL_X - from, 1, fire.at(.95F));
        // drops of it go along
        float along = Util.getMillis() % 1400 / 1400F, x = Mth.lerp(along, from, FUEL_X - 3);
        box(g, x, pipe, 4, 3, fire.at(1));
    }

    private void fuelColumn(ProfileArt a, Fire fire, HeatScale scale, ForgeThermalData.Fuel fuel, float cap) {
        var g = a.g;
        boolean magmatic = menu.magmatic();
        float head = y(scale, most(fuel)), fill = Math.max(0, guiFill) * moment.rise();
        double bucket = fuel == null || fuel.fluid().isEmpty() ? HellForgeBlockEntity.BUCKET_FUEL : fuel.amount(), room = menu.getFuelCapacity() / bucket;
        a.centered(word("fuel"), FUEL_X + 9, Y + 46, 11, MUTED, true, 50);
        String of = Math.abs(room - Math.round(room)) < .05 ? String.valueOf(Math.round(room)) : String.format(Locale.ROOT, "%.1f", room);
        a.centered(String.format(Locale.ROOT, "%.1f / %s B", fill * room, of), FUEL_X + 7, Y + 60, 11, LIGHT, false, 56);
        box(g, FUEL_X - 1, head - 1, 20, FOOT - head + 2, LINE);
        box(g, FUEL_X, head, 18, FOOT - head, WELL);
        // as deep as the heat it aims at stands on the scale
        if (fill > .004F) liquid(g, fuel, FUEL_X + 1, Math.max(head, y(scale, aim(fuel, fill))), 16, head);
        if (menu.redstoneLevel() >= 0) box(g, FUEL_X, y(scale, aim(fuel, menu.effectiveFillLimit())), 18, 1, 0xffff4a3a);
        if (magmatic) {
            // only what stands above the reserve may leave
            float level = y(scale, aim(fuel, fill));
            if (level < cap && fill > 0) {
                box(g, FUEL_X + 19, level, 3, 1, CREAM);
                box(g, FUEL_X + 19, cap, 3, 1, CREAM);
                box(g, FUEL_X + 21, level, 1, cap - level + 1, CREAM);
            }
        }
        box(g, FUEL_X - 1, cap, 20, 1, with(CREAM, .75F));
        box(g, FUEL_X - 9, cap - 3, 7, 7, CREAM);
        box(g, FUEL_X - 8, cap - 2, 5, 5, settingCap || resting() && overFuel(a.mx, a.my) ? RED : ORNAMENT);
        at(a, 0, cap - 14, () -> a.right(word(magmatic ? "reserve_mark" : "cap"), FUEL_X - 3, 0, 11, MUTED, true, 60));
        slot(g, HellForgeBlockEntity.FUEL_SLOT, vanilla("lava_bucket"));
        image(g, at("gui/hellforge/dump"), FUEL_X - 14, ROW_Y + 4, 9, 9, over(a, DUMP) ? LIGHT : RED);
    }
    /** The fuel's own moving texture, its surface gently rolling. */
    private void liquid(GuiGraphics g, ForgeThermalData.Fuel fuel, int x, float level, int wide, float head) {
        g.flush();
        var sprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.parse(fuel == null ? "minecraft:block/lava_still" : fuel.liquidTexture()));
        int tint = fuel == null ? 0xffffff : fuel.tint();
        float t = minecraft.level.getGameTime() + minecraft.getTimer().getGameTimeDeltaPartialTick(false);
        RenderSystem.setShaderTexture(0, sprite.atlasLocation());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor((tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F, 1);
        var to = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        var pose = g.pose().last().pose();
        for (int i = 0; i < wide; i++) {
            float surface = surface(level, head, i, t);
            for (float foot = FOOT; foot > surface; foot -= 16) {
                float tall = Math.min(16, foot - surface), u0 = sprite.getU(i % 16 / 16F), u1 = sprite.getU((i % 16 + 1) / 16F), v0 = sprite.getV(1 - tall / 16), v1 = sprite.getV(1);
                to.addVertex(pose, x + i, foot - tall, 0).setUv(u0, v0);
                to.addVertex(pose, x + i, foot, 0).setUv(u0, v1);
                to.addVertex(pose, x + i + 1, foot, 0).setUv(u1, v1);
                to.addVertex(pose, x + i + 1, foot - tall, 0).setUv(u1, v0);
            }
        }
        var mesh = to.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        for (int i = 0; i < wide; i++) box(g, x + i, surface(level, head, i, t), 1, 1, 0x80ffffff);
        g.flush();
    }
    private static float surface(float level, float head, int i, float t) {
        return Math.clamp(level + 1.2F * Mth.sin(t * .12F + i * .42F) + .6F * Mth.sin(t * .07F - i * .21F), head, FOOT - 1);
    }

    private void lowerRow(GuiGraphics g, Fire fire, boolean magmatic) {
        if (magmatic) {
            slot(g, HellForgeBlockEntity.DROSS_SLOT, at("gui/hellforge/binding_crystal_hint"));
            slot(g, HellForgeBlockEntity.SCRAP_SLOT, at("gui/hellforge/" + (menu.crystalEssence().is(ModItems.INFERNAL_ESSENCE.get()) ? "infernal" : "mundane") + "_essence_hint"));
            box(g, X + 58, ROW_Y + 8, MELT_X - X - 66, 1, RED);
            for (int i = 0; i < 4; i++) box(g, MELT_X - 8 - i, ROW_Y + 8 - i, 1, 2 * i + 1, RED);
            slot(g, HellForgeBlockEntity.outputSlot(0), vanilla("bucket"));
            return;
        }
        boolean fed = menu.eatsDross() && menu.getSlot(HellForgeBlockEntity.DROSS_SLOT).hasItem();
        slot(g, HellForgeBlockEntity.DROSS_SLOT, at("item/dusk_dross"));
        slot(g, HellForgeBlockEntity.SCRAP_SLOT, at("item/forged_scrap"));
        if (!fed) return;
        int c = fire.at(.7F);
        box(g, DROSS_X - 1, ROW_Y - 1, 18, 1, c);
        box(g, DROSS_X - 1, ROW_Y + 16, 18, 1, c);
        box(g, DROSS_X - 1, ROW_Y, 1, 16, c);
        box(g, DROSS_X + 16, ROW_Y, 1, 16, c);
        new Ink(g, 1).glow(DROSS_X + 8, ROW_Y + 8, 17, 17, with(fire.glow, .28F));
    }

    // ---- the vaults

    private int mode(int port) { return menu.value(65 + port * 3); }
    private List<Integer> ports() {
        List<Integer> found = new ArrayList<>();
        for (int i = 0; i < PORTS; i++) if (mode(i) >= 0) found.add(i);
        return found;
    }
    private int scrolled(List<Integer> ports) { return first = Math.clamp(first, 0, Math.max(0, ports.size() - ROWS)); }

    /** What a place on the vaults' page does: a port, and the action sent for it (0 only chooses it). */
    private record Press(int port, int action, Component tip) {}

    private void vaults(ProfileArt a) {
        var g = a.g;
        List<Integer> ports = ports();
        Press hover = resting() ? pressAt(a.mx, a.my) : null;
        int from = scrolled(ports), channels = Math.min(9, menu.channels());
        for (int row = 0; row < ROWS && from + row < ports.size(); row++) {
            int port = ports.get(from + row), mode = mode(port), y = ROW_TOP + ROW_STEP * row;
            boolean me = port == chosen;
            box(g, X + 16, y, W - 32, ROW_H, me ? ORNAMENT : hover != null && hover.port == port ? PALE : LINE);
            box(g, X + 17, y + 1, W - 34, ROW_H - 2, me ? 0xff3e2c2e : 0xff2b2b2e);
            String name = HellForgeVaultBlock.Mode.values()[mode].getSerializedName(), blighted = (menu.value(19) & 15) >= 2 ? "_blighted" : "";
            g.flush();
            g.blit(at("block/forge_vault_" + name + blighted), X + 25, y + 10, 32, 32, 0, 0, 16, 16, 16, 16);
            a.text(word("vault", from + row + 1), X + 68, y + 10, 12, LIGHT, false, 58);
            int x = MODES_X;
            for (int i = 0; i < 3; i++) {
                String s = word("mode_" + i);
                int wide = a.width(s, 11, false);
                a.text(s, x, y + 11, 11, i == mode || lit(hover, port, HellForgeMenu.SET_MODE + port * 3 + i) ? LIGHT : PALE, false, 80);
                if (i == mode) box(g, x, y + 22, wide, 1, RED);
                x += wide + 14;
            }
            boolean auto = menu.value(66 + port * 3) == 1;
            String automatic = word("automatic");
            a.right(automatic, AUTO_END, y + 11, 11, auto || lit(hover, port, HellForgeMenu.AUTO + port) ? LIGHT : PALE, false, 80);
            int check = AUTO_END - a.width(automatic, 11, false) - 14;
            box(g, check, y + 10, 9, 9, LINE);
            box(g, check + 1, y + 11, 7, 7, auto ? RED : WELL);
            if (mode >= 3 || mode == 2) {
                a.text(word(mode == 2 ? "feeds_fire" : mode == 3 ? "both_ways" : "listens"), X + 68, y + 32, 11, MUTED, true, mode == 3 ? 58 : 240);
                if (mode != 3) continue;
            } else a.text(word("channels"), X + 68, y + 32, 11, MUTED, true, 58);
            for (int i = 0; i < channels; i++) {
                boolean on = (menu.value(67 + port * 3) & 1 << i) != 0, over = lit(hover, port, HellForgeMenu.MASK + port * 9 + i);
                int cx = MODES_X + 20 * i;
                box(g, cx, y + 29, 15, 14, on ? TAG_RIM : over ? PALE : LINE);
                box(g, cx + 1, y + 30, 13, 12, on ? TAG : WELL);
                a.centered(String.valueOf(i + 1), cx + 8, y + 33, 11, on || over ? CREAM : PALE, false, 13);
            }
        }
        if (ports.size() > ROWS) {
            float track = ROW_STEP * ROWS - 5, tall = Math.max(12, track * ROWS / ports.size());
            box(g, X + W - 13, ROW_TOP, 2, track, WELL);
            box(g, X + W - 13, ROW_TOP + (track - tall) * from / (ports.size() - ROWS), 2, tall, RED);
        }
        a.centered(word(ports.isEmpty() ? "no_vaults" : "find_vault"), X + W / 2, Y + H - 30, 11, MUTED, true, W - 60);
    }
    private static boolean lit(Press hover, int port, int action) { return hover != null && hover.port == port && hover.action == action; }

    private Press pressAt(double mx, double my) {
        List<Integer> ports = ports();
        int row = Mth.floor((my - ROW_TOP) / ROW_STEP), y = ROW_TOP + ROW_STEP * row;
        if (row < 0 || row >= ROWS || scrolled(ports) + row >= ports.size() || my >= y + ROW_H || mx < X + 16 || mx >= X + W - 16) return null;
        int port = ports.get(first + row), mode = mode(port), x = MODES_X;
        var a = new ProfileArt(null, font, mx, my, 1);
        if (a.over(X + 25, y + 10, 32, 32)) return new Press(port, HellForgeMenu.CYCLE + port, text("next_mode", word("mode_" + mode)));
        for (int i = 0; i < 3; i++) {
            int wide = a.width(word("mode_" + i), 11, false);
            if (a.over(x - 4, y + 6, wide + 8, 19)) return new Press(port, HellForgeMenu.SET_MODE + port * 3 + i, null);
            x += wide + 14;
        }
        int auto = a.width(word("automatic"), 11, false) + 16;
        if (a.over(AUTO_END - auto, y + 6, auto + 2, 17)) return new Press(port, HellForgeMenu.AUTO + port, null);
        if (mode == 0 || mode == 1 || mode == 3) for (int i = 0; i < Math.min(9, menu.channels()); i++)
            if (a.over(MODES_X + 20 * i, y + 28, 17, 16)) return new Press(port, HellForgeMenu.MASK + port * 9 + i, null);
        return new Press(port, 0, null);
    }

    // ---- the forge itself

    private void stage(ProfileArt a, Fire fire) {
        var g = a.g;
        float grown = moment.forge() * PandoraOpening.ease(stands), middle = SIDE_X + SIDE_W / 2F;
        catalysts(a);
        if (grown <= 0) return;
        Ink ink = new Ink(g, grown);
        ink.glow(middle, 150, 74, 20, 0xb0000000);
        ink.glow(middle, 118, 70, 46, with(fire.glow, .3F));
        g.flush();
        g.enableScissor(Mth.floor(left + STAGE[0] * fit), Mth.floor(top + 4 * fit), Mth.ceil(left + (STAGE[0] + STAGE[2]) * fit), Mth.ceil(top + 170 * fit));
        forge(g, middle, 92 + 8 * (1 - grown), .5F + .5F * grown);
        g.disableScissor();
        over(g);
        if (chosen >= 0) {
            float px = (float) canvasX(portPositions[chosen][0]), py = (float) canvasY(portPositions[chosen][1]), r = 9;
            if (inStage(px, py)) for (int i = 0; i < 2; i++) {
                int c = i == 0 ? 0xffffecbe : 0xffffb05c;
                float q = r - i;
                box(g, px - q, py - q, 2 * q, 1, c);
                box(g, px - q, py + q - 1, 2 * q, 1, c);
                box(g, px - q, py - q, 1, 2 * q, c);
                box(g, px + q - 1, py - q, 1, 2 * q, c);
            }
        }
    }
    private void catalysts(ProfileArt a) {
        if (moment.forge() < 1 || menu.magmatic()) return;
        var g = a.g;
        for (int i = 0; i < 2; i++) {
            int n = menu.value(5 + i), x = SIDE_X + 38 + 62 * i;
            g.flush();
            g.blit(at("block/hell_forge_" + (i == 0 ? "speed" : "yield") + "_catalyst"), x, 172, 12, 12, 0, 0, 16, 16, 16, 16);
            a.text(word(i == 0 ? "speed" : "yield", n), x + 16, 175, 11, n == 0 ? MUTED : LIGHT, false, 46);
        }
    }
    private static boolean inPlace(double x, double y) { return x >= STAGE[0] && y >= STAGE[1] && x < STAGE[0] + STAGE[2] && y < STAGE[1] + STAGE[3]; }

    private boolean inStage(double x, double y) { return stands > 0 && inPlace(x, y); }

    private void forge(GuiGraphics g, float cx, float cy, float grown) {
        if (!oriented && menu.value(10) > 0) {
            rotation = Direction.from3DDataValue(menu.value(11)).toYRot() - 45;
            oriented = true;
        }
        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx + panX, cy + panY, 150);
        var shape = HellForgeStructure.Shape.unpack(menu.value(10));
        float scale = 92 * zoom * grown / Math.max(shape.radius() * 2 + 1, shape.height());
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(rotation));
        pose.translate(0, -shape.centreY(), 0); // a tower turns around its middle, not its floor
        drawBlock(g, ModBlocks.DEMONIC_CORE.get().defaultBlockState(), 0, 0, 0);
        BlockPos centre = new BlockPos((menu.value(13) & 65535) | (menu.value(14) << 16), (menu.value(15) & 65535) | (menu.value(16) << 16),
                (menu.value(17) & 65535) | (menu.value(18) << 16));
        previewCentre = centre;
        int r = shape.radius(), face = 0;
        for (int px = -r; px <= r; px++) for (int py = shape.yMin(); py <= shape.yMax(); py++) for (int pz = -r; pz <= r; pz++) {
            int axes = shape.axes(px, py, pz);
            if (axes == 0 || (px == 0 && py == 0 && pz == 0)) continue;
            if (!shape.roof() && py == shape.yMax() && axes == 1) continue;
            BlockState block = ModBlocks.COMPRESSED_NETHERRACK.get().defaultBlockState();
            if (axes == 1) {
                int mode = mode(face);
                Vector3f projected = pose.last().pose().transformPosition(new Vector3f(px, py, pz));
                portPositions[face][0] = projected.x;
                portPositions[face][1] = projected.y;
                portPositions[face][2] = projected.z;
                block = mode >= 0 ? ModBlocks.HELL_FORGE_VAULT.get().defaultBlockState().setValue(HellForgeVaultBlock.MODE, HellForgeVaultBlock.Mode.values()[mode])
                        : ModBlocks.HELLGLASS.get().defaultBlockState();
                face++;
            }
            if (minecraft.level.hasChunkAt(centre.offset(px, py, pz))) block = minecraft.level.getBlockState(centre.offset(px, py, pz));
            drawBlock(g, block, px, py, pz);
        }
        float fill = Math.max(0, guiFill) * moment.rise();
        if (r >= 2 && fill > .004F) {
            // Interior of the shell: blocks are centred on integer coordinates, so it spans +-(r - 0.5) minus one layer.
            HellForgeFuelRenderer.draw(g.bufferSource(), pose.last(), -(r - 1) - .5F, r - 1 + .5F, shape.yMin() + .5F,
                    -(r - 1) - .5F, r - 1 + .5F, shape.height() - (shape.roof() ? 2 : 1), fill, minecraft.level.getGameTime(), fuel());
        }
        g.flush();
        pose.popPose();
        Lighting.setupFor3DItems();
    }
    private void drawBlock(GuiGraphics g, BlockState block, float x, float y, float z) {
        g.pose().pushPose();
        g.pose().translate(x - .5, y - .5, z - .5);
        var dispatcher = minecraft.getBlockRenderer();
        var data = dispatcher.getBlockModel(block).getModelData(minecraft.level, previewCentre == null ? BlockPos.ZERO : previewCentre.offset((int) x, (int) y, (int) z), block, ModelData.EMPTY);
        dispatcher.renderSingleBlock(block, g.pose(), g.bufferSource(), 15728880, OverlayTexture.NO_OVERLAY, data, null);
        g.pose().popPose();
    }
    private int portAt(double x, double y) {
        if (!inStage(x, y)) return -1;
        int best = -1;
        for (int i = 0; i < PORTS; i++) if (mode(i) >= 0 && Math.abs(x - canvasX(portPositions[i][0])) < 9 && Math.abs(y - canvasY(portPositions[i][1])) < 9
                && (best < 0 || portPositions[i][2] > portPositions[best][2])) best = i;
        return best;
    }

    // ---- what is told under the cursor

    private void tips(GuiGraphics g, int mouseX, int mouseY, int mx, int my) {
        over(g);
        renderTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || settingCap || turning) return;
        List<Component> lines = tip(mx, my);
        if (!lines.isEmpty()) g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }
    private List<Component> tip(int mx, int my) {
        var a = new ProfileArt(null, font, mx, my, 1);
        int ribbon = ribbonAt(mx, my);
        if (ribbon >= 0) return (ribbon == 1) == vaultPage ? List.of() : List.of(text(ribbon == 0 ? "tab_forge" : "tab_vaults"));
        if (portAt(mx, my) >= 0) return List.of(text("vault", ports().indexOf(portAt(mx, my)) + 1));
        if (vaultPage) {
            Press press = pressAt(mx, my);
            return press == null || press.tip == null ? List.of() : List.of(press.tip);
        }
        if (hoveredSlot != null && hoveredSlot.index == HellForgeBlockEntity.SCRAP_SLOT && menu.magmatic()) {
            ItemStack required = menu.crystalEssence(), present = hoveredSlot.getItem();
            boolean wrong = !present.isEmpty() && (required.isEmpty() || !present.is(required.getItem()));
            if (!present.isEmpty() && !wrong) return List.of();
            List<Component> lines = new ArrayList<>();
            lines.add(required.isEmpty() ? text("essence_needs_fluid") : text("essence_required", required.getHoverName()));
            if (wrong) lines.add(text("essence_wrong").copy().withStyle(ChatFormatting.RED));
            return lines;
        }
        if (over(a, SORT)) return List.of(text(menu.value(12) == 1 ? "sort_on" : "sort_off"));
        if (over(a, DUMP)) return List.of(text("dump"));
        if (over(a, AXIS)) return materialLines();
        if (overFuel(mx, my)) {
            List<Component> lines = new ArrayList<>();
            var fuel = fuel();
            double unit = fuel == null || fuel.fluid().isEmpty() ? HellForgeBlockEntity.FUEL_PER_MB : fuel.perMb();
            lines.add(text("fuel_amount", Math.round(menu.getStoredFuel() / unit), Math.round(menu.getFuelCapacity() / unit)));
            lines.add(text(menu.magmatic() ? "reserve" : "fill_limit", Math.round(menu.fillLimit() * 100)).copy().withStyle(ChatFormatting.GOLD));
            if (menu.redstoneLevel() >= 0) lines.add(text("fill_redstone", menu.redstoneLevel(), Math.round(menu.effectiveFillLimit() * 100)).copy().withStyle(ChatFormatting.RED));
            return lines;
        }
        int channels = menu.channels();
        for (int lane = 0; lane < channels; lane++) {
            Need need = need(lane);
            if (need == null || Math.abs(mx - middle(lane, channels)) > 10) continue;
            HeatScale scale = new HeatScale(Math.round(high));
            if (my < boxTop(scale, need) - 2 || my > y(scale, need.least) + 2) continue;
            List<Component> lines = new ArrayList<>();
            lines.add(need.name);
            lines.add((need.most > 0 ? text("range", degrees(need.least), degrees(need.most)) : text("least", degrees(need.least), need.gives)).copy().withStyle(ChatFormatting.GRAY));
            lines.add(text("status." + menu.status(lane)).copy().withStyle(menu.status(lane) == 2 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            return lines;
        }
        return List.of();
    }
    /** Every material the forge knows, with its range and whether this forge, as it is now, can work it. */
    private List<Component> materialLines() {
        List<Component> lines = new ArrayList<>();
        lines.add(text("materials").copy().withStyle(ChatFormatting.GOLD));
        int tier = menu.value(19) & 15;
        double low = menu.value(8), most = menu.value(9);
        for (var entry : ForgeThermalData.materialTable(minecraft.level)) {
            var m = entry.material();
            boolean ok = m.minCoreTier() <= tier && m.min() <= most && m.max() >= low;
            lines.add(Component.literal(ok ? "\u2714 " : "\u2718 ").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED)
                    .append(entry.items().getFirst().getHoverName().copy().withStyle(ChatFormatting.WHITE))
                    .append(Component.literal("  " + ForgeClientConfig.temperature(m.min()) + " - " + ForgeClientConfig.temperature(m.max())).withStyle(ChatFormatting.GRAY)));
        }
        lines.add(text("change_unit").copy().withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
    @Override protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        var recipe = ForgeThermalData.recipe(minecraft.level, stack);
        if (recipe.isPresent()) {
            var material = ForgeThermalData.material(minecraft.level, stack, recipe.get().id());
            lines.add(text("range", ForgeClientConfig.temperature(material.min()), ForgeClientConfig.temperature(material.max())));
        }
        var fuel = ForgeThermalData.fuel(minecraft.level, stack);
        if (fuel != null) lines.add(text("range", ForgeClientConfig.temperature(fuel.min()), ForgeClientConfig.temperature(fuel.max())));
        return lines;
    }

    // ---- input

    private boolean overFuel(double x, double y) {
        return !vaultPage && x >= FUEL_X - 10 && x < FUEL_X + 20 && y >= y(new HeatScale(Math.round(high)), most(fuel())) - 3 && y < FOOT + 2;
    }
    /** The cap goes to the heat under the cursor: as much fuel as aims at that. */
    private void setCap(double y) {
        var fuel = fuel();
        double heat = new HeatScale(Math.round(high)).heat((FOOT - y) / (FOOT - TOP)), span = most(fuel) - least(fuel);
        action(HellForgeMenu.FILL_LIMIT + (int) Math.round(1000 * (span <= 0 ? 1 : Math.clamp((heat - least(fuel)) / span, 0, 1))));
    }
    private void turnTo(boolean vaults) {
        if (vaultPage == vaults) return;
        vaultPage = vaults;
        menu.showForge(!vaults);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, .85F, .7F));
    }
    private void choose(int port) {
        chosen = port;
        int row = ports().indexOf(port);
        if (row < first) first = row;
        if (row >= first + ROWS) first = row - ROWS + 1;
    }
    /** Goes past the opening or the closing; false when there is none to go past. */
    private boolean skip() {
        if (resting()) return false;
        if (closing >= 0) leave();
        else time = ForgeOpening.RISEN;
        return true;
    }
    private static boolean in(int[] r, double x, double y) { return x >= r[0] && y >= r[1] && x < r[0] + r[2] && y < r[1] + r[3]; }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (skip()) return true;
        double cx = canvasX(x), cy = canvasY(y);
        return click(cx, cy, button) || super.mouseClicked(x, y, button);
    }
    private boolean click(double x, double y, int button) {
        if (inStage(x, y) && menu.getCarried().isEmpty()) {
            int port = button == 0 ? portAt(x, y) : -1;
            if (port >= 0) {
                turnTo(true);
                choose(port);
            } else turning = true;
            return true;
        }
        if (button != 0) return false;
        int ribbon = ribbonAt(x, y);
        if (in(cross(), x, y)) onClose();
        else if (ribbon >= 0) turnTo(ribbon == 1);
        else if (vaultPage) {
            Press press = pressAt(x, y);
            if (press == null) return false;
            chosen = press.port;
            if (press.action > 0) action(press.action);
        } else if (in(SORT, x, y)) action(1);
        else if (in(DUMP, x, y)) action(0);
        else if (in(AXIS, x, y)) ForgeClientConfig.cycle();
        else if (overFuel(x, y)) {
            settingCap = true;
            setCap(y);
        } else return false;
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        settingCap = turning = false;
        return !resting() || super.mouseReleased(x, y, button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!resting()) return true;
        float px = (float) (dx / fit), py = (float) (dy / fit);
        if (settingCap) setCap(canvasY(y));
        else if (turning && button == 0) {
            rotation += px * 2;
            pitch = Math.clamp(pitch + py * 1.5F, -89, 89);
        } else if (turning && button == 1) {
            panX = Math.clamp(panX + px, -70, 70);
            panY = Math.clamp(panY + py, -70, 70);
        } else return super.mouseDragged(x, y, button, dx, dy);
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) {
        if (!resting()) return true;
        double cx = canvasX(x), cy = canvasY(y);
        if (inStage(cx, cy)) zoom = Math.clamp(zoom + (float) sy * .1F, .5F, 2.5F);
        else if (vaultPage && cx >= X && cx < X + W && cy >= Y && cy < Y + H) first -= (int) Math.signum(sy);
        else return super.mouseScrolled(x, y, sx, sy);
        return true;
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
    @Override protected boolean hasClickedOutside(double x, double y, int guiLeft, int guiTop, int button) {
        x = canvasX(x);
        y = canvasY(y);
        return !in(new int[]{X, Y, W, H}, x, y) && !in(new int[]{SIDE_X, BAG_Y, SIDE_W, BAG_H}, x, y) && !inPlace(x, y);
    }
}
