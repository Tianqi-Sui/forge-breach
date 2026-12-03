# Forge Breach 1.7.5

Minecraft 1.20.1 / Forge 47.x 服务端与通用模组。

## 本版内容

- 按 YSM `custom` 目录补齐现有角色的模型映射：
  - 基金会：`MTF 中尉` → `mtf_commander`，`MTF 安全主管` → `mtf_internal`。
  - 混沌分裂者：士兵/扫描专员/恶魔/重装/指挥官 → `ci_soldier`/`ci_scanner`/`ci_demoman`/`ci_juggernaut`/`ci_commander`。
  - 蛇之手：士兵/特种专员/指挥官 → `sh_soldier`/`sh_chemist`/`sh_commander`。
  - 美国陆军：士兵/特别专员/指挥官/渗透者 → `uiu_soldier`/`uiu_specialist`/`uiu_commander`/`uiu_infiltrator`。
  - 保留 GOC 三角色、D级人员四角色、科研人员六角色和 `SCP-912` 的原有映射。
- 没有对应 YSM 模型的角色显式回退 `default`，切换角色时不会残留上一个角色的模型。
- `scp811` 暂无对应现有角色，本次不启用；`sci_speedwone` 按要求不启用。
- 保留 1.7.4 的混沌分裂者指挥官全类型创造弹药箱、1.7.3 的任意地点枪械改装、1.7.2 的音效与入场动画改动。
- 客户端与服务端需同时更新到 1.7.5；TaCZ 建议 `tacz-1.20.1-1.1.8-hotfix2.jar`。

## 构建

```text
gradle -p C:\Mine\Work\mod\RxForge_server\1.7.5 build --no-daemon --offline
```

离线构建如卡在 ForgeGradle 证书检查，可设：

```text
GRADLE_OPTS=-Dnet.minecraftforge.gradle.check.certs=false -Dforgegradle.env_check=false
```

产物：`build/libs/forge-breach-1.7.5.jar`。
