# 分支 / Fork 项目登记表

仓库主页：https://github.com/2334732104-oss/xuerou-miaomiao-workshop

本文件是「项目分栏」的详细登记表，也是以后 fork / 新增分支挂主页的规则。每个条目都写清：**状态分类、版本、分支来源、解决的问题/改进、已实机验证到哪里、潜在问题**。状态口径与主页一致；未实机验证的也可以公开留档，但只能标为 ideas/参考，不能冒充可用成品。

## 当前登记

| 项目 | 分支 | 状态分类 | 版本 / 归档 | 来源 | 解决的问题与改进 | 潜在问题 / 验证边界 |
|---|---|---|---|---|---|---|
| 女仆微调 (Maid Tweaks) | `maidtweaks` | ⚠️ 测试版（Beta）· 本机长期自用可运行 | `1.0.3-beta`；[Release](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta) | 女仆主线，自 1.0.0 → 1.0.2-beta 延续 | 上班班次弹性睡眠/同伴同步/找床协调、12/24/32 格跟随与手工岸点游泳、空手右键背包（含飞机乘客）、飞机座位/视角/安全下车、可编辑键位保护/资源包锁、Voxy 高空持续视野 | Beta 不等同完整稳定版；TLM 版本绑定 [1.5.4,1.6)；不同 YSM/TLM 模型动作可能不同；复杂地形寻路/工作任务抢占/未加载区块摇铃超时/异常崩溃光源残留/其他 mixin 覆盖见 KNOWN_ISSUES |
| 女仆微调 · 胶片床边复活 + 默认死亡不掉落 | `maidtweaks-maid-respawn` | ⚠️ 新功能测试版（Beta）· 独立功能分支，非正式稳定版 | `1.0.3-beta` + film bed revive + keepInventory（**216,293 bytes，提交 `5075b37`**）；[测试归档预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-maid-respawn-v1.0.3-beta) | 从 `maidtweaks` `08358f0` 切出；初版自动回床已废弃并从分支移除 | 不改 TLM 原版死亡/墓碑/胶片/祭坛/神龛；新增 `MaidFilmBedReviveHandler` 监听 `RightClickBlock`（HIGHEST）：手持 TLM `ItemFilm` 右键原版/染色/BedBlock 子类/TLM 女仆床 → 取消睡眠与方块使用 → 原版 `BedBlock.findStandUpPosition` 找床边安全落脚（无空间提示且不消耗）→ 直接调原版 `ItemFilm.filmToMaid` 复活并消耗该胶片 → 仅将新生成女仆精确居中摆到床边、面向床外、站姿、40tick 无敌，动作栏提示与日志。无青金石/扣血/祭坛/神龛/等待。**默认死亡不掉落** `[maidKeepInventory] enabled=true`：`MaidKeepInventoryHandler` 只用 TLM 官方事件——`MaidDeathEvent` 只观察快照（绝不取消）、`MaidAndItemTransformEvent.ToItem` 把被抽走的 `MaidBackpackType/MaidInventory/MaidBaubleInventory/MaidHideInventory/MaidTaskInventory/MaidExperience/ArmorItems/HandItems/MaidBackpackData` 写回胶片 `MAID_INFO`、`MaidTombstoneEvent` 清空墓碑中非胶片重复物品只留满载胶片；背包/装备/饰品/经验/熔炉储罐内容默认随胶片保存，用我们的右键床或 TLM 原生祭坛/神龛复活都会带回来，不丢不复制；设 false 恢复原版。配置 `[maidRespawn] enabled`、`[maidKeepInventory] enabled` 均默认 true | **仅编译 + live 部署启动冒烟通过**（12138 screen=none、无本项目 Mixin 错误、配置两项均 true、旧键清理、旧自动回床类已移除）；**右键床真实点击与真实女仆死亡不掉落全流程尚未实测**，真实死亡→胶片携带→墓碑只剩胶片→复活后背包装备经验完整还原、胶片消耗/观感、消失诅咒保留/不丢不复制、非 BedBlock 自定义床、其它模组墓碑追加物品、多人/跨维度均待验收。详见 docs/FILM_BED_REVIVE.md |
| 女仆护卫 (Maid Guard) | `maidguard` | ⚠️ 测试版（Beta）· 核心已实用，新行为待回归 | `1.0.3-beta`；[Release](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidguard-v1.0.3-beta) | 从女仆微调拆出的独立模组分支 | 事件驱动护卫、唤醒睡眠女仆、统一武器评分/远程优先/TACZ 弹药、小目标增伤/破甲、1.0.3-beta 中立怪过滤/和平苦力怕/安全收枪/可选回床联动 | 新过滤与收枪仍待继续回归；自定义中立怪/和平苦力怕类名变化可能误判；无护卫数量上限/追击距离/低血撤退；详见 KNOWN_ISSUES |
| 模组汉化包 | `maidtweaks-lang-zh` | ✅ 可用（资源包 · 本机已启用实机加载） | [dist zip](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-lang-zh/dist/MaidTweaks-ModChinese.zip) 128,260 bytes，71 命名空间/3,522 缺失键 | 独立 orphan 分支（`39bb589`），与代码分支无继承 | 只补缺失 zh_cn 键不覆盖已有翻译，占位符 0 失配；验证 workflow | 机器翻译为主/少量人工修正，术语可能生硬；只适配配套 1.21.1 包；第三方坏 lang 文件不在范围；不包含任何第三方 jar/贴图 |
| 统一配方/物品互通补丁 | `maidtweaks-unification` | ✅ 自用稳定（本机实机验证 · 数据兼容层） | `2.0.0` data-only jar 106,888 bytes；[Release](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-unification-v2.0.0) | 独立 orphan 分支；来自本机静态审计 + 自研通用引擎 v2（取代手工 v1） | 265 等效类/177 组 384 条输入替代/标签补充与合成/恢复 4 原版配方/探针剔除 3 幽灵 ID；live 日志 19587 recipes、3545371 modifications、本模组错误 0 | **只对配套整合包实机验证**，换包/增删模组可能悬空引用；自动版启动约 +2.2s；只统一配方输入不统一物品本体；重复 crate/桶输出冲突与第三方坏 lang 未处理 |
| 拼装船适配（船载具研发） | `maidtweaks-ships` | 🧪 未经完整实机验证 · 实验/测试归档，不是稳定版 | `1.0.3-beta` 实验构建（d661eaf + 稳定层 ec1f170 + 甲板相对动画/落水兜底 ecf07b3，228,058 bytes）；[实验预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-ships-v1.0.3-beta-exp) | 从 `maidtweaks` `7e3dcb2` 切出的独立研发分支，不回写主线/旧飞机快照 | 可选 AlekiShips 反射桥；女仆自动登非驾驶空舱/安全下船/导航锁；确定性统一座位几何修玩家座椅反馈抖与全生物 Y 双算；恢复远程船体插值与清 lerp 残余；第 2 项初版：乘船女仆步行周期改由相对甲板局部位移驱动，100 tick 宽限内落水/跌出且主人仍同船≤32格直接回空舱 | 第 1 项仅服务端/命令数值验证；第 2 项仅编译+启动冒烟，动画观感/停步过渡/YSM 女仆/真实落水恢复未实测；客户端逐帧观感、长航、YSM 玩家姿态、甲板碰撞、W/S 帆锚状态机未完成；依赖本地 dev 船模；详见 docs/SHIP_BRANCH、VALIDATION_LOG |
| 光速船 (Lightspeed Boat) | `lightspeedboat` | 🧪 未经实机验证 · WIP 骨架，仅供 ideas 参考与留档 | `1.0.0-wip` 源码；**不发布 jar** | 独立 WIP 分支，早期主页索引分出；上游 yezhiyi9670/lightspeed-boat（MIT）移植预览 | 仅 NeoForge 1.21.1 工程/配置骨架/摩擦 mixin 初版近似；CI 权限修复 | 仅编译过，从未实机；不等价上游、驱动转向/状态机/双端同步缺失；未来半砖平滑等全未实现；可能崩溃，不应用于存档 |
| 苦力怕微调 (Creeper Tweaks) | `creepertweaks` | 🧪 未经实机验证 · WIP 源码骨架，仅供 ideas 参考与留档 | `0.1.0-WIP` 源码；**不发布 jar** | 早期主页索引 `605e76c` 另起的独立 WIP 分支 | 写出中立化/雪原和平/喂食/事件兼容的初版代码与配置骨架 | 全部行为未实机；可能误吞物品或与其他 AI 模组冲突；未联动 Maid Guard；上游改名失效；详见 KNOWN_ISSUES |
| Terminal Bridge | `termbridge` | 🔧 自用开发工具 · 可用（非游玩模组） | `0.1.0`；[工具归档预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/termbridge-v0.1.0)；dist 7,423 bytes | 独立 orphan 分支，本地自研 termbridge 源码 | 文件命令桥：open/status/cmd/ccmd/quit；无需抢前台即可驱动单人测试，已用于船只座位验证；轮询/日志加固 | 执行器型工具，本地可写文件者即可发指令/退出，勿用于公共/共享环境；仅 integrated server；文本命令无复杂转义；异步结果需读日志；版本绑定 1.21.1/21.1.235 |
| 飞机兼容旧快照 | `maidtweaks-aircraft` | 🧊 历史冻结快照 · 只读留档，不是最新稳定版 | 停在 `849b77c` 的旧构建；不发布 jar/Release | 从女仆主线历史分叉的快照 | 历史记录：12/24/32 格范围、移除自研飞机门恢复原版、飞机联动修正 | 缺少之后主线所有新修正；仅历史追溯，不建议安装；请用 maidtweaks 新 Release |
| 仓库主页 / 索引 | `main` | 📌 门面/索引 | 当前页 | 默认分支 | README + BRANCHES 统一登记新版本与状态 | 不含模组源码；旧 Release 已由新版本取代 |

