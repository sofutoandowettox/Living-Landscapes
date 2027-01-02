package bushify;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.carver.*;

final class Karst extends WorldCarver<CarverConfiguration> {
    private static final boolean CHECK=Boolean.getBoolean("bushify.qa.biomeCheck");
    private static final ResourceLocation SEED=ResourceLocation.parse("bushify:karst");
    Karst(){super(CarverConfiguration.CODEC.codec());}

    public boolean isStartChunk(CarverConfiguration config,RandomSource random){
        return Countryside.KARST.get();
    }

    // Use the same quart sampler as NoiseBasedChunkGenerator.applyCarvers. The
    // stored chunk palette can differ from this sampler near biome boundaries.
    private static Function<BlockPos,Holder<Biome>> cached(CarvingContext context,
            Function<BlockPos,Holder<Biome>> original){
        var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if(server==null || server.overworld()==null)return original;
        var level=server.overworld();
        var source=level.getChunkSource();
        var generator=source.getGenerator();
        if(source.randomState()!=context.randomState() ||
                generator.getClass()!=net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class)return original;
        var biomes=generator.getBiomeSource();
        var climate=context.randomState().sampler();
        // A climate tie can depend on the previous search. Only reuse consecutive
        // samples, never a result from before a different search.
        var manager=level.getBiomeManager().withDifferentSource(new net.minecraft.world.level.biome.BiomeManager.NoiseBiomeSource(){
            private long last;
            private Holder<Biome> value;
            public Holder<Biome> getNoiseBiome(int x,int y,int z){
                long key=BlockPos.asLong(x,y,z);
                if(value==null || last!=key){
                    last=key;
                    value=biomes.getNoiseBiome(x,y,z,climate);
                }
                return value;
            }
        });
        if(!CHECK)return manager::getBiome;
        return p->{
            var actual=manager.getBiome(p);
            var expected=original.apply(p);
            if(!actual.equals(expected))System.out.println("KARST_MISMATCH "+p);
            if(p.getX()==-102 && p.getY()==-18 && p.getZ()==180)System.out.println("KARST_RECHECK "+actual.equals(expected));
            return expected;
        };
    }

