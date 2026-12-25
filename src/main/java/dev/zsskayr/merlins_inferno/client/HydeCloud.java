package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A piece of the fire about a charging Hyde: a rag torn along the way it streams, a billow, an ember or a drop of blood. It is born with the
 * Hyde's own pace, which the air takes from it little by little: left behind at once, at three blocks a tick, it would be
 * a dotted line and no cloud. All but what is {@code over} the body is drawn a little farther off than it is, through the same
 * outline, so that the silhouette always stands before it. The same shapes in the ground's own colour are the dust it raises.
 */
final class HydeCloud extends Particle {
    enum Kind { RAG, BILLOW, EMBER }

    /** The sheet, in texels: eight frames across, four billows down and under them four rags. */
    private static final float WIDE = 256, HIGH = 160, BILLOW = 24, RAG_WIDE = 32, RAG_HIGH = 16, RAGS_AT = 96;
    private static final int FRAMES = 8;
    private static final ResourceLocation SHEET = at("hyde_charge"), BLOOD = at("hyde_charge_blood"), DUST = at("hyde_dust"), WHITE = at("white");
    /** What the air makes of the dust's pace upwards, in blocks a tick. */
    private static final double RISES = .025;
    /** Blocks farther off it is drawn, and those from the eye within which it is not, or a rider would see nothing else. */
    private static final float BEHIND = 1.3F, NEAR = 1.6F, CLEAR = 2, BIT_NEAR = 2.2F;

    private final Kind kind;
    private TextureAtlasSprite sprite;
    private final Vec3 carried;
    private final float from, to;
    private final int shape, turn;
    private final double kept, sinks;
    private boolean over, dust, wet;
    /** How far through its frames it is as it is born. */
    private float start = .12F;
    private double floor;
    private float much = 1;
    private int light = LightTexture.FULL_BRIGHT;
    /** The charge it came off, which it never outruns once that is over. */
    private HydeCharge charge;

