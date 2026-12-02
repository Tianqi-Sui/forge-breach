package com.rx.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * SCP-409 方块：右键直接回收 —— 方块原地消失（setAir），使用者获得一个物品形式的 SCP-409
 * （优先进入背包 addItem，背包满则掉落原地）。
 */
public class Scp409Block extends Block {
    public Scp409Block(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        // 服务端：方块消失
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        // 给予使用者一个物品形式的 SCP-409
        ItemStack stack = new ItemStack(RxSkillsMod.SCP_409_ITEM.get());
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        return InteractionResult.CONSUME;
    }
}
