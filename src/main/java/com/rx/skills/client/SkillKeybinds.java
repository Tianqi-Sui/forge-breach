package com.rx.skills.client;

import java.util.Locale;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;

import org.lwjgl.glfw.GLFW;

/**
 * 技能快捷键绑定（Forge 1.20.1 移植版，行为与 Fabric 版一致）。
 * <p>
 * 从左到右共 14 个技能槽（v1.3.1 由 10 扩至 11；v1.3.3 由 11 扩至 12；v1.3.5 由 12 扩至 13；v1.5.0 由 13 扩至 14），
 * 默认快捷键分别为 R、G、Z、B、V、U、O、K、L、J、N、H、Y、I，
 * 对应 1~14 号技能，可在“设置 → 控制 → Rx技能”中改键；HUD 图标左上角显示当前实际绑定的键。
 * M 键（{@link #MANAGE_KEY}）开关技能管理页面。
 */
public final class SkillKeybinds {
    /** 14 个技能槽的默认 GLFW 键码（避开 F/C/T 等原版冲突键） */
    public static final int[] KEY_GLFW = {
            GLFW.GLFW_KEY_R,
            GLFW.GLFW_KEY_G,
            GLFW.GLFW_KEY_Z,
            GLFW.GLFW_KEY_B,
            GLFW.GLFW_KEY_V,
            GLFW.GLFW_KEY_U,
            GLFW.GLFW_KEY_O,
            GLFW.GLFW_KEY_K,
            GLFW.GLFW_KEY_L,
            GLFW.GLFW_KEY_J,
            GLFW.GLFW_KEY_N,
            GLFW.GLFW_KEY_H,
            GLFW.GLFW_KEY_Y,
            GLFW.GLFW_KEY_I
    };

    /** 14 个技能槽对应的按键绑定 */
    private static final KeyMapping[] KEY_BINDINGS = new KeyMapping[14];

    /** 技能管理页开关按键（默认 M 键，可在控制中改键） */
    public static KeyMapping MANAGE_KEY;

    private static boolean registered = false;

    private SkillKeybinds() {
    }

    /**
     * 注册全部技能快捷键与管理页按键（幂等）。
     * 必须在客户端 MOD 总线 RegisterKeyMappingsEvent 中调用。
     */
    public static void register(net.minecraftforge.client.event.RegisterKeyMappingsEvent event) {
        if (registered) {
            return;
        }
        registered = true;
        MANAGE_KEY = new KeyMapping(
                "key.neoncmrx.manage",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_M,
                "category.neoncmrx");
        event.register(MANAGE_KEY);
        for (int i = 0; i < KEY_BINDINGS.length; i++) {
            final int slot = i + 1;
            KEY_BINDINGS[i] = new KeyMapping(
                    "key.neoncmrx.slot" + slot,
                    InputConstants.Type.KEYSYM,
                    KEY_GLFW[i],
                    "category.neoncmrx");
            event.register(KEY_BINDINGS[i]);
        }
    }

    public static int count() {
        return KEY_BINDINGS.length;
    }

    public static KeyMapping get(int index) {
        return KEY_BINDINGS[index];
    }

    public static KeyMapping getManageKey() {
        return MANAGE_KEY;
    }

    /**
     * 获取 1~6 号技能槽“当前实际绑定”的按键显示文本（HUD 用）。
     */
    public static String boundKeyLabel(int slot) {
        InputConstants.Key key = boundKey(slot);
        if (key == null) {
            return "";
        }
        return key.getDisplayName().getString().trim();
    }

    /**
     * 获取用于日志输出的绑定键名称（不依赖语言文件是否已加载）。
     */
    public static String boundKeyDebugName(int slot) {
        InputConstants.Key key = boundKey(slot);
        if (key == null) {
            return "未绑定";
        }
        String name = key.getName();
        if (name.startsWith("key.keyboard.")) {
            String shortName = name.substring("key.keyboard.".length());
            return shortName.length() == 1 ? shortName.toUpperCase(Locale.ROOT) : shortName;
        }
        if (name.startsWith("key.mouse.")) {
            return "鼠标-" + name.substring("key.mouse.".length());
        }
        return name;
    }

    /** 取某个技能槽当前绑定的按键；未绑定或越界时返回 null。 */
    private static InputConstants.Key boundKey(int slot) {
        if (slot < 1 || slot > KEY_BINDINGS.length) {
            return null;
        }
        KeyMapping binding = KEY_BINDINGS[slot - 1];
        if (binding == null) {
            return null;
        }
        InputConstants.Key key = binding.getKey();
        if (key == null || key == InputConstants.UNKNOWN || key.getValue() == -1) {
            return null;
        }
        return key;
    }

    /**
     * 获取某个技能槽绑定键的 GLFW 键码（供原始按键状态读取）。
     * 未绑定或不是键盘键时返回 -1。
     */
    public static int boundKeyGlfw(int slot) {
        InputConstants.Key key = boundKey(slot);
        if (key == null || key.getType() != InputConstants.Type.KEYSYM) {
            return -1;
        }
        return key.getValue();
    }
}
