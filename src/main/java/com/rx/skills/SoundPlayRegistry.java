package com.rx.skills;

import java.util.List;
import java.util.Optional;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 音效播放注册表（v1.6.8 控制面板；v1.6.9 增加 /startsound 指令；v1.6.10 改为跟随目标实体播放；v1.7.2 新增 MTF-start 与 C-D-start）。
 * <p>
 * 客户端只发送音效 id，服务端按本表映射到实际注册的 SoundEvent，
 * 避免客户端伪造任意声音资源。目标选择器由服务端白名单校验。
 */
public final class SoundPlayRegistry {

    /** 单个可播放音效：面板显示名、内部 id、实际 SoundEvent id。 */
    public record SoundEntry(String id, String label, String eventId) {
    }

    private static final List<SoundEntry> SOUNDS = List.of(
            new SoundEntry("entry_ci", "CI突袭小组入场音效", "neoncmrx:entry_ci"),
            new SoundEntry("entry_goc", "GOC攻击小组入场音效", "neoncmrx:entry_goc"),
            new SoundEntry("mtf_start", "MTF-start", "neoncmrx:mtf_start"),
            new SoundEntry("scp079", "C-D-start", "neoncmrx:scp079"));

    private SoundPlayRegistry() {
    }

    public static List<SoundEntry> getSounds() {
        return SOUNDS;
    }

    public static Optional<SoundEntry> getById(String id) {
        return SOUNDS.stream().filter(entry -> entry.id().equals(id)).findFirst();
    }

    /** /startsound 参数兼容：内部 id、完整 SoundEvent id、显示名，以及常用短名。 */
    public static Optional<SoundEntry> findByInput(String value) {
        if (value == null || value.isEmpty()) {
            return Optional.empty();
        }
        String normalized = value.trim();
        return SOUNDS.stream().filter(entry ->
                entry.id().equalsIgnoreCase(normalized)
                        || entry.eventId().equalsIgnoreCase(normalized)
                        || entry.label().equalsIgnoreCase(normalized)
                        || ("ci".equalsIgnoreCase(normalized) && "entry_ci".equals(entry.id()))
                        || ("goc".equalsIgnoreCase(normalized) && "entry_goc".equals(entry.id()))
                        || ("mtf".equalsIgnoreCase(normalized) && "mtf_start".equals(entry.id()))
                        || ("mtf-start".equalsIgnoreCase(normalized) && "mtf_start".equals(entry.id()))
                        || ("scp-079".equalsIgnoreCase(normalized) && "scp079".equals(entry.id()))
                        || ("cd-start".equalsIgnoreCase(normalized) && "scp079".equals(entry.id()))
                        || ("c-d-start".equalsIgnoreCase(normalized) && "scp079".equals(entry.id()))
        ).findFirst();
    }

    /** 目标仅允许 @p/@s/@a/@e 或精确在线玩家名，防止指令注入。 */
    public static String resolveTarget(MinecraftServer server, String target) {
        if (server == null || target == null || target.isEmpty()) {
            return null;
        }
        if ("@p".equals(target) || "@s".equals(target) || "@a".equals(target) || "@e".equals(target)) {
            return target;
        }
        ServerPlayer exact = server.getPlayerList().getPlayerByName(target);
        return exact == null ? null : exact.getScoreboardName();
    }
}
