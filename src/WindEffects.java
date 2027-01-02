package bushify;

import java.lang.reflect.Method;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.levelgen.Heightmap;

// Optional Fabric mod via Connector. No hard link on a client without it or on a server.
final class WindEffects {
    private static Method direction,strength,enabled;
    private static boolean checked;
    static float speed;
    static double x,z;

    static void sample(ClientLevel level,BlockPos eye,int tick){
        speed=0;x=z=0;
        if(!Bushify.WIND_FX.get())return;
        try{
            if(!checked){
                checked=true;
                var type=Class.forName("net.vibzz.immersivewind.wind.WindManager",false,WindEffects.class.getClassLoader());
                enabled=Class.forName("net.vibzz.immersivewind.config.ModConfig",false,WindEffects.class.getClassLoader())
                        .getMethod("getEnableWind");
                strength=type.getMethod("getWindStrength");
                direction=type.getMethod("getWindDirection");
            }
            if(direction==null || !(boolean)enabled.invoke(null) || !level.canSeeSky(eye))return;
            int angle=(int)direction.invoke(null);
            speed=Math.clamp((int)strength.invoke(null),0,30)/30f;
            double radians=Math.toRadians(angle);
            x=Math.cos(radians)*speed;
            z=Math.sin(radians)*speed;
            if(Boolean.getBoolean("bushify.qa.wind") && tick%40==0)
                System.out.println("WIND_SAMPLE angle="+angle+" speed="+speed);
        }catch(ClassNotFoundException absent){
            return;
        }catch(ReflectiveOperationException | LinkageError | RuntimeException incompatible){
            direction=null;
            speed=0;x=z=0;
            System.err.println("[Bushify] Immersive Winds bridge inactive: "+incompatible.getClass().getSimpleName());
            return;
        }
        // Place a short trail downwind without changing the external particle whitelist.
        if(speed<.08f || tick%8!=0 || level.isRaining())return;
        var random=level.random;
        for(int i=0;i<5;i++){
            int u=eye.getX()+random.nextInt(17)-8,v=eye.getZ()+random.nextInt(17)-8;
            if(!level.hasChunk(u>>4,v>>4))continue;
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,u,v);
            if(Math.abs(y-eye.getY())>6)continue;
            var p=new BlockPos(u,y,v);
            if(!(level.getBlockState(p).getBlock() instanceof Bushify.Shrub) || !level.canSeeSky(p.above()))continue;
            for(int j=0;j<2+(int)(speed*2);j++)
                level.addParticle(ParticleTypes.FALLING_SPORE_BLOSSOM,u+.5+j*x*.55,y+.85+j*.1,v+.5+j*z*.55,0,0,0);
            break;
        }
    }
}
