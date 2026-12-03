# Forge Breach 1.7.3

Minecraft 1.20.1 / Forge 47.x 服务端与通用模组。

## 本版内容

- 新增「任意地点枪械改装」：手持枪械按 `X` 打开浅色改装面板，任意维度/位置可用。
- 面板按 TaCZ 的六个槽位（瞄准镜/枪口/枪托/握把/激光/扩容弹匣）分页列出全部**已注册且该枪械 tags 允许**的配件，左键安装/卸下。
- 安装不检查、也不消耗背包中的配件物品；服务端仍用 `IGun.allowAttachment` 做最终兼容校验，绕过 `hasAttachmentLock` 并显示橙色提示。
- 免费安装的配件在枪械 NBT `RxForgeRefitFree` 中按「槽位→配件 id」记录；卸下/替换时只丢弃本模组免费安装的旧件，玩家自带正品退回背包（满则掉落），不凭空产出物品。
- 新独立网络通道 `neoncmrx:gun_refit`（协议 1），主技能通道协议仍为 `6`；仅在检测到 TaCZ 时注册，TaCZ 为可选依赖（不打包）。
- 保留 1.7.2 全部内容：MTF-start 音效、C-D-start 更名、音效跟随实体、控制面板音效播放、CI 警告条居中、入场动画、观察者皮肤回退、科研人员分类与 YSM 模型匹配。
- 模组显示名 Forge Breach，描述 ForgeBreach。
- 客户端与服务端需同时更新到 1.7.3；TaCZ 建议 `tacz-1.20.1-1.1.8-hotfix2.jar`。

## 构建

```text
gradle -p C:\Mine\Work\mod\RxForge_server\1.7.3 build --no-daemon --offline
```

离线构建如卡在 ForgeGradle 证书检查，可设：

```text
GRADLE_OPTS=-Dnet.minecraftforge.gradle.check.certs=false -Dforgegradle.env_check=false
```

产物：`build/libs/forge-breach-1.7.3.jar`。
