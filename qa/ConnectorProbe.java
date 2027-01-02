package bushifyqa;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.fml.common.Mod;
import java.util.*;

@Mod("bushifyqa")
public class ConnectorProbe {
    boolean started;
    volatile boolean done;
    int ticks;
    public ConnectorProbe(){
        NeoForge.EVENT_BUS.addListener(this::client);
        if(Boolean.getBoolean("windwaves.debug"))NeoForge.EVENT_BUS.addListener(this::measureWind);
        if(Boolean.getBoolean("bushify.qa.weather"))NeoForge.EVENT_BUS.addListener(this::planes);
        NeoForge.EVENT_BUS.addListener(this::server);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,true,this::fog);
    }
    private final long[] frameTimes=new long[5000];
    private long previousFrame;
    private int count;
    void measureWind(net.neoforged.neoforge.client.event.RenderLevelStageEvent e){
        if(!gallery || e.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        long now=System.nanoTime();
        if(previousFrame!=0 && count<frameTimes.length)frameTimes[count++]=now-previousFrame;
        previousFrame=now;
    }
    void windStage(boolean active){
        if(count>0){
            Arrays.sort(frameTimes,0,count);
            System.out.println("WAVE_TIME active="+!active+" frames="+count+" median="+frameTimes[count/2]/1e6+" p95="+frameTimes[count*95/100]/1e6);
        }
        try{
            Class.forName("net.vibzz.immersivewind.config.ModConfig").getMethod("setEnableSwayingGrass",boolean.class).invoke(null,active);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
        previousFrame=count=0;
    }
    private long measured=-1;
    void planes(net.neoforged.neoforge.client.event.RenderLevelStageEvent e){
        if(e.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS)return;
        long t=Minecraft.getInstance().level.getDayTime();
        if(measured==t/40)return;
        measured=t/40;
        System.out.println("WEATHER_RENDER t="+t+" near="+com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart()
                +" far="+com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd());
    }
    private boolean observed;
    void fog(net.neoforged.neoforge.client.event.ViewportEvent.RenderFog e){
        if(!observed && e.isCanceled() && e.getMode()==net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN){
            float near=e.getNearPlaneDistance(),far=e.getFarPlaneDistance();
            if(!(near>=0 && near<far))throw new AssertionError("Invalid fog planes");
            System.out.println("ATMOSPHERE_RESULT near="+near+" far="+far);
            observed=true;
        }
    }
    private static final BlockPos WALL=new BlockPos(150,211,-3358);
    private static void checkLanterns(Level level){
        var id=BuiltInRegistries.BLOCK.getKey(level.getBlockState(WALL).getBlock());
        var tile=level.getBlockEntity(WALL);
        if(!id.toString().equals("amendments:wall_lantern") || tile==null
                || !level.getBlockState(WALL.east(2)).is(Blocks.LANTERN)
                || level.getBlockEntity(WALL.east(2))!=null
                || BuiltInRegistries.BLOCK_ENTITY_TYPE.containsKey(ResourceLocation.parse("immersivewind:lantern")))
            throw new AssertionError("Unexpected lantern registration "+id+" "+tile);
        System.out.println("LANTERNS_OK client="+level.isClientSide()+" wall="+id+" tile="+tile.getClass().getName());
    }
    private void checkIcons(Minecraft c){
        for(String id:List.of("ground_rose","woodland_rose","blooming_rose","hazel","rhododendron","ivory_rhododendron","young_spruce","royal_fern")){
            var stack=BuiltInRegistries.ITEM.get(ResourceLocation.parse("bushify:"+id)).getDefaultInstance();
            var model=(net.neoforged.neoforge.client.extensions.IBakedModelExtension)c.getItemRenderer().getModel(stack,null,null,0);
            var gui=model.applyTransform(net.minecraft.world.item.ItemDisplayContext.GUI,new com.mojang.blaze3d.vertex.PoseStack(),false);
            var hand=model.applyTransform(net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,new com.mojang.blaze3d.vertex.PoseStack(),false);
            var random=net.minecraft.util.RandomSource.create(1);
            var quads=gui.getQuads(null,null,random);
            int parts=hand.getQuads(null,null,random).size();
            System.out.println("ICON_CHECK "+id+" gui="+quads.size()+" hand="+parts+" sprite="+gui.getParticleIcon().contents().name());
            if(quads.size()!=1 || parts<2 || !gui.getParticleIcon().contents().name().getNamespace().equals("bushify"))
                throw new AssertionError("Invalid GUI or hand model for "+id);
        }
    }
    private String freshWorld;
    private volatile boolean gallery;
    private int frames;
    void client(ClientTickEvent.Post e){
        var c=Minecraft.getInstance();
        if (!started && c.screen!=null && c.getOverlay()==null){
            started=true;
            if(Boolean.getBoolean("bushify.qa.icons"))checkIcons(c);
            c.options.pauseOnLostFocus=false;
            c.options.renderDistance().set(4);
            c.options.simulationDistance().set(5);
            String n=freshWorld="Bushify"+System.currentTimeMillis();
            c.execute(()->c.createWorldOpenFlows().createFreshLevel(n,
                new LevelSettings(n,GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                new WorldOptions(Long.getLong("bushify.qa.seed",25L),true,false), a -> a.registryOrThrow(Registries.WORLD_PRESET)
                .getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),c.screen));
        }
        if(Boolean.getBoolean("bushify.qa.weather") && c.level!=null && c.player!=null && c.player.tickCount%40==0){
            var camera=c.gameRenderer.getMainCamera();
            var pos=camera.getBlockPosition();
            var fog=new net.neoforged.neoforge.client.event.ViewportEvent.RenderFog(
                net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN,net.minecraft.world.level.material.FogType.NONE,
                camera,0,180,192,com.mojang.blaze3d.shaders.FogShape.CYLINDER);
            var col=new net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor(camera,0,.5f,.5f,.5f);
            bushify.Atmosphere.fog(fog);
            bushify.Atmosphere.color(col);
            System.out.println("WEATHER_SAMPLE t="+c.level.getDayTime()+" pos="+pos+" sky="+c.level.getBrightness(LightLayer.SKY,pos)
                    +" biome="+c.level.getBiome(pos).unwrapKey()+" near="+fog.getNearPlaneDistance()+" red="+col.getRed()+" blue="+col.getBlue());
        }
        if(gallery && !done && c.player!=null && c.screen==null){
            c.options.hideGui=true;
            if(frames==0)c.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            int capture=Integer.getInteger("bushify.qa.captureTicks",140);
            if(frames==capture-10 && Boolean.getBoolean("bushify.qa.lanterns"))checkLanterns(c.level);
            if(Boolean.getBoolean("windwaves.debug")){
                if(frames==100 || frames==300)windStage(false);
                if(frames==200 || frames==400)windStage(true);
            }
            if(++frames==capture || (Boolean.getBoolean("windwaves.debug") && frames>=capture-100 && frames<capture && (capture-frames)%10==0))
                net.minecraft.client.Screenshot.grab(c.gameDirectory,c.getMainRenderTarget(),msg->System.out.println(msg));
            if(frames>=capture+20)done=true;
        }
        if(done && c.level!=null){
            c.level.disconnect();
            c.disconnect();
        } else if(done && !c.hasSingleplayerServer()) c.stop();
    }
    // Exercise both materials in the disposable QA world, independently of village placement.
    private void checkBridge(net.minecraft.server.level.ServerLevel level){
        if(!level.getServer().getWorldData().getLevelName().equals(freshWorld))throw new AssertionError("Expected disposable QA world");
        try{
            var type=Class.forName("bushify.RoadPlanner");
            var ctor=type.getDeclaredConstructors()[0];
            var stone=type.getDeclaredField("masonry");
            var run=type.getDeclaredMethod("run",bushify.VillageRoads.Link.class);
            ctor.setAccessible(true);stone.setAccessible(true);run.setAccessible(true);
            var spawn=level.getSharedSpawnPos();
            int x=spawn.getX()&~15,z=spawn.getZ()&~15,y=level.getSeaLevel();
            for(boolean masonry:new boolean[]{false,true}){
                for(int u=0;u<16;u++)for(int v=0;v<16;v++){
                    int a=x+u,b=z+v;
                    int top=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,a,b);
                    for(int h=Math.max(y+3,top);h>=y-5;h--){
                        Block block=h>=y?Blocks.AIR:h==y-5?Blocks.GRAVEL:v<2?Blocks.SAND:v>13?Blocks.RED_SAND:Blocks.WATER;
                        level.setBlock(new BlockPos(a,h,b),block.defaultBlockState(),2);
                    }
                }
                var road=ctor.newInstance(level,x,z,false,List.of());
                stone.setBoolean(road,masonry);
                run.invoke(road,new bushify.VillageRoads.Link(x+8,z-1,x+8,z+16));
                int lamps=0,braces=0,rails=0;
                for(int v=0;v<16;v++){
                    int walk=0;
                    for(int u=0;u<16;u++){
                        var p=new BlockPos(x+u,y,z+v);
                        var deck=level.getBlockState(p);
                        var below=level.getBlockState(p.below());
                        if(v<2 || v>13){
                            if(below.is(Blocks.DIRT_PATH)||below.is(Blocks.COARSE_DIRT))throw new AssertionError("Dirt on sand");
                            if(below.is(Blocks.SANDSTONE)||below.is(Blocks.CUT_SANDSTONE)||below.is(Blocks.SMOOTH_SANDSTONE)||
                               below.is(Blocks.RED_SANDSTONE)||below.is(Blocks.CUT_RED_SANDSTONE)||below.is(Blocks.SMOOTH_RED_SANDSTONE))walk++;
                        }else if(!deck.isAir() && level.isEmptyBlock(p.above()) && level.isEmptyBlock(p.above(2)))walk++;
                        if(level.getBlockState(p.above(2)).is(Blocks.LANTERN))lamps++;
                        if(below.is(masonry?Blocks.STONE_BRICK_STAIRS:Blocks.DARK_OAK_STAIRS) && !below.getFluidState().isEmpty())braces++;
                        var post=level.getBlockState(p.above());
                        if(post.is(masonry?Blocks.STONE_BRICK_WALL:Blocks.SPRUCE_FENCE)){
                            var connected=Block.updateFromNeighbourShapes(post,level,p.above());
                            if(connected.equals(post.getBlock().defaultBlockState()))throw new AssertionError("Detached rail "+p);
                            rails++;
                        }
                    }
                    if(walk<3)throw new AssertionError("Narrow crossing at "+v+" width "+walk);
                }
                System.out.println("BRIDGE_CHECK masonry="+masonry+" lamps="+lamps+" braces="+braces+" rails="+rails);
                if(lamps<2 || braces<4 || rails<12)throw new AssertionError("Missing details");
            }
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    void server(ServerTickEvent.Post e){
        if(done)return;
        ++ticks;
        if(ticks==25 && Boolean.getBoolean("bushify.qa.caves")){
            var server=e.getServer();
            var tab=BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.parse("bushify:landscapes"));
            tab.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(
                server.overworld().enabledFeatures(),true,server.registryAccess()));
            long expected=BuiltInRegistries.ITEM.keySet().stream().filter(k->k.getNamespace().equals("bushify")).count();
            if(expected==0 || tab.getDisplayItems().size()!=expected)throw new AssertionError("Incomplete tab");
            System.out.println("TAB_OK count="+expected);
        }
        String view=System.getProperty("bushify.qa.view");
        if(view!=null){
            var level=e.getServer().overworld();
            if(ticks<70 || gallery || level.players().isEmpty())return;
            if(!e.getServer().getWorldData().getLevelName().equals(freshWorld))throw new AssertionError("Expected disposable QA world");
            var player=level.players().getFirst();
            if(Boolean.getBoolean("bushify.qa.vision"))
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.NIGHT_VISION,1200,0,false,false));
            if(Boolean.getBoolean("bushify.qa.lanterns")){
                var id=ResourceLocation.parse("amendments:wall_lantern");
                var wall=BuiltInRegistries.BLOCK.get(id).defaultBlockState().setValue(
                        net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,net.minecraft.core.Direction.NORTH);
                level.setBlock(WALL.south(),Blocks.OAK_LOG.defaultBlockState(),3);
                level.setBlock(WALL,wall,3);
                level.setBlock(WALL.east(2).above(),Blocks.OAK_LOG.defaultBlockState(),3);
                level.setBlock(WALL.east(2),Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true),3);
                checkLanterns(level);
            }
            String[] pos=view.split(",");
            // Optional camera light for documenting dark caverns in the disposable world.
            if(Boolean.getBoolean("bushify.qa.light")){
                var light=BlockPos.containing(Double.parseDouble(pos[0]),Double.parseDouble(pos[1])+1,Double.parseDouble(pos[2]));
                for(var p:new BlockPos[]{light,light.east(4),light.east(6).south(3)})
                    if(level.isEmptyBlock(p))level.setBlock(p,Blocks.LIGHT.defaultBlockState(),2);
            }
            player.setGameMode(GameType.SPECTATOR);
            level.setDayTime(2500L);
            player.teleportTo(level,Double.parseDouble(pos[0]),Double.parseDouble(pos[1]),Double.parseDouble(pos[2]),
                    Float.parseFloat(pos[3]),Float.parseFloat(pos[4]));
            gallery=true;
            return;
        }
        if(Boolean.getBoolean("bushify.qa.botanica")){
            var level=e.getServer().overworld();
            if(ticks<70 || gallery || level.players().isEmpty())return;
            if(!e.getServer().getWorldData().getLevelName().equals(freshWorld))throw new AssertionError("Expected disposable QA world");
            var player=level.players().getFirst();
            var centre=player.blockPosition().atY(230);
            player.setGameMode(GameType.SPECTATOR);
            level.setDayTime(3200L);
            String[] plants={"maidenhair","spleenwort","liverwort","mycena"};
            for(int x=-14;x<=14;x++)for(int z=-8;z<=12;z++){
                var p=centre.offset(x,-1,z);
                level.setBlock(p,(z<1?Blocks.MOSS_BLOCK:Blocks.DEEPSLATE).defaultBlockState(),2);
                if(z==0 && x>=-4 && x<=3){
                    var b=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("bushify:"+plants[(x+4)/2]));
                    level.setBlock(p.above(),b.defaultBlockState(),2);
                }
                if(z==2){
                    String stone=x<0?"gneiss":"serpentinite";
                    String variant=Math.abs(x+(x<0?1:0))%6<2?stone+"_bricks":Math.abs(x+(x<0?1:0))%6<4?"polished_"+stone:stone;
                    var b=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("bushify:"+variant));
                    for(int j=1;j<=6;j++)level.setBlock(p.above(j),b.defaultBlockState(),2);
                }
            }
            player.teleportTo(level,centre.getX(),centre.getY()+.6,centre.getZ()-4.4,0,14);
            gallery=true;
            return;
        }
        if(Boolean.getBoolean("bushify.qa.shrubs")){
            var level=e.getServer().overworld();
            if(ticks<70 || gallery || level.players().isEmpty())return;
            if(!e.getServer().getWorldData().getLevelName().equals(freshWorld))throw new AssertionError("Expected disposable QA world");
            var player=level.players().getFirst();
            var centre=player.blockPosition().atY(205);
            player.setGameMode(GameType.SPECTATOR);
            level.setDayTime(2500L);
            for(int x=-12;x<=12;x++)for(int z=-6;z<=12;z++)
                level.setBlock(centre.offset(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
            if(Boolean.getBoolean("windwaves.debug")){
                for(int x=-11;x<=11;x++)for(int z=-3;z<=11;z++){
                    var p=centre.offset(x,0,z);
                    int k=Math.floorMod(x*41+z*13,23);
                    if(z==9){
                        level.setBlock(p,Blocks.OAK_LOG.defaultBlockState(),2);
                        for(int i=1;i<=3;i++)level.setBlock(p.above(i),Blocks.OAK_LEAVES.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true),2);
                    }else if(k==0)net.minecraft.world.level.block.DoublePlantBlock.placeAt(level,Blocks.TALL_GRASS.defaultBlockState(),p,2);
                    else level.setBlock(p,(k<3 ? Blocks.POPPY : k==4 ? BuiltInRegistries.BLOCK.get(ResourceLocation.parse("bushify:hazel"))
                            : k==5 ? Blocks.CORNFLOWER : Blocks.SHORT_GRASS).defaultBlockState(),2);
                }
                player.teleportTo(level,centre.getX()+.5,centre.getY()+.8,centre.getZ()-4.4,0,14);
                gallery=true;
                return;
            }
            if(Boolean.getBoolean("bushify.qa.blooms")){
                var root=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("bushify:root_ball")).defaultBlockState();
                var drops=Block.getDrops(root,level,centre,null);
                if(drops.size()!=1 || !drops.getFirst().is(Blocks.ROOTED_DIRT.asItem()) || drops.getFirst().getCount()!=1)
                    throw new AssertionError("Unexpected root ball drop "+drops);
                System.out.println("ROOT_DROP_OK "+drops);
                for(int i=0;i<2;i++)level.setBlock(centre.offset(-1,i,2),root,2);
                String[] row={"bushify:hazel","bushify:ground_rose","bushify:woodland_rose",
                        "bushify:blooming_rose","bushify:hazel"};
                for(int x=-2;x<=2;x++){
                    var b=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(row[x+2]));
                    level.setBlock(centre.offset(x,0,0),b.defaultBlockState(),2);
                    level.setBlock(centre.offset(x,0,-1),BuiltInRegistries.BLOCK.get(ResourceLocation.parse(
                            x%2==0?"minecraft:cornflower":"bushify:harebell")).defaultBlockState(),2);
                    if(x%2==0)for(int y=0;y<5;y++){
                        var p=centre.offset(x,y,2);
                        level.setBlock(p,Blocks.OAK_LOG.defaultBlockState(),2);
                        var moss=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("bushify:bark_moss")).defaultBlockState();
                        if(!moss.canSurvive(level,p.north()) || moss.canSurvive(level,p.south()))throw new AssertionError("Moss support");
                        if(y<3)level.setBlock(p.north(),moss,2);
                    }
                }
                if(Boolean.getBoolean("bushify.qa.overhead"))
                    player.teleportTo(level,centre.getX()+.5,centre.getY()+1.25,centre.getZ()+.5,0,90);
                else player.teleportTo(level,centre.getX()+.5,centre.getY()+.67,centre.getZ()-3.05,0,28);
                gallery=true;
                return;
            }
            String[] ids={"hazel","blooming_rose","woodland_rose","ground_rose"};
            for(int i=0;i<ids.length;i++){
                var block=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("bushify:"+ids[i]));
                level.setBlock(centre.offset(2*i-3,0,0),block.defaultBlockState(),2);
            }
            for(int x=-10;x<=10;x++)for(int z=2;z<=10;z++){
                if(Math.floorMod(23*x+7*z,5)<2)
                    level.setBlock(centre.offset(x,0,z),Blocks.SHORT_GRASS.defaultBlockState(),2);
            }
            player.teleportTo(level,centre.getX()+.5,centre.getY()-.12,centre.getZ()-3,0,16);
            gallery=true;
            return;
        }
        if(Boolean.getBoolean("bushify.qa.bridge")){
            if(started && ticks==30){checkBridge(e.getServer().overworld());done=true;}
            return;
        }
        if(Boolean.getBoolean("bushify.qa.performance")){
            if(verifyRow>=0)checkColumns(e.getServer().overworld());
            else if(ticks>=30)loadSurvey(e.getServer().overworld());
            return;
        }
        if(Boolean.getBoolean("bushify.qa.massif")){
            if(ticks>=30)surveyRelief(e.getServer().overworld(),ticks-30);
            return;
        }
        if(Boolean.getBoolean("bushify.qa.coast")){
            var level=e.getServer().overworld();
            int row=ticks-30;
            boolean pack=net.neoforged.fml.ModList.get().isLoaded("tectonic");
            int x=pack?-1728:1600,z=pack?-1216:-2368;
            if(row>=0 && row<22){
                int cx=(row<14?x:pack?768:-1696)>>4,cz=(row<14?z:pack?-3968:-1728)>>4;
                for(int i=0;i<(row<14?14:8);i++)level.getChunk(cx+i,cz+(row<14?row:row-14));
            }
            if(row==22){
                e.getServer().saveEverything(false,true,true);
                if(Boolean.getBoolean("bushify.qa.baseline")){done=true;return;}
            }
            if(row==23 && !level.players().isEmpty()){
                var player=level.players().getFirst();
                player.setGameMode(GameType.SPECTATOR);
                shore:for(int i=36;i<180;i++)for(int j=36;j<180;j++){
                    var p=new BlockPos(x+i,level.getSeaLevel()-1,z+j);
                    if(!level.getBlockState(p).is(Blocks.WATER) || !level.canSeeSky(p.above()))continue;
                    if(!level.getBiome(p).is(net.minecraft.tags.BiomeTags.IS_OCEAN)
                            && !level.getBiome(p).is(net.minecraft.tags.BiomeTags.IS_BEACH))continue;
                    if(!level.getBlockState(p.east()).isSolid() || !level.isEmptyBlock(p.above()))continue;
                    System.out.println("COAST_CAMERA "+p);
                    player.teleportTo(p.getX()+.5,p.getY()+4,p.getZ()+.5);
                    break shore;
                }
            }
            if(row==190){
                e.getServer().saveEverything(false,true,true);
                done=true;
            }
            return;
        }
        if(Boolean.getBoolean("bushify.qa.islands")){
            int row=ticks-30;
            if(row>=0 && row<10){
                int cx=row<5?-1216>>4:-1424>>4,cz=row<5?-388>>4:-173>>4;
                for(int i=-2;i<=2;i++)e.getServer().overworld().getChunk(cx+i,cz+row%5-2);
            }
            if(row==20)done=true;
            return;
        }
        if(Boolean.getBoolean("bushify.qa.weather")){
            var level=e.getServer().overworld();
            if(level.players().isEmpty()){ticks=0;return;}
            if(ticks==20){
                var p=level.players().getFirst();
                p.setGameMode(GameType.SPECTATOR);
                p.teleportTo(-746.5,91,-409.5);
            }
            if(ticks==160)level.setDayTime(6000);
            if(ticks==320)level.setDayTime(24000);
            if(ticks==480)done=true;
            return;
        }
        boolean terrain=Boolean.getBoolean("bushify.qa.terrain");
        int rows=terrain && !Boolean.getBoolean("bushify.qa.skipGrid")?16:0;
        // Spread the height survey and chunk requests across ticks for ModernFix's watchdog.
        if(ticks>=30 && ticks<30+rows){
            sampleGrid(e.getServer().overworld(),ticks-30);
            if(ticks==29+rows && Boolean.getBoolean("bushify.qa.gridOnly"))done=true;
            return;
        }
        boolean confluence=terrain && Boolean.getBoolean("bushify.qa.confluence");
        int surveyEnd=30+rows+(terrain?14:0)+(confluence?14:0)+sites.size();
        if(ticks>=30+rows && ticks<30+rows+sites.size()){
            var site=new ArrayList<>(sites.entrySet()).get(ticks-30-rows);
            var p=site.getValue();
            var world=e.getServer().overworld();
            world.getChunkAt(p);
            System.out.println("GEO_SITE "+site.getKey()+" "+p+" sea="+world.getBlockState(p.atY(world.getSeaLevel()-1)));
            return;
        }
        if(ticks>=30+rows && ticks<surveyEnd){
            int row=ticks-30-rows-sites.size();
            int x=row<14?Integer.getInteger("bushify.qa.terrainX",5):-38;
            int z=(row<14?Integer.getInteger("bushify.qa.terrainZ",-178):-229)+row%14;
            for(int i=0;i<14;i++)e.getServer().overworld().getChunk(x+i,z);
            return;
        }
        if(ticks==surveyEnd+180 && spring!=null){
            checkSpring(e.getServer().overworld());
            e.getServer().saveEverything(false,true,true);
            done=true;
            return;
        }
        if(ticks!=surveyEnd) return;
        var level=e.getServer().overworld();
        var origin=level.getSharedSpawnPos();
        boolean cutting=level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("bushify","cutting/reed")).isPresent();
        var loot=level.getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("bushify","loot_table/blocks/field_corn.json")).orElseThrow();
        try(var reader=loot.openAsReader()){
            boolean corn=reader.lines().anyMatch(s->s.contains("corn_delight:corn_seeds"));
            System.out.println("MODULE_RESULT cutting="+cutting+" corn="+corn);
        }catch(java.io.IOException ex){throw new RuntimeException(ex);}
        int plants=0,structures=0,water=0;
        var biomes=new TreeSet<String>();
        for(int i=-3;i<=3;i++) for(int j=-3;j<=3;j++){
            var chunk=level.getChunk((origin.getX()>>4)+i,(origin.getZ()>>4)+j);
            structures+=chunk.getAllStarts().size();
            var pos=chunk.getPos().getMiddleBlockPosition(80);
            biomes.add(level.getBiome(pos).unwrapKey().orElseThrow().location().toString());
            for(int x=-8;x<8;x++) for(int z=-8;z<8;z++){
                int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX()+x,pos.getZ()+z);
                var p=pos.offset(x,y-80,z);
                if(!level.getFluidState(p.below()).isEmpty()) water++;
                if(BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).getNamespace().equals("bushify")) plants++;
            }
        }
        System.out.println("CONNECTOR_RESULT chunks=49 origin="+origin+" structures="+structures+" water="+water+" plants="+plants+" biomes="+biomes);
        if(Boolean.getBoolean("bushify.qa.plots")) plots(level,origin);
        if(Boolean.getBoolean("bushify.qa.caves")) caves(level);
        if(Boolean.getBoolean("bushify.qa.lanes")) lanes(level);
        if(Boolean.getBoolean("bushify.qa.roads")) roads(level);
        if(Boolean.getBoolean("bushify.qa.terrain")) terrain(level);
        if(Boolean.getBoolean("bushify.qa.downs")) downs(level);
        if(Boolean.getBoolean("bushify.qa.forest"))forest(level);
        done=spring==null;
    }
    private void forest(net.minecraft.server.level.ServerLevel level){
        var src=level.getChunkSource();
        var biomes=src.getGenerator().getBiomeSource();
        var sampler=src.randomState().sampler();
        int best=-1,ox=0,oz=0;
        for(int x=-4096;x<=4096;x+=192)for(int z=-4096;z<=4096;z+=192){
            int score=0;
            for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++){
                var b=biomes.getNoiseBiome((x>>2)+i*10,20,(z>>2)+j*10,sampler);
                if(b.is(net.minecraft.world.level.biome.Biomes.FOREST)||b.is(net.minecraft.world.level.biome.Biomes.TAIGA)
                    || b.is(net.minecraft.world.level.biome.Biomes.BIRCH_FOREST))score++;
            }
            if(score>best){best=score;ox=x;oz=z;}
        }
        System.out.println("FOREST_SITE x="+ox+" z="+oz+" score="+best);
        int[] area=new int[3],covered=new int[3],trunks=new int[3];
        for(int i=-7;i<7;i++)for(int j=-7;j<7;j++){
            var chunk=level.getChunk((ox>>4)+i,(oz>>4)+j);
            for(int x=ox+i*16;x<ox+i*16+16;x++)for(int z=oz+j*16;z<oz+j*16+16;z++){
                int y=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,x,z);
                var p=new BlockPos(x,y,z);
                var b=level.getBiome(p);
                if(!b.is(net.minecraft.tags.BiomeTags.IS_FOREST) && !b.is(net.minecraft.tags.BiomeTags.IS_TAIGA))continue;
                double gap=bushify.ForestStand.open(level.getSeed(),x,z);
                int zone=gap>.82?2:gap>.42?1:0;
                area[zone]++;
                boolean canopy=false;
                for(int h=0;h<24;h++){
                    var state=chunk.getBlockState(p.below(h));
                    if(state.is(net.minecraft.tags.BlockTags.LEAVES))canopy=true;
                    if(state.is(net.minecraft.tags.BlockTags.LOGS) && chunk.getBlockState(p.below(h+1)).is(net.minecraft.tags.BlockTags.DIRT)){
                        trunks[zone]++;break;
                    }
                    if(state.is(net.minecraft.tags.BlockTags.DIRT)||state.is(Blocks.STONE))break;
                }
                if(canopy)covered[zone]++;
            }
        }
        System.out.println("FOREST_RESULT area="+Arrays.toString(area)+" covered="+Arrays.toString(covered)+" trunks="+Arrays.toString(trunks));
        level.getServer().saveEverything(false,true,true);
    }
    private void downs(net.minecraft.server.level.ServerLevel level){
        var src=level.getChunkSource();
        var gen=src.getGenerator();
        var state=src.randomState();
        int best=-1,ox=0,oz=0;
        for(int z=-4096;z<=4096;z+=128)for(int x=-4096;x<=4096;x+=128){
            if(!bushify.Downs.district(level.getSeed(),x,z))continue;
            var b=gen.getBiomeSource().getNoiseBiome(x>>2,20,z>>2,state.sampler());
            if(!bushify.Downs.eligible(b,80,level.getSeaLevel()))continue;
            int score=0;
            for(int i=-2;i<=2;i++) for(int j=-2;j<=2;j++){
                int a=x+i*48,c=z+j*48;
                if(!bushify.Downs.district(level.getSeed(),a,c))continue;
                var bio=gen.getBiomeSource().getNoiseBiome(a>>2,20,c>>2,state.sampler());
                if(bushify.Downs.eligible(bio,80,level.getSeaLevel()))score+=bio.is(net.minecraft.world.level.biome.Biomes.PLAINS)?4:3;
            }
            if(score>best){best=score;ox=x;oz=z;}
        }
        System.out.println("DOWNS_SITE x="+ox+" z="+oz+" score="+best);
        int hedges=0,walls=0,wheat=0,rape=0,oak=0,path=0,meadow=0,starts=0;
        for(int cx=(ox>>4)-10;cx<(ox>>4)+10;cx++)for(int cz=(oz>>4)-8;cz<(oz>>4)+14;cz++){
            var chunk=level.getChunk(cx,cz);
            starts+=chunk.getAllStarts().size();
            for(int a=cx*16;a<cx*16+16;a++)for(int c=cz*16;c<cz*16+16;c++){
                int y=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,a,c);
                var p=new BlockPos(a,y,c);
                if(chunk.getBlockState(p).is(Blocks.DIRT_PATH))path++;
                if(chunk.getBlockState(p).is(Blocks.OAK_LOG))oak++;
                if(chunk.getBlockState(p).is(Blocks.COBBLESTONE)||chunk.getBlockState(p).is(Blocks.MOSSY_COBBLESTONE))walls++;
                var s=chunk.getBlockState(p.above());
                if(s.getBlock() instanceof LeavesBlock && s.getValue(LeavesBlock.PERSISTENT))hedges++;
                String key=BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
                if(key.equals("bushify:field_wheat"))wheat++;
                if(key.equals("bushify:rapeseed"))rape++;
                if(key.startsWith("bushify:") && !key.equals("bushify:field_wheat") && !key.equals("bushify:rapeseed"))meadow++;
            }
        }
        System.out.println("DOWNS_RESULT hedges="+hedges+" walls="+walls+" wheat="+wheat+" rape="+rape+" oak="+oak+" paths="+path+" vegetation="+meadow+" starts="+starts);
        level.getServer().saveEverything(false,true,true);
    }
    private BlockPos spring,pool;
    private net.minecraft.core.Direction downhill;
    private void findSpring(net.minecraft.server.level.ServerLevel level,int cx,int cz){
        var chunk=level.getChunk(cx,cz);
        if(spring!=null)return;
        for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++){
            int top=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            for(int y=top;y>=top-4;y--){
                var p=new BlockPos(x,y,z);
                if(!chunk.getBlockState(p).is(Blocks.WATER)||!chunk.getBlockState(p.below()).is(Blocks.ANDESITE)) continue;
                for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    for(int len:new int[]{11,9,7}){
                    var q=p.relative(d,len);
                    if(q.getX()>>4!=cx || q.getZ()>>4!=cz)continue;
                    for(int drop=4;drop<=40;drop++){
                        var end=q.below(drop);
                        if(chunk.getFluidState(p.relative(d.getClockWise(),-1)).isSource())continue;
                        if(chunk.getBlockState(end).is(Blocks.WATER)&&chunk.getBlockState(end.below()).is(Blocks.GRAVEL)
                            && chunk.getBlockState(p.relative(d)).is(Blocks.WATER)
                            && chunk.getFluidState(p).isSource() && !chunk.getFluidState(p.relative(d)).isSource()){
                            spring=p;pool=end;downhill=d;return;
                            }
                        }
                    }
                }
            }
        }
    }
    private void checkSpring(net.minecraft.server.level.ServerLevel level){
        int columns=0,spill=0;
        int length=Math.abs(spring.getX()-pool.getX())+Math.abs(spring.getZ()-pool.getZ());
        int width=level.getFluidState(spring.relative(downhill.getClockWise())).isSource()?2:1;
        for(int i=0;i<length;i++){
            boolean wet=false;
            for(int y=pool.getY();y<=spring.getY();y++){
                var p=spring.relative(downhill,i).below(spring.getY()-y);
                if(level.getBlockState(p).is(Blocks.WATER))wet=true;
                for(int s:new int[]{-1,width}) if(i<length-1 && level.getBlockState(p.relative(downhill.getClockWise(),s)).is(Blocks.WATER))spill++;
            }
            if(wet) columns++;
        }
        System.out.println("FLOW_RESULT head="+spring+" pool="+pool+" length="+length+" width="+width+" wet="+columns+" spill="+spill+" ticks=180");
    }
    private void terrain(net.minecraft.server.level.ServerLevel level){
        var depth=ResourceLocation.parse("minecraft:worldgen/density_function/overworld/depth.json");
        System.out.println("TERRAIN_DEPTH "+level.getServer().getResourceManager().getResource(depth).orElseThrow().sourcePackId());

        checkValleys(level);
    }
    private final StringBuilder heights=new StringBuilder();
    private void surveyRelief(net.minecraft.server.level.ServerLevel level,int slice){
        var source=level.getChunkSource();
        var state=source.randomState();
        var gen=source.getGenerator();
        if(slice==0){
            state.router().depth().mapAll(fn->{if(fn instanceof bushify.Geography g)geo=g;return fn;});
            if(geo==null)throw new AssertionError("Missing terrain adapter");
        }
        if(slice<64){
            int z0=-5888+slice*64;
            for(int z=z0;z<z0+64;z+=8)for(int x=-3072;x<1024;x+=8){
                var p=new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x,80,z);
                double offset=geo.compute(p);
                if(!Double.isFinite(offset) || offset<geo.minValue() || offset>geo.maxValue())
                    throw new AssertionError("Invalid geography at "+x+","+z);
                int y=(int)Math.round(128*(1+offset));
                if(y<-256 || y>512)throw new AssertionError("Invalid offset");
                heights.append(y).append(x==1016?'\n':',');
                if(x%32!=0 || z%32!=0)continue;
                int top=gen.getBaseHeight(x,z,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,level,state);
                var b=gen.getBiomeSource().getNoiseBiome(x>>2,top>>2,z>>2,state.sampler());
                grid.append(x).append(',').append(z).append(',').append(top).append(',')
                    .append(b.unwrapKey().orElseThrow().location()).append('\n');
            }
            if(slice%8==7)System.out.println("MASSIF_SURVEY rows="+(slice+1)*8);
            return;
        }
        if(slice==64){
            try{
                java.nio.file.Files.writeString(java.nio.file.Path.of("massif.csv"),heights);
                java.nio.file.Files.writeString(java.nio.file.Path.of("ground.csv"),grid);
            }catch(java.io.IOException e){throw new RuntimeException(e);}
        }
        loadSurvey(level);
    }

    private int requested;
    // Fixed ground profiles shared with qa/earth_report.py, seed 25 in Homestead.
    private static final int[][] EARTH_SITES={
        {-608,-3072},{960,-3232},{160,-3328},{96,-2560},
        // Retest the previous fjord mouth across the whole 256 x 256 area.
        {-512,-5120},{-384,-5120},{-512,-5248},{-384,-5248}
    };
    private long startedAt,previous,slowest;
    private final List<ChunkPos> pending=new ArrayList<>();
    private final List<ChunkPos> survey=new ArrayList<>();
    private static final net.minecraft.server.level.TicketType<ChunkPos> SURVEY=
        net.minecraft.server.level.TicketType.create("bushifyqa",Comparator.comparingLong(ChunkPos::toLong));

    // Hold FULL tickets until the save, without blocking the server on missing chunks.
    private void loadSurvey(net.minecraft.server.level.ServerLevel level){
        var source=level.getChunkSource();
        long now=System.nanoTime();
        if(startedAt==0){
            startedAt=previous=now;
            System.out.println("SURVEY_START");
        }
        slowest=Math.max(slowest,now-previous);
        previous=now;
        if(now-startedAt>900_000_000_000L)throw new AssertionError("Survey stalled at "+requested);
        pending.removeIf(pos->source.getChunkNow(pos.x,pos.z)!=null);
        if(!pending.isEmpty())return;
        if(requested>0)System.out.println("SURVEY_READY chunks="+requested+" ms="+(now-startedAt)/1000000+" maxGapMs="+slowest/1000000);
        int regular=Boolean.getBoolean("bushify.qa.confluence")?392:196;
        int extra=requested-regular;
        boolean sites=Boolean.getBoolean("bushify.qa.sites");
        if(extra==0 || (sites && extra>0 && extra%64==0)){
            try{
                level.getServer().saveEverything(false,true,true);
            }finally{
                for(var pos:survey)source.removeRegionTicket(SURVEY,pos,0,pos);
            }
            survey.clear();
            if(!sites || extra==64*EARTH_SITES.length){
                if(Boolean.getBoolean("bushify.qa.columns"))verifyRow=0;
                else done=true;
                return;
            }
        }
        int x=requested<196?5:-38,z=(requested<196?-178:-229)+requested%196/14;
        int width=14;
        if(extra>=0){
            int[] centre=EARTH_SITES[extra/64];
            x=(centre[0]>>4)-4;
            z=(centre[1]>>4)-4+extra%64/8;
            width=8;
        }
        for(int i=0;i<width;i++){
            var pos=new ChunkPos(x+i,z);
            source.addRegionTicket(SURVEY,pos,0,pos);
            survey.add(pos);
            pending.add(pos);
        }
        requested+=width;
    }
    // Generic context bypasses all single-point caches, even for a repeated column.
    private record RawPoint(int blockX,int blockY,int blockZ)
            implements net.minecraft.world.level.levelgen.DensityFunction.FunctionContext {}
    private int verifyRow=-1;
    private long rawNs,scalarNs;
    // Keep this separate from chunk timing. Alternate order on identical, distinct columns.
    private void compareScalarRow(int z){
        double[] reference=new double[128];
        for(int pass=0;pass<2;pass++){
            boolean raw=(verifyRow&1)==pass;
            long start=System.nanoTime();
            for(int i=0;i<128;i++){
                int x=-3071+i*32;
                double result=raw?geo.compute(new RawPoint(x,80,z)):
                        geo.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x,80,z));
                if(pass==0)reference[i]=result;
                else if(Double.doubleToLongBits(reference[i])!=Double.doubleToLongBits(result))
                    throw new AssertionError("Cache changed offset at "+x+","+z);
            }
            if(verifyRow>=8){
                if(raw)rawNs+=System.nanoTime()-start;
                else scalarNs+=System.nanoTime()-start;
            }
        }
        if(verifyRow==39)System.out.println("SCALAR_CHECK count=4096 rawNs="+rawNs+" cachedNs="+scalarNs);
    }
    private void checkColumns(net.minecraft.server.level.ServerLevel level){
        var source=level.getChunkSource();
        var state=source.randomState();
        if(verifyRow==0){
            state.router().depth().mapAll(fn->{if(fn instanceof bushify.Geography g)geo=g;return fn;});
            if(geo==null)throw new AssertionError("Missing terrain adapter");
            if(!geo.horizontal())throw new AssertionError("Expected horizontal adapter");
            if(geo.atlasSeed()!=Double.hashCode(geo.glacier().getValue(513,0,-941)))
                throw new AssertionError("Atlas seed changed");
        }
        boolean earth=Boolean.getBoolean("bushify.qa.earth");
        int step=earth?32:128;
        int z=-5888+step*verifyRow;
        if(earth && verifyRow<40)compareScalarRow(z+1);
        for(int x=-3072;x<1024;x+=step){
            double reference=geo.compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x,0,z));
            if(x%128==0 && z%128==0)for(int y:new int[]{80,-48,300,80}){
                var p=new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x,y,z);
                if(Double.doubleToLongBits(geo.compute(p))!=Double.doubleToLongBits(reference)
                        || Double.doubleToLongBits(geo.compute(new RawPoint(x,y,z)))!=Double.doubleToLongBits(reference))
                    throw new AssertionError("Non-horizontal offset at "+p);
            }
            int top=source.getGenerator().getBaseHeight(x,z,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,level,state);
            grid.append(x).append(',').append(z).append(',').append(top).append(',')
                .append(Math.round(128*(1+reference)));
            if(earth){
                var p=new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x,0,z);
                var b=source.getGenerator().getBiomeSource().getNoiseBiome(x>>2,top>>2,z>>2,state.sampler());
                grid.append(',').append(geo.temperature().compute(p)).append(',').append(b.unwrapKey().orElseThrow().location())
                    .append(',').append(geo.continents().compute(p)).append(',').append(Math.abs(geo.river().compute(p)))
                    .append(',').append(geo.surface().compute(p)+.50375);
            }
            grid.append('\n');
        }
        if(++verifyRow==4096/step){
            try{
                java.nio.file.Files.writeString(java.nio.file.Path.of(earth?"earth.csv":"columns.csv"),grid.substring(grid.indexOf("\n")+1));
            }catch(java.io.IOException e){throw new RuntimeException(e);}
            System.out.println("COLUMNS_VERIFIED count="+verifyRow*verifyRow);
            done=true;
        }
    }
    private bushify.Geography geo;
    private final Map<String,BlockPos> sites=new TreeMap<>();
    private final Map<String,Double> scores=new HashMap<>();
    private void geography(int x,int z,int height){
        if(geo==null){grid.append(",,,,");return;}
        var p=new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x,80,z);
        double h=geo.surface().compute(p),land=geo.continents().compute(p),temp=geo.temperature().compute(p);
        double delta=128*(geo.compute(p)-h);
        h+=.50375;
        grid.append(',').append(land).append(',').append(temp).append(',').append(h).append(',').append(delta);
        String kind=null;
        if(land<0 && h>.02 && delta<-8 && height<62)kind="fjord";
        if(land>.12 && h>.04 && h<.32 && delta<-9 && height<62)kind="lake";
        if(land>.1 && h>.45 && delta<-10 && height>80)kind="valley";
        if(land<-.015 && h<.15 && delta>10 && height>76)kind="coast";
        if(kind!=null && Math.abs(delta)>scores.getOrDefault(kind,0.)){
            scores.put(kind,Math.abs(delta));
            sites.put(kind,new BlockPos(x,height,z));
        }
    }
    private final StringBuilder grid=new StringBuilder(Boolean.getBoolean("bushify.qa.massif")?"x,z,height,biome\n":Boolean.getBoolean("bushify.qa.region")?"x,z,height,biome,land,temp,h,delta\n":"x,z,height\n");
    private void sampleGrid(net.minecraft.server.level.ServerLevel level,int slice){
        var src=level.getChunkSource();
        var gen=src.getGenerator();
        var state=src.randomState();
        boolean region=Boolean.getBoolean("bushify.qa.region");
        if(region && slice==0)state.router().depth().mapAll(fn->{
            if(fn instanceof bushify.Geography g)geo=g;
            return fn;
        });
        int step=region?32:4;
        int first=(region?-4352:-2896)+slice*8*step;
        int left=region?-2048:-128;
        for(int z=first;z<first+8*step;z+=step) for(int x=left;x<left+128*step;x+=step){
            int h=gen.getBaseHeight(x,z,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,level,state);
            grid.append(x).append(',').append(z).append(',').append(h);
            if(region){
                var biome=gen.getBiomeSource().getNoiseBiome(x>>2,h>>2,z>>2,state.sampler());
                grid.append(',').append(biome.unwrapKey().orElseThrow().location());
                geography(x,z,h);
            }
            grid.append('\n');
        }
        if(slice!=15)return;
        try{
            java.nio.file.Files.writeString(java.nio.file.Path.of("terrain.csv"),grid);
        }catch(java.io.IOException e){throw new RuntimeException(e);}
        System.out.println("TERRAIN_GRID samples=16384");
    }
    private void checkValleys(net.minecraft.server.level.ServerLevel level){
        var src=level.getChunkSource();
        var gen=src.getGenerator();
        var state=src.randomState();
        int villages=0,starts=0;
        int ox=Integer.getInteger("bushify.qa.terrainX",5),oz=Integer.getInteger("bushify.qa.terrainZ",-178);
        for(int z=oz;z<oz+14;z++) for(int x=ox;x<ox+14;x++){
            var chunk=level.getChunk(x,z);
            findSpring(level,x,z);
            for(var entry:chunk.getAllStarts().entrySet()) if(entry.getValue().isValid()){
                starts++;
                var h=level.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(entry.getKey());
                if(h.is(net.minecraft.tags.StructureTags.VILLAGE)) villages++;
            }
        }
        System.out.println("TERRAIN_RESULT chunks=196 starts="+starts+" villages="+villages);
        if(Boolean.getBoolean("bushify.qa.confluence")){
            int wet=0;
            for(int z=-3664;z<-3440;z++)for(int x=-608;x<-384;x++){
                var block=level.getBlockState(new BlockPos(x,62,z));
                if(block.is(Blocks.WATER)||block.is(Blocks.ICE))wet++;
            }
            System.out.println("CONFLUENCE wet="+wet);
        }
        int minVillage=Integer.MAX_VALUE,maxVillage=Integer.MIN_VALUE;
        for(int z=-2880;z<=-2816;z+=16)for(int x=208;x<=272;x+=16){
            int h=gen.getBaseHeight(x+7,z+7,net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,level,state);
            minVillage=Math.min(minVillage,h);maxVillage=Math.max(maxVillage,h);
        }
        System.out.println("TERRAIN_VILLAGE range="+(maxVillage-minVillage)+" min="+minVillage+" max="+maxVillage);
        if(spring==null){
            int checks=0;
            for(int z=-181;z<-149 && spring==null && checks<60;z++)for(int x=-8;x<24 && spring==null && checks<60;x++){
                long v=level.getSeed()^(x*16)*73428767L^(z*16)*912931L^0x3721abL;
                if(Math.floorMod(bushify.FieldPlan.mix(v),100)>=16)continue;
                int low=999,high=-999;
                for(int i=0;i<4;i++)for(int j=0;j<4;j++){
                    int h=gen.getBaseHeight(x*16+i*4,z*16+j*4,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,level,state);
                    low=Math.min(low,h);high=Math.max(high,h);
                }
                if(high-low<7 || low<65)continue;
                checks++;
                findSpring(level,x,z);
            }
        }
        if(spring!=null){
            System.out.println("FLOW_START "+spring+" "+pool);
            level.getServer().getPlayerList().getPlayers().getFirst().teleportTo(spring.getX()+.5,spring.getY()+15,spring.getZ()+.5);
        }
    }

    private void roads(net.minecraft.server.level.ServerLevel level){
        var src=level.getChunkSource();
        var sampler=src.randomState().sampler();
        var generator=src.getGenerator();
        var spawn=level.getSharedSpawnPos();
        var tried=new HashSet<bushify.VillageRoads.Link>();
        for(int i=0;i<25;i++){
            int x=spawn.getX()+((i+3)%5-2)*768,z=spawn.getZ()+(((i+3)%25)/5-2)*768;
            var routes=bushify.VillageRoads.links(level,x,z);
            System.out.println("ROAD_SITES "+x+" "+z+" links="+routes.size());
            routes.sort(Comparator.comparingInt(link->link.x()==248 && link.z()==-2840 ? 0 : 1));
            for(var route:routes){
                if(!tried.add(route)) continue;
                for(int v=route.start()+64;v<route.end()-64;v+=5){
                    int u=route.middle(v),rx=route.sideways()?v:u,rz=route.sideways()?u:v;
                    var b=generator.getBiomeSource().getNoiseBiome(rx>>2,level.getSeaLevel()>>2,rz>>2,sampler);
                    if(!b.is(net.minecraft.tags.BiomeTags.IS_RIVER)) continue;
                    System.out.println("ROAD_CHECK "+route+" river="+rx+","+rz);
                    int villages=0;
                    for(var pos:List.of(new ChunkPos(route.x()>>4,route.z()>>4),new ChunkPos(route.endX()>>4,route.endZ()>>4))){
                        var starts=level.getChunk(pos.x,pos.z).getAllStarts();
                        for(var entry:starts.entrySet()) if(entry.getValue().isValid()){
                            var holder=level.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(entry.getKey());
                            if(holder.is(net.minecraft.tags.StructureTags.VILLAGE) || holder.unwrapKey().orElseThrow().location().getPath().startsWith("village_")) villages++;
                            System.out.println("ROAD_START "+holder.unwrapKey());
                        }
                    }
                    if(villages!=2) break;
                    int paths=0,deck=0,posts=0,covered=0;
                    for(int k=route.start();k<=route.end();k++){
                        int m=route.middle(k); boolean paved=false;
                        for(int j=m-2;j<=m+2;j++){
                            int a=route.sideways()?k:j,c=route.sideways()?j:k;
                            level.getChunk(a>>4,c>>4);
                            var p=level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(a,0,c)).below();
                            var block=level.getBlockState(p);
                            if(block.is(Blocks.DIRT_PATH)) paths++;
                            boolean span=(block.is(Blocks.SPRUCE_PLANKS)||block.is(Blocks.OAK_PLANKS)||block.is(Blocks.STRIPPED_SPRUCE_LOG)||
                                    block.is(Blocks.STONE_BRICKS)||block.is(Blocks.MOSSY_STONE_BRICKS)||block.is(Blocks.CRACKED_STONE_BRICKS))
                                    && level.getBlockState(p.below()).is(Blocks.WATER);
                            boolean sand=block.is(Blocks.CUT_SANDSTONE)||block.is(Blocks.SMOOTH_SANDSTONE)||block.is(Blocks.SANDSTONE)||
                                    block.is(Blocks.CUT_RED_SANDSTONE)||block.is(Blocks.SMOOTH_RED_SANDSTONE)||block.is(Blocks.RED_SANDSTONE);
                            if(Math.abs(j-m)<=1 && (block.is(Blocks.DIRT_PATH)||block.is(Blocks.COARSE_DIRT)||sand||span)) paved=true;
                            if(span){
                                if(deck++==0) System.out.println("ROAD_BRIDGE "+p);
                            }
                            if(block.is(Blocks.SPRUCE_FENCE)||block.is(Blocks.STONE_BRICK_WALL)) posts++;
                        }
                        if(paved) covered++;
                    }
                    System.out.println("ROAD_RESULT villages="+villages+" paths="+paths+" deck="+deck+" posts="+posts+" covered="+covered+"/"+(route.end()-route.start()+1));
                    if(deck>0 && paths>0 && villages==2) return;
                    break;
                }
                if(tried.size()>55) return;
            }
        }
    }
    private void lanes(net.minecraft.server.level.ServerLevel level){
        var recipes=level.getServer().getRecipeManager();
        int knives=0;
        for(String plant:List.of("reed","feather_grass","harebell","buttercup","wild_lupine","red_clover"))
            if(recipes.byKey(ResourceLocation.parse("bushify:cutting/"+plant)).isPresent()) knives++;
        var greens=BuiltInRegistries.ITEM.get(ResourceLocation.parse("bushify:rapeseed_greens")).getDefaultInstance();
        boolean leafy=greens.is(net.minecraft.tags.TagKey.create(Registries.ITEM,ResourceLocation.parse("c:foods/leafy_green")));
        var server=level.getServer();
        var source=server.createCommandSourceStack().withSuppressedOutput();
        var feature=level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(ResourceLocation.parse("bushify:wild_paths"));
        var random=net.minecraft.util.RandomSource.create(9812);
        int y=level.getMaxBuildHeight()-26,roads=0,walls=0,wild=0,broken=0,plots=0;
        for(int x=-832;x< -720;x+=16) for(int z=-400;z< -336;z+=16){
            var chunk=level.getChunk(x>>4,z>>4);
            if(chunk.getAllReferences().entrySet().stream().anyMatch(a->!a.getValue().isEmpty() && a.getKey().step()!=net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_STRUCTURES)) continue;
            server.getCommands().performPrefixedCommand(source,"fillbiome "+x+" "+(y-8)+" "+z+" "+(x+15)+" "+(y+7)+" "+(z+15)+" minecraft:plains");
            for(int i=x;i<x+16;i++) for(int j=z;j<z+16;j++){
                level.setBlock(new BlockPos(i,y-1,j),Blocks.DIRT.defaultBlockState(),2);
                level.setBlock(new BlockPos(i,y,j),Blocks.GRASS_BLOCK.defaultBlockState(),2);
            }
            feature.place(level,level.getChunkSource().getGenerator(),random,new BlockPos(x,y,z));
            plots++;
            for(int i=x;i<x+16;i++) for(int j=z;j<z+16;j++){
                var p=new BlockPos(i,y,j);
                var state=level.getBlockState(p.above());
                if(level.getBlockState(p).is(Blocks.DIRT_PATH)) roads++;
                if(state.getBlock() instanceof WallBlock){
                    walls++;
                    if(net.minecraft.core.Direction.Plane.HORIZONTAL.stream().noneMatch(d->level.getBlockState(p.above().relative(d)).getBlock() instanceof WallBlock)) broken++;
                }
                if(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().startsWith("farmersdelight:wild_")) wild++;
            }
        }
        System.out.println("LANE_RESULT knives="+knives+" leafy="+leafy+" plots="+plots+" paths="+roads+" walls="+walls+" isolated="+broken+" wild="+wild);
    }
    private void caves(net.minecraft.server.level.ServerLevel level){
        var recipes=level.getServer().getRecipeManager();
        for(String path:List.of("smelting/silver_ingot_compat_galosphere","blasting/silver_ingot_compat_galosphere",
                "splashing/galosphere/crushed_raw_silver","crushing/compat/galosphere/lumiere","crushing/compat/galosphere/allurite")){
            boolean active=recipes.byKey(ResourceLocation.parse("create:"+path)).isPresent();
            System.out.println("GALOSPHERE_RECIPE "+path+" active="+active);
        }
        var source=level.getChunkSource();
        var biomes=source.getGenerator().getBiomeSource();
        var sampler=source.randomState().sampler();
        var counts=new TreeMap<String,Integer>();
        var first=new TreeMap<String,BlockPos>();
        for(int i=-64;i<64;i++) for(int j=-64;j<64;j++) for(int y=-48;y<=32;y+=16){
            var key=biomes.getNoiseBiome(i*16,y>>2,j*16,sampler).unwrapKey().orElseThrow().location();
            if(key.getNamespace().equals("galosphere") || key.getNamespace().equals("yungscavebiomes")
                    || key.getPath().contains("cave") || key.getPath().equals("deep_dark")){
                counts.merge(key.toString(),1,Integer::sum);
                if(key.getNamespace().equals("galosphere")){
                    var pos=new BlockPos(i*64,y,j*64);
                    first.merge(key.toString(),pos,(a,b)->a.distSqr(BlockPos.ZERO)<b.distSqr(BlockPos.ZERO)?a:b);
                }
            }
        }
        System.out.println("CAVE_SAMPLE "+counts+" closest="+first);
        for(var entry:first.entrySet()){
            var p=entry.getValue();
            var chunk=level.getChunk(p.getX()>>4,p.getZ()>>4);
            var actual=chunk.getNoiseBiome(p.getX()>>2,p.getY()>>2,p.getZ()>>2);
            System.out.println("CAVE_CHUNK "+entry.getKey()+" actual="+actual.unwrapKey().orElseThrow().location());
        }
    }
    private void plots(net.minecraft.server.level.ServerLevel level,BlockPos origin){
        var registry=level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        var feature=registry.get(ResourceLocation.parse("bushify:habitat"));
        var server=level.getServer();
        var source=server.createCommandSourceStack().withSuppressedOutput();
        var generator=level.getChunkSource().getGenerator();
        var random=net.minecraft.util.RandomSource.create(9812);
        BlockPos plot=null;
        for(int i=-3;i<=3 && plot==null;i++) for(int j=-3;j<=3;j++){
            var chunk=level.getChunk((origin.getX()>>4)+i,(origin.getZ()>>4)+j);
            if(chunk.getAllReferences().values().stream().allMatch(java.util.Set::isEmpty)){
                plot=chunk.getPos().getMiddleBlockPosition(level.getMaxBuildHeight()-26);
                break;
            }
        }
        if(plot==null){System.out.println("REGION_QA no clear plot");return;}
        int x=plot.getX(),z=plot.getZ(),y=plot.getY();
        for(String id:List.of("minecraft:taiga","minecraft:birch_forest","minecraft:meadow","minecraft:plains",
                    "regions_unexplored:steppe","natures_spirit:chaparral")){
            server.getCommands().performPrefixedCommand(source,"fillbiome "+(x-8)+" "+(y-8)+" "+(z-8)+" "+(x+7)+" "+(y+7)+" "+(z+7)+" "+id);
            for(int i=-8;i<8;i++) for(int j=-8;j<8;j++){
                level.setBlock(plot.offset(i,0,j),Blocks.AIR.defaultBlockState(),2);
                level.setBlock(plot.offset(i,-1,j),Blocks.GRASS_BLOCK.defaultBlockState(),2);
            }
            for(int i=0;i<120;i++) feature.place(level,generator,random,plot.offset(random.nextInt(10)-5,0,random.nextInt(10)-5));
            var tally=new TreeMap<String,Integer>();
            for(int i=-8;i<8;i++) for(int j=-8;j<8;j++){
                var state=level.getBlockState(plot.offset(i,0,j));
                if(!state.isAir()) tally.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),1,Integer::sum);
            }
            System.out.println("REGION_QA "+id+" actual="+level.getBiome(plot).unwrapKey().orElseThrow().location()+" "+tally);
        }
    }
}
