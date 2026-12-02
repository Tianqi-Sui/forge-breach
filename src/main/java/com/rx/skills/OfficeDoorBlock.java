package com.rx.skills;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 办公室门方块（v1.4.4 新增）：
 * 两格高门，上半（door1_2 模型/材质）与下半（door1 模型/材质）通过 HALF 属性组合；
 * OPEN 属性控制开关状态（右键切换）；红石信号控制（覆写 neighborChanged 检测自身与
 * 另一半位置信号，有信号开门、无信号关门，类似原版门，周围一圈按钮按下可将其打开）；
 * 破坏联动：破坏任一半，另一半一并移除（原版门行为），掉落正常。
 */
public class OfficeDoorBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    /**
     * 关门碰撞箱：门板厚 4 像素、居中（models 里 z 6~10）。
     * 南北向门薄在 z 轴，东西向门经 blockstates 的 y 90/270 旋转后薄在 x 轴。
     */
    private static final VoxelShape SHAPE_CLOSED_NS = box(0.0D, 0.0D, 6.0D, 16.0D, 16.0D, 10.0D);
    private static final VoxelShape SHAPE_CLOSED_EW = box(6.0D, 0.0D, 0.0D, 10.0D, 16.0D, 16.0D);

    /**
     * 开门碰撞箱：门板绕方块竖轴转 90°，贴到铰链一侧（models/block/office_door_*_open.json，
     * 关门坐标系下占 x 0~4、z 0~16），四个朝向按与 blockstates 相同的 y 旋转得出，
     * 门口留出 12 像素可通行。
     */
    private static final VoxelShape SHAPE_OPEN_NORTH = box(0.0D, 0.0D, 0.0D, 4.0D, 16.0D, 16.0D);
    private static final VoxelShape SHAPE_OPEN_SOUTH = box(12.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape SHAPE_OPEN_EAST = box(0.0D, 0.0D, 12.0D, 16.0D, 16.0D, 16.0D);
    private static final VoxelShape SHAPE_OPEN_WEST = box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 4.0D);

    public OfficeDoorBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(OPEN, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, OPEN);
    }

    /** 放置逻辑参照原版门：下半需上方可替换空间，点击上半空间时门向下补齐。 */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() < level.getMaxBuildHeight() - 1
                && level.getBlockState(pos.above()).canBeReplaced(context)) {
            boolean powered = level.hasNeighborSignal(pos) || level.hasNeighborSignal(pos.above());
            return this.defaultBlockState()
                    .setValue(FACING, context.getHorizontalDirection())
                    .setValue(HALF, DoubleBlockHalf.LOWER)
                    .setValue(OPEN, powered);
        }
        return null;
    }

    /** 放置后自动补齐上半。 */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            @Nullable LivingEntity placer, ItemStack stack) {
        if (level.getBlockState(pos.above()).canBeReplaced()) {
            level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
        }
    }

    /** 右键切换开/关并播放门音效；上下两半一起切换（避免只更新一半）。 */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.sidedSuccess(true);
        }
        boolean open = !state.getValue(OPEN);
        setBothHalves(level, pos, state, open);
        level.playSound(null, pos,
                open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE,
                SoundSource.BLOCKS, 1.0F, 1.0F);
        return InteractionResult.sidedSuccess(true);
    }

    /** 把当前位置所在的门（上下两半）统一设置成 open 状态。 */
    private static void setBothHalves(Level level, BlockPos pos, BlockState state, boolean open) {
        BlockPos lowerPos = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        BlockState lower = level.getBlockState(lowerPos);
        if (lower.getBlock() instanceof OfficeDoorBlock) {
            level.setBlock(lowerPos, lower.setValue(OPEN, open), 3);
            BlockPos upperPos = lowerPos.above();
            BlockState upper = level.getBlockState(upperPos);
            if (upper.getBlock() instanceof OfficeDoorBlock) {
                level.setBlock(upperPos, upper.setValue(OPEN, open), 3);
            }
        }
    }

    /** 红石信号控制：自身或另一半位置有信号开、无信号关（周围一圈按钮按下可开门）。 */
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        boolean powered = level.hasNeighborSignal(pos)
                || level.hasNeighborSignal(pos.relative(
                        state.getValue(HALF) == DoubleBlockHalf.UPPER ? Direction.DOWN : Direction.UP));
        if (powered != state.getValue(OPEN)) {
            setBothHalves(level, pos, state, powered);
        }
    }

    /** 上下半联动：任一半变更/消失时同步 FACING/OPEN 或整体移除（原版门行为）。 */
    @Override
    public BlockState updateShape(BlockState state, Direction facing, BlockState facingState,
            LevelAccessor level, BlockPos currentPos, BlockPos facingPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (facing.getAxis() == Direction.Axis.Y
                && half == DoubleBlockHalf.LOWER == (facing == Direction.UP)) {
            return facingState.is(this) && facingState.getValue(HALF) != half
                    ? state.setValue(FACING, facingState.getValue(FACING))
                            .setValue(OPEN, facingState.getValue(OPEN))
                    : Blocks.AIR.defaultBlockState();
        }
        return half == DoubleBlockHalf.LOWER && facing == Direction.DOWN
                && !state.canSurvive(level, currentPos)
                        ? Blocks.AIR.defaultBlockState()
                        : super.updateShape(state, facing, facingState, level, currentPos, facingPos);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState belowState = level.getBlockState(below);
        return state.getValue(HALF) == DoubleBlockHalf.LOWER
                ? belowState.isFaceSturdy(level, below, Direction.UP)
                : belowState.is(this);
    }

    /** 破坏联动：创造模式破坏上半时一并移除下半；非创造由 updateShape 同步消失，掉落正常。 */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative()) {
            if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
                BlockPos below = pos.below();
                BlockState belowState = level.getBlockState(below);
                if (belowState.is(state.getBlock())
                        && belowState.getValue(HALF) == DoubleBlockHalf.LOWER) {
                    level.setBlock(below, Blocks.AIR.defaultBlockState(), 35);
                    level.levelEvent(player, 2001, below, Block.getId(belowState));
                }
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    /** 按 FACING + OPEN 返回碰撞/轮廓箱：关门是墙面的薄板，开门是贴铰链侧的薄板。 */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean open = state.getValue(OPEN);
        switch (state.getValue(FACING)) {
            case SOUTH:
                return open ? SHAPE_OPEN_SOUTH : SHAPE_CLOSED_NS;
            case EAST:
                return open ? SHAPE_OPEN_EAST : SHAPE_CLOSED_EW;
            case WEST:
                return open ? SHAPE_OPEN_WEST : SHAPE_CLOSED_EW;
            case NORTH:
            default:
                return open ? SHAPE_OPEN_NORTH : SHAPE_CLOSED_NS;
        }
    }

    /** 面剔除修复：不遮蔽相邻方块的面（同门锁方块处理）。 */
    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }
}
