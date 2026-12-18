# 雪柔喵喵的 1.21.1 模组杂物箱 ฅ^≥ ω ≤^ฅ♡

这里存放各种用途互不相干、各自独立维护的开源小模组与本地工程归档。  
**每个模组 / 方向一个独立分支**；源码、构建配置、更新说明与可下载归档都在对应分支和 Releases 下。仓库 `main` 只做门面、索引与排期，不放模组源码。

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

## 项目分栏

| 项目 / 分支 | 状态 | 版本与内容 | 来源 / 改进 / 潜在问题 |
|---|---|---|---|
| **女仆微调 (Maid Tweaks)** · `maidtweaks` | ⚠️ **测试版（Beta）** · 本机长期自用、核心功能实机通过 | `1.0.3-beta` 是本机正在运行使用的新主线：睡眠/找床、跟随、游泳上岸、空手右键背包、飞机兼容、Voxy 高空持续视野等。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks) · [**新 Release**](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta) | 女仆主线自 1.0.0 → 1.0.2-beta 延续；来源/改进/已知问题见分支 [README](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks/README.md)、[KNOWN_ISSUES](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks/KNOWN_ISSUES.md)。旧版已由 1.0.3-beta 取代。 |
| **女仆微调 · 胶片床边复活 + 默认死亡不掉落** · `maidtweaks-maid-respawn` | ⚠️ **新功能测试版（Beta）** · 独立功能分支，非正式稳定版 | 尽量保持 TLM 原版体验：新增**拿死亡女仆的胶片右键家里的床免费接她回来**（无需祭坛/神龛/额外素材/扣血）；并且**女仆默认开启死亡不掉落**，背包/装备/饰品/经验/背包内物品随胶片保存，复活时一起带回，墓碑只留一张满载家当的胶片，不丢不复制；配置 `[maidRespawn] enabled`、`[maidKeepInventory] enabled`（均默认 true）。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-maid-respawn) · [测试归档预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-maid-respawn-v1.0.3-beta) · [实现与边界](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-maid-respawn/docs/FILM_BED_REVIVE.md) | 从 `maidtweaks` `08358f0` 切出，提交 `5075b37`（216,293 bytes）。初版自动回床拦截已删除；当前 `MaidFilmBedReviveHandler` 直接复用 TLM `ItemFilm.filmToMaid`；`MaidKeepInventoryHandler` 只用 TLM 官方事件把物品写入胶片并清墓碑重复格，原生祭坛/神龛也受益。**仅编译+live 启动冒烟**；右键床真实点击、真实死亡→胶片携带物品→复活还原、无复制缺失待实机验收，不冒充已验证。 |
| **女仆护卫 (Maid Guard)** · `maidguard` | ⚠️ **测试版（Beta）** · 核心护卫实机可用，新特性仍需回归 | `1.0.3-beta`：独立护卫，事件驱动；中立怪过滤、和平苦力怕忽略、安全收枪、可选回床联动。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidguard) · [Release](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidguard-v1.0.3-beta) | 从女仆微调拆出的独立模组，NBT 松耦合；改进与潜在误判/追击上限未实现等见 [KNOWN_ISSUES](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidguard/KNOWN_ISSUES.md)。旧 1.0.0–1.0.2 已下架。 |
| **模组汉化包** · `maidtweaks-lang-zh` | ✅ **可用**（资源包 · 本机已启用实机加载） | 71 个命名空间、3,522 个缺失简化中文键；`dist/MaidTweaks-ModChinese.zip` 128,260 字节。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-lang-zh) · [构建好的资源包](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/raw/maidtweaks-lang-zh/dist/MaidTweaks-ModChinese.zip) | 独立 orphan 分支；机器翻译为主 + 少量人工修正，只补空不覆盖；术语可能生硬、只面向配套 1.21.1 整合包。详见 [README](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-lang-zh/README.md)。 |
| **统一配方/物品互通补丁** · `maidtweaks-unification` | ✅ **自用稳定**（本机实机验证）· 仅数据存档兼容层、非玩法模组 | `2.0.0` data-only 全局模组：265 等效类、177 组/384 条配方输入替代、恢复 4 个原版配方；live 日志 recipes 19587、世界正常。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-unification) · [Release](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-unification-v2.0.0) | 独立 orphan 分支；来自本机整合包静态审计 + 自研通用引擎 v2（取代旧手工 v1）。**只对本机整合包环境实机验证**；启动多约 2.2s、只统一输入不统一物品本体、重复产出冲突与第三方坏语言文件仍未处理。详见分支 README。 |
| **船载具研发（拼装船适配）** · `maidtweaks-ships` | 🧪 **未经完整实机验证** · 实验/测试归档，不是稳定版 | 可选 AlekiShips 适配 + 女仆安全登非驾驶舱/下船 + 统一乘员稳定层（确定性座位、远程船体插值）+ 女仆甲板相对步行动画初版/落水跌出兜底初版。稳定层只做过服务端命令数值验证，后两项仅编译与启动冒烟；长航、客户端观感、YSM/碰撞/帆锚控制待完成。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-ships) · [实验归档预发布（非成品）](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-ships-v1.0.3-beta-exp) | 从 `maidtweaks` `7e3dcb2` 切出的独立研发分支，不回写主线。需要可选本地 dev 船模，装正式船模版本可能退化。详见 [SHIP_BRANCH](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-ships/docs/SHIP_BRANCH.md) 与 VALIDATION_LOG。 |
| **光速船 (Lightspeed Boat)** · `lightspeedboat` | 🧪 **未经实机验证** · WIP 骨架，仅供 ideas 参考与留档 | 1.21.1 NeoForge 移植预览：只有配置与 `BoatMixin` 摩擦初版近似；驱动/转向、状态机、双端同步均未完成。**不发布 jar**。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/lightspeedboat) | 上游 yezhiyi9670/lightspeed-boat（MIT）的移植预览；旧分支来自早期主页索引。CI 成功只代表编译通过，不是可玩成品；未来半砖平滑/切线/回正都是规划未实现。详见分支 KNOWN_ISSUES。 |
| **苦力怕微调 (Creeper Tweaks)** · `creepertweaks` | 🧪 **未经实机验证** · WIP 源码骨架，仅供 ideas 参考与留档 | 计划中的原版苦力怕中立化、雪原苦力怕和平/喂食、Creeper Overhaul 事件兼容。**不发布 jar**。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/creepertweaks) | 从早期仓库主页索引另起的独立 WIP 分支，不继承新女仆/船代码。全部行为未实机测试，可能吞物品/与其他 AI 模组冲突。详见分支 README/KNOWN_ISSUES。 |
| **Terminal Bridge** · `termbridge` | 🔧 **自用开发工具** · 可用但非游玩模组 / 非普通玩家成品 | `0.1.0` 本地自动化桥：通过 `config/termbridge/command.txt` 查询状态、打开单人世界、执行服务端命令/正常退出；本机 live 正在用于验证。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/termbridge) · [工具归档预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/termbridge-v0.1.0) | 独立 orphan 分支、自研。**能写该文件即可执行指令/退出游戏，有本地执行器安全边界**；仅单人 integrated server，不要装在公共/共享环境。详见分支 README。 |
| **飞机兼容旧快照** · `maidtweaks-aircraft` | 🧊 **历史冻结快照** · 只读留档，不是最新版 | 停在 2026-12-17 上午的旧飞机兼容分支；不再追加，不发布 jar/Release。 [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-aircraft) | 从女仆主线分出的旧实验快照，可用改动已汇入主线；缺少之后睡眠/找床/Voxy/船等修正。请用 `maidtweaks` 新版本而不是它。 |
| **仓库主页 / 索引** · `main` | 📌 门面 | 仅 README、BRANCHES、许可证；不含模组源码。 | 分支来源/状态登记见 [BRANCHES.md](BRANCHES.md)。 |

## 当前排期（近期）

- **Maid Tweaks**：1.0.3-beta 继续按实机反馈回归与修正；新功能先备份、先在测试场景验证。
- **胶片床边复活 + 默认死亡不掉落（独立测试分支）**：继续实机验收真实女仆死亡→胶片携带全部家当→墓碑只剩胶片→拿胶片右键家里的床免费复活并完整带回背包/装备/经验；未完整验收前不并入主线、不标稳定版。
- **Maid Guard**：1.0.3-beta 的中立怪过滤、安全待机收枪、回床联动继续回归；后续评估同屏护卫上限、追击距离、低血量撤退。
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
