package dev.zsskayr.merlins_inferno.client.grimmorium;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.CreaturePieces;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Pen;
import dev.zsskayr.merlins_inferno.client.inspection.InspectionRig;
import dev.zsskayr.merlins_inferno.entity.CinderEntity;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;

/**
 * The middle of the bestiary: the creature itself, standing over the darkened world with no frame round it, its name on a slip of paper above and a pencilled man beside it for scale, who grows or shrinks as the
 * creatures change. It is a copy made for the book alone, never added to the world, whose clock the book turns by hand so
 * its idle plays. Drag turns it and lets it spin on a little, the wheel brings it closer, a double click eases it back.
 * A creature not yet seen is only its shape, hatched in pencil; one that will not draw is shown by its egg. Under it, the
 * arrows either side of where it stands in the chapter, and a dot for every creature.
 */
final class BestiaryStage {
    private static final Logger LOG = LogUtils.getLogger();
    /** Creatures that failed to draw once: from then on they are shown by their egg. */
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();
    private static final float YAW = -28, PITCH = 8;
    /** A creature comes onto the stage over this long; the slip with its name a little quicker. */
    private static final float ENTER_MS = 380, SLIP_MS = 300;
    private static final int LINE = 0xffb4a794, LIT = 0xfff3e6c8;
    /** At most this many dots; past it they show the creatures round this one. */
    private static final int DOTS = 21;

    private Entry entry;
    private LivingEntity creature;
    private float yaw = YAW, pitch = PITCH, zoom = 1, zoomShown = 1, spin;
    private boolean homing;
    private long changed, lastFrame, lastTurn;
    /** The man's measure as drawn, easing towards the creature's; and the lit dot's place, easing to its own. */
    private float manPerBlock = -1, dotShown = -1;
    /** Where the arrows and dots were last drawn, in the window's measure, to be clicked. */
    private float[] leftArrow = new float[4], rightArrow = new float[4];
    private float dotX0, dotY, dotStep;
    private int dotFirst, dotCount;

    private static String t(String key, Object... args) { return I18n.get("gui.merlins_inferno.grimmorium." + key, args); }

    /** Shows this entry's creature, made afresh when the entry changes; null leaves the stage to the man alone. */
    void show(Entry e) {
        if (e == entry) return;
        entry = e;
        creature = null;
        // Each creature is first met at its own size and turn; the man eases there from the size he was drawn at.
        if (manPerBlock > 0) manPerBlock *= zoomShown;
        zoom = zoomShown = 1;
        yaw = YAW;
        pitch = PITCH;
        homing = false;
        spin = 0;
        coiledAt = Float.NaN;
        changed = Util.getMillis();
        EntityType<? extends LivingEntity> type = e == null ? null : CreaturePieces.creature(e);
        var level = Minecraft.getInstance().level;
        if (type == null || level == null || BROKEN.contains(type)) return;
        try {
            creature = type.create(level);
            var player = Minecraft.getInstance().player;
            if (creature != null && player != null) creature.setPos(player.getX(), player.getY(), player.getZ());
            if (creature != null) still();
        } catch (RuntimeException ex) {
            LOG.warn("Grimmorium: {} could not be made for the bestiary: {}", type, ex.toString());
            BROKEN.add(type);
            creature = null;
        }
    }

    /** Eases the creature back to how it first stood. */
    void reset() {
        homing = true;
        spin = 0;
    }

    /** The book's own clock for the creature, so its idle plays. */
    void tick() {
        if (creature == null) return;
        creature.tickCount++;
        still();
        if (creature instanceof CinderEntity cinder) cinder.restInBook();
    }

    /**
     * Standing still on the ground: where it was is where it is, so nothing that reads its speed from its movement (the
     * Dullahan's walk, Mikha'el's gait) thinks it runs or flies.
     */
    private void still() {
        creature.setOnGround(true);
        creature.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        creature.setOldPosAndRot();
        creature.xOld = creature.getX();
        creature.yOld = creature.getY();
        creature.zOld = creature.getZ();
    }

    void turn(double dx, double dy) {
        homing = false;
        yaw += (float) dx * 0.9F;
        pitch = Math.clamp(pitch + (float) dy * 0.5F, -20, 45);
        spin = (float) dx * 0.9F;
        lastTurn = Util.getMillis();
    }

    void zoom(double by) {
        homing = false;
        zoom = Math.clamp(zoom * (by > 0 ? 1.12F : 1 / 1.12F), 0.6F, 2.8F);
    }

