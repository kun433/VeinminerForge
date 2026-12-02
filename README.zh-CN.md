# Veinminer (Forge)

[MiraculixxT/Veinminer](https://github.com/MiraculixxT/Veinminer) 的 Forge 移植版：挖掉一个方块，连通的同种方块会连锁挖掉。

**这是非官方衍生作品。** 原版 Veinminer 用 Kotlin 编写，面向 Fabric / NeoForge / Paper；本项目是针对 Minecraft Forge 的独立 Java 重实现，目前覆盖：

| 版本 | Forge | 构建 | 产物 |
| --- | --- | --- | --- |
| Minecraft 1.16.4 / 1.16.5 | 35.x | JDK 8+（`--release 8`） | `v1.16.4/build/libs/Veinminer-1.16.4-Forge-1.0.0.jar` |
| Minecraft 1.21 | 51.x | JDK 21+（`--release 21`） | `v1.21.0/build/libs/Veinminer-1.21.0-Forge-1.0.0.jar` |

仅服务端。把 jar 放进服务器 `mods/` 目录即可，客户端无需装模组。

## 功能

- 挖一个方块，整条矿脉连锁挖掉（对同类型邻居做 BFS，与上游算法一致）。
- 方块分组（`/veinminer groups`），例如把 `oak_log` 与 `oak_leaves` 编进一组就能整棵树一起挖。
- 所有参数可在线调整，以 JSON 存放在 `config/Veinminer/`（`settings.json`、`blocks.json`、`groups.json`），与原版布局一致。

## 指令

`/veinminer`（基础指令，显示版本）

| 指令 | 权限 | 说明 |
| --- | --- | --- |
| `/veinminer blocks add <方块>` / `remove <方块>` | op（等级 3） | 管理可连锁挖掘的方块列表 |
| `/veinminer toggle` | op（等级 3） | 全局开关连锁挖掘 |
| `/veinminer reload` | op（等级 3） | 从磁盘重载配置 |
| `/veinminer settings <键> <值>` | op（等级 3） | 调整 `mustSneak`、`cooldown`、`delay`、`maxChain`、`needCorrectTool`、`searchRadius`、`permissionRestricted`、`mergeItemDrops` |
| `/veinminer groups` / `list` | op（等级 3） | 查看方块分组 |
| `/veinminer groups create <名称> [方块1] [方块2]` | op（等级 3） | 创建分组 |
| `/veinminer groups remove <名称>` | op（等级 3） | 删除分组 |
| `/veinminer groups edit <名称> add <方块>` / `remove <方块>` | op（等级 3） | 编辑分组内容 |

## 默认设置（`config/Veinminer/settings.json`）

| 键 | 默认值 | 含义 |
| --- | --- | --- |
| `cooldown` | 20 tick | 每个玩家两次连锁挖掘的冷却 |
| `mustSneak` | `false` | 需要潜行才触发连锁挖掘 |
| `delay` | 1 tick | 单个方块被破坏之间的间隔 |
| `maxChain` | 100 | 单次连锁挖掘的最大方块数 |
| `needCorrectTool` | `true` | 只有手持正确工具才会连锁 |
| `searchRadius` | 1 | 邻居扫描半径 |
| `permissionRestricted` | `false` | 需要 `veinminer.use` 权限 |
| `mergeItemDrops` | `false` | 合并一次连锁挖掘的掉落物 |

## 构建

每个版本目录都是独立的 Gradle 工程：

```text
cd v1.16.4 && gradle build   # ForgeGradle 4，需要 JDK 8-11
cd v1.21.0 && gradle build   # ForgeGradle 6，需要 JDK 21
```

`gradle.properties` 是本机配置（JDK 路径、代理），有意不入库——需要时自行创建。

## 许可

本项目遵循原作品，以 **GNU Affero 通用公共许可证 v3.0（AGPL-3.0）** 发布。

- 原版 Veinminer 作者 [Miraculixx](https://github.com/MiraculixxT) 与 Max Bossing：<https://github.com/MiraculixxT/Veinminer>（AGPL 3.0）
- 本 Forge 移植版是衍生作品，因此同样以 AGPL-3.0 分发，全文见 [LICENSE](LICENSE)。

如果你修改本项目并以网络服务形式提供（Minecraft 服务器也算），必须按 AGPL-3.0 向该服务的用户提供对应源代码。
