package bushify;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.function.ToDoubleBiFunction;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext;

/** FlatCache is a marker outside NoiseChunk, e.g. in the carver's biome sampler.
 * Only immutable point queries can be reused. Never retain a world on a worker. */
final class PointCache<F extends DensityFunction> {
    private WeakReference<F> owner=new WeakReference<>(null);
    private final SinglePointContext[] points;
    private final double[] values;

    PointCache(int size){
        points=new SinglePointContext[size];
        values=new double[size];
    }

    double sample(F field,SinglePointContext p,boolean horizontal,ToDoubleBiFunction<F,SinglePointContext> evaluate){
        if(!owner.refersTo(field)){
            Arrays.fill(points,null);
            owner=new WeakReference<>(field);
        }
        int hash=p.blockX()*73856093 ^ p.blockZ()*19349663 ^ (horizontal?0:p.blockY()*83492791);
        int i=(hash ^ (hash>>>16)) & (points.length-1);
        var hit=points[i];
        if(hit!=null && hit.blockX()==p.blockX() && hit.blockZ()==p.blockZ()
                && (horizontal || hit.blockY()==p.blockY()))return values[i];
        double result=evaluate.applyAsDouble(field,p);
        if(owner.refersTo(field)){
            points[i]=p;
            values[i]=result;
        }
        return result;
    }
}
