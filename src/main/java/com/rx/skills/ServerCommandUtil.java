package com.rx.skills;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 服务端指令执行工具（v1.5.2 新增）。
 * <p>
 * 控制面板的给予物品、角色装备等指令在注册表中保留 {@code @p} 原始写法；
 * 执行时把 {@code @p}/{@code @s} 替换为面板选中玩家的实际用户名，
 * 再由服务器控制台命令源执行，避免 {@code @p} 按命令源坐标选到错误玩家。
 */
public final class ServerCommandUtil {
    /** 只匹配独立的 @p / @s 选择器，避免误替换 NBT 文本中的字符 */
    private static final Pattern PLAYER_SELECTOR = Pattern.compile("(?<![A-Za-z0-9_])@[ps](?![A-Za-z0-9_])");

    private ServerCommandUtil() {
    }

    /**
     * 以服务器控制台身份执行指令，并把目标选择器替换为指定玩家。
     *
     * @param server      服务端
     * @param target      面板选中的目标玩家
     * @param rawCommand  完整指令（可带前导 "/"）
     */
    public static void runForPlayer(MinecraftServer server, ServerPlayer target, String rawCommand) {
        String command = rawCommand.startsWith("/") ? rawCommand.substring(1) : rawCommand;
        String playerName = target.getScoreboardName();
        command = PLAYER_SELECTOR.matcher(command).replaceAll(Matcher.quoteReplacement(playerName));
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }
}
