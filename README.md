# 女仆微调 · 女仆床上重生 (Maid Tweaks: Maid Bed Respawn)

> ## 状态：⚠️ 新功能测试分支（Beta）· 女仆死亡后在上一次真正睡过的床上重生（live 启动 + 受控致死/回床/回退测试通过）
>
> - **版本**：在女仆微调主线 `1.0.3-beta`（`08358f0`）之上新增的独立功能分支 `maidtweaks-maid-respawn`；包含主线原有全部功能 + 本分支新增的床上重生。主线的 Beta 边界仍适用，本功能自身也仍属新功能测试。
> - **分支来源**：从 `maidtweaks` 主线提交 `08358f0` 切出，独立维护；不混入 `maidguard` / `maidtweaks-ships` / 汉化包等其它方向，也不动第三方 jar。TLM 仍通过 `@Mixin` 可选扩展记录睡觉位置、监听官方可取消 `MaidDeathEvent`。
> - **解决的问题/新功能**：TLM 原版女仆死亡后只能用备份/特殊道具恢复，没有“像玩家一样睡过的床就是重生点”。本分支在女仆真正入睡时把床的维度与方块坐标写入她自己的持久 NBT（随存档/备份保存）；致死时在最终死亡前取消并把**同一个女仆实体**送回那张床。
> - **和玩家一样的部分**：用原版 `BedBlock.findStandUpPosition` 找床边安全落脚点与朝向；清火焰/冰冻/药水效果/摔落与速度并恢复最大生命，给予短暂无敌帧；床被破坏、堵住或记录了不存在的维度时按配置退回主世界出生点附近的安全位置；跨维度死亡会回到床所在维度。
> - **和玩家不同的部分（有意保留）**：不删除/复制实体，UUID、背包、装备、好感度、模型、任务与备份数据都保留；不产生死亡掉落与散落经验；不需要玩家点重生按钮；不会消耗床。女仆**必须在本分支生效后至少真正睡过一次床**才有记录；之前从未在这里睡过床的女仆仍按 TLM 原版死亡处理（不会随便拿日程点充当床）。
> - **已验证（2026-12-18 晚，live 12138）**：编译/启动正常，`maidtweaks-maid-respawn` 日志与配置生效；用一次性测试女仆 + 临时测试床做受控致命伤害：① 注入有效床位记录 → 被传送到床边、满血 20、无敌帧正常，日志 `reason=last-slept-bed target=(260.500,121.563,321.500)`；② 拆掉床再致死 → 回主世界出生点安全位置，日志 `reason=world-spawn-fallback target=(-79.500,75.000,176.500)`；③ 清除记录后正常死亡 → 日志 `died without a usable respawn bed; normal death`，实体被移除。测试女仆/测试床/临时计分板均已清理。**仍未经真实自然入睡触发记录、跨维度、多人/主人通知、TLM 护符/其他模组死亡监听交互的实机验证**，所以仍标新功能测试分支而非稳定版。
> - **潜在问题/未验证边界**：真实睡眠 mixin 记录路径只验证了注入加载，尚未让测试女仆自然睡一觉确认 NBT 写入；尚未覆盖所有死亡来源、其他模组取消 `MaidDeathEvent`、TLM 额外生命护符优先消耗、其他模组的非标准床、跨维度、多人服务器。死亡时取消可能改变部分原本的死亡结算（好感度事件/其它监听器仍可能执行），请先备份存档并在测试存档验收。
> - **配置**（`config/maidtweaks-common.toml` 的 `[maidRespawn]`）：
>   - `enabled = true`：女仆床上重生开关；全局 `general.enabled=false` 时同样停用。
>   - `fallbackToWorldSpawn = true`：上次的床被破坏/堵住或维度不可用时退回主世界出生点；设 `false` 则这种女仆按原版死亡。
>
> 实现细节、边界与验证记录见 [docs/MAID_RESPAWN.md](docs/MAID_RESPAWN.md)；下方保留来自主线的基础功能、构建、配置与 KNOWN_ISSUES 文档。


## 项目分栏（分支 / Fork 导航）

> 仓库主页按独立方向分栏；以后 fork 或新增的分支模组统一挂到这里，并在 [docs/BRANCHES.md](docs/BRANCHES.md) 登记。

