package bushify;

import java.io.IOException;
import java.io.UncheckedIOException;

import static bushify.Geography.ramp;

/** Four 256² relief samples per region. Immutable after class initialisation. */
final class EarthAtlas {
    private static final byte[] MAPS=load();

    private static byte[] load(){
        try(var in=EarthAtlas.class.getResourceAsStream("/bushify/earth.bin")){
            if(in==null)throw new IOException("Missing Living Landscapes earth.bin");
            byte[] data=in.readNBytes(48*65536+1);
            if(data.length!=48*65536)throw new IOException("Invalid Living Landscapes earth.bin");
            return data;
        }catch(IOException e){throw new UncheckedIOException(e);}
    }

    private static double tile(int region,int seed,int x,int z,double u,double v){
        int bits=seed ^ x*0x7feb352d ^ z*0x846ca68b ^ region*0x9e3779b9;
        bits=(bits^(bits>>>16))*0x45d9f3b;
        bits^=bits>>>16;
        // The overlap extends each local coordinate from 0..1 to 0..1.25.
        double a=204*u,b=204*v;
        if((bits&4)!=0){double t=a;a=b;b=t;}
        if((bits&8)!=0)a=255-a;
        if((bits&16)!=0)b=255-b;
        int i=Math.clamp((int)a,0,254),j=Math.clamp((int)b,0,254);
        int k=((region*4+(bits&3))<<16)+(j<<8)+i;
        double north=(MAPS[k]&255)*(1-(a-i))+(MAPS[k+1]&255)*(a-i);
        double south=(MAPS[k+256]&255)*(1-(a-i))+(MAPS[k+257]&255)*(a-i);
        return (north+(south-north)*(b-j))/255;
    }

    private static double row(int region,int seed,int x,int z,double u,double v){
        double centre=tile(region,seed,x,z,u,v);
        if(u>=.25)return centre;
        double west=tile(region,seed,x-1,z,u+1,v);
        return west+(centre-west)*ramp(0,.25,u);
    }

    private static double sample(int region,int seed,double x,double z){
        int i=(int)Math.floor(x),j=(int)Math.floor(z);
        double u=x-i,v=z-j;
        double centre=row(region,seed,i,j,u,v);
        if(v>=.25)return centre;
        double north=row(region,seed,i,j-1,u,v+1);
        return north+(centre-north)*ramp(0,.25,v);
    }

    // Keep an existing deep channel open. The DEM supplies its shoreline, not bathymetry.
    static double fjord(double x,double z,double height,double weight,double grain,int seed){
        double relief=sample(3,seed,x/1536,z/1536);
        // Taper the extra depth to zero at the bank to avoid a sill at the ocean blend.
        double target=-.265+.274*ramp(.005,.108,relief)+.83*relief+.016*grain;
        if(target>height)weight*=ramp(-.085,.024,height);
        return height+.90*weight*(target-height);
    }

    static double adjust(double x,double z,double height,double temp,double land,double river,
                         double exposure,double grain,int seed){
        // Keep the sea, active channels and build ceiling under the original router.
        double weight=exposure*ramp(.015,.18,land)*ramp(.085,.245,river)
                *ramp(.008,.095,height)*ramp(1.82,1.34,height)*ramp(.82,.36,temp);
        if(weight<=0)return height;
        // Use the existing two-dimensional climate fields. The temperate Kii band
        // and the cold southern ranges meet at zero weight, never at a hard edge.
        double delta=0,remaining=1;
        // Open country uses only the low and middle bands. Fade before the summits.
        if(height<.65 && temp>-.45){
            double low=ramp(.65,.25,height);
            double plains=low*ramp(.28,.46,land)*ramp(-.45,-.295,temp)*ramp(.38,.21,temp);
            if(plains>0){
                double relief=sample(9,seed,x/1728,z/1728);
                delta+=plains*.76*(.036+.22*relief-.78*height);
                remaining-=plains;
            }
            double savanna=remaining*low*ramp(.25,.39,temp);
            if(savanna>0){
                double relief=sample(10,seed,x/2016,z/2016);
                double target=.05+.22*relief+.245*ramp(.56,.94,relief);
                delta+=savanna*.82*(target-.88*height);
                remaining-=savanna;
            }
            double tuscany=remaining*low*ramp(-.005,.12,temp)*ramp(.42,.27,land)*ramp(.04,.135,height);
            if(tuscany>0){
                double relief=sample(11,seed,x/1216,z/1216);
                delta+=tuscany*.78*(.042+.45*relief-height);
                remaining-=tuscany;
            }
        }
        if(remaining<=0)return height+weight*delta;
        if(temp<-.17 && height>.23){
            double patagonia=remaining*ramp(-.47,-.61,temp)*ramp(.19,.32,land)*ramp(.28,.56,height);
            if(patagonia>0){
                double relief=sample(6,seed,x/1920,z/1920);
                double target=.105+.35*relief+1.31*relief*relief;
                delta+=patagonia*.79*(target-height);
                remaining-=patagonia;
            }
            double southern=remaining*ramp(-.595,-.40,temp)*ramp(-.17,-.31,temp)
                    *ramp(.45,.255,land)*ramp(.23,.48,height)*ramp(1.21,.86,height);
            if(southern>0){
                double relief=sample(7,seed,x/1792,z/1792);
                // Keep the glacial floors broad, with a steep rise to the valley shoulders.
                double target=.085+1.14*relief+.29*ramp(.065,.42,relief);
                delta+=southern*.78*(target-height);
                remaining-=southern;
            }
        }else if(temp>-.17 && temp<.54 && height>.105 && height<.78){
            double kii=remaining*ramp(-.17,-.035,temp)*ramp(.54,.28,temp)*ramp(.53,.32,land)
                    *ramp(.105,.235,height)*ramp(.78,.44,height);
            if(kii>0){
                double relief=sample(8,seed,x/1088,z/1088);
                delta+=kii*.78*(.058+.79*relief-height);
                remaining-=kii;
            }
        }
        if(remaining<=0)return height+weight*delta;
        double alpine=ramp(.32,.83,height);
        double lakes=(1-alpine)*ramp(-.12,-.45,temp);
        double hills=1-alpine-lakes;
        // Trade shares within each elevation band so overlapping regions cannot stack.
        double highlands=hills*ramp(.24,-.09,temp)*ramp(.44,.22,land)*ramp(.065,.19,height);
        hills-=highlands;
        double altai=alpine*ramp(.17,.36,land);
        alpine-=altai;
        double original=0;
        if(hills>0){
            double relief=sample(0,seed,x/1280,z/1280);
            original+=hills*.70*(.032+.285*relief-.70*height);
        }
        if(lakes>0){
            double relief=sample(1,seed,x/1472,z/1472);
            // The common Pielinen shoreline lies near sea level. The aquifer
            // still decides which depressions fill with water.
            double bed=-.118+.136*ramp(0,.105,relief)+.40*relief+.018*grain;
            original+=lakes*.86*(bed-.91*height);
        }
        if(alpine>0){
            double relief=sample(2,seed,x/2048,z/2048);
            double target=.16+1.49*relief;
            original+=alpine*.72*(target-height);
        }
        if(altai>0){
            double relief=sample(4,seed,x/2432,z/2432);
            // Wide intermontane floors rise gradually into longer, higher ridges.
            double target=.24+.36*relief+1.12*relief*relief;
            original+=altai*.76*(target-height);
        }
        if(highlands>0){
            double relief=sample(5,seed,x/1664,z/1664);
            original+=highlands*.78*(.042+.65*relief-height);
        }
        return height+weight*(delta+remaining*original);
    }
}