    /** The class the creature is written under, from the mod's tags, undead last but one. */
    static String classOf(EntityType<?> type) {
        if (type == null) return "";
        if (type.is(ModTags.EntityTypes.DEMON)) return "demon";
        if (type.is(ModTags.EntityTypes.CELESTIALS)) return "celestial";
        if (type.is(ModTags.EntityTypes.HUMANS)) return "human";
        if (type.is(EntityTypeTags.UNDEAD)) return "undead";
        if (type.is(ModTags.EntityTypes.SUPERNATURAL)) return "supernatural";
        if (type.is(ModTags.EntityTypes.MAGICAL_MOBS)) return "magical";
        return "";
    }

    /** -1 over the left arrow, 1 over the right, 0 elsewhere, as they were last drawn. */
    int arrowAt(double mx, double my) {
        if (inside(leftArrow, mx, my)) return -1;
        if (inside(rightArrow, mx, my)) return 1;
        return 0;
    }

    /** The creature whose dot is under the pointer, by its place in the chapter, or -1. */
    int dotAt(double mx, double my) {
        if (dotCount == 0 || Math.abs(my - dotY) > dotStep * .6F) return -1;
        int i = Math.round((float) ((mx - dotX0) / dotStep));
        return i >= 0 && i < dotCount && Math.abs(mx - (dotX0 + i * dotStep)) <= dotStep / 2 ? dotFirst + i : -1;
    }

    private static boolean inside(float[] r, double x, double y) {
        return r[2] > r[0] && x >= r[0] && x < r[2] && y >= r[1] && y < r[3];
    }

    /**
     * The stage between {@code left} and {@code right}, {@code top} to {@code bottom}, in the window's measure, at
     * {@code scale} of the book's, showing {@code all}'s creature at {@code shown}, or none. {@code alpha} fades it in.
     * In a {@code narrow} window the slip with its name is left out, as the page beside it says the same.
     */
    void draw(GuiGraphics g, Font font, float left, float right, float top, float bottom, float scale,
              List<Entry> all, double mx, double my, float alpha, boolean narrow) {
        long now = Util.getMillis();
        float dt = Math.min(100, now - lastFrame);
        lastFrame = now;
        float weight = PaperMotion.weight();
        ease(dt, weight);
        float cx = (left + right) / 2;
        float enter = weight == 0 ? 1 : PaperMotion.out(PaperMotion.unit((now - changed) / (ENTER_MS * weight)));
        float slipIn = weight == 0 ? 1 : PaperMotion.out(PaperMotion.unit((now - changed) / (SLIP_MS * weight)));
        boolean known = entry != null && Known.level(entry) > Known.UNKNOWN;
        EntityType<? extends LivingEntity> type = entry == null ? null : CreaturePieces.creature(entry);

        // The ground, the man for scale and the creature.
        float stageTop = top + ((narrow ? 0 : PaperPiece.BANNER.height * .62F) + 14) * scale, ground = bottom - 46 * scale;
        float height = ground - stageTop;
        InspectionRig rig = creature == null ? null : rigOf(creature);
        double tall = rig == null ? 2 : Math.max(rig.height(), 0.5), wide = rig == null ? 1 : seen(creature, rig);
        // The Cinder's rest pose is stretched out; in the book it lies coiled.
        if (creature instanceof CinderEntity) {
            tall = 2;
            wide = 2 * CinderEntity.COIL_RADIUS + 1;
        }
        float perBlock = (float) Math.min(height * .86 / Math.max(tall, 2.0), (right - left) * .76 / wide);
        manPerBlock = manPerBlock < 0 || weight == 0 ? perBlock : Mth.lerp(1 - (float) Math.exp(-dt / 110), manPerBlock, perBlock);
        float drawn = perBlock * zoomShown * (.86F + .14F * enter);
        // Beside the man, and turned about its middle rather than its feet; the Cinder's coil is centred as it is drawn.
        float off = rig == null || creature instanceof CinderEntity ? 0
                : (float) ((rig.front() - rig.back()) / 2) * Mth.sin((180 + yaw) * Mth.DEG_TO_RAD);
        float at = left + (right - left) * .57F - off * drawn;
        man(g, entry == null ? cx : left + (right - left) * .1F, ground, manPerBlock * zoomShown, alpha);
        float lift = (1 - enter) * 8 * scale;
        if (entry == null) {
            PaperArt a = at(g, font, cx, ground + 10 * scale, scale, mx, my, alpha);
            a.centered(t("bestiary.choose"), 0, 0, 10, LINE, true, 200);
            g.pose().popPose();
        } else if (creature != null && !BROKEN.contains(type)) {
            if (known) render(g, at, ground - lift, drawn, rig, dt);
            else Silhouette.draw(g, 0, 0, g.guiWidth(), g.guiHeight(), alpha * enter, () -> render(g, at, ground - lift, drawn, rig, dt));
        } else if (type != null) {
            SpawnEggItem egg = SpawnEggItem.byId(type);
            if (egg != null) {
                Runnable draw = () -> {
                    g.pose().pushPose();
                    g.pose().translate(cx - 24 * scale, ground - lift - 56 * scale, 0);
                    g.pose().scale(3 * scale, 3 * scale, 1);
                    g.renderItem(new ItemStack(egg), 0, 0);
                    g.flush();
                    g.pose().popPose();
                };
                if (known) draw.run();
                else Silhouette.draw(g, 0, 0, g.guiWidth(), g.guiHeight(), alpha * enter, draw);
            }
        }

        // A creature drawn close reaches far out of the screen: with its depth forgotten, all that follows lies over it.
        g.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        if (!narrow) slip(g, font, cx, top - (1 - slipIn) * 10 * scale, scale, known, type, alpha * slipIn);
        footer(g, font, cx, bottom, scale, all, mx, my, alpha, dt, weight);
    }

