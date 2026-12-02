package com.rx.skills.client;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 武装技能客户端次数缓存（v1.2.1 新增）。
 * <p>
 * 服务端在武装技能激活后（无论是否生效，生效后次数已减）通过 S2C 下发本人剩余次数，
 * HUD 右上角角标显示该值；0 次时 HUD 渲染灰色 15% 透明覆盖层，客户端按键拦截不再发送激活包。
 * 重新添加武装技能时由 AddSkillPacket 服务端重置并同步为满次 6。
 */
public final class ClientArmedManager {
    private static final ClientArmedManager INSTANCE = new ClientArmedManager();

    /** 本地缓存的武装技能剩余次数（初始满次 6） */
    private final AtomicInteger charges = new AtomicInteger(6);

    private ClientArmedManager() {
    }

    public static ClientArmedManager getInstance() {
        return INSTANCE;
    }

    public int getCharges() {
        return charges.get();
    }

    public void setCharges(int value) {
        charges.set(value);
    }

    public void resetCharges() {
        charges.set(6);
    }
}
