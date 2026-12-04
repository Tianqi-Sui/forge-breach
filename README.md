# Forge Breach 1.7.9

Minecraft 1.20.1 / Forge 47.x 服务端与通用模组。

## 本版内容

- 技能槽改为固定 4 个：控制里只保留「激活技能槽 1~4」四条按键（默认 R / G / Z / B），
  不再随技能池里的技能数量增加而新增按键（此前是 10→11→12→13→14 一路跟着加）。
- 一个玩家最多同时装备 4 个技能；技能池里的技能本身数量不变，管理页「可选技能」
  仍然全部列出。槽位满 4 个后再添加会提示「4 个技能槽已满」，右键删除已有技能可空出槽位。
- 旧存档 / 旧版本里装备了超过 4 个技能的玩家，会被截断为前 4 个（服务端权威，登录时生效）。
- 沿用 1.7.8 的 Fumo 贴图修复：UV 岛外的纯黑空隙改为最近岛内颜色扩散填充，
  解决 7 个东方 Fumo 摆件在游戏里表面布满黑斑、细长“拉丝”的问题。
- 其余内容与 1.7.8 一致：Fumo 摆件方块（`fumo_reimu` 灵梦、`fumo_cirno` 琪露诺、
  `fumo_flandere` 芙兰、`fumo_inu` 犬走椛、`fumo_remilia` 蕾米莉亚、`fumo_yuuka` 幽香、
  `fumo_yuyu` 幽幽子）、控制面板、入场动画、音效播放、角色与 YSM 模型映射等。
- 几何仍放在 `assets/neoncmrx/fumomesh/`，不进 GeckoLib 扫描的 `geo/`，不会触发
  资源重载失败（文字变方块 / 完全无声）。
- 客户端与服务端需同时更新到 1.7.9；TaCZ 建议 `tacz-1.20.1-1.1.8-hotfix2.jar`。

## 构建

```text
gradle -p C:\Mine\Work\mod\RxForge_server\1.7.9 build --no-daemon --offline
```

离线构建如卡在 ForgeGradle 证书检查，可设：

```text
GRADLE_OPTS=-Dnet.minecraftforge.gradle.check.certs=false -Dforgegradle.env_check=false
```

产物：`build/libs/forge-breach-1.7.9.jar`。
