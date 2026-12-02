# Forge Breach

Minecraft **1.20.1** / **Forge 47.x** 的服务器与通用模组，模组 ID 为 `neoncmrx`。

## 下载

- [最新构建与历史版本](https://github.com/Tianqi-Sui/forge-breach/releases)
- 当前版本：**1.6.10**
- Release 附件包含可直接放入 `mods` 的构建产物；GitHub 同时提供每个版本的源码压缩包。

## 主要功能

- 角色控制面板与角色切换，支持基金会、混沌分裂者、蛇之手、美国陆军、全球超自然联盟、科研人员、D 级人员和 SCP 分类。
- CI 突袭小组 / GOC 攻击小组支援刷新；观察者以旁观模式参与过场。
- EntryAnims 入场动画：全屏铺满、过场期间隐藏聊天栏、物品栏、技能 HUD、本地玩家模型与第一人称手臂。
- CI 警告条固定居中，警示条纹只在实际框体内裁切滚动。
- 观察者切换后 YSM 使用 `default` 模型，显示对应玩家的正版皮肤。
- 控制面板「音效播放」：选择左列玩家后播放 CI、GOC 或 SCP-079 入场音效。
- 音效通过实体绑定声音包播放，会实时跟随目标玩家/实体；不再在固定坐标生成声音源。
- `/startsound <目标选择器> <音效>`：目标支持 `@p`、`@s`、`@a`、`@e` 或在线玩家名；音效支持 `entry_ci`、`entry_goc`、`scp079`，以及 `ci`、`goc`、`scp-079` 别名。

## 安装

1. 安装 Minecraft 1.20.1 与 Forge 47.x。
2. 将 Release 中的 `forge-breach-1.6.10.jar` 放入客户端和服务端的 `mods`。
3. 同时安装 **GeckoLib 4.8.4**（`geckolib-forge-1.20.1-4.8.4.jar`）。
4. 客户端与服务端必须使用相同版本；当前网络协议为 `6`。

## 构建

需要 JDK 17+ 与 Gradle：

```text
gradle build --no-daemon
```

构建脚本使用 `libs/` 下的 GeckoLib 4.8.4 作为本地依赖。产物位于 `build/libs/forge-breach-<version>.jar`。

## 版本发布约定

每个版本使用独立 tag 与 GitHub Release：源码提交到 `main`，Release 附件上传对应构建产物。后续更新继续沿用该方式，历史版本保持可下载。
