package bushify;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.util.RandomSource;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

final class Caverns {
    private static final TagKey<Biome> CAVES=TagKey.create(Registries.BIOME,ResourceLocation.parse("c:is_cave"));
    private static final TagKey<Biome> UNDERGROUND=TagKey.create(Registries.BIOME,ResourceLocation.parse("c:is_underground"));
    // Leave specialised cave biomes, including modded ones, to their own features.
    static boolean ordinary(Holder<Biome> b){
        var key=b.unwrapKey().orElse(null);
        if(key==null || b.is(CAVES) || b.is(UNDERGROUND))return false;
        String ns=key.location().getNamespace();
        return (ns.equals("minecraft") || ns.equals("regions_unexplored") || ns.equals("natures_spirit"))
            && !b.is(Biomes.DEEP_DARK)
            && !b.is(Biomes.LUSH_CAVES)
            && !b.is(Biomes.DRIPSTONE_CAVES);
    }
    static boolean rock(WorldGenLevel w,BlockPos p){
        var s=w.getBlockState(p);
        return s.is(Blocks.STONE)||s.is(Blocks.DEEPSLATE)||s.is(Blocks.TUFF)
            ||s.is(Blocks.ANDESITE)||s.is(Blocks.DIORITE)||s.is(Blocks.GRANITE);
    }
    static boolean place(WorldGenLevel w,BlockPos origin){
        if(w.getLevel().dimension()!=Level.OVERWORLD)return false;
        var chunk=w.getChunk(origin);
        if(!chunk.getAllReferences().isEmpty() || !chunk.getAllStarts().isEmpty())return false;
        boolean shapes=geometry(w,origin);
        return CaveGarden.place(w,origin) || shapes;
    }
    private static boolean geometry(WorldGenLevel w,BlockPos origin){
        if(!Countryside.CAVES.get())return false;
        var chunk=w.getChunk(origin);
        boolean dressed=false;
        if(Countryside.KARST.get() && w.getMinBuildHeight()<=-40){
            dressed=soften(w,chunk);
            dressed|=banks(w,origin);
        }
        var r=RandomSource.create(FieldPlan.mix(w.getSeed()^origin.asLong()^0x243b3L));
        for(int i=0;i<3;i++){
            int x=chunk.getPos().getMinBlockX()+5+r.nextInt(6);
            int z=chunk.getPos().getMinBlockZ()+5+r.nextInt(6);
            int top=Math.min(48,w.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z)-20);
            int bottom=Math.max(-52,w.getMinBuildHeight()+5);
            if(top<=bottom+6)continue;
            var p=new BlockPos.MutableBlockPos();
            for(int y=top-r.nextInt(6);y>bottom+3;y-=4){
                if(!w.isEmptyBlock(p.set(x,y,z)))continue;
                while(y>bottom && w.isEmptyBlock(p.set(x,y-1,z)))y--;
                if(y<=bottom || !rock(w,p.set(x,y-1,z)))continue;
                int h=1;
                while(h<=15 && y+h<=top && w.isEmptyBlock(p.set(x,y+h,z)))h++;
                if(h<6 || h>15 || y+h>top || !rock(w,p) || !ordinary(w.getBiome(p.set(x,y,z))))continue;
                if(form(w,new BlockPos(x,y,z),h,r.nextBoolean(),r.nextInt(3)))return true;
            }
        }
        return dressed;
    }

    // A neighbouring structure vetoes carving for its whole chunk. Round the exposed
    // ceiling on our side only, without modifying the waterline or narrowing low passages.
    private static boolean soften(WorldGenLevel w,net.minecraft.world.level.chunk.ChunkAccess chunk){
        var pos=chunk.getPos();
        int placed=0;
        var p=new BlockPos.MutableBlockPos();
        for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
            int dx=dir.getStepX(),dz=dir.getStepZ();
            var other=w.getChunk(pos.x+dx,pos.z+dz,
                net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_REFERENCES,false);
            if(other==null || other.getAllReferences().isEmpty() && other.getAllStarts().isEmpty())continue;
            for(int t=0;t<16;t++){
                int x=pos.getMinBlockX()+(dx==0?t:dx>0?15:0);
                int z=pos.getMinBlockZ()+(dz==0?t:dz>0?15:0);
                if(!chunk.getBlockState(p.set(x,-20,z)).is(Blocks.CAVE_AIR)
                        || !rock(w,p.relative(dir)))continue;
                double amount=Connector.noise(w.getSeed()^0x7ad51L,x,z,7);
                int reach=3+(int)(amount*4);
                // Grow each stratum from its attachment. Keep the river and two blocks
                // of headroom clear, and leave at least three open cells beyond each ledge.
                int fold=(int)(amount*5);
                double spur=Connector.noise(w.getSeed()^0x19bdaL,x,z,5);
                int along=dx==0?x:z;
                long fracture=w.getSeed()^0x95abL^(dx==0?z:x);
                int foot=-25+(int)(Connector.noise(fracture,along,3,3)*3.5);
                for(int h=foot;h<=-8;h++){
                    int band=Math.floorMod(h+fold,8);
                    double joint=Connector.noise(fracture,along,h,3);
                    double chip=Connector.noise(~fracture,along,h,2);
                    double base=Math.max(0,1-Math.abs(h-foot-2)*.21);
                    double shelf=amount*3+spur*2-Math.min(band,8-band)*.6;
                    int depth=Math.min(5,(int)(Math.max(shelf,base*(4.4-amount*2))
                            +3.8*(joint-.5)+1.9*(chip-.5)));
                    if(depth<1 || !rock(w,p.set(x+dx,h,z+dz)))continue;
                    int clear=0;
                    while(clear<depth+3 && chunk.getBlockState(p.set(x-clear*dx,h,z-clear*dz)).isAir())clear++;
                    depth=Math.min(depth,clear-3);
                    for(int i=0;i<depth;i++){
                        p.set(x-i*dx,h,z-i*dz);
                        if(!chunk.getBlockState(p).is(Blocks.CAVE_AIR) || !ordinary(w.getBiome(p)))break;
                        var stone=band==0 && depth>1?Blocks.TUFF:
                            h<=foot+2 && i>0?Blocks.COBBLED_DEEPSLATE:Blocks.DEEPSLATE;
                        if(!w.setBlock(p,stone.defaultBlockState(),2))break;
                        placed++;
                    }
                }
                for(int d=0;d<reach;d++){
                    int u=x-d*dx,v=z-d*dz;
                    if(!chunk.getBlockState(p.set(u,-20,v)).is(Blocks.CAVE_AIR))break;
                    int y=-19;
                    while(y<11 && chunk.getBlockState(p.set(u,y,v)).is(Blocks.CAVE_AIR))y++;
                    if(y< -15 || y>=11 || !rock(w,p))continue;
                    int drop=Math.min(y+18,1+(reach-d)*(reach-d)/4);
                    for(int j=1;j<=drop;j++){
                        p.set(u,y-j,v);
                        if(!ordinary(w.getBiome(p)) || !w.getBlockState(p.below()).isAir())break;
                        var stone=y-j>=0?Blocks.STONE:(y-j+2)%7==0?Blocks.TUFF:Blocks.DEEPSLATE;
                        if(!w.setBlock(p,stone.defaultBlockState(),2))break;
                        placed++;
                    }
                }
            }
        }
        if(placed>0 && Boolean.getBoolean("bushify.qa.caves"))System.out.println("KARST_RIM "+placed);
        return placed>0;
    }

    // Sample the waterline in this chunk only, with small colonies around each hit.
    private static boolean banks(WorldGenLevel w,BlockPos origin){
        int x0=origin.getX()&~15,z0=origin.getZ()&~15;
        var r=RandomSource.create(FieldPlan.mix(w.getSeed()^origin.asLong()^0xe832L));
        int count=0;
        for(int i=0;i<20;i++){
            var water=new BlockPos(x0+2+r.nextInt(12),-28,z0+2+r.nextInt(12));
            if(!w.getBlockState(water).is(Blocks.WATER) || !w.isEmptyBlock(water.above())
                    || !ordinary(w.getBiome(water)))continue;
            for(var side:net.minecraft.core.Direction.Plane.HORIZONTAL){
                var p=water.relative(side);
                if(!rock(w,p) || !w.isEmptyBlock(p.above()) || !ordinary(w.getBiome(p))
                        || !ordinary(w.getBiome(p.above())))continue;
                w.setBlock(p,(r.nextInt(4)==0?Blocks.CLAY:Blocks.MOSS_BLOCK).defaultBlockState(),2);
                var plant=switch(r.nextInt(5)){
                    case 0 -> Blocks.AZALEA;
                    case 1 -> Blocks.FERN;
                    case 2 -> Blocks.FLOWERING_AZALEA;
                    default -> Blocks.MOSS_CARPET;
                };
                if(plant.defaultBlockState().canSurvive(w,p.above()))w.setBlock(p.above(),plant.defaultBlockState(),2);
                count++;
            }
            if(r.nextInt(3)!=0)continue;
            var roof=water.above();
            while(roof.getY()<12 && w.isEmptyBlock(roof))roof=roof.above();
            if(roof.getY()<water.getY()+7 || !rock(w,roof))continue;
            int len=1+r.nextInt(5);
            for(int j=1;j<=len;j++){
                var p=roof.below(j);
                if(!ordinary(w.getBiome(p)))break;
                var vine=len==1?Blocks.HANGING_ROOTS.defaultBlockState():
                    (j==len?Blocks.CAVE_VINES:Blocks.CAVE_VINES_PLANT).defaultBlockState()
                        .setValue(net.minecraft.world.level.block.CaveVines.BERRIES,j==len || r.nextInt(4)==0);
                if(!vine.canSurvive(w,p))break;
                w.setBlock(p,vine,2);
                count++;
            }
        }
        if(count>0 && Boolean.getBoolean("bushify.qa.caves"))System.out.println("KARST_PLANTS "+count);
        return count>0;
    }

    private static boolean form(WorldGenLevel w,BlockPos root,int height,boolean rotate,int shape){
        // A span needs two grounded feet. Otherwise use a single flared pillar.
        if(shape==0)for(int side:new int[]{-3,3}){
            var foot=root.offset(rotate?0:side,0,rotate?side:0);
            if(!rock(w,foot.below()) || !w.isEmptyBlock(foot.above(3)))shape=1;
        }
        var shapeBlocks=new java.util.HashSet<BlockPos>();
        var supported=new java.util.ArrayDeque<BlockPos>();
        int phase=(int)(Connector.noise(w.getSeed()^0xbb42L,root.getX(),root.getZ(),48)*9);
        for(int u=-4;u<=4;u++)for(int v=-3;v<=3;v++){
            var base=root.offset(rotate?v:u,0,rotate?u:v);
            boolean grounded=rock(w,base.below());
            for(int h=0;h<height;h++){
                double t=(double)h/height;
                double a=shape==0?Math.abs(u)-3:u+.6*Math.sin(phase+t*4);
                double radius=switch(shape){
                    case 0 -> 1.15+.6*Math.max(0,1-h*.45)+3.5*Math.pow((double)h/(height-1),6);
                    case 1 -> .95+2.2*Math.pow(2*t-1,4);
                    default -> 4.3-h*1.35;
                };
                if(radius<=0 || a*a+v*v>radius*radius){
                    if(shape==2)break;
                    continue;
                }
                var p=base.above(h);
                if(!w.isEmptyBlock(p) || !ordinary(w.getBiome(p)))break;
                shapeBlocks.add(p);
                if(h==0 && grounded)supported.add(p);
            }
        }
        // Never leave detached pieces over a ravine or beyond a biome boundary.
        int count=0;
        while(!supported.isEmpty()){
            var p=supported.remove();
            if(!shapeBlocks.remove(p))continue;
            int layer=Math.floorMod(p.getY()+phase,7);
            var stone=layer==0?Blocks.TUFF:layer==1?Blocks.ANDESITE:
                p.getY()<0?Blocks.DEEPSLATE:layer==4?Blocks.DIORITE:Blocks.STONE;
            if(!w.isEmptyBlock(p) || !w.setBlock(p,stone.defaultBlockState(),2))continue;
            count++;
            if(Boolean.getBoolean("bushify.qa.caves"))System.out.println("CAVE_ROCK "+p+" "+stone);
            for(var side:net.minecraft.core.Direction.values()){
                var q=p.relative(side);
                if(shapeBlocks.contains(q))supported.add(q);
            }
        }
        if(count>0 && Boolean.getBoolean("bushify.qa.caves"))
            System.out.println("CAVE_FORM "+shape+" "+root+" height="+height+" blocks="+count);
        return count>0;
    }
}
