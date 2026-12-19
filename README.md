# 雪柔喵喵的 1.21.1 女仆附加子系统与配套工程 ฅ^≥ ω ≤^ฅ♡

这个仓库的立项中心不是若干个互不相关的单独小模组，而是**一整套面向 Touhou Little Maid（TLM）的女仆附加子系统**：女仆微调是主体，护卫、胶片床边复活/死亡不掉落、灵魂账本、工作/睡眠/游泳/载具兼容是同一子系统内按职责拆开的模块；TermBridge 是开发测试工具，汉化/互通补丁是配套层。**飞行视野等与女仆无关的独立需求另开独立分支，不再混进女仆包。**  
**每个模组 / 方向一个独立分支**；源码、构建配置、更新说明与可下载归档都在对应分支和 Releases 下。仓库 `main` 只做门面、索引、联动说明与排期，不放模组源码。

> **旧版本已下架**：早期 1.0.0 / 1.0.1 / 1.0.2 等旧 Release 与标签已被我们当前自用的新版本取代（git 历史仍可追溯）。  
> **上架原则**：能长期自用、实机跑得稳的新版本才作为正式推荐；Beta 明确写测试版边界；未完成/未验证的内容也可以发出来留档、给 ideas 参考，但**绝不冒充稳定成品**，没有可用 jar 的就不发 jar。

## 状态图例

| 标记 | 含义 |
|---|---|
| ✅ 可用 / 自用稳定 | 我们本机实际启用并稳定运行，版本经过对应范围的实机验证；仍会写明适用环境与局限 |
| ⚠️ 测试版（Beta） | 我们本机正在使用、核心功能实机通过，但仍有明确未完整回归的场景或边界，不等同于正式稳定版 |
| 🧪 未经实机验证 / 实验 | 只做了编译、局部测试或仍为骨架；**仅供 ideas 参考与留档**，不是拿来即用的成品，请勿用于正常长期存档 |
| 🔧 开发工具 | 自用辅助工程，不是玩家玩法模组，有额外安全边界 |
| 🧊 冻结快照 | 历史只读留档，不再维护，不建议安装 |
| 📦 资源包 | 非可执行模组 jar 的资源包归档 |

## 女仆附加子系统：联动关系（先看这里）

| 模块 / 分支 | 在子系统里的职责 | 安装与联动关系 |
|---|---|---|
| **MaidTweaks 主体** · `maidtweaks` | 主模组：工作/日程睡眠、跟随/家园、游荡、游泳/安全、飞机/船等兼容基础能力；并已吸收灵魂账本与胶片复活/死亡不掉落 | **只装一个主线 MaidTweaks jar**。`1.0.3-beta.3` 已包含原 `maidtweaks-soul-ledger` 修复及原 `maidtweaks-maid-respawn` 最终代码；不要再叠加旧beta、`maidtweaks-soul-ledger` 分支构建或 `maidtweaks-maid-respawn` 旧jar，否则同mod id/重复处理会导致版本边界混乱。 |
| **灵魂账本** · `maidtweaks-soul-ledger`（已汇入主线） | 管理女仆死亡快照/复活账本与远端持久召回副本退役，防止胶片复活产生重复女仆 | 不再作为单独安装包；与主线同一提交发布。旧版召回副本复活修复已在该线通过强化回归；回收后离线账本检查是验收的一部分。 |
| **胶片床边复活 + 死亡不掉落** · 原`maidtweaks-maid-respawn`（已并入主线） | 胶片右键床边免费召回复活；女仆死亡时把背包/装备/饰品/经验等写入TLM胶片并清墓碑重复格，默认不掉落 | 从`1.0.3-beta.3`起由主线直接提供，不额外装旧respawn jar。复活走TLM官方`ItemFilm.filmToMaid`路径并与灵魂账本协同；真实死亡→胶片→右键床全链仍需补足实机验收，不因合分支就标稳定。 |
| **MaidGuard 女仆护卫** · `maidguard` | 独立战斗职责：按主人受袭/威胁接管武器、目标选择、远程/近战/TACZ兼容、恢复原任务装备 | **可选同装的独立jar**，是女仆子系统里的战斗同伴而非MaidTweaks内置类。与MaidTweaks通过TLM/NBT松耦合协作（护卫期间自研睡眠不应抢回控制）；两者可分别升级，但首次升级后应重做同场护卫+换班恢复测试。当前只保证已验证beta.5组合，不宣称任意版本交叉组合。 |
| **拼装船适配** · `maidtweaks-ships` | 女仆子系统可选载具扩展：乘船登舱/座位稳定/甲板相对行走/落水恢复等实验 | 独立实验分支，**不是主线依赖、不回写主线**。与MaidTweaks载具/跟随逻辑有重叠，必须按实验预发布说明单独测试；未完成前不要把它当作主线船功能。 |
| **汉化资源包 / 统一配方补丁** · `maidtweaks-lang-zh` / `maidtweaks-unification` | 配套层：补充第三方模组中文、对配套整合包输入配方做数据层互通 | 资源包仅补空不覆盖；互通jar data-only、不统一物品本体。它们不要求改MaidTweaks源码，但互通结果只对本机整合包环境验证，不是全环境通用前置。 |
| **TermBridge** · `termbridge` | 自用自动化测试桥，不参与女仆玩法 | 开发工具，仅单人 integrated server，文件命令可执行/退出；用于路试采证，不属于玩家运行女仆子系统的必需依赖。 |
| **Voxy Flight View** · `voxy-flight-view` | **非女仆模块**：从MaidTweaks拆出的独立飞行视野/LOD实验模组 | 独立mod id `voxyflightview`，不引用TLM/MaidTweaks，不随女仆包安装。旧`1.0.3-beta.2`含当时飞行调整；`beta.3`已移除飞行专用分支，若同时装旧beta.2与独立版可能重复调Voxy。独立版目前仅静态构建审计、未单独实机飞行。 |
| **Lightspeed Boat / Creeper Tweaks** | 非女仆附属的独立WIP想法 | 只有源码骨架、不发布jar，不与MaidGuard/Tweaks联动；不要与成熟子系统混为一体或当作已可用组件。 |

