package com.rx.skills;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 门锁方块（v1.4.2）：自适应摆放方向，类似按钮——放置时根据玩家点击的面
 * （clickedFace 的 opposite）设置 FACING，支持上下左右 6 个方向贴墙放置。
 * 模型为贴墙模型（models/block/doorlock.json 默认朝 north），由
 * blockstates/doorlock.json 按 FACING 旋转模型，碰撞箱在本类按同一旋转
 * 变换（y90/y180/y270 水平旋转，x270/x90 垂直旋转）同步旋转，保证
 * 碰撞箱与旋转后的模型一致。
 * 右键交互播放拉杆音效（LEVER_CLICK）不变；面剔除修复不变
 * （getOcclusionShape 返回空，使相邻完整方块紧贴门锁的面正常渲染）。
 * 仅服务端触发音效（playSound 传 null 播放者时由服务端广播给周围玩家，客户端可听见）。
 */
public class DoorLockBlock extends Block {
    /** 6 向方向属性（上下左右），默认 NORTH。 */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

    /** 与 doorlock.json 贴墙模型一致的基准碰撞箱（FACING=north，模型已整体绕 Y 180° 修正，贴墙边 z=0 朝墙）：主体 [5,3,0]->[11,12,2]，上凸 [6,4,2]->[10,8,3]，下凸 [6,9,2]->[10,11,3]。 */
    private static final VoxelShape SHAPE_NORTH = Shapes.or(
            box(5.0D, 3.0D, 0.0D, 11.0D, 12.0D, 2.0D),
            box(6.0D, 4.0D, 2.0D, 10.0D, 8.0D, 3.0D),
            box(6.0D, 9.0D, 2.0D, 10.0D, 11.0D, 3.0D));

    /** 预置 6 向碰撞箱，与 blockstates 的模型旋转（north 不转 / east y270 / south y180 / west y90 / up x270 / down x90）保持一致。 */
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);
    static {
        SHAPES.put(Direction.NORTH, SHAPE_NORTH);
        for (Direction dir : Direction.values()) {
            if (dir != Direction.NORTH) {
                SHAPES.put(dir, rotate(SHAPE_NORTH, dir));
            }
        }
    }

    public DoorLockBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    /** 放置时按点击面的 opposite 设置朝向（点击墙顶面 -> 朝上贴地板，点击墙面 -> 贴墙朝外等）。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getClickedFace().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!level.isClientSide) {
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, 1.0F);
            // v1.4.4 门锁联动：切换相邻一圈（6 个面）范围内办公室门的 OPEN 状态。
            // 按"整扇门"去重（上半/下半命中时定位到下半锚点），上下半同步切换，避免重复切换。
            Set<BlockPos> handled = new HashSet<>();
            for (Direction dir : Direction.values()) {
                BlockPos neighbor = pos.relative(dir);
                BlockState neighborState = level.getBlockState(neighbor);
                if (neighborState.getBlock() instanceof OfficeDoorBlock) {
                    BlockPos anchor = neighborState.getValue(OfficeDoorBlock.HALF) == DoubleBlockHalf.UPPER
                            ? neighbor.below()
                            : neighbor;
                    if (!handled.add(anchor)) {
                        continue;
                    }
                    BlockState lower = level.getBlockState(anchor);
                    if (lower.getBlock() instanceof OfficeDoorBlock) {
                        boolean open = !lower.getValue(OfficeDoorBlock.OPEN);
                        level.setBlock(anchor, lower.setValue(OfficeDoorBlock.OPEN, open), 3);
                        BlockState upper = level.getBlockState(anchor.above());
                        if (upper.getBlock() instanceof OfficeDoorBlock) {
                            level.setBlock(anchor.above(), upper.setValue(OfficeDoorBlock.OPEN, open), 3);
                        }
                    }
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * 将基准碰撞箱按目标方向旋转（与模型 JSON 的 ModelRotation 变换一致）。
     * <p>
     * 注意单位：{@link VoxelShape#forAllBoxes} 回调给出的是 <b>0~1 的方块空间</b>坐标，
     * 而 {@link #transform} 与 {@link Block#box} 用的是 <b>0~16 像素空间</b>。
     * 早期版本直接把 0~1 的坐标喂给 transform/box，导致除 NORTH（不旋转、直接用
     * 基准箱）以外的 5 个方向碰撞箱被算成 0.94~1.0 格的小碎片 ——
     * 表现为准星无白框、挖穿、能穿过方块。这里先乘 16 换算到像素空间。
     */
    private static VoxelShape rotate(VoxelShape shape, Direction dir) {
        VoxelShape[] result = new VoxelShape[] { Shapes.empty() };
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
            double[] a = transform(dir, minX * 16.0D, minY * 16.0D, minZ * 16.0D);
            double[] b = transform(dir, maxX * 16.0D, maxY * 16.0D, maxZ * 16.0D);
            double mnX = Math.min(a[0], b[0]), mxX = Math.max(a[0], b[0]);
            double mnY = Math.min(a[1], b[1]), mxY = Math.max(a[1], b[1]);
            double mnZ = Math.min(a[2], b[2]), mxZ = Math.max(a[2], b[2]);
            result[0] = Shapes.or(result[0], box(mnX, mnY, mnZ, mxX, mxY, mxZ));
        });
        return result[0];
    }

    /**
     * 模型旋转坐标变换（16 网格、绕方块中心）：south=y180、east/west=水平 90°、up=x270、down=x90。
     * <p>
     * 注意 EAST / WEST：原版 blockstates 的 {@code "y": 90 / 270} 旋转方向与本类原先假设的
     * 欧拉旋转方向相反，导致这两个方向的碰撞箱落在与模型相反的一侧（N/S 因绕 Y 180° 对称而
     * 不受影响）。这里直接对调 EAST / WEST 的变换，使碰撞箱与 F3 白框/模型落在同一侧。
     */
    private static double[] transform(Direction dir, double x, double y, double z) {
        switch (dir) {
            case EAST:
                return new double[] { z, y, 16.0D - x };
            case SOUTH:
                return new double[] { 16.0D - x, y, 16.0D - z };
            case WEST:
                return new double[] { 16.0D - z, y, x };
            case UP:
                return new double[] { x, z, 16.0D - y };
            case DOWN:
                return new double[] { x, 16.0D - z, y };
            case NORTH:
            default:
                return new double[] { x, y, z };
        }
    }
}