    public boolean carve(CarvingContext context,CarverConfiguration config,ChunkAccess chunk,
            Function<BlockPos,Holder<Biome>> biome,RandomSource random,Aquifer aquifer,
            ChunkPos start,CarvingMask mask){
        // Vanilla visits neighbouring start chunks too. Evaluate the shared field exactly once.
        if(!start.equals(chunk.getPos()) || !chunk.getAllReferences().isEmpty()
                || !chunk.getAllStarts().isEmpty() || chunk.getMinBuildHeight()>-40)return false;
        long seed=context.randomState().getOrCreateRandomFactory(SEED).at(0,0,0).nextLong();
        int level=config.y.sample(random,context);
        var p=new BlockPos.MutableBlockPos();
        Function<BlockPos,Holder<Biome>> sample=null;
        int air=0,water=0,wide=0;
        for(int x=start.getMinBlockX();x<=start.getMaxBlockX();x++)
        for(int z=start.getMinBlockZ();z<=start.getMaxBlockZ();z++){
            double warp=Connector.noise(seed,x,z,39)-.5;
            double main=Math.abs(Connector.noise(seed^123L,x,z,145)-.5+.09*warp)*165;
            double fork=Math.abs(Connector.noise(seed^321L,x,z,93)-.5+.13*warp)*128;
            if(main>36 && fork>36)continue;
            if(fork<main+4)fork+=Math.max(0,.52-Connector.noise(seed^421L,x,z,132))*95;
            // Round the saddle where tributaries meet, retaining the original waterline.
            double distance=Math.min(main,fork);
            if(distance>36)continue;
            double hall=Math.clamp((Connector.noise(seed^801L,x,z,66)-.51)*3.7,0,1);
            // Keep a through gallery where two narrow branches just miss each other.
            double detail=Connector.noise(seed^88L,x,z,9);
            double width=8+22*hall+3*warp+4*(detail-.5);
            if(distance>=width)continue;
            double merge=Math.max(0,1-Math.abs(main-fork)/4);
            double radius=Math.max(0,distance-2.5*merge*merge);
            double arch=Math.sqrt(1-radius*radius/(width*width));
            int roof=level+(int)((15+17*hall+7*warp)*arch+detail*3);
            // Scalloped coves and sloping talus above a continuous low-water channel.
            double ledge=Connector.noise(seed^0x8431L,x,z,17);
            double bed=distance*.50-1.6+detail;
            double bank=bed-Math.max(0,ledge-.38)*2.1;
            double rubble=Connector.noise(seed^0x815bL,x,z,4);
            double slope=Math.clamp((radius/width-.48)*2.1,0,1);
            // Keep the old channel bed intact, including its supporting block.
            int floor=level+(int)Math.floor(bed<1?bed:bank<1?0:
                    Math.min(6,bank)+slope*(2+5*ledge+3*rubble));
            if(radius<5)floor=Math.min(floor,level+1);
            int limit=chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z)-18;
            roof=Math.min(roof,limit);
            if(roof-floor<3)continue;
            var base=chunk.getBlockState(p.set(x,floor-1,z));
            // Open into existing dry caves without pouring a river into the lower cavern.
            if(!base.is(config.replaceable) && (!base.isAir() || floor<=level))continue;
            if(sample==null)sample=cached(context,biome);
            if(!Caverns.ordinary(sample.apply(p.set(x,floor,z))))continue;
            // Join dry cavities across a thin stone partition, leaving thick roofs and aquifers intact.
            for(int dy=1;dy<=Math.min(7,limit-roof);dy++){
                var above=chunk.getBlockState(p.set(x,roof+dy,z));
                if(above.isAir()){
                    if(dy>1 && chunk.getBlockState(p.above()).isAir()
                            && Caverns.ordinary(sample.apply(p)))roof+=dy-1;
                    break;
                }
                if(!above.is(config.replaceable) || mask.get(x&15,roof+dy,z&15))break;
            }
            for(int y=floor;y<=roof;y++){
                p.set(x,y,z);
                if(mask.get(x&15,y,z&15))continue;
                var state=chunk.getBlockState(p);
                if(!state.is(config.replaceable) || y!=floor && !Caverns.ordinary(sample.apply(p)))continue;
                boolean wet=y<=level;
                chunk.setBlockState(p,(wet?Blocks.WATER:Blocks.CAVE_AIR).defaultBlockState(),false);
                mask.set(x&15,y,z&15);
                if(wet)water++;else air++;
            }
            // Surface only solid, freshly exposed banks. Never reskin a vein or drop gravel into a void.
            if(floor>level && chunk.getBlockState(p.set(x,floor,z)).is(Blocks.CAVE_AIR)
                    && Caverns.ordinary(sample.apply(p.set(x,floor-1,z)))){
                var ground=chunk.getBlockState(p);
                if((ground.is(Blocks.DEEPSLATE) || ground.is(Blocks.STONE) || ground.is(Blocks.TUFF))
                        && chunk.getBlockState(p.below()).is(config.replaceable)){
                    var cover=ledge<.28?Blocks.CLAY:rubble>.64?Blocks.GRAVEL:
                        rubble>.47?Blocks.COBBLED_DEEPSLATE:ledge>.58?Blocks.TUFF:null;
                    if(cover!=null)chunk.setBlockState(p,cover.defaultBlockState(),false);
                }
            }
            if(hall>.7)wide++;
        }
        if(air>0 && Boolean.getBoolean("bushify.qa.caves"))
            System.out.println("KARST x="+start.getMinBlockX()+" z="+start.getMinBlockZ()+" air="+air+" water="+water+" hall="+wide);
        return air+water>0;
    }
}
