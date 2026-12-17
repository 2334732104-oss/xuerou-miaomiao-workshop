# 已知问题 / 限制

> **测试版（Beta）提示：本分支为测试版，不保证稳定运行。使用前请先备份存档，并先在测试存档验证；不要直接用于长期存档。**


## 环境

- 仅支持 **Minecraft 1.21.1 + NeoForge 21.1.x + Touhou Little Maid [1.5.4,1.6)**
- 不硬依赖 Farmer's Delight、TACZ 附属或其他模组；TACZ 为可选兼容
- TLM 更新到 1.6+ 后需要重新验证 mixin 目标

## 行为

- 护卫要求女仆背包里有**可用武器**；没有匹配弹药且弹匣为空时不会开火
- 创造弹药盒只用于测试；正式环境请给女仆对应口径的普通弹药
- 女仆范围固定为格数：强活动 12 格、弱活动 24 格、游荡锚点 32 格（followWalkDistance=32）；不读取也不修改游戏环境加载；部分工作任务会把女仆拉回工作点，不属于跟随任务
- 仅安装客户端时，服务端侧行为（护卫、寻路、伤害拦截）不会生效

## 客户端

- 首次打开创造/女仆背包的卡顿主要来自创造页构建；已改为进入世界时预构建（约占进世界 2.3s）
- 使用 C2ME 时保存按钮已改为服务器线程，但仍建议不要在主线程做其他重负载操作

## 兼容性

- 与 Lithium/C2ME 的 PalettedContainer mixin 有已知日志级覆盖警告，当前运行正常
- 与 TACZ 1.1.8 hotfix r6 联测；其他 TACZ 版本未验证

## 2026-12-16 补充

- 空闲游荡参考原版猫频率（约 60 tick / 3 秒一次尝试），跟随模式与家园模式均运行；idle 任务长时间无路径时会清理陈旧目标。
- 摇铃未加载区块依赖 TLM `MaidWorldData` 中的最近位置，最多等待 60 秒；若世界数据无记录则无法定位。
- 航标灯使用临时原版 `minecraft:light` 方块；异常硬崩溃可能留下不可见光源，正常关灯/退出会清理；原版 light 方块不能染色。
- 载具右键女仆背包只作用于直接右键女仆乘客；右键载具本身保持原模组行为（飞机储物按 E）。
- 资源包锁与键位保护仅在客户端生效；若模组加载崩溃发生在保护逻辑之前，材质包可能暂时显示丢失，应先检查日志中的 Mixin/FML 错误。
- 只有实际回床/GOING_TO_BED/睡眠才暂停跟随与游荡；白班黄昏 13000 起进入弹性睡眠窗口，夜间班 0-8000；跟随女仆家园外无床保持跟随并显示犯困台词；水中可达主人时游泳上岸不传送；女仆 TLM 游泳速度为玩家实测泳速的 80%。


## 2026-12-17 测试版收尾补充

- 带门飞机（Civilian Aviation 有 hasDoors() 的机型、IA Steampunked Buzzard）保持原版右键门盒开门；无门飞机（Trimotor、Bell47g、Pzlp11、官方飞机等）保持原版直接交互；maidtweaks 不再覆盖飞机门
- Pzl37Los 的 Civilian 门是顶部乘员舱盖 door_hatch，不是机腹投弹舱门
- 空手右键女仆仅限主手空、自有、清醒、存活且手长范围内的女仆；后舱不可远程打开。飞机上使用直接 payload + 驾驶舱相机射线/同载具兜底；若仍无法打开，检查日志 client maid right-click send 与 maid gui request rejected
- 泳装识别基于模型 ID/名称关键词，新增模型可在 MaidSwimFollowHandler 关键词表补充


## 2026-12-17 地面睡眠判定补充

- 白班（DAY）自然睡眠窗口为 dayTime 13000-24000（黄昏起），不再等到 TLM REST 的 16000；夜班（NIGHT）窗口 0-8000；全天班（ALL）默认不主动睡，只有同班次同伴已去睡时才跟随。
- 同班次、32 格内的女仆正在睡觉或正走向床时，其他同班次女仆也会去睡；同伴触发的睡眠有 60 秒宽限，之后若不在自身睡眠窗口则自然醒来。
- 家园范围内（家园点 32 格或文礼混合家园范围）的跟随女仆与非跟随女仆一样找床；附近有床时无视跟随状态，不再要求主人在床边 48 格内。
- 睡眠巡检每 40 tick 一次并监听黄昏/清晨等时间边界，自然时间到黄昏即可触发，不需要手动刷新时间。
- 弹性睡眠期间 TLM `MaidClearSleepTask` 不再因为 brain activity 非 REST 把女仆叫醒。


