# 女仆微调 (Maid Tweaks)

> ## 🧊 历史冻结快照（只读留档）· 不是最新版，不发布 jar / Release
>
> - **状态与用途**：这是 2026-12-17 上午的旧飞机兼容开发分支快照，已冻结、不再追加任何改动；仅用于留档和追溯历史实现。内容可能停在当时的测试版，不代表我们当前稳定运行的新版本。
> - **分支来源**：女仆微调主线的历史分叉快照（停在 `849b77c`）；曾负责飞机相关实验，后来相关可用改动已汇入 `maidtweaks` 主线，后续不再回写本快照。
> - **相对早期旧版已包含的改进（仅历史记录）**：女仆相对主人范围固定 12/24/32 格、移除自研飞机门处理器并恢复 Civilian Aviation 原版右键开门、女仆座位/视角/安全下车等飞机联动基础。
> - **潜在问题/限制**：基于当时旧代码，不包含之后主线的弹性睡眠、找床协调、Voxy 高空视野修复、船分支或其他新修正；已知问题同当时 Beta 声明，叠加旧模组/版本可能不兼容。**当前请使用 [maidtweaks 主线](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks) 的新版本，不要选这个历史快照安装。**

> **以下为历史文档原文（其中的“当前/测试版”等措辞指当时状态）：**


Touhou Little Maid 的体验向微调模组。所有功能都尽量采用事件驱动实现，避免常驻轮询。

## 功能

- **女仆床可用**：玩家可以在女仆床上睡觉、设置重生点；白天/雷暴规则与原版一致
- **按工作状态睡觉**：白班夜里睡、夜班白天睡、全天班不睡；只在该休息（REST）时找床
- **任意床**：女仆会睡原版床、女仆床以及没有注册 POI 的模组床（范围 48 格）
- **危险方块规避**：营火、火、岩浆、岩浆块、仙人掌、甜浆果、凋零玫瑰、细雪等
- **悬崖/深水规避**：寻路对落差和水域加高代价，狭窄空间仍可贴墙通过
- **坠落保护**：女仆不会受到坠落伤害
- **游泳 buff**：和女仆一起游泳时，双方获得海豚的恩惠 + 水下呼吸
- **摇铃召唤**：绑定女仆后右键摇铃即可召唤；跨维度通过手动迁移实体实现，未加载区块会强制加载并等待实体出现
- **与 Maid Guard 配合**：护卫功能已拆分为独立模组 `maidguard`，本模组只保留睡觉/床/摇铃/安全/游泳/保存等体验修正
- **手动存档**：暂停菜单底部新增「保存世界」按钮


## 1.0.3-beta 新增

- **键位保护可编辑**：打开按键设置时暂停恢复；用户保存后自动写入新的基准快照，不再被模组被动覆写
- **家园范围混合判定**：绑定床 32 格 + Civillis（文礼）城镇中心/高文明区；夜间会从家园范围内走回自己的床
- **村民式游荡**：空闲时使用原版 `RandomStroll` 的 0.4 速度、10×7 搜索范围；家园限制与夜间回床仍由 TLM / 本模组处理
- **跟随与游泳**：安全跟随步态、超过 64 格/不可达传送、上岸寻岸与泳姿稳定
- **Immersive Aircraft 联动**：女仆座位高度对齐玩家、解除座椅视角夹角、创造破坏/坠毁前安全下车、载具状态跟随主人、第一人称驾驶舱动态模糊关闭、Civilian Aviation 异常灯光特效停用
- **可选依赖**：Immersive Aircraft、Civillis 使用官方类；没有安装时相关联动自动跳过

外部配置与 Photon 补丁说明见 [docs/OPTIONAL_INTEGRATIONS.md](docs/OPTIONAL_INTEGRATIONS.md)。

## 依赖与兼容性

- Minecraft 1.21.1
- NeoForge 21.1.x
- [Touhou Little Maid](https://modrinth.com/mod/touhou-little-maid) **1.5.4（`[1.5.4,1.6)`）**
- **不需要 Farmer's Delight 或其他模组**；危险方块标签只引用原版方块
- 可选联动：[Immersive Aircraft](https://modrinth.com/mod/immersive-aircraft)、[Civillis / 文礼](https://modrinth.com/mod/civillis)（未安装时自动跳过）
- 客户端与服务端都建议安装；仅在客户端安装时服务端侧行为不会生效

> 女仆的驯服/诱惑食物由 TLM 自己的配置 `touhou_little_maid-common.toml` 决定。
> TLM 默认是蛋糕；本整合使用 **原版南瓜派 `minecraft:pumpkin_pie`**（易获取、有仪式感，且不依赖其他模组）。
> 如需改回蛋糕或换别的食物，修改该文件的 `MaidTamedItem` / `MaidTemptationItem` 即可。

## 安装

把 jar 放进 `mods/` 目录即可，客户端与服务端都需要安装（部分功能仅客户端）。

## 构建

```bash
./gradlew build
```

产物在 `build/libs/maidtweaks-1.0.3-beta.jar`。

## 配置

首次启动会生成 `config/maidtweaks-common.toml`，所有功能都通过它控制（无 GUI）：

| 分组 | 选项 |
|---|---|
| `general` | `enabled` 总开关 |
| `guard` | `enabled`、`radius`、`threatRadius`、`wakeSleepingMaids`、`graceTicks`、`watchTicks`、`minGuardTicks`、`arrowThreshold` |
| `sleep` | `enabled`、`bedSearchRadius`、`playerRadius`、`retryIntervalTicks`、`maxRetries` |
| `bed` | `maidBedForPlayer`、`protectBedsWithSleepingMaid` |
| `safety` | `enabled`、`fallImmunity`、`hazardRescue`、`avoidCliffs`、`cliffDepth`、`avoidDeepWater` |
| `swim` | `enabled`、`radius`、`dolphinsGrace`、`waterBreathing`、`buffDurationTicks` |
| `bell` | `enabled`、`crossDimension`、`instantSummon`、`loadUnloadedChunk` |
| `client` | `saveButton` |

## 开发与交接文档

- [开发交接手册](docs/DEV_HANDOVER.md)：当前行为、固定成功流程、错误与经验目录、交接检查表
- [开发验证与试错日志](docs/VALIDATION_LOG.md)：每次验证/试错必须追加记录

> Beta 分支不保证稳定；所有改动先备份存档并在测试存档验证。

## 已知限制

- 女仆饥饿速率未修改：TLM 1.5.4 中没有被动饥饿递减逻辑
- 跨维度摇铃依赖 TLM 记录的最近位置；女仆死亡后无法召回

## 许可

MIT
## 致谢

- 原模组：[Touhou Little Maid](https://modrinth.com/mod/touhou-little-maid)（作者 Tartaric Acid）
- 本模组是独立的附属扩展，不包含原模组代码，与原作者无隶属关系
- 图标：本项目自制
## A/B 版本说明

同一份代码、同一套默认参数，只区分发布对象：

- **A 版本地全量**：完整模组环境（可搭配附属、TACZ 枪包、任务扩展等）
- **B 版外发轻量**：只保证 **原版游戏 + 原版女仆 + 原版 TACZ** 环境可用，不依赖任何附属

两个版本功能与配置完全一致，区别只在测试/发布环境。