## 项目分栏

| 项目 / 分支 | 状态 | 版本与内容 | 来源 / 改进 / 潜在问题 |
|---|---|---|---|
| **女仆微调 (Maid Tweaks)** · `maidtweaks` | ⚠️ **测试版（Beta）** · 女仆子系统主体；beta.5为整合＋回床及醒后回岗栅栏门/手开门修复新构建 | `1.0.3-beta.5` 主线整合＋回床/清醒移动手开门修复：工作/日程睡眠、跟随/游泳/安全、家园工作锚修复、仅idle游荡0.36、末影腰包默认false、**灵魂账本**以及**胶片床边复活/默认死亡不掉落**。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks) · [**beta.2已实测归档**](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta.2) · [**beta.5回床/回岗门修复预发布**](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta.5) · [beta.3归档](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta.3) | 已推送主线快进整合`maidtweaks-soul-ledger`与原`maidtweaks-maid-respawn`历史，不再需要叠加分支jar。beta.4已测关闭橡木栅栏门/橡木门/铜门回床真睡并复关、铁门负向；beta.5将有限协助扩到清醒移动回岗，诊断候选实测醒后开同一栅栏门穿回内侧并复关。244,743bytes `F475A9C9…`；beta.5仅启动冒烟，beta.2九项/53项不冒称新哈希全重签。胶片右键床真实死亡全链、多女仆床竞争等仍未关闭，不标Stable。 |
| **灵魂账本 / 胶片床边复活 + 死亡不掉落** · `maidtweaks-soul-ledger`、原`maidtweaks-maid-respawn` | ✅ **已并入主线开发树（随Beta.3发布）** · 不再是需要单独安装的玩法包 | 灵魂账本：女仆死亡快照/胶片复活账本、召回远端旧副本退役；胶片床边复活：手持TLM胶片右键床调用官方复活、默认把背包/装备/饰品/经验等随胶片保存并清墓碑重复格。 [灵魂账本实现报告](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks/docs/ROADTEST-HOME-WORKER-ANCHORS.md) · [胶片实现与边界](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks/docs/FILM_BED_REVIVE.md) · [beta.3整合说明](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks/docs/RELEASE-NOTES-v1.0.3-beta.3.md) | 两分支均已成为主线祖先/同一整合提交；旧`maidtweaks-maid-respawn`与`beta.2`仅留历史，不再叠加安装。灵魂账本远端副本修复有强化回归记录；胶片复活/掉落保护目前主要编译+启动冒烟与代码审计，真实右键床、真实死亡到完整返还及与旧账本副本不冲突仍需实机验收。 |
| **女仆护卫 (Maid Guard)** · `maidguard` | ⚠️ **测试版（Beta）** · 独立战斗同伴，核心局部实测通过，新提案未实现 | `1.0.3-beta.5`：事件驱动护卫、近战/弓弩/TACZ弹药识别、武器耐久变化时不复制装备、护卫后恢复原任务/装备。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidguard) · [**beta.5 预发布**](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidguard-v1.0.3-beta.5) | 从MaidTweaks拆出的**可选独立jar**，与微调通过TLM/NBT协作但不捆绑；当前实机验证以本地beta.5组合为准，升级另一包后需重跑同场护卫+换班恢复。TACZ内部状态实测但逐发弹药/DPS归因有限；濒死撤退、队友互救换岗等新功能仅提案留档。详见[发布边界](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidguard/docs/RELEASE-NOTES-v1.0.3-beta.5.md)。 |
| **模组汉化包** · `maidtweaks-lang-zh` | ✅ **可用**（资源包 · 本机已启用实机加载） | 71 个命名空间、3,522 个缺失简化中文键；`dist/MaidTweaks-ModChinese.zip` 128,260 字节。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-lang-zh) · [构建好的资源包](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/raw/maidtweaks-lang-zh/dist/MaidTweaks-ModChinese.zip) | 独立 orphan 分支；机器翻译为主 + 少量人工修正，只补空不覆盖；术语可能生硬、只面向配套 1.21.1 整合包。详见 [README](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-lang-zh/README.md)。 |
| **统一配方/物品互通补丁** · `maidtweaks-unification` | ✅ **自用稳定**（本机实机验证）· 仅数据存档兼容层、非玩法模组 | `2.0.0` data-only 全局模组：265 等效类、177 组/384 条配方输入替代、恢复 4 个原版配方；live 日志 recipes 19587、世界正常。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-unification) · [Release](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-unification-v2.0.0) | 独立 orphan 分支；来自本机整合包静态审计 + 自研通用引擎 v2（取代旧手工 v1）。**只对本机整合包环境实机验证**；启动多约 2.2s、只统一输入不统一物品本体、重复产出冲突与第三方坏语言文件仍未处理。详见分支 README。 |
| **Linkart Refabricated · NeoForge 原生 EMU** · `linkart-neoforge` | ⚠️ **测试版（Beta）** · 二十车/四动力/燃料联动真实整合包验证通过，人工终审待完成 | `6.2.0-neoforge.0.2.0-beta.1`：34,089 bytes，SHA256 `2855FBED…CCB8EA2`。**原生NeoForge，无Connector/Fabric API、无HUD**；任意座位W/S控制、四台有效动力决定档位、第五+本Beta暂不增力不耗油、直接相邻箱子车供注册燃料且拒绝木基建材、岩浆桶返空桶、普通轨半速充能轨全档硬上限120km/h。 [分支/源码](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/linkart-neoforge) · [**实测jar**](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/raw/linkart-neoforge/dist/linkart-6.2.0-neoforge.0.2.0-beta.1.jar) · [预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/linkart-neoforge-v0.2.0-beta.1) | 基于MIT上游Linkart Refabricated原生改写，保留归属；真实401×201大回路1200格，20车=5炉+箱+14普通车，120秒241帧全20/20，根行程1652.2格，间距每帧1.200格，19从车链接保持；四炉燃耗第五不燃；真实S停稳不反向。普通轨60、充能直线约120km/h。 | 本资产是已实测Beta，不等于最终线性手感终审：线性jerk限幅、四台以上也增强牵引/耗燃料等属于后续候选，不包含在此资产。未穷举全部矿车变体/模组车/坡道岔道/多人/长期性能；先备份测试。任何时刻只允许一个真实Minecraft游戏实例。 |
| **迷上城建 NeoForge 原生实验切片 (MishangUC NeoForge Experimental Slice)** · `mishanguc-neoforge` | 🧪 **实验部分移植 / 未完整验证** · 有可下载试验 jar，不是完整模组 | `0.1.1-alpha` 原生 NeoForge 仅注册3个普通整块道路：`road_block`、`road_filled_with_white`、`road_filled_with_yellow`；75,979 bytes，SHA256 `50E3C127…C86B067AB`。 [分支/源码](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/mishanguc-neoforge) · [**试验 jar**](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/raw/mishanguc-neoforge/dist/mishanguc-1.6.6-neoforge.0.1.1-alpha.jar) · [预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/mishanguc-neoforge-v0.1.1-alpha) | 非官方部分移植，原作者 SolidBlock/上游 LGPL-3.0-only；保留许可、归属与对应源码。三块曾在真实 NeoForge 21.1.235 备份超平坦通过加载/setblock/给予清理/生存右键物耗16→15/重载持久；普通Block+BlockItem简化实现，无完整连接/标线/染色/标牌/工具/BE。缺真实挖掘GUI/长期稳定矩阵，勿用于未备份主档、不标Stable；完整官方内容请用 `mishanguc-connector` 方案。 |
| **迷上城建跨加载器方案 (MishangUC Connector Compatibility)** · `mishanguc-connector` | 🧊 **已归档历史兼容层原型** · 不再维护/不推荐新部署（方向转原生NeoForge） | 官方 MishangUC `1.6.6` Fabric 包经现有 Sinytra Connector `2.0.0-beta.17` + FFAPI `2.3.4` 在 NeoForge 21.1.235 整包原样运行；分支只含兼容说明、指纹清单、只读校验脚本与脱敏边界，**不含任何第三方 jar/存档**。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/mishanguc-connector) · [兼容说明](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/mishanguc-connector/README.md) · [验证边界](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/mishanguc-connector/VALIDATION.md) | 证明官方 Fabric 包的方块/物品/BlockEntity/配方注册与代表性交互可在真实整车运行；全量登记1134物品/1732 blockstates IDs/1228配方，烟测114/114、工具与BE重载通过。仅限该版本组合，不宣称任意跨加载器模组通用；真实左键手感、全部视觉与多人/专用服务器未验，人工终审未完成，未发 Release/不标 Stable。 |
| **船载具研发（拼装船适配）** · `maidtweaks-ships` | 🧪 **未经完整实机验证** · 实验/测试归档，不是稳定版 | 可选 AlekiShips 适配 + 女仆安全登非驾驶舱/下船 + 统一乘员稳定层（确定性座位、远程船体插值）+ 女仆甲板相对步行动画初版/落水跌出兜底初版。稳定层只做过服务端命令数值验证，后两项仅编译与启动冒烟；长航、客户端观感、YSM/碰撞/帆锚控制待完成。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-ships) · [实验归档预发布（非成品）](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-ships-v1.0.3-beta-exp) | 从 `maidtweaks` `7e3dcb2` 切出的独立研发分支，不回写主线。需要可选本地 dev 船模，装正式船模版本可能退化。详见 [SHIP_BRANCH](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-ships/docs/SHIP_BRANCH.md) 与 VALIDATION_LOG。 |
| **光速船 (Lightspeed Boat)** · `lightspeedboat` | 🧪 **未经实机验证** · WIP 骨架，仅供 ideas 参考与留档 | 1.21.1 NeoForge 移植预览：只有配置与 `BoatMixin` 摩擦初版近似；驱动/转向、状态机、双端同步均未完成。**不发布 jar**。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/lightspeedboat) | 上游 yezhiyi9670/lightspeed-boat（MIT）的移植预览；旧分支来自早期主页索引。CI 成功只代表编译通过，不是可玩成品；未来半砖平滑/切线/回正都是规划未实现。详见分支 KNOWN_ISSUES。 |
| **苦力怕微调 (Creeper Tweaks)** · `creepertweaks` | 🧪 **未经实机验证** · WIP 源码骨架，仅供 ideas 参考与留档 | 计划中的原版苦力怕中立化、雪原苦力怕和平/喂食、Creeper Overhaul 事件兼容。**不发布 jar**。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/creepertweaks) | 从早期仓库主页索引另起的独立 WIP 分支，不继承新女仆/船代码。全部行为未实机测试，可能吞物品/与其他 AI 模组冲突。详见分支 README/KNOWN_ISSUES。 |
| **Voxy Flight View（独立飞行视野）** · `voxy-flight-view` | 🧪 **独立实验预发布** · 非女仆模块，仅静态构建审计，未单独实机飞行 | `0.1.0-beta`：从女仆微调旧提交`99b00f0`/`299c894`/`7e3dcb2`抽取飞行高度时保留远端地形加载、目标Voxy视距与粗粒度LOD的调整，重命名为独立mod id `voxyflightview`，无TLM/MaidTweaks依赖。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/voxy-flight-view) · [实验预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/voxy-flight-view-v0.1.0-beta) | 独立jar `6006FF6B…` 13,085 bytes，jar内容仅独立模组类与元数据。**不混在 MaidTweaks beta.3/beta.4 内**，旧beta.2同时装可能重复调节。未实机启动/飞行/下降恢复/性能量化，不冒充已可用或Stable。详见分支README。 |
| **Terminal Bridge** · `termbridge` | 🔧 **自用开发工具** · 可用但非游玩模组 / 非普通玩家成品 | `0.2.0` 本地开发观测/执行桥（20,755 bytes，SHA256 `8EC1B32A…`）：文件命令桥 + Agent API，可查询状态、打开单人世界、执行服务端命令/模拟交互/正常退出；已用于真实整合包和MishangUC整车取证。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/termbridge) · [工具归档预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/termbridge-v0.2.0) | 独立 orphan 分支、自研。**能写该文件即可执行指令/退出游戏，有本地执行器安全边界**；仅单人 integrated server，不要装在公共/共享环境。详见分支 README。 |
| **飞机兼容旧快照** · `maidtweaks-aircraft` | 🧊 **历史冻结快照** · 只读留档，不是最新版 | 停在 2026-12-17 上午的旧飞机兼容分支；不再追加，不发布 jar/Release。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-aircraft) | 从女仆主线分出的旧实验快照，可用改动已汇入主线；缺少之后睡眠/找床/Voxy/船等修正。请用 `maidtweaks` 新版本而不是它。 |
| **仓库主页 / 索引** · `main` | 📌 门面 | 仅 README、BRANCHES、许可证；不含模组源码。 | 分支来源/状态登记见 [BRANCHES.md](BRANCHES.md)。 |

