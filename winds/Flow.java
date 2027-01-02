package windwaves;

import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformFloat4v;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;
import net.vibzz.immersivewind.config.ModConfig;
import net.vibzz.immersivewind.wind.WindManager;

// Render thread only. Integrate camera travel in the moving wind frame so a
// direction change at large world coordinates cannot fling the waves sideways.
public final class Flow {
    private static final float[] flow=new float[4],field=new float[4];
    private static double last=-1,x,z,angle;
    private static boolean unavailable,iris=true;
    private static long report=-1;
    private static final boolean debug=Boolean.getBoolean("windwaves.debug");

    public static void upload(GlUniformFloat4v wind,GlUniformFloat4v terrain){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || unavailable){flow[3]=0;wind.set(flow);return;}
        double now=mc.level.getGameTime()+(double)mc.getTimer().getGameTimeDeltaPartialTick(true);
        if(now!=last && !mc.isPaused()){
            try{
                sample(mc,now);
            }catch(LinkageError | RuntimeException e){
                unavailable=true;
                flow[3]=0;
                System.err.println("[Wind Waves] Disabled: "+e);
            }
            last=now;
        }
        wind.set(flow);
        terrain.set(field);
    }

    private static void sample(Minecraft mc,double now){
        var camera=mc.gameRenderer.getMainCamera().getPosition();
        double dt=last<0 || now<last ? 0 : Math.min(.2,(now-last)/20);
        double target=Math.toRadians(WindManager.getWindDirection());
        double speed=Math.clamp(WindManager.getWindStrength()/30.0,0,1);
        boolean active=ModConfig.getEnableWind() && ModConfig.getEnableSwayingGrass();
        if(iris){
            try{active &= !IrisApi.getInstance().isShaderPackInUse();}
            catch(NoClassDefFoundError missing){iris=false;}
        }
        double dx=camera.x-x,dz=camera.z-z;
        if(last<0 || now<last || dx*dx+dz*dz>4096){
            angle=target;
            dx=dz=0;
        }
        angle+=Math.IEEEremainder(target-angle,2*Math.PI)*(1-Math.exp(-dt*1.6));
        x=camera.x;z=camera.z;
        flow[0]=(float)Math.cos(angle);
        flow[1]=(float)Math.sin(angle);
        flow[2]=wrap(flow[2]+.45*(dx*flow[0]+dz*flow[1]-dt*(1.9+5.0*speed)));
        flow[3]=active ? (float)(flow[3]+(Math.sqrt(speed)-flow[3])*(1-Math.exp(-dt*3))) : 0;
        field[0]=wrap(field[0]+.63*(dz*flow[0]-dx*flow[1]));
        field[1]=wrap(field[1]+dt*(.8+speed));
        field[2]=Math.clamp(ModConfig.getGrassRenderDistance(),1,128);
        field[3]=Math.max(0,field[2]-Math.max(1,ModConfig.getGrassFadeDistance()));
        if(debug && (long)now/20!=report){
            report=(long)now/20;
            System.out.println("WAVES flow="+java.util.Arrays.toString(flow)+" field="+java.util.Arrays.toString(field));
        }
    }

    private static float wrap(double phase){return (float)Math.IEEEremainder(phase,2*Math.PI);}
}
