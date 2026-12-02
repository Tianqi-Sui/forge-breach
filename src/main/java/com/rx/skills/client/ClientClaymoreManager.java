package com.rx.skills.client;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 诡雷技能客户端次数缓存（v1.3.1 新增）。
 * <p>
 * 服务端在诡雷技能激活后（放置诡雷减次）或回收诡雷（加次）后通过 S2C 下发本人剩余次数，
 * HUD 右上角角标显示该值；0 次时 HUD 渲染灰色 15% 透明覆盖层，客户端按键拦截不再发送激活包。
 * 重新添加诡雷技能时由 AddSkillPacket 服务端重置并同步为满次 3。
 */
public final class ClientClaymoreManager {
    private static final ClientClaymoreManager INSTANCE = new ClientClaymoreManager();

    /** 本地缓存的诡雷技能剩余次数（初始满次 3） */
    private final AtomicInteger charges = new AtomicInteger(3);

    private ClientClaymoreManager() {
    }

    public static ClientClaymoreManager getInstance() {
        return INSTANCE;
    }

    public int getCharges() {
        return charges.get();
    }

    public void setCharges(int value) {
        charges.set(value);
    }

    public void resetCharges() {
        charges.set(3);
    }
}
