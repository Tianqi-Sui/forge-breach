package com.rx.skills.client;

/**
 * 控制面板权限缓存：由服务端 PanelAccessPacket 每秒同步一次。
 * 只有服务端 OP（permission level >= 2）才允许按 M 打开技能管理页。
 * 技能快捷键本身不受此限制，所有玩家都能正常释放技能。
 */
public final class ClientPanelAccess {

    private static volatile boolean allowed = false;

    private ClientPanelAccess() {
    }

    public static boolean isAllowed() {
        return allowed;
    }

    public static void setAllowed(boolean value) {
        allowed = value;
    }
}
