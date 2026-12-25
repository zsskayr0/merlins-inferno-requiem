package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Where burning Hydes ran: the {@link HydeScorch mark} of their paws, small flames that stand in it, and the blood that fell beside.
 * One for all of them, kept among the particles, and nothing but a sight: it lights nothing, hurts nobody and changes no block.
 */
final class HydeTrail extends Particle implements HydeScorch.Ground {
    /** What lies on the ground: the mark hot, ember and ash, four frames of the first two, and the splashes beside the ash. */
    private static final ResourceLocation SHEET = CoatPaint.at("textures/entity/hyde/charge/ground.png");
    private static final float WIDE = 1536, HIGH = 1152, PIECE = 8, SPLASH = 16, SPLASHES_U = 384, SPLASHES_V = 768;
    private static final int FRAMES = 4, MOST_SPLASHES = 420, MOST_FLAMES = 900;
    /** Ticks for which a flame and a splash are there, more or less. */
    private static final double FLAME = 140, SPLASH_LASTS = 300;
    private static final ParticleRenderType GROUND = new ParticleRenderType() {
        @Override public BufferBuilder begin(Tesselator tesselator, TextureManager textures) {
            RenderSystem.depthMask(false);
            RenderSystem.setShaderTexture(0, SHEET);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }
        @Override public String toString() { return "MERLINS_INFERNO_HYDE_TRAIL"; }
    };

    private record Piece(int piece, double x, double y, double z, float much, int light) {}
    private record Splash(Vec3 at, Vec3 way, double size, int shape, double t, double life, int light) {}
    private record Flame(Vec3 at, double high, double size, float k, double t, double life) {}

    private static HydeTrail now;
    final HydeScorch scorch = new HydeScorch();
    private final List<List<Piece>> pieces = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    private final List<Splash> splashes = new ArrayList<>();
    private final List<Flame> flames = new ArrayList<>();
    private int ticked;
    private int idle;
    private VertexConsumer buffer;
    private Vec3 eye;

    private HydeTrail(ClientLevel level) {
        super(level, 0, 0, 0);
        hasPhysics = false;
        ticked = clock();
    }
    /** Runs on with the world as it is seen, whatever the server says of the time. */
    private static int clock() { return Minecraft.getInstance().levelRenderer.getTicks(); }

    /** The one of this world: a new one if there is none, or if the game has let go of it. */
    static HydeTrail of(ClientLevel level) {
        if (now == null || now.level != level || !now.isAlive() || Math.abs(clock() - now.ticked) > 5) {
            if (now != null) now.remove();
            now = new HydeTrail(level);
            Minecraft.getInstance().particleEngine.add(now);
            Minecraft.getInstance().particleEngine.add(now.new Flames());
        }
        return now;
    }
    static void forget() { now = null; }

    // ---- the ground