    /** {@code own} in blocks a second as the Hyde sees it, {@code carried} its own pace in blocks a tick; {@code hold} is the air's, 1/s. */
    HydeCloud(ClientLevel level, Kind kind, Vec3 at, Vec3 own, Vec3 carried, double from, double to, double seconds, double hold, double sinks) {
        super(level, at.x, at.y, at.z);
        this.kind = kind;
        this.carried = carried;
        this.from = (float) from / 2;
        this.to = (float) to / 2;
        this.sinks = sinks / 400;
        kept = Math.exp(-hold / 20);
        xd = carried.x + own.x / 20;
        yd = carried.y + own.y / 20;
        zd = carried.z + own.z / 20;
        if (carried != Vec3.ZERO) {
            // it came with the Hyde: for the first tick too, or it would be drawn a tick's run ahead of that
            xo = x - xd;
            yo = y - yd;
            zo = z - zd;
        }
        lifetime = Math.max(2, (int) Math.round(seconds * 20));
        shape = random.nextInt(4);
        turn = random.nextInt(4);
        hasPhysics = false;
        sprite = sprite(kind == Kind.EMBER ? WHITE : SHEET);
    }
    private static TextureAtlasSprite sprite(ResourceLocation name) { return ((TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES)).getSprite(name); }
    private static ResourceLocation at(String name) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, name); }

    HydeCloud of(HydeCharge charge) {
        this.charge = charge;
        return this;
    }
    HydeCloud over() {
        over = true;
        return this;
    }
    /** Fresh off a burst: it starts at its brightest. */
    HydeCloud hot() { return start(0); }
    HydeCloud start(float frame) {
        start = frame;
        return this;
    }
    /** Fed on blood, and red. */
    HydeCloud blood() {
        if (kind != Kind.EMBER) sprite = sprite(BLOOD);
        return this;
    }
    /** A drop of that itself: it burns with no light of its own, and leaves a splash where it falls. */
    HydeCloud wet() {
        wet = true;
        light = LevelRenderer.getLightColor(level, BlockPos.containing(x, y, z));
        return this;
    }

    /** Of that colour, as light as it is there, and never lower than the ground it came from. */
    HydeCloud dust(float[] colour, double floor, float much) {
        dust = over = true;
        sprite = sprite(DUST);
        float shade = .9F + random.nextFloat() * .2F;
        setColor(Math.min(1, colour[0] * shade), Math.min(1, colour[1] * shade), Math.min(1, colour[2] * shade));
        this.floor = floor + .12;
        this.much = much;
        light = 0;
        lit();
        return this;
    }
    /** By the light about it. Within a block there is none, and it keeps what it had. */
    private void lit() {
        BlockPos at = BlockPos.containing(x, y + .3, z);
        if (light == 0 || !level.getBlockState(at).isSolidRender(level, at)) light = LevelRenderer.getLightColor(level, at);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        yd -= sinks;
        if (charge != null) {
            Vec3 held = charge.held(new Vec3(xd, yd, zd));
            xd = held.x;
            yd = held.y;
            zd = held.z;
        }
        setPos(x + xd, y + yd, z + zd);
        xd *= kept;
        yd *= kept;
        zd *= kept;
        if (wet && yd < 0) {
            double top = HydeTrail.top(level, x, yo, z);
            if (y <= top) {
                if (random.nextFloat() < .55F) HydeTrail.of(level).splash(new Vec3(x, top, z), new Vec3(xd, 0, zd), .1 + from * (3.5 + 3.5 * random.nextDouble()));
                remove();
            }
        }
        if (!dust) return;
        yd += RISES * (1 - kept);
        if (y < floor) setPos(x, floor, z);
        lit();
    }

    @Override public void render(VertexConsumer buffer, Camera camera, float partial) {
        Vec3 eye = camera.getPosition();
        Vector3f c = new Vector3f((float) (Mth.lerp(partial, xo, x) - eye.x), (float) (Mth.lerp(partial, yo, y) - eye.y), (float) (Mth.lerp(partial, zo, z) - eye.z));
        float near = (float) smooth((c.dot(camera.getLookVector()) - NEAR) / CLEAR), u = Math.min(1, (age + partial) / lifetime);
        if (near < .05F) return;
        Vector3f x = new Vector3f(camera.getLeftVector()).negate(), y = new Vector3f(camera.getUpVector());
        float k = over || kind == Kind.EMBER ? 1 : 1 + BEHIND / Math.max(1, c.length());
        if (kind == Kind.EMBER) {
            float left = Math.min(1, (1 - u) * 3);
            if (carried != Vec3.ZERO && c.dot(camera.getLookVector()) < BIT_NEAR) return;
            if (wet) {
                // drawn out along the way it flies, as its Hyde sees that
                Vector3f way = new Vector3f((float) (xd - carried.x), (float) (yd - carried.y), (float) (zd - carried.z)).mul(20);
                float a = way.dot(x), b = way.dot(y), n = Math.max(1e-4F, (float) Math.sqrt(a * a + b * b));
                Vector3f right = new Vector3f(x).mul(a / n).add(new Vector3f(y).mul(b / n)).mul(from * Math.min(3.2F, 1 + n * .22F)), up = new Vector3f(x).mul(-b / n).add(new Vector3f(y).mul(a / n)).mul(from * .8F);
                put(buffer, c, right, up, k, .5F, .5F, 0, 0, left);
                return;
            }
            put(buffer, c, x.mul(from), y.mul(from), k, .5F, .5F, 0, 0, left);
            return;
        }
        float size = Mth.lerp(1 - (1 - u) * (1 - u), from, to);
        int frame = Math.min(FRAMES - 1, (int) ((start + u * (1 - start)) * FRAMES));
        if (kind == Kind.BILLOW) {
            // by quarter turns only, or its texels would no longer lie with the world's
            float cos = turn == 0 ? 1 : turn == 2 ? -1 : 0, sin = turn == 1 ? 1 : turn == 3 ? -1 : 0;
            Vector3f right = new Vector3f(x).mul(cos).add(new Vector3f(y).mul(sin)).mul(size), up = new Vector3f(x).mul(-sin).add(new Vector3f(y).mul(cos)).mul(size);
            put(buffer, c, right, up, k, frame * BILLOW / WIDE, shape * BILLOW / HIGH, BILLOW / WIDE, BILLOW / HIGH, near * .95F);
            return;
        }
        Vector3f way = new Vector3f((float) (xd - carried.x), (float) (yd - carried.y), (float) (zd - carried.z));
        float across = way.dot(x), rise = way.dot(y), flat = (float) Math.sqrt(across * across + rise * rise), whole = way.length();
        if (flat < 1e-5F) {
            across = flat = 1;
            rise = 0;
        }
        // foreshortened as it comes at the eye or goes from it
        float along = whole < 1e-5F ? 1 : Math.min(1, flat / whole + .3F);
        across /= flat;
        rise /= flat;
        Vector3f right = new Vector3f(x).mul(across).add(new Vector3f(y).mul(rise)).mul(size * 1.5F * along), up = new Vector3f(x).mul(-rise).add(new Vector3f(y).mul(across)).mul(size * .75F);
        put(buffer, c, right, up, k, frame * RAG_WIDE / WIDE, (RAGS_AT + shape * RAG_HIGH) / HIGH, RAG_WIDE / WIDE, RAG_HIGH / HIGH, near);
    }
    private void put(VertexConsumer buffer, Vector3f c, Vector3f right, Vector3f up, float k, float u, float v, float wide, float high, float much) {
        corner(buffer, c, right, up, -1, -1, k, u, v + high, much);
        corner(buffer, c, right, up, 1, -1, k, u + wide, v + high, much);
        corner(buffer, c, right, up, 1, 1, k, u + wide, v, much);
        corner(buffer, c, right, up, -1, 1, k, u, v, much);
    }
    private void corner(VertexConsumer buffer, Vector3f c, Vector3f right, Vector3f up, int a, int b, float k, float u, float v, float much) {
        buffer.addVertex((c.x + right.x * a + up.x * b) * k, (c.y + right.y * a + up.y * b) * k, (c.z + right.z * a + up.z * b) * k)
                .setUv(sprite.getU(u), sprite.getV(v)).setColor(rCol, gCol, bCol, much * this.much).setLight(light);
    }

    static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
