# Forge Breach 1.7.2

Minecraft 1.20.1 / Forge 47.x 服务端与通用模组。

## 本版内容

- 控制面板「音效播放」新增 `MTF-start`（`mtf-start.mp3` 已转为 OGG 并注册）。
- 原 `SCP-079` 音效显示名改为 `C-D-start`，内部 id `scp079` 保持不变以兼容旧指令。
- `/startsound <目标> <音效>` 支持 `entry_ci`、`entry_goc`、`mtf_start`、`scp079`，以及 `ci`、`goc`、`mtf-start`、`mtf`、`scp-079`、`cd-start`、`c-d-start` 和显示名。
- 音效播放使用 `ClientboundSoundEntityPacket` 绑定目标实体：声音实时跟随目标玩家/实体移动，不再在固定坐标生成声音源。
- 控制面板「音效播放」只使用左列选中的玩家作为目标，不显示 `@p`/`@s`/`@a`/`@e` 目标选择器。
- 保留 1.6.10 的全部内容：CI 警告条水平居中、入场动画全屏、纯净过场、观察者回退正版皮肤、支援刷新、科研人员分类与 YSM 模型匹配。
- 模组显示名 Forge Breach，描述 ForgeBreach。
- 网络协议为 `6`，客户端与服务端需同时更新到 1.7.2。

## 构建

```text
gradle -p C:\Mine\Work\mod\RxForge_server\1.7.2 build --no-daemon
```

产物：`build/libs/forge-breach-1.7.2.jar`。
