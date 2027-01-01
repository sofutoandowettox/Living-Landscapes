package bushify;

import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

final class ForestDecor {
    static final class Stump extends Block {
        Stump(){super(Properties.of().strength(.7f).sound(SoundType.WOOD).noOcclusion());}
        private static final VoxelShape BODY=Shapes.or(box(2,0,2,14,5,14),box(2,5,2,5,12,14),
            box(11,5,2,14,10,14),box(5,5,2,11,11,5),box(5,5,11,11,9,14));
        protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){return BODY;}
    }
    static final class Litter extends Block {
        Litter(){super(Properties.of().replaceable().noCollission().noOcclusion().instabreak().sound(SoundType.GRASS));}
        protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
            return box(0,0,0,16,1,16);
        }
        protected boolean canSurvive(BlockState s,LevelReader w,BlockPos p){
            return w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP);
        }
        protected BlockState updateShape(BlockState s,Direction d,BlockState n,LevelAccessor w,BlockPos p,BlockPos q){
            return d==Direction.DOWN && !canSurvive(s,w,p)?Blocks.AIR.defaultBlockState():s;
        }
    }
    static final class Moss extends Block {
        static final DirectionProperty FACE=BlockStateProperties.HORIZONTAL_FACING;
        Moss(){
            super(Properties.of().replaceable().noCollission().instabreak().sound(SoundType.MOSS_CARPET));
            registerDefaultState(defaultBlockState().setValue(FACE,Direction.NORTH));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE);}
        protected BlockState rotate(BlockState s,Rotation r){return s.setValue(FACE,r.rotate(s.getValue(FACE)));}
        protected BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(FACE)));}
        public BlockState getStateForPlacement(BlockPlaceContext c){
            var d=c.getClickedFace();
            return d.getAxis().isHorizontal()?defaultBlockState().setValue(FACE,d):null;
        }
        protected boolean canSurvive(BlockState s,LevelReader w,BlockPos p){
            return w.getBlockState(p.relative(s.getValue(FACE).getOpposite())).is(BlockTags.LOGS);
        }
        protected BlockState updateShape(BlockState s,Direction d,BlockState n,LevelAccessor w,BlockPos p,BlockPos q){
            return d==s.getValue(FACE).getOpposite() && !n.is(BlockTags.LOGS)?Blocks.AIR.defaultBlockState():s;
        }
        protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext ctx){
            return switch(s.getValue(FACE)){
                case NORTH -> box(0,0,14,16,16,16);
                case SOUTH -> box(0,0,0,16,16,2);
                case EAST -> box(0,0,0,2,16,16);
                default -> box(14,0,0,16,16,16);
            };
        }
    }
}
