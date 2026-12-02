package com.rx.skills.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端技能冷却管理器（Forge 1.20.1 移植版，行为与 Fabric 版一致）。
 * <p>
 * 由服务端 S2C 冷却开始包驱动：记录各技能冷却结束时间（毫秒），
 * 供 HUD 渲染灰色半透明倒计时图层，并在冷却期间阻止客户端发送激活请求。
 */
public final class ClientCooldownManager {
    private static final ClientCooldownManager INSTANCE = new ClientCooldownManager();

    /** skillId -> 冷却结束时间戳 millis */
    private final Map<String, Long> cooldownEndMillis = new ConcurrentHashMap<>();

    private ClientCooldownManager() {
    }

    public static ClientCooldownManager getInstance() {
        return INSTANCE;
    }

    /** 开始冷却，ticks 为游戏刻（20 tick = 1 秒）。 */
    public void startCooldown(String skillId, int ticks) {
        if (ticks <= 0) {
            return;
        }
        cooldownEndMillis.put(skillId, System.currentTimeMillis() + ticks * 50L);
    }

    /** 是否处于冷却中（过期自动清理）。 */
    public boolean isOnCooldown(String skillId) {
        return remainingSeconds(skillId) > 0;
    }

    /** 清除某技能冷却（删除/重新添加同技能时经 S2C cooldown_clear 包同步清除客户端冷却显示）。 */
    public void clearCooldown(String skillId) {
        cooldownEndMillis.remove(skillId);
    }

    /** 剩余秒数（向上取整），无冷却返回 0。 */
    public long remainingSeconds(String skillId) {
        Long end = cooldownEndMillis.get(skillId);
        if (end == null) {
            return 0L;
        }
        long remain = end - System.currentTimeMillis();
        if (remain <= 0) {
            cooldownEndMillis.remove(skillId);
            return 0L;
        }
        return (remain + 999L) / 1000L;
    }
}
