package poc;

import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.cache.object.*;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.nio.file.*;
import java.util.*;

@Mod("mesh_poc")
public class MeshPoc {
    static final String MODE = System.getProperty("mesh_poc.mode", "external");
    static final Path OUTPUT = Path.of(System.getProperty("mesh_poc.output"));
    static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, "mesh_poc");
    static final DeferredHolder<EntityType<?>, EntityType<Probe>> TYPE = TYPES.register("probe",
        () -> EntityType.Builder.of(Probe::new, MobCategory.CREATURE).sized(1.8F, 2F).build("mesh_poc:probe"));
    static boolean started, scene, saved, finished;
    static int ticks, readyTicks;
    static ArmorStand camera;
    static final Map<String,List<Double>> cpuMicros = new LinkedHashMap<>();
    static long start = System.nanoTime();
    static final List<Map<String,Object>> samples = new ArrayList<>();
    static final Map<String,Object> result = new LinkedHashMap<>();

    public MeshPoc(IEventBus bus) {
        if (MODE.equals("scoped")) GeckoLibUtil.addCustomBakedModelFactory("mesh_poc",new ScopedMeshFactory());
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(TYPE.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).build()));
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(TYPE.get(), ctx -> new Renderer(ctx)));
        NeoForge.EVENT_BUS.addListener(MeshPoc::tick);
        NeoForge.EVENT_BUS.addListener(MeshPoc::login);
        NeoForge.EVENT_BUS.addListener(MeshPoc::frame);
    }
    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("mesh_poc", path); }
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if(ticks%200==0)System.out.println("MESH_POC_STATE ticks="+ticks+" ready="+readyTicks+" screen="+(mc.screen==null?"null":mc.screen.getClass().getSimpleName()));
        if(!started && ticks>40 && mc.screen!=null && mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen")) mc.setScreen(new TitleScreen());
        if (!started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            started = true;
            mc.options.renderDistance().set(3);
            mc.options.simulationDistance().set(5);
            mc.options.pauseOnLostFocus = false;
            mc.options.enableVsync().set(false);
            mc.options.hideGui = true;
            LevelSettings settings = new LevelSettings("HydeMeshProbe", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                true, new GameRules(), WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("HydeMeshProbe-"+System.currentTimeMillis(), settings, new WorldOptions(42L,false,false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
        }
        if (mc.level != null && mc.player != null && scene) {
            readyTicks++;
            if (camera==null) {
                camera=new ArmorStand(mc.level,1,1.5,9.5);
                camera.setYRot(180);camera.yHeadRot=180;camera.yHeadRotO=180;camera.yBodyRot=180;
                camera.setXRot(7);camera.setOldPosAndRot();
                mc.setCameraEntity(camera);
            }
            mc.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            mc.player.setPos(1,1,9.5);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        }
        if (ticks > 4000 && !finished) fail("timeout", null);
    }
    static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) || scene) return;
        ServerLevel level = player.serverLevel();
        level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        for (int x=-10;x<=10;x++) for(int z=-8;z<=12;z++) level.setBlock(new BlockPos(x,0,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        for (int i=0;i<2;i++) {
            Probe entity = TYPE.get().create(level);
            entity.setPos(i == 0 ? -2.2 : 1.1, 1, 0);
            entity.setYRot(145); entity.yBodyRot=145; entity.setNoAi(true); entity.setPersistenceRequired();
            entity.setCustomName(Component.literal(i == 0 ? "CUBES control" : "HYBRID mesh + cube + plane"));
            entity.setCustomNameVisible(true);
            level.addFreshEntity(entity);
        }
        ArmorStand stand = new ArmorStand(level,4.1,1,-.3);
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET}) {
            String suffix=switch(slot){case HEAD->"helmet";case CHEST->"chestplate";case LEGS->"leggings";default->"boots";};
            var item=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("merlins_inferno","ebony_"+suffix));
            stand.setItemSlot(slot,new ItemStack(item));
        }
        stand.setCustomName(Component.literal("Existing Ebony armor")); stand.setCustomNameVisible(true); level.addFreshEntity(stand);
        player.teleportTo(level,1,1,9.5,180,0);
        scene=true;
    }
    static void frame(RenderFrameEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();
        if (finished || mc.level==null || mc.player==null || !scene || mc.screen!=null) return;
        try {
            if (readyTicks>=145 && !saved) { capture("frame-a.png"); sample(); saved=true; }
            if (readyTicks>=185 && saved && !finished) {
                capture("frame-b.png"); sample();
                result.put("mode",MODE); result.put("minecraft", "1.21.1"); result.put("neoforge","21.1.249");
                result.put("geckolib","4.8.4"); result.put("samples",samples);
                result.put("elapsed_seconds",(System.nanoTime()-start)/1e9);
                result.put("world_created",true); result.put("hybrid_entity_rendered",cpuMicros.containsKey("HYBRID mesh + cube + plane"));
                result.put("merlins_factory_unchanged",software.bernie.geckolib.loading.object.BakedModelFactory.getForNamespace("merlins_inferno") == software.bernie.geckolib.loading.object.BakedModelFactory.DEFAULT_FACTORY);
                Map<String,Object> timing=new LinkedHashMap<>();
                cpuMicros.forEach((k,v)->{var sorted=v.stream().sorted().toList();if(!sorted.isEmpty())timing.put(k,Map.of("samples",sorted.size(),"median_us",sorted.get(sorted.size()/2),"p95_us",sorted.get(Math.min(sorted.size()-1,(int)(sorted.size()*.95)))));});
                result.put("render_cpu_submission_not_gpu",timing);
                result.put("status",cpuMicros.isEmpty()?"no_visible_entities":"completed"); write(); finished=true; mc.stop();
            }
        } catch(Throwable t) { fail("capture_or_model_failure",t); }
    }
    static void sample() {
        Minecraft mc=Minecraft.getInstance();
        for (Entity e:mc.level.entitiesForRendering()) if(e instanceof Probe p) {
            Renderer r=(Renderer)(Object)mc.getEntityRenderDispatcher().getRenderer(p);
            var model=r.getGeoModel().getBakedModel(r.getGeoModel().getModelResource(p));
            Map<String,Object> item=new LinkedHashMap<>(); item.put("entity",p.getName().getString());
            item.put("baked_cubes",count(model.topLevelBones()));
            GeoBone articulated=model.getBone("articulated").orElseThrow();
            item.put("animated_rotation_x",articulated.getRotX());
            item.put("animated_rotation_z",articulated.getRotZ());
            item.put("bone_mesh_quads",articulated.getCubes().stream().mapToInt(c->(int)Arrays.stream(c.quads()).filter(Objects::nonNull).count()).sum());
            item.put("equipment_child",articulated.getChildBones().stream().anyMatch(b->b.getName().equals("equipment")));
            if(MODE.equals("scoped") && p.getName().getString().startsWith("HYBRID")) item.put("two_anchor_membrane",MembraneProbe.last);
            samples.add(item);
        }
    }
    static int count(List<GeoBone> bones) { int n=0;for(var b:bones)n+=b.getCubes().size()+count(b.getChildBones());return n; }
    static void capture(String name) throws Exception {
        Files.createDirectories(OUTPUT);
        try(NativeImage image=Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) { image.writeToFile(OUTPUT.resolve(name)); }
    }
    static void write() throws Exception { Files.createDirectories(OUTPUT);Files.writeString(OUTPUT.resolve("result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result)); }
    static void fail(String reason,Throwable t) {
        finished=true;result.put("status",reason);if(t!=null){result.put("error",t.toString());t.printStackTrace();}
        try{write();}catch(Exception x){x.printStackTrace();}Minecraft.getInstance().stop();
    }
    public static class Probe extends PathfinderMob implements GeoEntity {
        final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
        Probe(EntityType<? extends PathfinderMob> type,Level world){super(type,world);}
        @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers){
            controllers.add(new AnimationController<>(this,"test",0,s->s.setAndContinue(RawAnimation.begin().thenLoop("animation.probe.flex"))));
        }
    }
    static class Model extends GeoModel<Probe> {
        @Override public ResourceLocation getModelResource(Probe e){return id(e.getName().getString().startsWith("CUBES")?"geo/control.geo.json":"geo/hybrid.geo.json");}
        @Override public ResourceLocation getTextureResource(Probe e){return id("textures/neutral.png");}
        @Override public ResourceLocation getAnimationResource(Probe e){return id("animations/probe.animation.json");}
    }
    static class Renderer extends GeoEntityRenderer<Probe> {
        Renderer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context ctx){super(ctx,new Model());shadowRadius=.5F;}
        @Override protected int getBlockLightLevel(Probe e,BlockPos pos){return 15;}
        @Override public void actuallyRender(com.mojang.blaze3d.vertex.PoseStack stack,Probe p,BakedGeoModel model,
            net.minecraft.client.renderer.RenderType type,net.minecraft.client.renderer.MultiBufferSource source,
            com.mojang.blaze3d.vertex.VertexConsumer buffer,boolean rerender,float partial,int light,int overlay,int color){
            long before=System.nanoTime();
            super.actuallyRender(stack,p,model,type,source,buffer,rerender,partial,light,overlay,color);
            if(MODE.equals("scoped") && p.getName().getString().startsWith("HYBRID"))
                MembraneProbe.draw(stack,model.getBone("articulated").orElseThrow(),buffer,light,overlay);
            if(!rerender && readyTicks>=60 && readyTicks<=185)cpuMicros.computeIfAbsent(p.getName().getString(),k->new ArrayList<>()).add((System.nanoTime()-before)/1e3);
        }
    }
}
