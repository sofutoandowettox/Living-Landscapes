package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biomes;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;

final class Mosaic {
    private static BlockPos surface(WorldGenLevel w,int x,int z){
        int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        if(y<=w.getMinBuildHeight() || y+12>=w.getMaxBuildHeight()) return null;
        var p=new BlockPos(x,y,z);
        var state=w.getBlockState(p);
        if(!Woodland.soil(w.getBlockState(p.below())) || !(state.isAir() || state.is(Blocks.SHORT_GRASS))) return null;
        return p;
    }
    // Ocean biome tags survive terrain uplift. Decorate dry columns without changing the biome.
    static boolean island(WorldGenLevel w,BlockPos c){
        int x=c.getX(),z=c.getZ(),sea=w.getSeaLevel();
        if(c.getY()<sea && w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x-6,z-6)<=sea
                && w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x+6,z+6)<=sea
                && w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x-6,z+6)<=sea
                && w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x+6,z-6)<=sea)return false;
        long seed=w.getSeed()^0x704e21L;
        var r=RandomSource.create(FieldPlan.mix(seed^x*73428767L^z*912931L));
        var routes=Countryside.ROADS.get() && w.getLevel().getServer().getWorldData().worldGenOptions().generateStructures()
                ? VillageRoads.links(w,x,z):java.util.List.<VillageRoads.Link>of();
        boolean trees=Countryside.FOREST.get() && Countryside.AGES.get();
        boolean changed=false;
        for(int i=0;i<256;i++){
            int u=x-8+(i&15),v=z-8+(i>>4);
            var p=surface(w,u,v);
            if(p==null || p.getY()<=sea || !w.isEmptyBlock(p) || !w.isEmptyBlock(p.above())
                    || routes.stream().anyMatch(link->link.near(u,v,4)))continue;
            var b=w.getBiome(p);
            if(!b.is(BiomeTags.IS_OCEAN))continue;
            boolean cold=b.is(Biomes.COLD_OCEAN) || b.is(Biomes.DEEP_COLD_OCEAN)
                    || b.is(Biomes.FROZEN_OCEAN) || b.is(Biomes.DEEP_FROZEN_OCEAN);
            boolean shore=p.getY()<=sea+2 || Woodland.bank(w,p);
            double grove=Connector.noise(seed,u,v,26);
            double patch=Connector.noise(~seed,u,v,6);
            if(trees && !shore && grove>.32 && Math.abs(u-x)<=4 && Math.abs(v-z)<=4
                    && r.nextDouble()<.058*grove && w.getHeight(Heightmap.Types.MOTION_BLOCKING,u,v)==p.getY()
                    && routes.stream().noneMatch(link->link.near(u,v,7))){
                var tree=cold?new LocalTree(Blocks.SPRUCE_LOG,Blocks.SPRUCE_LEAVES,true)
                        :new LocalTree(Blocks.OAK_LOG,Blocks.OAK_LEAVES,false);
                var age=r.nextDouble()<.37?LeaningTree.Age.YOUNG:LeaningTree.Age.MATURE;
                if(LeaningTree.vintage(w,r,p,tree,age)){changed=true;continue;}
            }
            if(r.nextDouble()>.035+.48*patch*patch)continue;
            Block plant=shore?Bushify.SEDGE.get():patch>.68 && r.nextInt(5)==0?Bushify.HAZEL.get()
                    :grove>.5 && cold?(r.nextBoolean()?Blocks.FERN:Bushify.GRASS.get())
                    :r.nextInt(7)==0?Bushify.YARROW.get():Blocks.SHORT_GRASS;
            var state=plant.defaultBlockState();
            if(state.canSurvive(w,p))changed|=w.setBlock(p,state,2);
        }
        return changed;
    }

    static boolean place(WorldGenLevel w,RandomSource r,BlockPos c,boolean forest){
        if(!forest){
            if(Ecosystem.at(w.getBiome(c))!=Ecosystem.PASTURE || r.nextInt(36)!=0) return false;
            var p=surface(w,c.getX(),c.getZ());
            if(p==null || Woodland.bank(w,p)) return false;
            for(int i=-5;i<=5;i++) for(int j=-5;j<=5;j++){
                var q=surface(w,p.getX()+i,p.getZ()+j);
                if(q==null || Math.abs(q.getY()-p.getY())>2 ||
                    w.getHeight(Heightmap.Types.MOTION_BLOCKING,q.getX(),q.getZ())>q.getY()+1) return false;
            }
            return LeaningTree.grow(w,r,p,Direction.from2DDataValue(r.nextInt(4)),LocalTree.at(w,p),true);
        }
        boolean placed=bank(w,r,c);
        var region=Ecosystem.at(w.getBiome(c));
        if((region==Ecosystem.KARELIAN || region==Ecosystem.JAPANESE) && r.nextInt(9)==0){
            for(int n=0;n<3;n++){
                int x=c.getX()+r.nextInt(9)-4,z=c.getZ()+r.nextInt(9)-4;
                for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++){
                    if(Math.abs(dx)+Math.abs(dz)>1 || ((dx!=0 || dz!=0) && r.nextBoolean())) continue;
                    var p=surface(w,x+dx,z+dz);
                    if(p==null || !w.isEmptyBlock(p) || !w.isEmptyBlock(p.above()) || Woodland.bank(w,p)) continue;
                    w.setBlock(p,(r.nextBoolean()?Blocks.MOSSY_COBBLESTONE:Blocks.ANDESITE).defaultBlockState(),2);
                    if(dx==0 && dz==0 && r.nextBoolean()) w.setBlock(p.above(),Blocks.MOSS_CARPET.defaultBlockState(),2);
                    placed=true;
                }
            }
        }
        if(!Countryside.GLADES.get()) return placed;
        for(int i=-8;i<8;i++) for(int j=-8;j<8;j++){
            int x=c.getX()+i,z=c.getZ()+j;
            double open=Connector.opening(w.getSeed(),x,z);
            if(open<.44 || open>.83 || Math.floorMod(FieldPlan.mix(w.getSeed()^x*73428767L^z*912931L),100)>=18) continue;
            var p=surface(w,x,z);
            if(p==null || !w.isEmptyBlock(p) || !w.getBiome(p).is(Habitat.WOODS) ||
                    w.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z)>p.getY()+1) continue;
            Block plant=switch(region){
                case KARELIAN,TUNDRA -> Bushify.GRASS.get();
                case TROPICAL -> Bushify.BROMELIAD.get();
                case BIRCH,JAPANESE -> Bushify.BELL.get();
                default -> Bushify.YARROW.get();
            };
            var state=plant.defaultBlockState();
            if(state.canSurvive(w,p)) placed|=w.setBlock(p,state,2);
        }
        return placed;
    }

    static boolean bank(WorldGenLevel w,RandomSource r,BlockPos c){
        if(r.nextInt(4)!=0) return false;
        for(int t=0;t<24;t++){
            int x=c.getX()+r.nextInt(12)-6,z=c.getZ()+r.nextInt(12)-6;
            var p=surface(w,x,z);
            if(p==null || !Woodland.bank(w,p)) continue;
            var dir=Direction.from2DDataValue(r.nextInt(4));
            int length=3+r.nextInt(3);
            var end=p.relative(dir,length-1);
            if(!Connector.inside(c,end.getX(),end.getZ())) continue;
            boolean clear=true;
            for(int i=0;i<length;i++){
                var q=p.relative(dir,i);
                if(!w.isEmptyBlock(q) || !w.isEmptyBlock(q.above()) || !Woodland.soil(w.getBlockState(q.below()))){
                    clear=false;
                    break;
                }
            }
            if(!clear) continue;
            var wood=LocalTree.at(w,p).log().defaultBlockState().setValue(RotatedPillarBlock.AXIS,dir.getAxis());
            for(int i=0;i<length;i++){
                var q=p.relative(dir,i);
                w.setBlock(q,wood,2);
                if(r.nextBoolean()) w.setBlock(q.above(),Blocks.MOSS_CARPET.defaultBlockState(),2);
            }
            return true;
        }
        return false;
    }
}
