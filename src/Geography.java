package bushify;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Horizontal adjustment of the existing Overworld offset, measured in 128-block units. */
public record Geography(DensityFunction surface, DensityFunction continents, DensityFunction river,
                        DensityFunction temperature, DensityFunction blend,
                        DensityFunction spine, DensityFunction uplands, NoiseHolder trunk, DensityFunction branch,
                        NoiseHolder glacier, NoiseHolder basins, NoiseHolder grain, boolean horizontal, int atlasSeed) implements DensityFunction.SimpleFunction {
    // Derive this once for each mapped graph. mapAll binds a fresh noise holder for each world.
    public Geography(DensityFunction surface, DensityFunction continents, DensityFunction river,
                     DensityFunction temperature, DensityFunction blend, DensityFunction spine,
                     DensityFunction uplands, NoiseHolder trunk, DensityFunction branch,
                     NoiseHolder glacier, NoiseHolder basins, NoiseHolder grain, boolean horizontal){
        this(surface,continents,river,temperature,blend,spine,uplands,trunk,branch,glacier,basins,grain,horizontal,
                Double.hashCode(glacier.getValue(513,0,-941)));
    }
    static final KeyDispatchDataCodec<Geography> CODEC=KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i->i.group(
        HOLDER_HELPER_CODEC.fieldOf("surface").forGetter(Geography::surface),
        HOLDER_HELPER_CODEC.fieldOf("continents").forGetter(Geography::continents),
        HOLDER_HELPER_CODEC.fieldOf("river").forGetter(Geography::river),
        HOLDER_HELPER_CODEC.fieldOf("temperature").forGetter(Geography::temperature),
        HOLDER_HELPER_CODEC.fieldOf("blend").forGetter(Geography::blend),
        HOLDER_HELPER_CODEC.fieldOf("spine").forGetter(Geography::spine),
        HOLDER_HELPER_CODEC.fieldOf("uplands").forGetter(Geography::uplands),
        NoiseHolder.CODEC.fieldOf("trunk").forGetter(Geography::trunk),
        HOLDER_HELPER_CODEC.fieldOf("branch").forGetter(Geography::branch),
        NoiseHolder.CODEC.fieldOf("glacier").forGetter(Geography::glacier),
        NoiseHolder.CODEC.fieldOf("basins").forGetter(Geography::basins),
        NoiseHolder.CODEC.fieldOf("grain").forGetter(Geography::grain),
        com.mojang.serialization.Codec.BOOL.optionalFieldOf("horizontal",false).forGetter(Geography::horizontal)
    ).apply(i,Geography::new)));

    public KeyDispatchDataCodec<Geography> codec(){return CODEC;}
    public double minValue(){return surface.minValue()-1.25;}
    public double maxValue(){return surface.maxValue()+1.10;}
    public DensityFunction mapAll(Visitor v){
        return v.apply(new Geography(surface.mapAll(v),continents.mapAll(v),river.mapAll(v),
                temperature.mapAll(v),blend.mapAll(v),spine.mapAll(v),uplands.mapAll(v),v.visitNoise(trunk),branch.mapAll(v),
                v.visitNoise(glacier),v.visitNoise(basins),v.visitNoise(grain),horizontal));
    }
    static double ramp(double a,double b,double value){
        double t=Math.clamp((value-a)/(b-a),0,1);
        return t*t*(3-2*t);
    }
    private static final ThreadLocal<PointCache<Geography>> POINTS=ThreadLocal.withInitial(()->new PointCache<>(256));
    public double compute(FunctionContext p){
        // NoiseChunk builds its own flat grid at Y=0 with a fresh mapped graph.
        if(p instanceof SinglePointContext point && p.blockY()!=0)
            return POINTS.get().sample(this,point,horizontal,Geography::calculate);
        return calculate(p);
    }
    private double calculate(FunctionContext p){
        double old=surface.compute(p),h=old+.50375,land=continents.compute(p);
        if(land<=-.32 || h<-.38 || h>1.85)return old;
        double stream=Math.abs(river.compute(p));
        double alpha=blend.compute(p);
        double mask=alpha*ramp(.045,.15,stream);
        if(mask<=0)return old;
        double x=p.blockX(),z=p.blockZ();
        double temp=temperature.compute(p);
        double cold=ramp(.23,-.27,temp);
        double detail=grain.getValue(x,0,z);
        double axis=Math.abs(glacier.getValue(x,0,z)+.065*detail);
        double coast=ramp(-.32,-.17,land)*ramp(.21,-.055,land);
        double cut=0;
        if(coast>0){
            // A submerged trough flanked by steep rock walls at cold coasts.
            double mouth=cold*coast*ramp(.92,.42,h);
            double channel=ramp(.112,.044,axis);
            double rim=ramp(.052,.126,axis)*ramp(.33,.145,axis);
            cut=mouth*(channel*Math.min(0,-.17+.035*detail-h)+rim*(.31+.075*detail));
            // Headlands taper offshore and leave sheltered beaches between them.
            double cliff=ramp(-.08,.14,detail+.46*basins.getValue(x,0,z));
            cut+=coast*cliff*ramp(-.045,.025,h)*ramp(.44,.18,h)*(.13+.05*cold)*(1-channel);
            // Smaller scallops cut into the existing shore, leaving ribs of rock between coves.
            double shore=h+cut;
            double band=coast*ramp(-.115,-.035,shore)*ramp(.32,.11,shore)*(1-channel*cold);
            if(band>0){
                double inlet=grain.getValue(z*1.65+51,0,-x*1.65-113)+.21*detail;
                double bay=ramp(.105,.47,inlet)*Math.clamp(-.065+.017*detail-shore,-.20,0);
                double spur=ramp(-.08,-.42,inlet)*ramp(-.042,.016,shore)*(.085+.064*cliff);
                cut+=band*(bay+spur);
            }
        }
        double inland=ramp(-.06,.16,land);
        if(inland>0 && h>0){
            // Long glacial lake basins with ragged shores and occasional emergent skerries.
            double low=cold*inland*ramp(0,.038,h)*ramp(.38,.17,h);
            if(low>0){
                double bowl=basins.getValue(x,0,z)+.18*detail;
                double island=ramp(.44,.74,detail);
                double bed=-.085+.046*detail+.15*island;
                cut+=low*ramp(.24,.44,bowl)*Math.min(0,bed-h);
            }
            // In the high country a broad floor replaces the narrow V at the valley axis.
            double alpine=inland*ramp(.32,.65,h)*ramp(1.85,1.35,h);
            double floor=.29+.13*h+.025*detail;
            cut+=alpine*(ramp(.18,.064,axis)*Math.min(0,floor-h)
                    +.105*ramp(.10,.19,axis)*ramp(.35,.21,axis));
        }
        mask=Math.clamp(mask,0,1);
        double local=Math.clamp(cut,-.72,.42);
        double above=h+local;
        // Anchor both coasts and lake beds to the original profile. Ease out before the build ceiling.
        double weight=ramp(-.105,.10,land)*ramp(.002,.155,above)*ramp(1.85,1.42,h)*ramp(.05,.30,stream);
        double signed=trunk.getValue(x,0,z);
        double distance=Math.abs(signed);
        double feeder=branch.compute(p);
        double channel=Tributaries.channel(distance,feeder);
        if(weight>0){
            double target=massif(p,above,axis,detail,distance,channel);
            // Reserve gentle foothills for settlements. Only mature ranges and the
            // continental interior can lift the ground by a full mountain height.
            if(target>above){
                double interior=ramp(.24,.47,land);
                weight*=.08+.92*(interior+(1-interior)*ramp(.25,.78,above));
            }
            local+=weight*(target-above);
        }
        double height=h+mask*Math.clamp(local,-1.25,1.10);
        double exposure=Math.clamp(alpha,0,1)*ramp(-.065,.13,land)
                *ramp(.045,.105,stream)*ramp(.003,.060,height)*ramp(1.85,1.42,h);
        // Extend the atlas into the narrow coastal band that the inland mask excludes.
        double fjord=mask*cold*ramp(-.265,-.155,land)*ramp(.13,.01,land)
                *ramp(-.19,-.045,h)*ramp(.87,.41,h)*ramp(.085,.245,stream);
        if(exposure>0 || fjord>0){
            double adjusted=height;
            if(exposure>0){
                double eroded=erosion(x,z,height,stream,signed,feeder,channel,detail);
                double base=height+exposure*(eroded-height);
                adjusted=EarthAtlas.adjust(x,z,base,temp,land,stream,exposure,detail,atlasSeed);
            }
            if(fjord>0)adjusted=EarthAtlas.fjord(x,z,adjusted,fjord,detail,atlasSeed);
            return old+Math.clamp(adjusted-h,-1.25,1.10);
        }
        return old+mask*Math.clamp(local,-1.25,1.10);
    }

    private double erosion(double x,double z,double height,double stream,double signed,double feeder,double channel,double detail){
        // Derivatives of the raw seeded field only. Neighbouring density caches may
        // belong to a different chunk and must never be sampled for a finite difference.
        double east=trunk.getValue(x+24,0,z),west=trunk.getValue(x-24,0,z);
        double south=trunk.getValue(x,0,z+24),north=trunk.getValue(x,0,z-24);
        double gx=(east-west)/48,gz=(south-north)/48;
        double slope=Math.sqrt(gx*gx+gz*gz+0.00000625);
        double dist=Math.abs(signed);
        double junction=ramp(.21,.02,dist)*ramp(.16,.015,feeder);
        // The signed curvature gives opposite responses on the two banks of a bend.
        double bend=Math.tanh((east+west+north+south-4*signed)*9)*Math.tanh(signed*18);
        double high=ramp(.14,.86,height);
        double spread=(1+.56*junction+.24*bend+.14*detail)*(1-.32*high);
        double bank=Math.min(dist/slope,channel/(.004+.24*slope));
        double run=Math.min(212*stream,bank)/spread;
        // Broad alluvial floors, then a low terrace and a concave footslope.
        // Away from wet channels the same divide can carry a hanging dry valley.
        double wet=ramp(.44,.16,stream);
        double floor=.020+.014*ramp(3,24,run)+.032*ramp(20,33,run)+.27*ramp(26,102,run);
        double plain=ramp(108,20,run)*wet;
        double cut=plain*Math.max(0,height-floor)*(.85-.22*high);
        // Project a sample part way downhill. This stretches smaller tributaries
        // across contours and makes their incision taper into the common valley floor.
        double shift=39*Math.tanh(signed/(58*slope))/slope;
        double u=x-gx*shift,v=z-gz*shift;
        double ravine=Math.abs(grain.getValue(u,0,v)+.13*detail);
        double rill=Math.abs(grain.getValue(-v*2.15,0,u*2.15)+.25*detail);
        double tributary=ramp(.29,.012,ravine);
        double grooves=.58*tributary+.25*ramp(.17,.015,rill)*(.40+.60*tributary)
                +.42*ramp(.23,.026,channel);
        double incision=grooves*ramp(6,42,run)*ramp(.12,.70,height)*(.055+.20*high);
        double fan=ramp(5,22,run)*ramp(50,22,run)*tributary*(.022+.022*high);
        return Math.max(.012,height-cut-incision+fan);
    }

    private double massif(FunctionContext p,double base,double glacial,double detail,double trunkDist,double fork){
        double x=p.blockX(),z=p.blockZ();
        double valley=spine.compute(p);
        double high=uplands.compute(p);
        // Long, asymmetric interfluves share their axis with the existing paired ranges.
        double province=glacier.getValue(z*.32,0,-x*.32);
        double belt=ramp(-.30,.42,province+.62*high);
        double crest=.226+.055*province+.024*detail;
        double side=valley-crest;
        double shoulder=Math.max(0,1-Math.abs(side)/(side<0?.21:.35));
        double ridge=shoulder*shoulder;
        double massif=ramp(.015,.38,high+.20*belt)*(.32+.68*belt);
        double plain=.045+.095*high+.036*province+.025*detail;
        double summit=.29+.58*high+.63*massif;
        // Each smaller ravine joins its parent at the same elevation. The trunk and
        // first feeders use the same seeded fields as the actual river network.
        double gully=Math.min(fork,.48*fork+.75*Math.abs(detail));
        double ravine=Math.min(gully,.63*gully+.58*Math.abs(grain.getValue(-z*2.35,0,x*2.35)));
        double drainage=.42*ramp(.012,.35,trunkDist)+.29*ramp(.008,.22,fork)
                +.19*ramp(.005,.135,gully)+.10*ramp(.002,.074,ravine);
        double floor=ramp(.017,.13,valley)*ramp(.012,.13,glacial);
        double rise=(.18*massif+summit*ridge)*(.21+.79*drainage)*(.28+.72*floor);
        double target=plain+rise+base*(.16+.38*floor)*(.58+.42*drainage);
        // Broad lowlands remain habitable. Preserve high peaks without a flat hard cap.
        double mix=.76+.12*massif;
        if(target>1.16)target=1.16+.52*Math.tanh((target-1.16)/.52);
        return base+mix*(Math.max(.022,target)-base);
    }
}