    /** The top of the ground right there, no higher than a step over {@code near} and at most a block or two under it, or not a number. */
    static double top(ClientLevel level, double x, double near, double z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(near + .5), Mth.floor(z));
        for (int i = 0; i < 3; i++, at.move(0, -1, 0)) {
            BlockState state = level.getBlockState(at);
            if (!state.getFluidState().isEmpty()) return Double.NaN;
            if (state.isAir()) continue;
            double top = -1;
            if (state.is(Blocks.SNOW)) top = state.getValue(SnowLayerBlock.LAYERS) / 8.0;
            else if (state.isCollisionShapeFullBlock(level, at)) top = 1;
            else {
                double fx = x - at.getX(), fz = z - at.getZ();
                for (AABB box : state.getCollisionShape(level, at).toAabbs()) if (fx >= box.minX && fx <= box.maxX && fz >= box.minZ && fz <= box.maxZ) top = Math.max(top, box.maxY);
            }
            if (top < 0) continue;
            return at.getY() + top > near + .75 ? Double.NaN : at.getY() + top;
        }
        return Double.NaN;
    }
    @Override public double top(double x, double near, double z) { return top(level, x, near, z); }
    @Override public int light(double x, double y, double z) { return LevelRenderer.getLightColor(level, BlockPos.containing(x, y, z)); }

    // ---- what is told to it

    double time(float partial) { return age + partial; }
    /** A small fire of the game's own, that stands in the crack and sinks into it as it dies. */
    void flame(Vec3 at, double high, double size) {
        double top = top(at.x, at.y, at.z);
        if (!(at.y - top <= 1) || flames.size() >= MOST_FLAMES) return;
        flames.add(new Flame(new Vec3(at.x, top, at.z), high, size, random.nextFloat(), age, FLAME * (.7 + .5 * random.nextDouble())));
    }
    /** Blood that came down there, drawn out along the way it flew. */
    void splash(Vec3 at, Vec3 way, double size) {
        if (splashes.size() >= MOST_SPLASHES || way.horizontalDistanceSqr() < 1e-8) return;
        splashes.add(new Splash(at, new Vec3(way.x, 0, way.z).normalize(), size, random.nextInt(4), age, SPLASH_LASTS * (.7 + .4 * random.nextDouble()), light(at.x, at.y + .3, at.z)));
    }

    private void put(int stage, int piece, double x, double y, double z, float much, int light) {
        pieces.get(stage).add(new Piece(piece, x, y, z, much, stage == HydeScorch.ASH ? light : LightTexture.FULL_BRIGHT));
    }
    @Override public void tick() {
        age++;
        ticked = clock();
        splashes.removeIf(s -> age - s.t > s.life);
        flames.removeIf(f -> age - f.t > f.life);
        Vec3 from = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (var stage : pieces) stage.clear();
        scorch.pieces(age, this, from.x, from.z, HydeCharge.FAR, this::put);
        idle = scorch.isEmpty() && splashes.isEmpty() && flames.isEmpty() ? idle + 1 : 0;
        if (idle > 40) remove();
    }

    // ---- as it is drawn

    @Override public ParticleRenderType getRenderType() { return GROUND; }
    @Override public AABB getRenderBoundingBox(float partial) { return AABB.INFINITE; }
    @Override public void render(VertexConsumer buffer, Camera camera, float partial) {
        this.buffer = buffer;
        eye = camera.getPosition();
        double time = time(partial);
        int frame = (int) (time * .35) % FRAMES;
        scorch.fresh(time, this, this::put);
        for (int stage = HydeScorch.ASH; stage >= HydeScorch.HOT; stage--) for (Piece p : pieces.get(stage)) {
            float u = (p.piece % HydeScorch.GRID + (stage == HydeScorch.ASH ? 0 : frame * HydeScorch.GRID)) * PIECE, v = (p.piece / HydeScorch.GRID + stage * HydeScorch.GRID) * PIECE;
            // against the clock as it is seen from above, or shader packs take it for its back
            for (int i = 0; i < 4; i++) {
                int a = i / 2, b = i == 1 || i == 2 ? 1 : 0;
                corner(p.x + a * .5, p.y + .012, p.z + b * .5, (u + Mth.lerp(a, .03F, PIECE - .03F)) / WIDE, (v + Mth.lerp(b, .03F, PIECE - .03F)) / HIGH, p.much, p.light);
            }
        }
        for (Splash s : splashes) {
            if (s.at.distanceToSqr(eye) > HydeCharge.FAR * HydeCharge.FAR) continue;
            float much = 1 - (float) HydeCloud.smooth(((time - s.t) / s.life - .7) / .3), u = SPLASHES_U + s.shape * SPLASH;
            for (int i = 0; i < 4; i++) {
                int a = i / 2, b = i == 1 || i == 2 ? 1 : 0;
                double x = (a * 2 - 1) * s.size, z = (b * 2 - 1) * 1.5 * s.size;
                corner(s.at.x + s.way.z * x + s.way.x * z, s.at.y + .016, s.at.z - s.way.x * x + s.way.z * z, (u + a * SPLASH) / WIDE, (SPLASHES_V + b * SPLASH) / HIGH, much, s.light);
            }
        }
    }
    /** A little nearer the eye than it is, so that the ground does not come through from afar. */
    private void corner(double x, double y, double z, float u, float v, float much, int light) {
        buffer.addVertex((float) ((x - eye.x) * .996), (float) ((y - eye.y) * .996), (float) ((z - eye.z) * .996)).setUv(u, v).setColor(1, 1, 1, much).setLight(light);
    }

    /** The flames in it, which are drawn with the game's blocks. */
    private final class Flames extends Particle {
        private final TextureAtlasSprite[] fire = new TextureAtlasSprite[2];
        private Flames() {
            super(HydeTrail.this.level, 0, 0, 0);
            hasPhysics = false;
            TextureAtlas atlas = (TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS);
            for (int i = 0; i < 2; i++) fire[i] = atlas.getSprite(ResourceLocation.withDefaultNamespace("block/fire_" + i));
        }
        @Override public void tick() { if (!HydeTrail.this.isAlive()) remove(); }
        @Override public ParticleRenderType getRenderType() { return ParticleRenderType.TERRAIN_SHEET; }
        @Override public AABB getRenderBoundingBox(float partial) { return AABB.INFINITE; }
        @Override public void render(VertexConsumer buffer, Camera camera, float partial) {
            Vec3 eye = camera.getPosition();
            for (Flame f : flames) {
                if (f.at.distanceToSqr(eye) > HydeCharge.FAR * HydeCharge.FAR) continue;
                double h = height((time(partial) - f.t) / f.life) * f.high;
                if (h <= .04) continue;
                // the tips of it last: less of its picture is shown as it goes down
                TextureAtlasSprite sprite = fire[f.k < .5F ? 0 : 1];
                float shown = (float) Math.min(1, h);
                double wide = (.34 + .16 * f.k) * f.size, up = h * (.7 + .5 * f.k) * f.size, turn = f.k * 3, x = f.at.x - eye.x, y = f.at.y + .02 - eye.y, z = f.at.z - eye.z;
                for (int q = 0; q < 2; q++) {
                    double dx = Math.cos(turn + q * Math.PI / 2) * wide, dz = Math.sin(turn + q * Math.PI / 2) * wide;
                    boolean away = dx * z - dz * x > 0;
                    for (int i = 0; i < 4; i++) {
                        int n = away ? 3 - i : i, a = n == 1 || n == 2 ? 1 : -1;
                        buffer.addVertex((float) (x + dx * a), (float) (y + (n > 1 ? up : 0)), (float) (z + dz * a)).setUv(sprite.getU(a > 0 ? 1 : 0), sprite.getV(n > 1 ? 0 : shown)).setColor(1F, 1F, 1F, 1F).setLight(LightTexture.FULL_BRIGHT);
                    }
                }
            }
        }
    }
    /** How high a flame stands at that part of its life: up at once, and slowly down again. */
    static double height(double age) { return HydeCloud.smooth(age / .04) * (1 - HydeCloud.smooth((age - .35) / .65)); }
}