    /**
     * How wide a creature is at the turn it is first shown in, in blocks. The mounts are measured off their models, whose
     * tails and spread legs their rigs leave out; the rest are the box their rig makes.
     */
    private static double seen(LivingEntity creature, InspectionRig rig) {
        if (creature.getType() == ModEntityTypes.KRANDAL.get()) return 7.9 * creature.getScale();
        if (creature.getType() == ModEntityTypes.HYDE.get()) return 2.9 * creature.getScale();
        if (creature.getType() == ModEntityTypes.COURSER.get()) return 3.6 * creature.getScale();
        if (creature instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern)
            return (wyvern.kind() == dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.BOREAL ? 13 : wyvern.kind() == dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.VERDANT ? 9.2 : 8.2) * creature.getScale();
        float turn = YAW * Mth.DEG_TO_RAD;
        return (rig.front() + rig.back()) * Math.abs(Mth.sin(turn)) + 2 * rig.side() * Mth.cos(turn);
    }

    /** Spin left over from a drag, the wheel's zoom and a double click's way home, eased by the frame. */
    private void ease(float dt, float weight) {
        if (weight == 0) {
            zoomShown = zoom;
            if (homing) {
                yaw = YAW;
                pitch = PITCH;
                zoom = zoomShown = 1;
                homing = false;
            }
            return;
        }
        float k = 1 - (float) Math.exp(-dt / 90);
        zoomShown = Mth.lerp(k, zoomShown, zoom);
        if (Util.getMillis() - lastTurn > 60 && Math.abs(spin) > .01F) {
            yaw += spin * dt / 16;
            spin *= (float) Math.exp(-dt / 240);
        }
        if (homing) {
            float to = YAW + 360 * Math.round((yaw - YAW) / 360);
            yaw = Mth.lerp(k, yaw, to);
            pitch = Mth.lerp(k, pitch, PITCH);
            zoom = Mth.lerp(k, zoom, 1);
            if (Math.abs(yaw - to) < .2F && Math.abs(pitch - PITCH) < .2F && Math.abs(zoom - 1) < .005F) {
                yaw = YAW;
                pitch = PITCH;
                zoom = 1;
                homing = false;
            }
        }
    }

    /** The slip with the name, a banner of the sheet's paper cut small. */
    private void slip(GuiGraphics g, Font font, float cx, float top, float scale, boolean known, EntityType<?> type, float opacity) {
        if (opacity <= .01F) return;
        g.pose().pushPose();
        float slip = scale * .62F;
        g.pose().translate(cx - PaperPiece.BANNER.width * slip / 2, top, 0);
        g.pose().scale(slip, slip, 1);
        PaperArt a = new PaperArt(g, font, 0, 0, opacity);
        PaperPiece.BANNER.draw(g, 0, 0, 0, opacity);
        int mid = PaperPiece.BANNER.width / 2;
        if (entry == null) {
            a.centered(t("chapter.bestiary"), mid, 20, 20, INK, false, 240);
            a.centered(t("bestiary.roster.hint"), mid, 46, 12, MUTED, true, 240);
        } else {
            String name = known ? I18n.get(entry.titleKey()) : "? ? ?";
            a.centered(name, mid, 20, 20, known ? INK : Pen.PENCIL, false, 240);
            String kind = t("bestiary.kind." + entry.category());
            String cls = classOf(type);
            String sub = !known ? t("bestiary.unseen") : cls.isEmpty() ? kind : t("bestiary.class." + cls) + " \u00b7 " + kind;
            a.centered(sub, mid, 46, 12, MUTED, true, 240);
        }
        g.pose().popPose();
    }

