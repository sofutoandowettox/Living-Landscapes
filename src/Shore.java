package bushify;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

final class Shore {
    private record Edge(BlockPos land,Direction inland){}
    static boolean marine(Holder<Biome> b){
        return b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_BEACH) || b.is(Biomes.STONY_SHORE);
    }
    static boolean natural(BlockState b){
        return Woodland.soil(b) || b.is(Blocks.SAND) || b.is(Blocks.GRAVEL) || b.is(Blocks.STONE)
                || b.is(Blocks.GRANITE) || b.is(Blocks.ANDESITE) || b.is(Blocks.DIORITE) || b.is(Blocks.TUFF);
    }
    static boolean place(WorldGenLevel w,BlockPos c){
        int sea=w.getSeaLevel(),x=c.getX()-8,z=c.getZ()-8;
        if(!marine(w.getBiome(c)))return false;
        // Reject open water and dry uplands before scanning the shoreline.
        boolean dry=false,wet=false;
        for(int i=1;i<16;i+=4)for(int j=1;j<16;j+=4){
            int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x+i,z+j);
            if(y>sea)dry=true;
            if(y==sea && w.getBlockState(new BlockPos(x+i,sea-1,z+j)).is(Blocks.WATER))wet=true;
        }
        if(!wet || !dry)return false;
        var routes=Countryside.ROADS.get() && w.getLevel().getServer().getWorldData().worldGenOptions().generateStructures()
                ? VillageRoads.links(w,x+8,z+8):List.<VillageRoads.Link>of();
        for(var link:routes)if(link.near(x+8,z+8,17))return false;
        var edges=new ArrayList<Edge>();
        for(int i=0;i<16;i++)for(int j=0;j<16;j++){
            var p=new BlockPos(x+i,sea-1,z+j);
            if(!w.getBlockState(p).is(Blocks.WATER) || !w.isEmptyBlock(p.above())
                    || w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x+i,z+j)!=sea)continue;
            for(var d:Direction.Plane.HORIZONTAL){
                var land=p.relative(d);
                if(!Connector.inside(c,land.getX(),land.getZ()) || !natural(w.getBlockState(land)))continue;
                int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,land.getX(),land.getZ());
                if(y<sea || y>sea+24 || !natural(w.getBlockState(land.atY(y-1))))continue;
                edges.add(new Edge(land.atY(y),d));
            }
        }
        if(edges.isEmpty())return false;
        long seed=w.getSeed()^0x5eaf12L;
        var r=RandomSource.create(FieldPlan.mix(seed^x*73428767L^z*912931L));
        boolean changed=false;
        double rough=Connector.noise(seed,x+8,z+8,42);
        if(Countryside.CRAGS.get()){
            for(var e:edges)changed|=ledge(w,c,e,seed);
            if(r.nextDouble()<.35+.63*rough){
                int target=rough>.54?2:1;
                for(int i=0;i<12 && target>0;i++){
                    var e=edges.get(r.nextInt(edges.size()));
                    if(boulder(w,c,e,r)){target--;changed=true;}
                }
            }
        }
        if(Countryside.DEADWOOD.get() && r.nextDouble()<.68-.45*rough){
            for(int i=0;i<14;i++){
                var e=edges.get(r.nextInt(edges.size()));
                if(driftwood(w,c,e,r))return true;
            }
        }
        return changed;
    }

    private static boolean ledge(WorldGenLevel w,BlockPos c,Edge e,long seed){
        boolean changed=false;
        for(int i=0;i<5;i++){
            var q=e.land.relative(e.inland,i);
            int x=q.getX(),z=q.getZ();
            if(!Connector.inside(c,x,z))break;
            int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
            if(y<w.getSeaLevel()+2+i || y>w.getSeaLevel()+24 || !w.isEmptyBlock(q.atY(y+1)))continue;
            double band=Connector.noise(seed,x,z,9);
            if(band<.24)continue;
            for(int depth=0;depth<Math.min(5,y-w.getSeaLevel());depth++){
                var p=q.atY(y-depth);
                if(!natural(w.getBlockState(p)))break;
                Block rock=band>.72?Blocks.GRANITE:((y-depth)>>2 & 1)==0?Blocks.STONE:Blocks.ANDESITE;
                changed|=w.setBlock(p,rock.defaultBlockState(),2);
            }
        }
        return changed;
    }

    private static boolean boulder(WorldGenLevel w,BlockPos c,Edge e,RandomSource r){
        var p=e.land;
        if(p.getY()>w.getSeaLevel()+2 || !w.isEmptyBlock(p) || !w.isEmptyBlock(p.above()))return false;
        var side=e.inland.getClockWise();
        int width=1+r.nextInt(2),height=r.nextInt(3)==0?3:2;
        Block stone=r.nextBoolean()?Blocks.ANDESITE:Blocks.STONE;
        int n=0;
        for(int i=-width;i<=width;i++)for(int j=0;j<=2;j++){
            var q=p.relative(side,i).relative(e.inland,j);
            if(!Connector.inside(c,q.getX(),q.getZ()))continue;
            int dy=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,q.getX(),q.getZ())-p.getY();
            if(dy<0 || dy>1 || !natural(w.getBlockState(q.above(dy).below())))continue;
            double radius=i*i/(double)(width*width)+j*j*.42;
            int top=height-(int)(radius+r.nextDouble()*.65);
            for(int k=dy;k<top;k++){
                var a=q.above(k);
                if(!w.isEmptyBlock(a))break;
                w.setBlock(a,(r.nextInt(5)==0?Blocks.TUFF:stone).defaultBlockState(),2);
                n++;
            }
        }
        if(n>0)report("rock",p,n);
        return n>0;
    }

    private static boolean driftwood(WorldGenLevel w,BlockPos c,Edge e,RandomSource r){
        var p=e.land;
        if(p.getY()>w.getSeaLevel()+2)return false;
        var d=r.nextBoolean()?e.inland.getClockWise():e.inland.getCounterClockWise();
        int length=3+r.nextInt(5);
        var start=p.relative(d,-r.nextInt(length));
        for(int i=0;i<length;i++){
            var q=start.relative(d,i);
            if(!Connector.inside(c,q.getX(),q.getZ()) || !w.isEmptyBlock(q) || !w.isEmptyBlock(q.above())
                    || !natural(w.getBlockState(q.below())))return false;
        }
        var site=Connector.sample(w,p);
        boolean pine=site.cold() || r.nextBoolean();
        Block bark=pine?Blocks.SPRUCE_LOG:Blocks.OAK_LOG,wood=pine?Blocks.STRIPPED_SPRUCE_LOG:Blocks.STRIPPED_OAK_LOG;
        for(int i=0;i<length;i++){
            var q=start.relative(d,i);
            w.setBlock(q,(i==0 || r.nextInt(4)==0?bark:wood).defaultBlockState().setValue(RotatedPillarBlock.AXIS,d.getAxis()),2);
        }
        var snag=start.relative(d,1).relative(e.inland);
        if(Connector.inside(c,snag.getX(),snag.getZ()) && w.isEmptyBlock(snag) && natural(w.getBlockState(snag.below())))
            w.setBlock(snag,bark.defaultBlockState().setValue(RotatedPillarBlock.AXIS,e.inland.getAxis()),2);
        report("wood",start,length);
        return true;
    }
    private static void report(String kind,BlockPos p,int n){
        if(Boolean.getBoolean("bushify.qa.coast"))System.out.println("COAST_SITE "+kind+" "+p+" size="+n);
    }
}
