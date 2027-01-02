package bushify;

public class CheckAtlas {
    static double value(double x, double z, int region, int seed) {
        return switch(region){
            case 0 -> EarthAtlas.adjust(x,z,.09,-.02,.26,.42,1,.04,seed);
            case 1 -> EarthAtlas.adjust(x,z,.18,-.56,.55,.42,1,.04,seed);
            case 2 -> EarthAtlas.adjust(x,z,1.22,.02,.17,.42,1,.04,seed);
            case 3 -> EarthAtlas.fjord(x,z,.08,1,.04,seed);
            case 4 -> EarthAtlas.adjust(x,z,.98,-.25,.42,.42,1,.04,seed);
            case 5 -> EarthAtlas.adjust(x,z,.25,-.11,.20,.42,1,.04,seed);
            case 6 -> EarthAtlas.adjust(x,z,.83,-.65,.42,.42,1,.04,seed);
            case 7 -> EarthAtlas.adjust(x,z,.64,-.36,.22,.42,1,.04,seed);
            case 8 -> EarthAtlas.adjust(x,z,.35,.05,.22,.42,1,.04,seed);
            case 9 -> EarthAtlas.adjust(x,z,.20,.02,.55,.42,1,.04,seed);
            case 10 -> EarthAtlas.adjust(x,z,.18,.43,.45,.42,1,.04,seed);
            case 11 -> EarthAtlas.adjust(x,z,.21,.18,.23,.42,1,.04,seed);
            default -> throw new AssertionError(region);
        };
    }
    private static void checkPointCache(){
        var first=net.minecraft.world.level.levelgen.DensityFunctions.constant(1);
        var second=net.minecraft.world.level.levelgen.DensityFunctions.constant(2);
        var cache=new PointCache<net.minecraft.world.level.levelgen.DensityFunction>(1);
        var high=new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(-32,96,12);
        var low=new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(-32,-12,12);
        var other=new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(32,96,12);
        if(cache.sample(first,high,true,(f,p)->1)!=1 ||
           cache.sample(first,low,true,(f,p)->{throw new AssertionError("Column miss");})!=1 ||
           cache.sample(first,other,true,(f,p)->3)!=3 ||
           cache.sample(second,other,false,(f,p)->4)!=4 ||
           cache.sample(second,high,false,(f,p)->p.blockY())!=96 ||
           cache.sample(second,low,false,(f,p)->p.blockY())!=-12)throw new AssertionError("Stale point");
    }
    private static void checkPointMemo(){
        var counter=new net.minecraft.world.level.levelgen.DensityFunction.SimpleFunction(){
            int calls;
            public double compute(FunctionContext p){calls++;return p.blockY();}
            public double minValue(){return -64;}
            public double maxValue(){return 320;}
            public net.minecraft.util.KeyDispatchDataCodec<? extends net.minecraft.world.level.levelgen.DensityFunction> codec(){
                throw new UnsupportedOperationException();
            }
        };
        var a=new PointMemo(0,counter);
        var b=new PointMemo(1,counter);
        var p=new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(0,32,1);
        var q=new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(0,33,1);
        if(a.compute(p)!=32 || b.compute(p)!=32 || a.compute(p)!=32 || counter.calls!=2
              || a.compute(q)!=33 || counter.calls!=3)throw new AssertionError("Wrong memo reuse");
        var other=new PointMemo(0,net.minecraft.world.level.levelgen.DensityFunctions.constant(50));
        if(other.compute(q)!=50 || a.compute(q)!=33 || counter.calls!=4)throw new AssertionError("Graph collision");
    }
    public static void main(String[] args) {
        var output=System.out;
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        checkPointCache();
        checkPointMemo();
        int n=0;
        double max=0;
        int[] pitches={1280,1472,2048,1536,2432,1664,1920,1792,1088,1728,2016,1216};
        for(int region=0;region<pitches.length;region++) {
            int pitch=pitches[region];
            double min=Double.POSITIVE_INFINITY,peak=Double.NEGATIVE_INFINITY;
            for(int seed:new int[]{0,-812735,35441}){
                for(int k=-10;k<=10;k++) for(int phase=0;phase<=1;phase++){
                    double edge=pitch*(k+phase*.25);
                    for(double axis:new double[]{edge,-2345.25,0,799.875}){
                        double errX=Math.abs(value(edge-1e-5,axis,region,seed)-value(edge+1e-5,axis,region,seed));
                        double errZ=Math.abs(value(axis,edge-1e-5,region,seed)-value(axis,edge+1e-5,region,seed));
                        max=Math.max(max,Math.max(errX,errZ));
                        if(!(max<1e-5))throw new AssertionError("Atlas seam "+edge);
                        double y=value(edge,axis,region,seed);
                        min=Math.min(min,y);
                        peak=Math.max(peak,y);
                        n+=2;
                    }
                }
            }
            if(peak-min<.08 || (region==3 && (min>=0 || peak<.35)))
                throw new AssertionError("Missing relief "+region);
        }
        for(int i=-1000;i<=1000;i++){
            int x=i*29999,z=i*18777;
            if(EarthAtlas.fjord(x,z,-.11,1,0,i)>-.11 || EarthAtlas.fjord(x,z,.1,0,0,i)!=.1 ||
               EarthAtlas.adjust(x,z,.22,.02,.4,0,1,.1,i)!=.22 ||
               EarthAtlas.adjust(x,z,.22,.02,0,.4,1,.1,i)!=.22 ||
               EarthAtlas.adjust(x,z,.22,.02,.4,.4,0,.1,i)!=.22)throw new AssertionError("Mask");
            double y=value(x,z,Math.floorMod(i,pitches.length),i);
            if(!Double.isFinite(y) || y!=value(x,z,Math.floorMod(i,pitches.length),i))throw new AssertionError("Repeat");
        }
        output.println("Seam probes="+n+" max difference in blocks="+128*max);
    }
}