### 2026-12-17 跟随模式家园识别补充

- 跟随女仆的家园识别不只看自己旧的 SchedulePos：如果她物理上处在任一家园模式女仆的 32 格/文礼家园范围内，也按该家园中心找床。
- 找床时若附近有可用床但临时路径检测失败，跟随女仆仍会先锁定该床并暂停跟随，由导航重寻路；仍不可达则走正常重试/放弃流程。
- 空手直接右键女仆会打开女仆背包 GUI（这是功能，不是放不了方块）；打开容器界面期间 Minecraft 本身不能放方块；主手拿着方块时不会触发女仆背包。


### 2026-12-17 高空飞行地平线补充

- Voxy sectionRenderDistance 为 8（8×32=256 区块/4096 格）；飞行高度 >120 时 subdivisionSize 随高度粗化到最高 256，Voxy distance 保持 8，与 VoxySeedGen fillRadius 256 对齐。
- 高空不再降低服务器 viewDistance（保持原版 12），仅 simulationDistance 仍可降；pauseBackgroundWorkAtCloudBase 默认关闭，Voxy 后台摄取不再在云层上暂停。
- 相关参数在 config/maidtweaks/altitude-optimization.json：preserveFlightChunkLoading、flightVoxySectionRenderDistance、pauseBackgroundWorkAtCloudBase。
- 若显卡余量不足，可把 flightVoxySectionRenderDistance 降到 8 或把 Voxy sectionRenderDistance 降到 6；若需要更远可提高。


### 2026-12-17 飞行持续覆盖补充（VoxySeedGen continuous）

- 原 voxyseedgen.json 的 continuous=false，导致 VoxySeedGen 只在启动/手动命令时填充一次，不会随飞机移动继续生成，飞机会很快飞出已填充区域。
- 已改为 continuous=true、fillRadius=256、threads=6、trees=false、foliage=false、waterFeatures=true、structures=false；只补低精度地形/水面，不生成树冠/叶子/结构轮廓，也不生成真实区块（realChunks=false）。
- 首次进入世界会一次性铺满 256 区块范围的粗 LOD（实测 212,928 chunks / 36.4s，期间 FPS 14 平均/1 最低；进度会保存，之后进入世界直接续接）；飞行中 VoxySeedGen 持续跟随玩家补齐前方/侧方 tiles。


### 2026-12-17 AlekiShips 船载具适配（maidtweaks-ships 实验分支）

- 视频中的船模是 aleki's Nifty Ships。Modrinth 正式发布版最新 1.0.14 只支持 MC 1.20.1；1.21.1 适配来自作者 GitLab 的 dev/1.21 分支（2.0.0，构建产物约 22.6MB），该版本尚未正式发布，船模本体不随 Maid Tweaks 仓库分发。
- 适配方式：AlekiShipsCompat 通过反射访问 AbstractVehicle / EmptyCompartmentEntity；MaidShipHandler 仅在主人已在船上、女仆处于跟随且 isRideable()、非家园/睡眠/战斗/午睡状态、有空闲非驾驶空舱且距离足够近时让女仆 startRiding(空舱)；不占用驾驶位、不改船控制/视角。
- 开发版 EmptyCompartmentEntity#positionRider 对非玩家乘客把世界坐标 Y 当局部坐标，TLM 女仆会飞到空中；AlekiShipSeatPositionMixin 只对 EntityMaid 在 RETURN 重新定位，玩家和其他生物不受影响。若船模后续修复/改动此方法，需要同步调整或移除该 mixin。
- 实测（服务端）：登船、随船位置、主人下船后下船、Hina 坐姿高度 65.98（甲板 Y=66）、重复登船均正常；背包右键沿用飞机同款 payload，仍需在实机航行时确认客户端手感。
- 女仆必须开启 TLM 的「可骑乘」配置才会自动上船；未开启时保持原跟随/家园行为。
- 未做：女仆掌舵、睡眠在船舱、船帆/火炮操作、Sloop 全尺寸航行回归；这些不属于本次桥接范围。