## 当前排期（近期）

- **Maid Tweaks 主线**：`1.0.3-beta.5`修复回床及醒后回岗卡关闭栅栏门/手开门，保留灵魂账本/胶片复活/不掉落；代表实测与启动冒烟完成，仍需补多门/多人并发/跨重载、胶片真实死亡等，不标Stable。
- **迷上城建跨加载器方案**：真实 NeoForge 1.21.1 整包自动验收通过（1134件实注册物品、1732方块状态ID、1228配方、烟测114/114、工具/BE持久化），`mishanguc-connector` 分支已归档为历史兼容层验证，不再维护或推荐部署；方向转为原生 NeoForge 移植，并已发布首个原生小模组 `linkart-neoforge` Beta。
- **迷上城建原生切片**：`0.1.1-alpha` 三普通道路试验 jar 与完整对应源码已放入 `mishanguc-neoforge` 分支（LGPL-3.0-only、非完整移植）；只建议超平坦测试/实验参考，完整功能请用 `mishanguc-connector`。
- **胶片床边复活 + 默认死亡不掉落**：最终代码已合入MaidTweaks主线，原独立分支保留历史；继续验收真实死亡→胶片携带家当→墓碑只剩胶片→真实右键床复活、消耗/不丢不复制、灵魂账本不产生重复副本，以及异常边界。
- **Maid Guard**：`1.0.3-beta.5`已正式预发布归档；继续做不同武器/弹药的护卫与控制恢复，后续健康换岗、濒死<10%有限无敌脱战、互救和玩家脱战掩护等仍按提案流程，等现有工作可靠性后再实现。
- **拼装船适配**：第 1 项统一乘员稳定层已部署并做服务端数值验证；第 2 项女仆相对甲板动画/落水兜底已有初版并上线冒烟，待实机看动画与落水恢复；后续做 YSM 玩家单腿站姿、整船甲板碰撞与路缘、W/S 帆锚推进刹车状态机与全流程回归。未完成前一直保持实验/未完整验证标注。
- **统一补丁**：live 用 v2.0.0；重复箱子/木桶产出取舍、第三方坏语言文件待拍板，策略词表调整后需重新探针。
- **汉化包**：按反馈润色机器翻译条目。
- **Creeper Tweaks / Lightspeed Boat**：继续只作 ideas 留档；将来完成并实机通过后才改标并发布可用 jar。

