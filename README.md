# 女仆微调 · 胶片床边复活 (Maid Tweaks: Film Bed Revival)

> ## 状态：⚠️ 新功能测试分支（Beta）· 拿死亡女仆的胶片右键家里的床，免费把她接回来
>
> - **版本**：基于女仆微调主线 `1.0.3-beta`（`08358f0`）的独立功能分支 `maidtweaks-maid-respawn`。主线原有全部功能与 Beta 边界仍适用；本功能也仍是新功能测试，不冒充正式稳定版。
> - **分支来源**：从 `maidtweaks` `08358f0` 切出。初版曾尝试“致死瞬间拦截自动回床”，后按 sensei 的设计改为**完全保留 TLM 原版死亡/墓碑/胶片生成/祭坛/神龛逻辑**，只新增一个极薄的事件层：用原版胶片右键床即可复活。旧自动拦截代码与 Mixin 已从分支移除。
> - **解决的问题**：TLM 原版死后会掉墓碑（内含该女仆的胶片和物品），但复活需要祭坛配方（胶片+青金石等）或神龛且扣血，太麻烦、太像仪式。本分支让玩家只要**手里拿着死亡女仆的胶片，直接右键家里的床**，她就会像玩家回出生点一样回到床边。**不需要祭坛、神龛、仪式建筑、额外素材、扣血或等待。**
> - **具体行为**：玩家手持任意带数据的 TLM `film` 右键任意可正常辨认的床（各色原版床、TLM 女仆床、继承 `BedBlock` 的模组床）→ 用原版 `BedBlock.findStandUpPosition` 找床边安全落脚点 → 调 TLM 自己的 `ItemFilm.filmToMaid(...)` 按原始胶片数据生成女仆并正常消耗这 1 张胶片 → 把刚生成的女仆摆到床侧安全位置、面向床外、站姿、40 tick 短暂无敌 → 给主人一条简短提示“%s 在床上睁开眼，回到了你身边”。右键床不会再触发睡觉/设置重生点/误放其他方块。
> - **原版逻辑零改写**：`maidtweaks` 主线对 TLM 的睡眠、死亡、墓碑没有新增 Mixin 拦截；本分支不监听/取消 `MaidDeathEvent`，不改 `ItemFilm`、`AltarRecipe`、`BlockShrine`，也不动第三方 jar。TLM 自己掉墓碑/胶片、其他模组监听死亡、额外生命护符、物品附魔消失规则、祭坛与神龛复活全部照原版继续工作；玩家仍可选择原来的祭坛/神龛方式。
> - **女仆数据范围按 TLM 胶片原规则**：复活使用胶片中保存的女仆数据（与 TLM 原生神龛/祭坛复活一致）。TLM 的 `maidToFilm` 会剥离背包/Bauble/经验/装备等字段并单独留在墓碑里——因此胶片负责“人回来”，物品仍在原版死亡墓碑中需玩家自行取回；本分支不额外吞并或复制任何掉落物，也不把墓碑自动搬回家。
> - **和玩家的不同**：不是自动重生，而是需要玩家亲自拿胶片回家右键床；不用额外成本；同一张胶片消耗一次；不需要先睡过这张床，也不要求这张床是玩家重生点——只要是家附近的床就行。床边被完全堵住找不到落脚位时会提示“床边没有足够的安全空间”，不消耗胶片。
> - **配置**（`config/maidtweaks-common.toml` 的 `[maidRespawn] enabled=true`）：功能总开关；全局 `general.enabled=false` 时同样停用。旧版曾生成的 `fallbackToWorldSpawn` 已废弃，不再使用。
> - **验证状态**：已编译并部署到 live，12138 正常启动、旧自动回床 Mixin/配置清理正常、`[maidRespawn] enabled=true` 生效、无本项目 mixin 错误。**右键床实际触发复活的游戏内点击路径尚未实测**（本轮没有自动模拟玩家右键；不冒充已验证）。仍标 Beta：需要先在测试存档用真实流程验收——女仆原版死亡掉墓碑 → 取出她的胶片 → 拿胶片右键家里的床 → 确认床边重生/胶片消耗/无额外素材/无祭坛或神龛参与。详见 [docs/FILM_BED_REVIVE.md](docs/FILM_BED_REVIVE.md)。
>
> 实现细节、来源、边界与验证记录见 [docs/FILM_BED_REVIVE.md](docs/FILM_BED_REVIVE.md)；下方保留来自主线的功能、构建、配置与 KNOWN_ISSUES 文档。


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
