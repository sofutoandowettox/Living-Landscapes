package bushify;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Reuse shared relief subexpressions within one scalar climate query. */
record PointMemo(int slot,DensityFunction input) implements DensityFunction.SimpleFunction {
    private static final int SLOTS=5;
    static final KeyDispatchDataCodec<PointMemo> CODEC=KeyDispatchDataCodec.of(RecordCodecBuilder.mapCodec(i->i.group(
        Codec.intRange(0,SLOTS-1).fieldOf("slot").forGetter(PointMemo::slot),
        HOLDER_HELPER_CODEC.fieldOf("input").forGetter(PointMemo::input)
    ).apply(i,PointMemo::new)));

    private static final ThreadLocal<List<PointCache<PointMemo>>> LAST=ThreadLocal.withInitial(()->
            IntStream.range(0,SLOTS).mapToObj(i->new PointCache<PointMemo>(1)).toList());

    public double compute(FunctionContext p){
        // NoiseChunk fills the flat grid at zero and performs its own caching.
        if(p instanceof SinglePointContext point && p.blockY()!=0)
            return LAST.get().get(slot).sample(this,point,false,(node,at)->node.input.compute(at));
        return input.compute(p);
    }
    public DensityFunction mapAll(Visitor visitor){return visitor.apply(new PointMemo(slot,input.mapAll(visitor)));}
    public double minValue(){return input.minValue();}
    public double maxValue(){return input.maxValue();}
    public KeyDispatchDataCodec<PointMemo> codec(){return CODEC;}
}