## 远期愿望单（画饼，不承诺时间）

- **飞控 / 航电（独立分支待开）**：机场间定点自动导航、自动进近、下滑道、跑道对齐、优雅自动降落；先只读 PAPI/ILS HUD，再做姿态增稳/飞行指引，最后自动拉平与滑跑；借鉴 KSP 社区思路，自研 MC 适配。
- **轻量 Blockbench 模型补丁工作流**：不改第三方 jar，只改成熟模型的视觉/碰撞盒/连接点。
- **女仆护卫紧急救援**：条件判定成立自动触发的救命机制，不等待人工确认；已记录原则、未排期。
- **游戏内生活配套**：洋馆、机场/跑道等景观与生活配套随兴趣推进。

## 新分支怎么挂主页

1. 独立研究方向另建独立分支，不混入 `main` 或其它模组分支；
2. 在 `README.md` 项目分栏和 [BRANCHES.md](BRANCHES.md) 各加一行：来源、方向、状态、版本、入口、潜在问题；
3. 发布模组双语命名「中文名 (English Name)」；状态必须诚实标成可用/自用稳定、测试版 Beta、或未经实机验证仅供 ideas 参考与留档，不虚标；
4. **绝不**上传第三方 jar、贴图、存档、玩家名/UUID、密钥/Token、私人绝对路径；不改第三方 jar；未验证内容也可以公开留档但不得伪装成品；
5. 改动先备份可回滚，保留交接/验证记录。

## 许可证

各模组/分支许可证见对应分支；仓库整体 MIT。
