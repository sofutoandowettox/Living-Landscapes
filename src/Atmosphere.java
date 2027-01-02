package bushify;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid="bushify", value=Dist.CLIENT)
public final class Atmosphere {
    private static float mist, warm;
    private static boolean active;
    private static int tick;
    private static final java.util.function.BooleanSupplier SHADERS=iris();

    private static java.util.function.BooleanSupplier iris(){
        if(!ModList.get().isLoaded("iris")) return ()->false;
        try{
            var api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            var instance=api.getMethod("getInstance").invoke(null);
            var check=api.getMethod("isShaderPackInUse");
            return ()->{
                try{return (boolean)check.invoke(instance);}
                catch(ReflectiveOperationException | LinkageError ex){return true;}
            };
        }catch(ReflectiveOperationException | LinkageError ex){return ()->true;}
    }

    private static boolean clear(Camera c){
        return c.isInitialized() && c.getFluidInCamera()==FogType.NONE
            && !(c.getEntity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS)
                || e.hasEffect(MobEffects.DARKNESS) || e.hasEffect(MobEffects.NIGHT_VISION)));
    }

    @SubscribeEvent
    public static void update(ClientTickEvent.Post event){
        var client=Minecraft.getInstance();
        var level=client.level;
        var camera=client.gameRenderer.getMainCamera();
        if(level==null || level.dimension()!=Level.OVERWORLD || !clear(camera)){
            active=false;
            mist=warm=0;
            return;
        }
        if(client.isPaused() || ++tick%4!=0) return;
        WindEffects.sample(level,camera.getBlockPosition(),tick);
        active=!SHADERS.getAsBoolean();
        if(!active){mist=warm=0;return;}
        var p=camera.getBlockPosition();
        float sky=Mth.clamp((level.getBrightness(LightLayer.SKY,p)-5)/10f,0,1);
        if(sky==0 && Bushify.CAVE_FOG.get() && p.getY()<level.getSeaLevel()
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING,p.getX(),p.getZ())>p.getY()+12
                && Caverns.ordinary(level.getBiome(p))){
            boolean lava=false,water=false;
            for(var side:Direction.values()){
                var q=p.relative(side,3);
                if(!level.hasChunkAt(q))continue;
                var fluid=level.getFluidState(q);
                lava|=fluid.is(FluidTags.LAVA);
                water|=fluid.is(FluidTags.WATER);
            }
            mist=Mth.lerp(.18f,mist,water?.61f:lava?.48f:.28f);
            warm=Mth.lerp(.18f,warm,lava?.9f:water?-.8f:-.25f);
            if(tick%12==0){
                var r=level.random;
                var q=p.offset(r.nextInt(13)-6,r.nextInt(5)-1,r.nextInt(13)-6);
                if(level.hasChunkAt(q) && level.isEmptyBlock(q))
                    level.addParticle(lava?ParticleTypes.ASH:water?ParticleTypes.WHITE_ASH:ParticleTypes.MYCELIUM,
                        q.getX()+.5,q.getY()+.5,q.getZ()+.5,0,0,0);
            }
            return;
        }
        float heat=0,wet=0;
        int n=0;
        for(int dx=-12;dx<=12;dx+=12)for(int dz=-12;dz<=12;dz+=12){
            var q=p.offset(dx,0,dz);
            int x=q.getX(),z=q.getZ();
            if(!level.hasChunk(x>>4,z>>4))continue;
            var b=level.getBiome(q);
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
            boolean lake=Math.abs(y-p.getY())<16 && level.getFluidState(new BlockPos(x,y,z)).is(FluidTags.WATER);
            wet+=lake || b.is(Habitat.WET)?1f:b.is(Habitat.JUNGLE)?.8f:b.is(Habitat.WOODS)?.48f:b.value().hasPrecipitation()?.18f:0;
            heat+=b.value().getBaseTemperature();
            n++;
        }
        if(n==0){active=false;return;}
        wet/=n;
        float high=Mth.clamp((p.getY()-level.getSeaLevel()-28)/95f,0,1);
        float t=level.getDayTime()%24000;
        float dawn=Math.max(0,1-Math.min(t,24000-t)/2800);
        float dusk=Math.max(0,1-Math.abs(t-12000)/2300);
        float rain=level.getRainLevel(1);
        if(Bushify.SURF.get() && sky>.35f && Math.abs(p.getY()-level.getSeaLevel())<18)
            surf(level,p,rain);
        float haze=Mth.clamp(wet*(.23f+.77f*dawn+.37f*dusk)+.25f*rain,0,1)*(1-.7f*high);
        float tint=Mth.clamp((heat/n-.65f)*1.15f-high-.35f*wet-.25f*rain,-1,1);
        mist=Mth.lerp(.18f,mist,sky*haze*(1-.45f*WindEffects.speed));
        warm=Mth.lerp(.18f,warm,sky*tint*(.62f+.38f*Math.max(dawn,dusk)));
    }

    private static boolean seenSurf;
    private static void surf(ClientLevel level,BlockPos camera,float rain){
        var r=level.random;
        int y=level.getSeaLevel()-1;
        for(int i=0;i<18;i++){
            int x=camera.getX()+r.nextInt(21)-10,z=camera.getZ()+r.nextInt(21)-10;
            if(!level.hasChunk(x>>4,z>>4))continue;
            var p=new BlockPos(x,y,z);
            if(!level.getBlockState(p).is(Blocks.WATER) || !level.isEmptyBlock(p.above())
                    || !level.canSeeSky(p.above()) || !Shore.marine(level.getBiome(p)))continue;
            double wave=Math.sin(level.getGameTime()*.105+x*.17+z*.13);
            if(wave<.28-.45*rain)continue;
            for(var d:Direction.Plane.HORIZONTAL){
                var edge=p.relative(d);
                if(!level.hasChunk(edge.getX()>>4,edge.getZ()>>4) || !Shore.natural(level.getBlockState(edge)))continue;
                boolean rock=Shore.natural(level.getBlockState(edge.above()));
                var side=d.getClockWise();
                int count=2+(rock?3:0)+(int)(rain*3);
                for(int j=0;j<count;j++){
                    double spread=r.nextDouble()-.5;
                    double u=x+.5+.39*d.getStepX()+spread*side.getStepX();
                    double v=z+.5+.39*d.getStepZ()+spread*side.getStepZ();
                    level.addParticle(j%3==0?ParticleTypes.BUBBLE_POP:ParticleTypes.SPLASH,
                        u,y+.93,v,-d.getStepX()*.045+WindEffects.x*.065,.04+(.045+rain*.05)*(rock?2:1)*r.nextDouble(),-d.getStepZ()*.045+WindEffects.z*.065);
                }
                if(!seenSurf && Boolean.getBoolean("bushify.qa.coast")){
                    System.out.println("COAST_SURF "+p+" particles="+count);
                    seenSurf=true;
                }
                return;
            }
        }
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void color(ViewportEvent.ComputeFogColor e){
        if(!active || !clear(e.getCamera()))return;
        float k=warm*Bushify.TINT.get().floatValue();
        if(Math.abs(k)<.001f)return;
        e.setRed(Mth.clamp(e.getRed()*(1+.11f*k),0,1));
        e.setBlue(Mth.clamp(e.getBlue()*(1-.14f*k),0,1));
    }

    private static float strength(Camera camera,float near,float far){
        if(!active || near<=0 || far<=near || far<48 || !clear(camera))return 0;
        return mist*Bushify.MIST.get().floatValue();
    }

    // BCLib handles sky and terrain in the same method and skips NeoForge on success.
    private static boolean terrain;
    @SubscribeEvent
    public static void stage(net.neoforged.neoforge.client.event.RenderLevelStageEvent e){
        terrain=e.getStage()==net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY;
    }
    public static void bclib(Camera camera){
        if(!terrain)return;
        float near=RenderSystem.getShaderFogStart(),far=RenderSystem.getShaderFogEnd();
        float k=strength(camera,near,far);
        if(k<.005f)return;
        RenderSystem.setShaderFogStart(near*(1-.78f*k));
        RenderSystem.setShaderFogEnd(far*(1-.14f*k));
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void fog(ViewportEvent.RenderFog e){
        if(e.getMode()!=FogRenderer.FogMode.FOG_TERRAIN)return;
        float near=e.getNearPlaneDistance(),far=e.getFarPlaneDistance();
        float k=strength(e.getCamera(),near,far);
        if(k<.005f)return;
        e.setNearPlaneDistance(near*(1-.78f*k));
        e.setFarPlaneDistance(far*(1-.14f*k));
        e.setCanceled(true);
    }
}
