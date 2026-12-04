package com.rx.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Fumo 摆件方块（v1.7.6 新增）。
 * <p>
 * 类似箱子的可交互方块实体：本体不参与烘焙模型渲染（{@link RenderShape#ENTITYBLOCK_ANIMATED}），
 * 由 {@code client.FumoBlockRenderer} 用自带 poly_mesh 渲染器绘制 1:1 三角面模型。
 * <p>
 * 碰撞箱按模型实际顶点范围生成（X/Z 取模型半宽、Y 取模型高度），并随
 * {@link #FACING} 做 90° 旋转（模型 X/Z 对称，旋转等价于交换半宽），保证 F3 白框、
 * 碰撞与脚下的模型完全对齐。
 */
public class FumoBlock extends BaseEntityBlock {
    /** 水平朝向：模型正面（源模型 +Z）指向的方向。 */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final FumoVariant variant;
    /** 四个水平朝向对应的碰撞箱，下标为 {@link Direction#get2DDataValue()}。 */
    private final VoxelShape[] shapes = new VoxelShape[4];

    public FumoBlock(FumoVariant variant, Properties properties) {
        super(properties);
        this.variant = variant;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            this.shapes[dir.get2DDataValue()] = buildShape(dir);
        }
    }

    public FumoVariant variant() {
        return this.variant;
    }

    /**
     * 按模型顶点范围生成碰撞箱：底面贴地（y=0），X/Z 以方块中心为轴。
     * 旋转 90°/270° 时模型的 X/Z 半宽互换。
     */
    private VoxelShape buildShape(Direction facing) {
        boolean swap = facing.get2DDataValue() % 2 != 0;
        double halfX = swap ? this.variant.halfWidthZ() : this.variant.halfWidthX();
        double halfZ = swap ? this.variant.halfWidthX() : this.variant.halfWidthZ();
        return Shapes.box(0.5D - halfX, 0.0D, 0.5D - halfZ,
                0.5D + halfX, this.variant.heightInBlocks(), 0.5D + halfZ);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // 模型正面朝向放置者
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    public boolean useShapeForLightOcclusion(BlockState state) {
        return false;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FumoBlockEntity(pos, state);
    }

    /**
     * 右键交互（v1.7.6 占位）。
     * <p>
     * 目前只做"可交互"响应：客户端挥手、服务端返回成功，不产生任何世界效果；
     * 后续要加功能（换姿势、播放音效、开界面等）时在这里接入即可。
     */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FumoBlockEntity fumo) {
            fumo.onInteract(player, hand, hit);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
