package windwaves.mixin;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer",remap=false)
abstract class MarkPlants {
    // Per renderer, never shared between chunk builder workers.
    @Unique private int waves$bits;

    @Inject(method="renderModel",at=@At("HEAD"))
    private void waves$mark(BakedModel model, BlockState s, BlockPos world, BlockPos local, CallbackInfo ci) {
        waves$bits=0;
        Block b=s.getBlock();
        int y=local.getY(), kind;
        if(b instanceof LeavesBlock || s.is(BlockTags.LEAVES)) kind=4;
        else if(b instanceof BushBlock && s.getFluidState().isEmpty()){
            if(b instanceof DoublePlantBlock && s.hasProperty(DoublePlantBlock.HALF)){
                if(s.getValue(DoublePlantBlock.HALF)==DoubleBlockHalf.UPPER)y--;
                kind=5;
            }else if(b instanceof TallGrassBlock)kind=1;
            else if(b instanceof FlowerBlock || s.is(BlockTags.SMALL_FLOWERS))kind=2;
            else if(b instanceof SweetBerryBushBlock || b instanceof SaplingBlock)kind=3;
            else {
                var id=BuiltInRegistries.BLOCK.getKey(b);
                String path=id.getPath();
                if(path.endsWith("grass") || path.endsWith("fern") || path.endsWith("sedge") || path.equals("woodrush"))kind=1;
                else if(path.endsWith("bush") || path.endsWith("_rose") || path.equals("hazel") || path.contains("rhododendron"))kind=3;
                else if(id.getNamespace().equals("bushify"))kind=2;
                else return;
            }
        }else return;
        // Sodium uses bits 0..2. Store the base modulo four even across section boundaries.
        waves$bits=(kind<<5)|((y&3)<<3);
    }

    @ModifyArg(method="bufferQuad",at=@At(value="INVOKE",target="Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/builder/ChunkMeshBufferBuilder;push([Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)V"),index=1)
    private int waves$material(int bits){return bits | waves$bits;}
}
