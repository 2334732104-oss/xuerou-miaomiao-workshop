# 分支 / Fork 项目登记表

仓库主页：https://github.com/2334732104-oss/xuerou-miaomiao-workshop

本文件是「项目分栏」的详细登记表，也是以后 fork / 新增分支挂主页的规则。每个条目都写清：**状态分类、版本、分支来源、解决的问题/改进、已实机验证到哪里、潜在问题**。状态口径与主页一致；未实机验证的也可以公开留档，但只能标为 ideas/参考，不能冒充可用成品。

## 当前登记

| 项目 | 分支 | 状态分类 | 版本 / 归档 | 来源 | 解决的问题与改进 | 潜在问题 / 验证边界 |
|---|---|---|---|---|---|---|
| 女仆微调 (Maid Tweaks)・主体 | `maidtweaks` | ⚠️ 测试版（Beta）・整合新构建待实机复签 | `1.0.3-beta.5`，244,743 bytes，SHA256 `F475A9C9…`；[beta.5回床/回岗门修复预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta.5)；[beta.4归档](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta.4)；[beta.3归档](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta.3)；[beta.2已实测归档](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta.2) | 维持主线`maidtweaks`快进到原soul-ledger tip `e993614`，整合灵魂账本、最终胶片复活/不掉落、远端副本退役、不跟随工作锚、速度0.36等 | 女仆子系统主体、只装此主线jar；不能与旧beta.2、soul-ledger构建、旧respawn jar叠加。beta.4实测关栅栏/木/铜门回床真睡与铁门负向，beta.5扩到醒后回岗穿门复关（诊断同源代码），最终仅启动冒烟。前版九项/53项不冒称新哈希全重签；不Stable |
| 灵魂账本 / 胶片床边复活+不掉落（已并入主线） | `maidtweaks-soul-ledger` / `maidtweaks-maid-respawn` | ✅ 已整合入主线开发树・随Beta.3发布，不是独立成品 | 同主线`e993614`；历史胶片最终代码`e905b93`/`5075b37`/`56978e8`已成为祖先 | 原胶片分支从主线08358f0切出，后成为soul-ledger祖先；beta.3快进到同一整合树 | 灵魂账本持久副本退役与强化回归；TLM胶片右键床免费复活、默认死亡不掉落、官方事件保存物品并清墓碑重复格 | 不再单独安装；胶片真实死亡/右键床/完整返还仍缺全链实机验收；不把合分支当Stable |
| 女仆护卫 (Maid Guard)・独立战斗同伴 | `maidguard` | ⚠️ 测试版（Beta）・核心局部实测 | `1.0.3-beta.5` 30,872 bytes，SHA256 `1FB798AE…`；[beta.5预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidguard-v1.0.3-beta.5) | 从女仆微调拆出的独立模组，当前tip `b0820ed`含归档说明与提案 | 事件驱动护卫、统一远程/近战与TACZ、beta.5武器耐久变化切枪不复制；隔离双威胁/中性牛/多任务恢复实测 | 可选同装，与微调经TLM/NBT松耦合；升级任一方需重测护卫+睡眠换班。新医疗/撤退/互救/Civilis守卫仅6dde48d提案未实现；逐发TACZ归因等边界见release notes，不Stable |
| 模组汉化包 | `maidtweaks-lang-zh` | ✅ 可用（资源包 · 本机已启用实机加载） | [dist zip](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-lang-zh/dist/MaidTweaks-ModChinese.zip) 128,260 bytes，71 命名空间/3,522 缺失键 | 独立 orphan 分支（`39bb589`），与代码分支无继承 | 只补缺失 zh_cn 键不覆盖已有翻译，占位符 0 失配；验证 workflow | 机器翻译为主/少量人工修正，术语可能生硬；只适配配套 1.21.1 包；第三方坏 lang 文件不在范围；不包含任何第三方 jar/贴图 |
| 统一配方/物品互通补丁 | `maidtweaks-unification` | ✅ 自用稳定（本机实机验证 · 数据兼容层） | `2.0.0` data-only jar 106,888 bytes；[Release](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-unification-v2.0.0) | 独立 orphan 分支；来自本机静态审计 + 自研通用引擎 v2（取代手工 v1） | 265 等效类/177 组 384 条输入替代/标签补充与合成/恢复 4 原版配方/探针剔除 3 幽灵 ID；live 日志 19587 recipes、3545371 modifications、本模组错误 0 | **只对配套整合包实机验证**，换包/增删模组可能悬空引用；自动版启动约 +2.2s；只统一配方输入不统一物品本体；重复 crate/桶输出冲突与第三方坏 lang 未处理 |
| 拼装船适配（船载具研发） | `maidtweaks-ships` | 🧪 未经完整实机验证 · 实验/测试归档，不是稳定版 | `1.0.3-beta` 实验构建（d661eaf + 稳定层 ec1f170 + 甲板相对动画/落水兜底 ecf07b3，228,058 bytes）；[实验预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-ships-v1.0.3-beta-exp) | 从 `maidtweaks` `7e3dcb2` 切出的独立研发分支，不回写主线/旧飞机快照 | 可选 AlekiShips 反射桥；女仆自动登非驾驶空舱/安全下船/导航锁；确定性统一座位几何修玩家座椅反馈抖与全生物 Y 双算；恢复远程船体插值与清 lerp 残余；第 2 项初版：乘船女仆步行周期改由相对甲板局部位移驱动，100 tick 宽限内落水/跌出且主人仍同船≤32格直接回空舱 | 第 1 项仅服务端/命令数值验证；第 2 项仅编译+启动冒烟，动画观感/停步过渡/YSM 女仆/真实落水恢复未实测；客户端逐帧观感、长航、YSM 玩家姿态、甲板碰撞、W/S 帆锚状态机未完成；依赖本地 dev 船模；详见 docs/SHIP_BRANCH、VALIDATION_LOG |
| 光速船 (Lightspeed Boat) | `lightspeedboat` | 🧪 未经实机验证 · WIP 骨架，仅供 ideas 参考与留档 | `1.0.0-wip` 源码；**不发布 jar** | 独立 WIP 分支，早期主页索引分出；上游 yezhiyi9670/lightspeed-boat（MIT）移植预览 | 仅 NeoForge 1.21.1 工程/配置骨架/摩擦 mixin 初版近似；CI 权限修复 | 仅编译过，从未实机；不等价上游、驱动转向/状态机/双端同步缺失；未来半砖平滑等全未实现；可能崩溃，不应用于存档 |
| 苦力怕微调 (Creeper Tweaks) | `creepertweaks` | 🧪 未经实机验证 · WIP 源码骨架，仅供 ideas 参考与留档 | `0.1.0-WIP` 源码；**不发布 jar** | 早期主页索引 `605e76c` 另起的独立 WIP 分支 | 写出中立化/雪原和平/喂食/事件兼容的初版代码与配置骨架 | 全部行为未实机；可能误吞物品或与其他 AI 模组冲突；未联动 Maid Guard；上游改名失效；详见 KNOWN_ISSUES |
| Voxy Flight View（独立飞行视野实验） | `voxy-flight-view` | 🧪 未实机・独立实验预发布，仅静态构建审计 | `0.1.0-beta` 13,085 bytes，SHA256 `6006FF6B…`；[实验预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/voxy-flight-view-v0.1.0-beta) | 独立orphan分支；从历史提交`99b00f0`/`299c894`/`7e3dcb2`移植飞行专用调整 | mod id `voxyflightview`，独立包名/配置/日志，无TLM/MaidTweaks依赖；飞行时保留地形加载、Voxy目标视距与粗粒度LOD，下降恢复 | 非女仆子系统模块，不混入beta.3；未单模组实机启动/飞行/下降恢复/性能，旧beta.2同装可能重复。仅实验归档不Stable |
| 迷上城建跨加载器兼容方案 (MishangUC Connector Compatibility) | `mishanguc-connector` | ⚠️ 配套实测可用（Beta）· 真实整车自动验收通过，人工终审待作者 | 官方 MishangUC `1.6.6+mc1.21.1` Fabric jar（SHA256 `4EB5EDD9…A8A70BB`）经 Connector `2.0.0-beta.17+1.21.1` + FFAPI `0.116.15+2.3.4+1.21.1` 在 NeoForge 21.1.235 实际运行；[分支说明](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/mishanguc-connector/README.md)；**无 Release/不分发第三方 jar** | 独立 orphan 分支；来源为上游 SolidBlock-cn/mishanguc 官方发布物、Sinytra Connector 与 Forgified Fabric API，由真实 326 原模组整合包测试得出，不是自研完整移植 | 现有配置/超平坦/Photon v1.4 下验证：物品模型名1161中1134真实注册物品可手持、1112 BlockItem与1732 blockstates IDs setblock、1228配方注册可授予、运行烟测114/114、road_tool/id_checker/rotating_tool与染色BlockEntity NBT及重启持久化；REI受控搜索road_block可见（此前误判已撤回）。分支提供manifest+只读verify_stack.py，只读文件不下载/不启动游戏 | 只验证该版本组合，不外推任意Fabric模组；真实整包验收的Connector为既有安装副本指纹`CA70B57D…5564F0`，官方资产`270B2D38…D08A986`只做过干净加载器核验；FFAPI2.3.6需NeoForge21.1.262+不可直接替换。真实左键手感、六组UI中余三组、全state/多人/专用服务器及长期稳定未验；人工终审待完成，不标Stable |
| 迷上城建 NeoForge 原生实验切片 (MishangUC NeoForge Experimental Slice) | `mishanguc-neoforge` | 🧪 实验部分移植・未完整验证，有可下载试验 jar | `0.1.1-alpha` jar 75,979 bytes，SHA256 `50E3C12725C2C2EFB0C00003B8FEC927024DE58DE75AA4D18FB0FF5C86B067AB`；[源码/分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/mishanguc-neoforge)；[试验 jar](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/raw/mishanguc-neoforge/dist/mishanguc-1.6.6-neoforge.0.1.1-alpha.jar)；预发布 `mishanguc-neoforge-v0.1.1-alpha` | 从本地实验工程公开的 orphan 分支；非官方、非上游发布；原生 NeoForge DeferredRegister 部分实现，保留上游 LICENSE/版权/有限模型贴图与对应源码 | 仅3个普通整块道路：road_block/白填充/黄填充，加入建筑方块标签并带对应配方/掉落。复用上游原始模型/三张贴图/语言，普通Block+BlockItem，不含完整RoadBlock连接/自动标线/染色/标牌/灯/栏杆/工具/BE | 三块在NeoForge 21.1.235超平坦备份真实加载/setblock/give+clear/生存use_block物耗16→15 Health20/正常重启持久通过；仅有限实测，不冒称完整移植或Stable。真实持续挖掘拾取GUI/多人/长期稳定未验；勿用于未备份主档。完整官方功能走`mishanguc-connector`兼容路线 |
| Terminal Bridge | `termbridge` | 🔧 自用开发工具 · 可用（非游玩模组，非Stable成品） | `0.2.0` 20,755 bytes，SHA256 `8EC1B32AE66A22FED87D1385BEECA48880C9FC677FC177C42AD036C5986E44F7`；[工具归档预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/termbridge-v0.2.0)；分支 `dist/termbridge-0.2.0.jar`；旧0.1.0附件7,423 bytes仅早期归档 | 独立 orphan 分支，本地自研 termbridge 源码 | 文件命令桥：open/status/cmd/ccmd/quit；无需抢前台即可驱动单人测试，已用于船只座位验证；轮询/日志加固 | 执行器型工具，本地可写文件者即可发指令/退出，勿用于公共/共享环境；仅 integrated server；文本命令无复杂转义；异步结果需读日志；版本绑定 1.21.1/21.1.235 |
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