| 分栏 | 方向 | 内容与状态 | 入口 |
|---|---|---|---|
| **女仆微调（默认主页）** | 女仆体验向微调 | Touhou Little Maid 1.5.4 睡眠/跟随/游泳/飞机兼容/Voxy 空中视野；1.0.3-beta 测试版 | [maidtweaks 分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks) |
| **船载具研发** | aleki's Nifty Ships 适配 | 女仆自动登船/下船、座位位置修正、原版问题自研清单；独立研发，不回写主分支 | [maidtweaks-ships 分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-ships) · [研发说明](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-ships/docs/SHIP_BRANCH.md) |
| **模组汉化包** | Minecraft 1.21.1 zh_cn 补全 | 71 个命名空间、3,522 个缺失键；仅缺失键资源包，含源文件、构建脚本、验证 workflow 与成品 zip | [maidtweaks-lang-zh 分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-lang-zh) · [资源包成品](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-lang-zh/dist/MaidTweaks-ModChinese.zip) |
| **飞机兼容（旧快照）** | 历史快照 | 只读保留，不再追加改动 | [maidtweaks-aircraft 分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-aircraft) |
| **Fork / 后续分支** | 待登记 | 以后所有 fork 出来的模组/分支都挂到主页这里，写清方向、入口与维护状态 | [分支登记表](docs/BRANCHES.md) |

Touhou Little Maid 的体验向微调模组。所有功能都尽量采用事件驱动实现，避免常驻轮询。

## 功能

- **女仆床可用**：玩家可以在女仆床上睡觉、设置重生点；白天/雷暴规则与原版一致
- **按工作状态睡觉**：白班从黄昏（dayTime 13000）进入睡眠窗口、夜班白天睡、全天班默认不主动睡；不再严格卡 TLM REST 边界，跟随/家园都适用
- **任意床**：女仆会睡原版床、女仆床以及没有注册 POI 的模组床（范围 48 格）
- **危险方块规避**：营火、火、岩浆、岩浆块、仙人掌、甜浆果、凋零玫瑰、细雪等
- **悬崖/深水规避**：寻路对落差和水域加高代价，狭窄空间仍可贴墙通过
- **坠落保护**：女仆不会受到坠落伤害
- **游泳 buff**：和女仆一起游泳时，双方获得海豚的恩惠 + 水下呼吸
- **摇铃召唤**：绑定女仆后右键摇铃即可召唤；跨维度通过手动迁移实体实现，未加载区块会强制加载并等待实体出现
- **与 Maid Guard 配合**：护卫功能已拆分为独立模组 `maidguard`，本模组只保留睡觉/床/摇铃/安全/游泳/保存等体验修正
- **手动存档**：暂停菜单底部新增「保存世界」按钮


## 2026-12-17 测试版收尾（1.0.3-beta）

- 女仆相对主人范围固定为格数：强活动 12 格、弱活动 24 格、游荡/水漂外圈锚点 32 格；不读取、不修改游戏环境加载
- 跟随防拉回：主人离开空闲锚点至少 4 格才触发；陆地静止时女仆自然游荡/返回，不粗暴传送
- 游泳上岸：手工岸点方案（搜索半径 32、缓存 60 tick、优先主人一侧岸点）；4 套泳装识别；仅 1 格深水可漂浮，2 格以上不上浮；80% 玩家实测泳速
- 空手右键自有、清醒、存活的女仆直接打开背包 GUI：飞机上使用驾驶舱相机射线 + 同载具座位兜底，并经本模组 payload 直接请求服务端打开；不远程打开后舱乘客
- 实机已验证：飞机上右键旁边女仆可打开背包 GUI，支持空中管理女仆武器配置
- 地面睡眠更灵活：白班黄昏 13000 起即可找床；同班次 32 格内女仆去睡会带动同伴；家园范围内跟随女仆同样找床，附近有床时无视跟随状态
- 跟随找床优先级：家园点或相邻家园模式女仆的家园范围内，跟随女仆也按家园搜床；附近有床时先清空跟随/召回/疾跑并让路，找床和睡眠不打架
- 高空飞行地平线：Voxy 基础与飞行均 8 sections（256 区块 / 4096 格）；VoxySeedGen 开启 continuous 持续跟随生成（fillRadius=256、6 线程、地形优先、关树/叶/结构），LOD 轮廓细化降到粗粒度（最高 256）；服务器视距保持原值、不暂停后台摄取，地形持续向地平线延展
- 飞机门：不自研统一门交互；带门飞机走 Civilian Aviation / IA Steampunked 原版右键门盒，无门飞机保持原版
- 详细调研见 docs/AIRCRAFT_DOORS_RESEARCH.md

## 1.0.3-beta 新增

- **键位保护可编辑**：打开按键设置时暂停恢复；用户保存后自动写入新的基准快照，不再被模组被动覆写
- **家园范围混合判定**：绑定床 32 格 + Civillis（文礼）城镇中心/高文明区；夜间会从家园范围内走回自己的床
- **村民式游荡**：空闲时使用原版 `RandomStroll` 的 0.4 速度、10×7 搜索范围；家园限制与夜间回床仍由 TLM / 本模组处理
- **跟随与游泳**：安全跟随步态、主人相对 12/24/32 格范围、手工岸点上岸与泳姿稳定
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
- 女仆 12/24/32 格为模组自身活动/回传阈值，不强制加载区块，也不改变游戏环境 simulationDistance/renderDistance
- 飞机门交互由带门附属模组原版右键门盒负责；maidtweaks 不再覆盖飞机门行为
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
