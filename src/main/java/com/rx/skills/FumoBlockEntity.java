package com.rx.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Fumo 摆件方块实体（v1.7.6 新增）。
 * <p>
 * 只承担"方块实体"身份与交互入口：模型变体由所属方块决定，渲染在客户端
 * {@code FumoBlockRenderer} 中完成，服务端不保存任何额外数据（不写 NBT）。
 */
public class FumoBlockEntity extends BlockEntity {

    public FumoBlockEntity(BlockPos pos, BlockState state) {
        super(RxSkillsMod.FUMO_BLOCK_ENTITY.get(), pos, state);
    }

    /** 当前方块对应的模型变体。 */
    public FumoVariant variant() {
        return this.getBlockState().getBlock() instanceof FumoBlock fumo
                ? fumo.variant()
                : FumoVariant.REIMU;
    }

    /**
     * 交互回调（v1.7.6 占位，不产生任何效果）。
     * <p>
     * 后续要实现具体交互（播放音效 / 旋转 / 打开界面等）时在此补充；
     * 客户端不会调用（{@link FumoBlock#use} 只在服务端触发）。
     */
    public void onInteract(Player player, InteractionHand hand, BlockHitResult hit) {
        // 预留：暂不实现任何交互效果。
    }
}