    /** "‹ 3 of 17 ›" close together under the creature, and under that a dot for each, the lit one sliding to its place. */
    private void footer(GuiGraphics g, Font font, float cx, float bottom, float scale, List<Entry> all, double mx, double my,
                        float alpha, float dt, float weight) {
        dotCount = 0;
        leftArrow = new float[4];
        rightArrow = new float[4];
        if (all.isEmpty() || alpha <= .01F) return;
        int at = entry == null ? -1 : all.indexOf(entry);
        float y = bottom - 30 * scale;
        PaperArt a = at(g, font, cx, y, scale, mx, my, alpha);
        String count = at < 0 ? t("bestiary.count", all.size()) : t("bestiary.of", at + 1, all.size());
        int half = a.width(count, 10, true) / 2 + 12;
        a.centered(count, 0, 0, 10, LINE, true, 120);
        leftArrow = new float[] {cx - (half + 12) * scale, y - 6 * scale, cx - (half - 4) * scale, y + 14 * scale};
        rightArrow = new float[] {cx + (half - 4) * scale, y - 6 * scale, cx + (half + 12) * scale, y + 14 * scale};
        boolean overLeft = inside(leftArrow, mx, my), overRight = inside(rightArrow, mx, my);
        a.text("\u2039", -half - (overLeft ? 1 : 0), -4, 16, overLeft ? LIT : LINE, false, 20);
        a.right("\u203a", half + (overRight ? 1 : 0), -4, 16, overRight ? LIT : LINE, false, 20);
        g.pose().popPose();

        // The dots: every creature, or a window of them round this one.
        int n = all.size(), shown = Math.min(n, DOTS);
        int first = n <= DOTS ? 0 : Mth.clamp((at < 0 ? 0 : at) - DOTS / 2, 0, n - DOTS);
        float step = 8 * scale, x0 = cx - (shown - 1) * step / 2, dy = y + 17 * scale;
        dotFirst = first;
        dotCount = shown;
        dotX0 = x0;
        dotY = dy;
        dotStep = step;
        float goal = at < 0 ? -1 : at - first;
        dotShown = dotShown < -.5F || goal < 0 || weight == 0 ? goal : Mth.lerp(1 - (float) Math.exp(-dt / 70), dotShown, goal);
        int hover = dotAt(mx, my);
        for (int i = 0; i < shown; i++) {
            float x = x0 + i * step;
            boolean edge = n > DOTS && (i == 0 && first > 0 || i == shown - 1 && first + shown < n);
            float r = (edge ? .9F : 1.4F) * scale;
            boolean seen = Known.level(all.get(first + i)) > Known.UNKNOWN;
            int ink = first + i == hover ? LIT : seen ? 0xffb4a794 : 0xff6f655a;
            dot(g, x, dy, r, alpha, ink);
        }
        if (dotShown >= 0) dot(g, x0 + dotShown * step, dy, 2.2F * scale, alpha, 0xffd0443c);
    }

    private static void dot(GuiGraphics g, float x, float y, float r, float alpha, int ink) {
        int color = Math.round(alpha * (ink >>> 24)) << 24 | ink & 0xffffff;
        int ri = Math.max(1, Math.round(r));
        for (int k = -ri; k <= ri; k++) {
            int w = Math.round((float) Math.sqrt(Math.max(0, r * r - k * k)));
            g.fill(Math.round(x) - w, Math.round(y) + k, Math.round(x) + w + 1, Math.round(y) + k + 1, color);
        }
    }

