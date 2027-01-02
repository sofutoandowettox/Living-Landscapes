package bushify;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Zero preserves old tufts and player plantings. 1..4 lean south, west, north, east. */
final class WindGrass extends Bushify.Shrub {
    private static final IntegerProperty WIND=IntegerProperty.create("wind",0,4);
    private static final MapCodec<WindGrass> CODEC=simpleCodec(WindGrass::new);
    WindGrass(Properties p){
        super(p);
        registerDefaultState(defaultBlockState().setValue(WIND,0));
    }
    protected MapCodec<WindGrass> codec(){return CODEC;}
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(WIND);
    }

    // Warped wave fronts in world coordinates. Their local normal gives the direction of growth.
    static double phase(long seed,int x,int z){
        double a=.21*x+.073*z,b=.21*z-.073*x;
        double along=switch((int)FieldPlan.mix(seed)&3){case 0->a;case 1->b;case 2->-a;default->-b;};
        return along+12*Connector.noise(seed^0xf374aL,x,z,52)+1.9*Connector.noise(seed^0x892c1L,x,z,16);
    }
    static int direction(long seed,int x,int z){
        double dx=phase(seed,x+3,z)-phase(seed,x-3,z);
        double dz=phase(seed,x,z+3)-phase(seed,x,z-3);
        return Math.abs(dx)>Math.abs(dz)?dx>0?4:2:dz>0?1:3;
    }
    static boolean crest(long seed,int x,int z,int density){
        int roll=Math.floorMod(FieldPlan.mix(seed^x*73428767L^z*912931L^0x89cb23L),100);
        if(roll>=density)return false;
        double band=Math.cos(phase(seed,x,z));
        return band>.05 && roll<density*band*(.26+.73*Connector.noise(seed^0x357abL,x,z,35));
    }
    static boolean meadow(WorldGenLevel w,BlockPos p){
        var b=w.getBiome(p);
        return b.is(Habitat.MEADOW) && !b.is(Habitat.WOODS) && !b.is(Habitat.WET)
                && !b.is(BiomeTags.IS_RIVER) && !b.is(BiomeTags.IS_BEACH);
    }
    static BlockState wild(Block plant,WorldGenLevel w,BlockPos p){
        var state=plant.defaultBlockState();
        if(!(plant instanceof WindGrass) || !Countryside.WIND.get() || w.getLevel().dimension()!=Level.OVERWORLD
                || !meadow(w,p))return state;
        return state.setValue(WIND,direction(w.getSeed(),p.getX(),p.getZ()));
    }
}
