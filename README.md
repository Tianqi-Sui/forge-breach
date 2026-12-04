# Forge Breach 1.7.6

Minecraft 1.20.1 / Forge 47.x 服务端与通用模组。

## 本版内容

- 新增 7 个东方 Fumo 摆件方块（可交互方块实体，类似箱子）：
  - `fumo_reimu` 灵梦、`fumo_cirno` 琪露诺、`fumo_flandere` 芙兰、`fumo_inu` 犬走椛、
    `fumo_remilia` 蕾米莉亚、`fumo_yuuka` 幽香、`fumo_yuyu` 幽幽子。
- 模型来自 `C:\Mine\产物\fumo模型` 的 Bedrock `poly_mesh`（format 1.16.0）几何，
  按 1:1 三角面逐三角形绘制，不减面、不方块化，保留原始布偶轮廓与布料褶皱。
- 自定义渲染：方块本体不烘焙 JSON 模型，由 `FumoBlockRenderer` 直接提交三角网格，
  GeckoLib 4.8.4 不消费 `poly_mesh`，因此不走 GeckoLib。
- 碰撞箱按模型顶点实际包围盒逐变体生成，并随放置朝向旋转 90° 交换 X/Z 半宽；
  七个变体最高约 0.95 格，均落在单格内，可站在其上、可正常选中。
- 右键可交互：`FumoBlockEntity#onInteract` 已接通服务端回调，当前为空实现（本版不加效果）。
- 贴图由 2048² 降采样到 1024²（源材质为 1-bit alpha，`entityCutoutNoCull` 裁切）；
  物品图标为软件光栅化的 128² 3/4 视角预览图。
- 网格解析在后台线程完成，进入世界时预加载全部七个模型，避免首次放置时卡顿。
- 保留 1.7.5 的 YSM 模型映射、1.7.4 的混沌分裂者指挥官全类型创造弹药箱、
  1.7.3 的任意地点枪械改装、1.7.2 的音效与入场动画改动。
- 客户端与服务端需同时更新到 1.7.6；TaCZ 建议 `tacz-1.20.1-1.1.8-hotfix2.jar`。

## 构建

```text
gradle -p C:\Mine\Work\mod\RxForge_server\1.7.6 build --no-daemon --offline
```

离线构建如卡在 ForgeGradle 证书检查，可设：

```text
GRADLE_OPTS=-Dnet.minecraftforge.gradle.check.certs=false -Dforgegradle.env_check=false
```

产物：`build/libs/forge-breach-1.7.6.jar`。
