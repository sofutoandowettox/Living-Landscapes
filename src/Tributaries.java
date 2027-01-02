package bushify;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** One signed river signal for terrain, biomes and aquifers. */
record Tributaries(DensityFunction main, DensityFunction continents, NoiseHolder trunk, NoiseHolder branch, boolean horizontal)
        implements DensityFunction.SimpleFunction {
    static final KeyDispatchDataCodec<Tributaries> CODEC=KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i->i.group(
        HOLDER_HELPER_CODEC.fieldOf("main").forGetter(Tributaries::main),
        HOLDER_HELPER_CODEC.fieldOf("continents").forGetter(Tributaries::continents),
        NoiseHolder.CODEC.fieldOf("trunk").forGetter(Tributaries::trunk),
        NoiseHolder.CODEC.fieldOf("branch").forGetter(Tributaries::branch),
        com.mojang.serialization.Codec.BOOL.optionalFieldOf("horizontal",false).forGetter(Tributaries::horizontal)
    ).apply(i,Tributaries::new)));

    public KeyDispatchDataCodec<Tributaries> codec(){return CODEC;}
    public double minValue(){return Math.min(0,main.minValue());}
    public double maxValue(){return Math.max(0,main.maxValue());}
    public DensityFunction mapAll(Visitor visitor){
        return visitor.apply(new Tributaries(main.mapAll(visitor),continents.mapAll(visitor),
                visitor.visitNoise(trunk),visitor.visitNoise(branch),horizontal));
    }
    private static double smooth(double x,double from,double to){
        double t=Math.clamp((x-from)/(to-from),0,1);
        return t*t*(3-2*t);
    }
    static double channel(double valley,double feeder){
        return Math.min(valley,1.38*feeder+.16*valley);
    }
    private static final ThreadLocal<PointCache<Tributaries>> POINTS=ThreadLocal.withInitial(()->new PointCache<>(256));
    public double compute(FunctionContext p){
        if(p instanceof SinglePointContext point && p.blockY()!=0)
            return POINTS.get().sample(this,point,horizontal,Tributaries::calculate);
        return calculate(p);
    }
    private double calculate(FunctionContext p){
        double ridge=main.compute(p),dist=Math.abs(ridge);
        if(dist>=.44 || dist==0)return ridge;
        double x=p.blockX(),z=p.blockZ();
        double valley=Math.abs(trunk.getValue(x,0,z));
        double fork=channel(valley,Math.abs(branch.getValue(x,0,z)));
        if(fork>=.085)return ridge;
        double land=continents.compute(p);
        if(land<=-.17)return ridge;
        double reach=dist<.24?1-.01*smooth(dist,.15,.24):.99*smooth(dist,.44,.24);
        double width=fork<.010?1-.004*smooth(fork,0,.010)
                :fork<.029?.996-.166*smooth(fork,.010,.029):.83*smooth(fork,.085,.029);
        // Keep the main channel and the sign of the original ridge on both banks.
        return ridge*(1-.992*smooth(land,-.17,-.07)*reach*width);
    }
}
