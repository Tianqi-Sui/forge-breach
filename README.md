# Forge Breach 1.7.8

Minecraft 1.20.1 / Forge 47.x 服务端与通用模组。

## 本版内容

- 修复 7 个东方 Fumo 摆件在游戏内渲染碎裂的问题：方块贴图 UV 岛之外原本是纯黑空隙
  （蕾米莉亚那张有 49% 的像素接近纯黑），游戏缩小采样时黑色会渗进岛内，表现为模型
  表面布满黑色碎斑与细长“拉丝”、轮廓毛糙。
- 处理方式：按每个变体的 UV 岛光栅化掩码，把岛外像素用最近岛内颜色逐环扩散填充，
  再对填充区轻微平滑；成品贴图岛外不再有黑，采样落点取到的都是邻近布料颜色。
  7 张 1024² 贴图的近黑像素占比：remilia 49.1%→0.3%、flandere 25.1%→3.1%、
  yuyu 40.8%→1.7%、reimu 11.0%→8.1%（灵梦头发本身是黑的，属正常内容）。
- 其余内容与 1.7.7 一致：7 个 Fumo 摆件方块（`fumo_reimu` 灵梦、`fumo_cirno` 琪露诺、
  `fumo_flandere` 芙兰、`fumo_inu` 犬走椛、`fumo_remilia` 蕾米莉亚、`fumo_yuuka` 幽香、
  `fumo_yuyu` 幽幽子），可交互方块实体，右键有响应但本版不产生效果。
- 几何仍在 `assets/neoncmrx/fumomesh/<变体>.json`，不放进 GeckoLib 扫描的 `geo/`，
  不会再触发 1.7.6 那种资源重载失败（文字变方块、完全无声）。
- 碰撞箱按模型顶点包围盒逐变体生成，随放置朝向 90° 交换 X/Z 半宽，最高约 0.95 格。
- 客户端与服务端需同时更新到 1.7.8；TaCZ 建议 `tacz-1.20.1-1.1.8-hotfix2.jar`。

## 构建

```text
gradle -p C:\Mine\Work\mod\RxForge_server\1.7.8 build --no-daemon --offline
```

离线构建如卡在 ForgeGradle 证书检查，可设：

```text
GRADLE_OPTS=-Dnet.minecraftforge.gradle.check.certs=false -Dforgegradle.env_check=false
```

产物：`build/libs/forge-breach-1.7.8.jar`。
