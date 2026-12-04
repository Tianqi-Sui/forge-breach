# Forge Breach 1.7.7

Minecraft 1.20.1 / Forge 47.x 服务端与通用模组。

## 本版内容

- 修复 1.7.6 的致命问题：Fumo 几何文件放在 `assets/neoncmrx/geo/` 下，
  被 GeckoLib 的资源重载扫描当成自己的模型解析并抛错，导致整次资源重载失败——
  表现为主界面全部文字变成方块、游戏完全无声。
- 几何文件改放 `assets/neoncmrx/fumomesh/<变体>.json`（不再位于 GeckoLib 扫描的 `geo/` 目录），
  由本模组自带的 poly_mesh 解析器读取，GeckoLib 不会再碰它们。
- 方块模型的 `particle` 改指向 128² 物品图标，避免 7 张 1024² 大贴图被拼进方块图集。
- 内容同 1.7.6：7 个东方 Fumo 摆件方块（`fumo_reimu` 灵梦、`fumo_cirno` 琪露诺、
  `fumo_flandere` 芙兰、`fumo_inu` 犬走椛、`fumo_remilia` 蕾米莉亚、`fumo_yuuka` 幽香、
  `fumo_yuyu` 幽幽子），可交互方块实体，右键有响应但本版不产生效果。
- 碰撞箱按模型顶点包围盒逐变体生成，随放置朝向 90° 交换 X/Z 半宽，最高约 0.95 格。
- 模型按 `poly_mesh` 1:1 三角面绘制，不减面、不方块化；后台线程解析，进入世界时预加载。
- 客户端与服务端需同时更新到 1.7.7；TaCZ 建议 `tacz-1.20.1-1.1.8-hotfix2.jar`。

## 构建

```text
gradle -p C:\Mine\Work\mod\RxForge_server\1.7.7 build --no-daemon --offline
```

离线构建如卡在 ForgeGradle 证书检查，可设：

```text
GRADLE_OPTS=-Dnet.minecraftforge.gradle.check.certs=false -Dforgegradle.env_check=false
```

产物：`build/libs/forge-breach-1.7.7.jar`。
