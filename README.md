# Forge Breach 1.7.4

Minecraft 1.20.1 / Forge 47.x 服务端与通用模组。

## 本版内容

- 混沌分裂者 指挥官自带装备新增「全类型创造弹药箱」（`tacz:ammo_box{AllTypeCreative:1b}`）。
- 保留 1.7.3 全部内容：任意地点枪械改装（手持枪械按 `X` 打开面板，六个槽位分页，免费装卸已注册且该枪允许的配件）。
- 枪械改装记录写入 NBT `RxForgeRefitFree`；卸下/替换只丢弃本模组免费安装的旧件，玩家自带正品退回背包（满则掉落）。
- 独立网络通道 `neoncmrx:gun_refit`（协议 1），主技能通道协议仍为 `6`；TaCZ 为可选依赖，不打包。
- 保留 1.7.2 全部内容：MTF-start 音效、C-D-start 更名、音效跟随实体、控制面板音效播放、CI 警告条居中、入场动画、观察者皮肤回退、科研人员分类与 YSM 模型匹配。
- 模组显示名 Forge Breach，描述 ForgeBreach。
- 客户端与服务端需同时更新到 1.7.4；TaCZ 建议 `tacz-1.20.1-1.1.8-hotfix2.jar`。

## 构建

```text
gradle -p C:\Mine\Work\mod\RxForge_server\1.7.4 build --no-daemon --offline
```

离线构建如卡在 ForgeGradle 证书检查，可设：

```text
GRADLE_OPTS=-Dnet.minecraftforge.gradle.check.certs=false -Dforgegradle.env_check=false
```

产物：`build/libs/forge-breach-1.7.4.jar`。
