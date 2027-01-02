package bushify;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.tags.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** One independent pass after canopy and trails. No live-world lookups or shared mutable state. */
final class ForestFloor {
    private final WorldGenLevel w;
    private final BlockPos center;
    private final long seed;
    private final List<VillageRoads.Link> roads;
    private final List<BlockPos> soil=new ArrayList<>(), shade=new ArrayList<>();
    private final double damp,age;
    static boolean enabled(){
        return Countryside.DEADWOOD.get() || Countryside.MOSS.get() || Countryside.LITTER.get() || Countryside.FUNGI.get();
    }
    static boolean place(WorldGenLevel w,BlockPos center){
        return new ForestFloor(w,center).scatter();
    }
    private ForestFloor(WorldGenLevel w,BlockPos c){
        this.w=w;center=c;
        seed=FieldPlan.mix(w.getSeed()^c.getX()*73428767L^c.getZ()*912931L^0x6a247cL);
        age=Countryside.AGES.get()?ForestStand.age(w.getSeed(),c.getX(),c.getZ(),w.getBiome(c),
                Connector.opening(w.getSeed(),c.getX(),c.getZ())):.5;
        damp=Math.clamp(Connector.sample(w,c).moisture()*.7+
            Connector.noise(w.getSeed()^0x56b1,c.getX(),c.getZ(),30)*.3,0,1);
        roads=Countryside.ROADS.get() && w.getLevel().getServer().getWorldData().worldGenOptions().generateStructures()
            ? VillageRoads.links(w,c.getX(),c.getZ()):List.of();
    }
    private boolean free(BlockPos p){
        int x=p.getX(),z=p.getZ();
        if(!Connector.inside(center,x,z))return false;
        for(var link:roads)if(link.near(x,z,4))return false;
        var state=w.getBlockState(p);
        return state.isAir() || state.is(Blocks.SHORT_GRASS);
    }
    private boolean floor(BlockPos p){
        return free(p) && Woodland.soil(w.getBlockState(p.below())) && !Woodland.bank(w,p);
    }
    private boolean scatter(){
        for(int i=-7;i<=6;i++)for(int j=-7;j<=6;j++){
            int x=center.getX()+i,z=center.getZ()+j;
            int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            if(y<w.getSeaLevel()-5 || y>=w.getMaxBuildHeight()-12)continue;
            var p=new BlockPos(x,y,z);
            if(!floor(p))continue;
            var b=w.getBiome(p);
            if(b.is(BiomeTags.IS_RIVER) || !(b.is(Habitat.WOODS)||b.is(Habitat.JUNGLE)))continue;
            soil.add(p);
            int top=w.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z);
            if(top>y+1 && w.getBlockState(p.atY(top-1)).is(BlockTags.LEAVES))shade.add(p);
        }
        if(soil.isEmpty())return false;
        boolean changed=false;
        if(Countryside.DEADWOOD.get()){
            var r=RandomSource.create(seed);
            double decay=Countryside.AGES.get()?age:Connector.noise(w.getSeed()^0x781acL,center.getX(),center.getZ(),37);
            double gap=Connector.opening(w.getSeed(),center.getX(),center.getZ());
            if(gap<.82 && r.nextDouble()<.19+.57*decay){
                int kind=r.nextInt(10);
                for(int n=0;n<18 && !changed;n++){
                    var p=soil.get(r.nextInt(soil.size()));
                    if(kind<4)changed=fallen(p,Direction.from2DDataValue(r.nextInt(4)),4+r.nextInt(5),r);
                    else if(kind<7)changed=snag(p,4+r.nextInt(5),r);
                    else{
                        changed=w.setBlock(p,Bushify.STUMP.get().defaultBlockState(),2);
                        if(changed)report("stump",p,1);
                    }
                }
            }
        }
        if(Countryside.MOSS.get())changed|=moss(RandomSource.create(seed^43917));
        if(Countryside.FUNGI.get())changed|=fungi(RandomSource.create(seed^83041));
        if(Countryside.LITTER.get())changed|=litter(RandomSource.create(seed^19287));
        return changed;
    }
    private BlockState wood(Block log,Direction d){
        return log.defaultBlockState().setValue(RotatedPillarBlock.AXIS,d.getAxis());
    }
    private boolean fallen(BlockPos p,Direction d,int length,RandomSource r){
        var side=d.getClockWise();
        int gaps=0;
        for(int i=0;i<length;i++){
            var q=p.relative(d,i);
            if(!free(q))return false;
            if(!Woodland.soil(w.getBlockState(q.below()))){
                if(i==0 || i==length-1 || ++gaps>1 || !w.isEmptyBlock(q.below()) ||
                    !Woodland.soil(w.getBlockState(q.below(2))))return false;
            }
        }
        var back=p.relative(d,-1);
        if(!floor(back) || !free(p.above()) || !free(p.above(2)) || !free(back.above())
            || !free(p.relative(side)) || !free(p.relative(side,-1)))return false;
        var log=LocalTree.at(w,p).log();
        for(int i=0;i<length;i++)w.setBlock(p.relative(d,i),wood(log,d),2);
        w.setBlock(back,Blocks.ROOTED_DIRT.defaultBlockState(),2);
        w.setBlock(back.above(),Blocks.ROOTED_DIRT.defaultBlockState(),2);
        w.setBlock(p.above(),wood(log,Direction.UP),2);
        w.setBlock(p.above(2),wood(log,Direction.UP),2);
        for(int sign:new int[]{-1,1}){
            var root=p.relative(side,sign);
            w.setBlock(root,wood(log,side),2);
            if(free(root.above()) && r.nextBoolean())w.setBlock(root.above(),Blocks.ROOTED_DIRT.defaultBlockState(),2);
        }
        var twig=p.relative(d,length-2).relative(side,r.nextBoolean()?1:-1);
        if(free(twig))w.setBlock(twig,wood(log,side),2);
        for(int i=1;i<length;i++){
            var q=p.relative(d,i).above();
            if(r.nextDouble()<damp*.65 && w.isEmptyBlock(q))w.setBlock(q,Blocks.MOSS_CARPET.defaultBlockState(),2);
        }
        report("fallen",p,length);
        return true;
    }
    private boolean snag(BlockPos p,int h,RandomSource r){
        for(int i=1;i<=h;i++)if(!w.isEmptyBlock(p.above(i)))return false;
        var d=Direction.from2DDataValue(r.nextInt(4));
        var branch=p.above(h-2).relative(d);
        if(!free(branch))return false;
        var log=LocalTree.at(w,p).log();
        for(int i=0;i<h;i++)w.setBlock(p.above(i),wood(log,Direction.UP),2);
        w.setBlock(branch,wood(log,d),2);
        if(h>=6 && free(branch.above()))w.setBlock(branch.above(),wood(log,Direction.UP),2);
        var stub=p.above(h-4).relative(d.getOpposite());
        if(h>=5 && free(stub))w.setBlock(stub,wood(log,d),2);
        report("snag",p,h);
        return true;
    }
    private boolean moss(RandomSource r){
        if(damp<.25)return false;
        int n=0;
        for(var p:shade){
            if(r.nextDouble()>damp*(.42+.56*age) || !floor(p))continue;
            for(var d:Direction.Plane.HORIZONTAL){
                var trunk=p.relative(d);
                var state=w.getBlockState(trunk);
                if(!state.is(BlockTags.LOGS) || !w.getBlockState(trunk.above()).is(state.getBlock())
                    || !Woodland.soil(w.getBlockState(trunk.below())))continue;
                int height=1+r.nextInt(3);
                for(int i=0;i<height;i++){
                    var q=p.above(i);
                    if(!free(q) || !w.getBlockState(trunk.above(i)).is(state.getBlock()))break;
                    w.setBlock(q,Bushify.MOSS.get().defaultBlockState().setValue(ForestDecor.Moss.FACE,d.getOpposite()),2);
                    n++;
                }
                break;
            }
            if(n>=8)break;
        }
        return n>0;
    }
    private boolean fungi(RandomSource r){
        if(shade.isEmpty() || r.nextDouble()>damp*(.21+.52*age))return false;
        for(int n=0;n<6;n++){
            var c=shade.get(r.nextInt(shade.size()));
            var patch=new ArrayList<BlockPos>();
            for(var q:soil){
                int dx=c.getX()-q.getX(),dz=c.getZ()-q.getZ();
                if(dx*dx+dz*dz>14 || Math.abs(c.getY()-q.getY())>1 || !floor(q))continue;
                if(r.nextInt(5)==0)patch.add(q);
            }
            if(patch.size()<3)continue;
            var fungus=r.nextInt(3)==0?Blocks.RED_MUSHROOM:Blocks.BROWN_MUSHROOM;
            int count=Math.min(8,patch.size());
            for(int i=0;i<count;i++){
                var q=patch.get(i);
                w.setBlock(q.below(),Blocks.PODZOL.defaultBlockState(),2);
                w.setBlock(q,fungus.defaultBlockState(),2);
            }
            report("fungi",patch.getFirst(),count);
            return true;
        }
        return false;
    }
    private boolean litter(RandomSource r){
        int n=0;
        for(var p:shade){
            double fall=Connector.noise(w.getSeed()^0xf072,p.getX(),p.getZ(),6);
            if(r.nextDouble()>Math.max(0,fall-.25)*(.36+.60*age) || !floor(p))continue;
            w.setBlock(p,Bushify.LITTER.get().defaultBlockState(),2);
            n++;
        }
        return n>0;
    }
    private static void report(String kind,BlockPos p,int size){
        if(Boolean.getBoolean("bushify.qa.forest"))System.out.println("FLOOR_SITE "+kind+" "+p+" size="+size);
    }
}
