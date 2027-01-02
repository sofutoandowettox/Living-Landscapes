package bushify;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.registries.DeferredBlock;

final class CaveGarden extends BushBlock {
    private static final MapCodec<CaveGarden> CODEC=simpleCodec(CaveGarden::new);
    private static final VoxelShape LOW=box(1,0,1,15,5,15), HIGH=box(2,0,2,14,12,14);
    private static final DeferredBlock<Block> GNEISS=stone("gneiss",MapColor.STONE);
    private static final DeferredBlock<Block> GREEN=stone("serpentinite",MapColor.COLOR_GREEN);
    private static final DeferredBlock<CaveGarden> MAIDEN=herb("maidenhair",0);
    private static final DeferredBlock<CaveGarden> SPLEEN=herb("spleenwort",0);
    private static final DeferredBlock<CaveGarden> LIVER=herb("liverwort",0);
    private static final DeferredBlock<CaveGarden> MYCENA=herb("mycena",6);

    private CaveGarden(Properties p){super(p);}
    protected MapCodec<CaveGarden> codec(){return CODEC;}
    protected boolean mayPlaceOn(BlockState floor,BlockGetter world,BlockPos pos){
        return super.mayPlaceOn(floor,world,pos) || floor.is(GNEISS.get()) || floor.is(GREEN.get())
            || floor.is(Blocks.CLAY) || floor.is(Blocks.CALCITE) || floor.is(Blocks.STONE)
            || floor.is(Blocks.DEEPSLATE) || floor.is(Blocks.ANDESITE) || floor.is(Blocks.TUFF)
            || floor.is(Blocks.GRANITE) || floor.is(Blocks.DIORITE);
    }
    protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
        return this==LIVER.get() || this==MYCENA.get()?LOW:HIGH;
    }
    private static DeferredBlock<CaveGarden> herb(String id,int light){
        var b=Bushify.BLOCKS.register(id,()->new CaveGarden(Properties.of().mapColor(MapColor.PLANT)
            .noCollission().instabreak().sound(SoundType.MOSS_CARPET).lightLevel(s->light)));
        Bushify.ITEMS.registerSimpleBlockItem(b);
        return b;
    }
    private static DeferredBlock<Block> stone(String id,MapColor color){
        var b=Bushify.BLOCKS.register(id,()->new Block(Properties.ofFullCopy(Blocks.STONE).mapColor(color)));
        Bushify.ITEMS.registerSimpleBlockItem(b);
        return b;
    }
    static void register(){
        masonry("gneiss",MapColor.STONE);
        masonry("serpentinite",MapColor.COLOR_GREEN);
    }
    private static void masonry(String id,MapColor color){
        stone("polished_"+id,color);
        var bricks=stone(id+"_bricks",color);
        Bushify.ITEMS.registerSimpleBlockItem(Bushify.BLOCKS.register(id+"_brick_slab",
            ()->new SlabBlock(Properties.ofFullCopy(Blocks.STONE).mapColor(color))));
        Bushify.ITEMS.registerSimpleBlockItem(Bushify.BLOCKS.register(id+"_brick_stairs",
            ()->new StairBlock(bricks.get().defaultBlockState(),Properties.ofFullCopy(Blocks.STONE).mapColor(color)){}));
    }

    static boolean place(WorldGenLevel w,BlockPos origin){
        boolean flora=Countryside.BOTANICA.get(),stone=Countryside.MATERIALS.get();
        if((!flora && !stone) || w.getMinBuildHeight()>-40)return false;
        int x0=origin.getX()&~15,z0=origin.getZ()&~15;
        long seed=w.getSeed();
        var r=RandomSource.create(FieldPlan.mix(seed^origin.asLong()^0x9ae701L));
        var probe=new BlockPos.MutableBlockPos();
        int rocks=0,plants=0;
        // Seek a bank first, then sample exposed shelves. Never scan an entire section.
        for(int i=0;i<18;i++){
            int x=x0+2+r.nextInt(12),z=z0+2+r.nextInt(12);
            int y=i<10?-28:r.nextInt(67)-37;
            boolean wet=w.getBlockState(probe.set(x,y,z)).is(Blocks.WATER);
            if(!wet){
                if(!w.isEmptyBlock(probe))continue;
                int low=y-7;
                while(y>low && w.isEmptyBlock(probe.set(x,y,z)))y--;
                if(!Caverns.rock(w,probe))continue;
            }
            if(!Caverns.ordinary(w.getBiome(probe)) || w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,x,z)<y+12)continue;
            Block material=Connector.noise(seed^0x34971L,x,z,47)>.61?GREEN.get():GNEISS.get();
            Block plant=wet?(r.nextBoolean()?MAIDEN.get():LIVER.get()):(r.nextBoolean()?MYCENA.get():SPLEEN.get());
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
                if(dx*dx+dz*dz>4+r.nextInt(3))continue;
                var base=new BlockPos(x+dx,y,z+dz);
                if(!wet && w.isEmptyBlock(base))base=base.below();
                var p=base.above();
                if(!w.isEmptyBlock(p) || !(Caverns.rock(w,base) || w.getBlockState(base).is(Blocks.MOSS_BLOCK))
                        || !Caverns.ordinary(w.getBiome(base)) || !Caverns.ordinary(w.getBiome(p)))continue;
                if(stone && Caverns.rock(w,base) && r.nextInt(5)!=0){
                    if(w.setBlock(base,material.defaultBlockState(),2))rocks++;
                    var below=base.below();
                    if(r.nextBoolean() && Caverns.rock(w,below) && Caverns.ordinary(w.getBiome(below))
                            && w.setBlock(below,material.defaultBlockState(),2))rocks++;
                }
                if(flora && r.nextInt(4)==0 && plant.defaultBlockState().canSurvive(w,p)
                        && w.setBlock(p,plant.defaultBlockState(),2))plants++;
            }
            if(rocks+plants>0)break;
        }
        if(rocks+plants>0 && Boolean.getBoolean("bushify.qa.caves"))
            System.out.println("CAVE_GARDEN x="+x0+" z="+z0+" rock="+rocks+" plant="+plants);
        return rocks+plants>0;
    }
}
