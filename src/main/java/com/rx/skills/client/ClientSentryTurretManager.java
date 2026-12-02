package com.rx.skills.client;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 哨戒炮台技能客户端次数缓存（v1.2.7 新增）。
 * <p>
 * 服务端在哨戒炮台技能激活后（放置炮台减次）或拾取炮台后通过 S2C 下发本人剩余次数，
 * HUD 右上角角标显示该值；0 次时 HUD 渲染灰色 15% 透明覆盖层，客户端按键拦截不再发送激活包。
 * 重新添加哨戒炮台技能时由 AddSkillPacket 服务端重置并同步为满次 1。
 */
public final class ClientSentryTurretManager {
    private static final ClientSentryTurretManager INSTANCE = new ClientSentryTurretManager();

    /** 本地缓存的哨戒炮台技能剩余次数（初始满次 1） */
    private final AtomicInteger charges = new AtomicInteger(1);

    private ClientSentryTurretManager() {
    }

    public static ClientSentryTurretManager getInstance() {
        return INSTANCE;
    }

    public int getCharges() {
        return charges.get();
    }

    public void setCharges(int value) {
        charges.set(value);
    }

    public void resetCharges() {
        charges.set(1);
    }
}