    /** A {@link PaperArt} at (x, y) at the book's scale; pop the pose when done. */
    private static PaperArt at(GuiGraphics g, Font font, float x, float y, float scale, double mx, double my, float alpha) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        return new PaperArt(g, font, (mx - x) / scale, (my - y) / scale, alpha);
    }

    /** The heading the Cinder's coil was laid for; NaN until it is. */
    private float coiledAt = Float.NaN;

    private static InspectionRig rigOf(LivingEntity creature) {
        try {
            return InspectionRig.of(creature);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void render(GuiGraphics g, float cx, float ground, float perBlock, InspectionRig rig, float dt) {
        EntityType<?> type = creature.getType();
        float body = 180 + yaw;
        // The Cinder's body follows the path its head took; the book lays it coiled once, and turns the whole coil
        // about its middle rather than about the head, so it keeps its own heading and the turn goes to the pose.
        CinderEntity cinder = creature instanceof CinderEntity c ? c : null;
        if (cinder != null && Float.isNaN(coiledAt)) {
            cinder.layCoiled(body);
            coiledAt = body;
        }
        float spin = cinder == null ? 0 : body - coiledAt;
        if (cinder != null) body = coiledAt;
        creature.yBodyRot = creature.yBodyRotO = body;
        creature.setYRot(body);
        creature.yRotO = body;
        creature.yHeadRot = creature.yHeadRotO = body;
        creature.setXRot(0);
        creature.xRotO = 0;
        double tall = rig == null ? creature.getBbHeight() : rig.height();
        Quaternionf tilt = new Quaternionf().rotateX(pitch * (float) Math.PI / 180);
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
        var stack = g.pose();
        var mine = stack.last();
        try {
            if (cinder == null) InventoryScreen.renderEntityInInventory(g, cx, ground - (float) (tall / 2 * perBlock), perBlock,
                    new Vector3f(0, (float) (tall / 2), 0), pose, tilt, creature);
            else centred(g, cx, ground - (float) (tall / 2 * perBlock), perBlock, new Vector3f(0, (float) (tall / 2), 0),
                    pose.rotateY(-spin * Mth.DEG_TO_RAD), tilt, creature, -cinder.coilX(), -cinder.coilZ());
        } catch (RuntimeException ex) {
            LOG.warn("Grimmorium: {} would not draw in the bestiary, shown by its egg from now on: {}", type, ex.toString());
            BROKEN.add(type);
            while (stack.last() != mine && !stack.clear()) stack.popPose();
            com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
        } finally {
            g.flush();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    /**
     * InventoryScreen.renderEntityInInventory, with the creature moved by (dx, dz) after the turn: what turns about the
     * stage's spot is that point of the creature, not its feet.
     */
    private static void centred(GuiGraphics g, float x, float y, float scale, Vector3f translate, Quaternionf pose,
                                Quaternionf camera, LivingEntity entity, double dx, double dz) {
        g.pose().pushPose();
        g.pose().translate(x, y, 50);
        g.pose().scale(scale, scale, -scale);
        g.pose().translate(translate.x, translate.y, translate.z);
        g.pose().mulPose(pose);
        com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.overrideCameraOrientation(camera.conjugate(new Quaternionf()).rotateY((float) Math.PI));
        dispatcher.setRenderShadow(false);
        try {
            RenderSystem.runAsFancy(() -> dispatcher.render(entity, dx, 0, dz, 0, 1, g.pose(), g.bufferSource(), 0xf000f0));
            g.flush();
        } finally {
            dispatcher.setRenderShadow(true);
            g.pose().popPose();
            com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
        }
    }

    /** The man's boxes, in sixteenths of a block from his feet: head, body, arms and legs. */
    private static final float[][] MAN = {{-4, 32, 8, 8}, {-4, 24, 8, 12}, {-8, 24, 4, 12}, {4, 24, 4, 12}, {-4, 12, 4, 12}, {0, 12, 4, 12}};

    /**
     * A grown man drawn in pencil, as tall as one is beside it: hatched and edged as a creature not yet seen is, a little
     * fainter, with the lines between his head, body, arms and legs drawn over.
     */
    private static void man(GuiGraphics g, float x, float ground, float perBlock, float alpha) {
        float u = perBlock / 16;
        Silhouette.draw(g, 0, 0, g.guiWidth(), g.guiHeight(), .8F * alpha, () -> {
            for (float[] b : MAN)
                g.fill(Math.round(x + b[0] * u), Math.round(ground - b[1] * u), Math.round(x + (b[0] + b[2]) * u),
                        Math.round(ground - (b[1] - b[3]) * u), 0xffffffff);
        });
        int line = Math.round(0x58 * alpha) << 24 | 0xd8ccb4;
        for (float[] b : MAN) box(g, x + b[0] * u, ground - b[1] * u, b[2] * u, b[3] * u, line, 0);
    }

    private static void box(GuiGraphics g, float x, float y, float w, float h, int color, int wash) {
        int x0 = Math.round(x), y0 = Math.round(y), x1 = Math.round(x + w), y1 = Math.round(y + h);
        g.fill(x0, y0, x1, y0 + 1, color);
        g.fill(x0, y1 - 1, x1, y1, color);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, color);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, color);
        if (wash != 0) g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, wash);
    }
}