## 旧 Release / 标签清理记录

- 女仆微调旧 `v1.0.0`、`v1.0.1`、`maidtweaks-v1.0.2-beta` 与旧稳定标签已由 `maidtweaks-v1.0.3-beta` 取代并从 Releases/标签移除（历史提交仍可查）。
- 女仆护卫旧 `maidguard-v1.0.0`、`maidguard-v1.0.1`、`maidguard-v1.0.2` 已由 `maidguard-v1.0.3-beta` 取代并从 Releases/标签移除。
- 新增归档：`maidtweaks-v1.0.3-beta`、`maidtweaks-unification-v2.0.0`、`maidtweaks-ships-v1.0.3-beta-exp`（实验预发布）、`termbridge-v0.1.0`（工具预发布）。光速船/苦力怕微调仅分支源码留档，不提供可安装 jar。
- 新增独立功能分支归档：`maidtweaks-maid-respawn-v1.0.3-beta`（测试版预发布，已刷新为胶片床边复活修订版 `e905b93` / 212,907 bytes；不取代主线 Latest）。

## 以后 fork / 新分支挂主页规则

1. 新 fork/新方向单独建分支，不混入 `main` 与其它模组分支；优先 orphan 或清晰来源记录。
2. 默认主页 `main` 的 `README.md` 与 `BRANCHES.md` 同步登记：状态分类、版本、来源、改进、已实机验证边界、潜在问题、入口链接。
3. 状态必须四选一并置于 README 顶部：✅ 可用/自用稳定、⚠️ 测试版 Beta、🧪 未经实机验证仅供 ideas 参考与留档、🔧 自用开发工具；另可用 🧊 冻结快照/📦 资源包等限定语。
4. 发布模组保持「中文名 (English Name)」双语命名；公开留档允许发未实机内容，但无可用构建就不发 jar，有构建也只能标实验预发布。
5. **不上传**第三方 jar、贴图、存档、玩家名/UUID、Token、密钥、私人绝对路径；不改第三方 jar；第三方兼容走事件/反射/可选 `@Pseudo` mixin。
6. 改动先备份可回滚，保留交接/验证文档；发布前重新核对 `git status`、差异、构建与实机状态，不虚标。
