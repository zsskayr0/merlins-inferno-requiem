package hydepreview;

import com.google.gson.GsonBuilder;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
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
import org.lwjgl.glfw.GLFW;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.util.GeckoLibUtil;
import java.nio.file.*;
import java.util.*;

/** Opt-in art scene. Does not register a renderer/model for merlins_inferno:hyde. */
@Mod("hyde_art_preview")
public final class HydeArtPreview {
    static final Path OUTPUT=Path.of(System.getProperty("hyde_art_preview.output"));
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"hyde_art_preview");
    static final DeferredHolder<EntityType<?>,EntityType<Probe>> TYPE=TYPES.register("study",()->EntityType.Builder.of(Probe::new,MobCategory.CREATURE).sized(1.35F,1.55F).build("hyde_art_preview:study"));
    static boolean started,scene,finished;
    static int ticks,ready,stage;
    static final int GROUND=-60;
    static Probe serverProbe;
    static net.minecraft.server.level.ServerPlayer serverPlayer;
    static ArmorStand camera;
    static final List<Map<String,Object>> captures=new ArrayList<>();
    static long rendered;
    public HydeArtPreview(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent e)->e.put(TYPE.get(),Mob.createMobAttributes().add(Attributes.MAX_HEALTH,20).build()));
        bus.addListener((EntityRenderersEvent.RegisterRenderers e)->e.registerEntityRenderer(TYPE.get(),Renderer::new));
        NeoForge.EVENT_BUS.addListener(HydeArtPreview::tick);
        NeoForge.EVENT_BUS.addListener(HydeArtPreview::login);
        NeoForge.EVENT_BUS.addListener(HydeArtPreview::frame);
    }
    static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("hyde_art_preview",path);}
    static void tick(ClientTickEvent.Post e) {
        Minecraft mc=Minecraft.getInstance();ticks++;
        if(ticks%200==0)System.out.println("HYDE_ART_STATE ticks="+ticks+" ready="+ready+" stage="+stage+" screen="+(mc.screen==null?"null":mc.screen.getClass().getSimpleName()));
        if(!started&&ticks>40&&mc.screen!=null&&mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen"))mc.setScreen(new TitleScreen());
        if(!started&&mc.screen instanceof TitleScreen&&mc.getOverlay()==null){
            if(GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(),GLFW.GLFW_VISIBLE)!=GLFW.GLFW_FALSE)throw new IllegalStateException("Preview window must be hidden");
            started=true;mc.options.renderDistance().set(4);mc.options.simulationDistance().set(5);
            mc.options.pauseOnLostFocus=false;mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);
            mc.options.hideGui=true;mc.options.fov().set(48);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0);
            LevelSettings settings=new LevelSettings("HydeArtReview",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("HydeArtReview-"+System.currentTimeMillis(),settings,new WorldOptions(42L,false,false),
              access->access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),mc.screen);
        }
        if(mc.level!=null&&mc.player!=null&&scene){
            ready++;
            if(camera==null){camera=new ArmorStand(mc.level,5.2,GROUND+1.6,6.7);aimCamera(camera,new Vec3(0,GROUND+1.2,-.2));mc.setCameraEntity(camera);}
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if(ticks>3600&&!finished)finish("timeout");
    }
    static void aimCamera(ArmorStand entity,Vec3 target){
        Vec3 d=target.subtract(entity.getX(),entity.getEyeY(),entity.getZ());
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(d.y,Math.sqrt(d.x*d.x+d.z*d.z)));
        entity.setYRot(yaw);entity.yHeadRot=yaw;entity.yHeadRotO=yaw;entity.yBodyRot=yaw;
        entity.setXRot(pitch);entity.setOldPosAndRot();
    }
    static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(!(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)||scene)return;
        serverPlayer=p;ServerLevel level=p.serverLevel();level.setDayTime(6000);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,level.getServer());
        level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false,level.getServer());
        for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++){
            if(Math.abs(x)<8&&Math.abs(z)<8)level.setBlock(new BlockPos(x,GROUND-1,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        }
        serverProbe=TYPE.get().create(level);serverProbe.setPos(0,GROUND,0);serverProbe.setYRot(20);serverProbe.yBodyRot=20;serverProbe.yHeadRot=20;
        serverProbe.setNoAi(true);serverProbe.setNoGravity(true);serverProbe.setPersistenceRequired();serverProbe.setCustomName(Component.literal("rest"));
        level.addFreshEntity(serverProbe);p.teleportTo(level,-2.35,GROUND,1.85,20,0);scene=true;
    }
    static void frame(RenderFrameEvent.Post e){
        Minecraft mc=Minecraft.getInstance();
        if(finished||mc.level==null||mc.player==null||!scene||mc.screen!=null||ready<160)return;
        try{
            if(stage==0){capture("jogador_ao_lado.png");stage=1;ready=0;mc.getSingleplayerServer().execute(()->serverPlayer.startRiding(serverProbe,true));}
            else if(stage==1&&mc.player.getVehicle() instanceof Probe){capture("jogador_montado.png");stage=2;ready=0;
                mc.getSingleplayerServer().execute(()->{serverPlayer.stopRiding();serverPlayer.teleportTo(serverPlayer.serverLevel(),-2.35,GROUND,1.85,20,0);serverProbe.setCustomName(Component.literal("glide"));serverProbe.setPos(0,GROUND+2,0);});
                camera.setPos(6.8,GROUND+4.5,8.7);aimCamera(camera,new Vec3(0,GROUND+2,-.2));}
            else if(stage==2){capture("patagio_aberto.png");stage=3;ready=0;
                camera.setPos(1,GROUND+9,2);aimCamera(camera,new Vec3(0,GROUND+2.8,0));}
            else if(stage==3){capture("patagio_superior.png");stage=4;finish("completed");}
        }catch(Throwable t){t.printStackTrace();finish("failed: "+t);}
    }
    static void capture(String name)throws Exception{
        Minecraft mc=Minecraft.getInstance();Files.createDirectories(OUTPUT);
        try(NativeImage im=Screenshot.takeScreenshot(mc.getMainRenderTarget())){im.writeToFile(OUTPUT.resolve(name));}
        Map<String,Object> observation=new LinkedHashMap<>(Map.of("file",name,"real_player",true,"riding",mc.player.getVehicle() instanceof Probe,
          "player_position",List.of(mc.player.getX(),mc.player.getY(),mc.player.getZ()),"render_calls",rendered,
          "window_visible",GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(),GLFW.GLFW_VISIBLE)!=0,
          "window_focused",GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(),GLFW.GLFW_FOCUSED)!=0,
          "mouse_grabbed",mc.mouseHandler.isMouseGrabbed()));
        for(Entity entity:mc.level.entitiesForRendering())if(entity instanceof Probe p){
            Renderer renderer=(Renderer)(Object)mc.getEntityRenderDispatcher().getRenderer(p);
            var baked=renderer.getGeoModel().getBakedModel(renderer.getGeoModel().getModelResource(p));
            observation.put("baked_cube_or_plane_elements",count(baked.topLevelBones()));
        }
        captures.add(observation);
    }
    static int count(List<software.bernie.geckolib.cache.object.GeoBone> bones){int n=0;for(var b:bones)n+=b.getCubes().size()+count(b.getChildBones());return n;}
    static void finish(String status){
        if(finished)return;finished=true;
        try{Files.createDirectories(OUTPUT);Files.writeString(OUTPUT.resolve("result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
          "status",status,"minecraft","1.21.1","neoforge","21.1.249","geckolib","4.8.4","captures",captures,
          "fixture_namespace","hyde_art_preview","normal_hyde_renderer_replaced",false,"actual_render_calls",rendered,
          "seat_note","Diagnostic fixture seat only; normal Hyde riding code unchanged.","model_scale",1.0)));}catch(Exception x){x.printStackTrace();}
        Minecraft.getInstance().stop();
    }
    public static final class Probe extends PathfinderMob implements GeoEntity {
        final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
        Probe(EntityType<? extends PathfinderMob> type,Level world){super(type,world);}
        @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
        @Override public void registerControllers(AnimatableManager.ControllerRegistrar c){}
        @Override protected boolean canAddPassenger(Entity p){return !isVehicle();}
        @Override public Vec3 getPassengerRidingPosition(Entity p){return position().add(new Vec3(0,1.65,-.35).yRot((float)-Math.toRadians(getYRot())));}
    }
    static final class Model extends GeoModel<Probe>{
        @Override public ResourceLocation getModelResource(Probe p){return id(p.getName().getString().equals("glide")?"geo/glide.geo.json":"geo/rest.geo.json");}
        @Override public ResourceLocation getTextureResource(Probe p){return id("textures/hyde.png");}
        @Override public ResourceLocation getAnimationResource(Probe p){return id("animations/empty.animation.json");}
    }
    static final class Renderer extends GeoEntityRenderer<Probe>{
        Renderer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context c){super(c,new Model());shadowRadius=.7F;addRenderLayer(new AutoGlowingGeoLayer<>(this));}
        @Override public void render(Probe p,float yaw,float partial,com.mojang.blaze3d.vertex.PoseStack stack,net.minecraft.client.renderer.MultiBufferSource source,int light){rendered++;super.render(p,yaw,partial,stack,source,light);}
    }
}
