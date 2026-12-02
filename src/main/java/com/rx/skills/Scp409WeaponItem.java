package com.rx.skills;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;

/**
 * SCP-409 武器（近战剑类）：攻击命中生物时，目标直接死亡，并在目标位置生成 1×1×2 蓝冰（blue_ice）。
 * <p>
 * 强杀逻辑放在 {@link #hurtEnemy} 中：服务端命中即在目标方块位置（y 与 y+1 共两格）填充 blue_ice，
 * 再调用 {@link LivingEntity#kill()} 直接处死目标；武器一次性消耗（写回物品栏并同步）。
 */
public class Scp409WeaponItem extends SwordItem {
    public Scp409WeaponItem() {
        super(Tiers.NETHERITE, 5, -2.4F, new Item.Properties());
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean result = super.hurtEnemy(stack, target, attacker);
        // 服务端执行：不依赖目标存活状态（super 造成的伤害可能已直接击杀目标，
        // 若此时跳过分支会导致蓝冰不生成、武器不消耗）
        if (!target.level().isClientSide) {
            // 以目标所在方块位置为基准，在目标格与上方一格填充 blue_ice，生成 1×1×2 蓝冰柱
            BlockPos pos = target.blockPosition();
            fillBlueIce(target.level(), pos);
            // 目标若仍存活则直接处死（服务端权威，触发正常死亡掉落）
            if (target.isAlive()) {
                target.kill();
            }
            // 一次性消耗：武器本体消失（剑不可堆叠，减 1 即清空）
            if (!stack.isEmpty()) {
                stack.shrink(1);
                // 攻击者为玩家时，同步物品栏确保客户端也看到武器消失
                if (attacker instanceof ServerPlayer player) {
                    player.getInventory().setChanged();
                    player.inventoryMenu.broadcastChanges();
                }
            }
        }
        return result;
    }

    /** 在目标方块位置（pos）及其上方一格（pos.above(1)）填充 blue_ice，生成 1×1×2 蓝冰柱。 */
    private static void fillBlueIce(Level level, BlockPos pos) {
        BlockPos p1 = pos;
        BlockPos p2 = pos.above(1);
        level.setBlock(p1, net.minecraft.world.level.block.Blocks.BLUE_ICE.defaultBlockState(), 3);
        level.setBlock(p2, net.minecraft.world.level.block.Blocks.BLUE_ICE.defaultBlockState(), 3);
    }
}
