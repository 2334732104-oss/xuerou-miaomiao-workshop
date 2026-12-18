# 开发验证与试错日志

> 规则：每次验证、试错、修复后都必须追加记录。禁止只把结论留在聊天里。  
> 本文件不记录本机绝对路径、玩家名、UUID、密钥或存档内容；本地备份只写目录名。

## 记录模板

```markdown
### YYYY-MM-DD HH:mm - 标题
- 类型：试错 / 修复 / 实机验证 / 发布
- 现象：
- 根因：
- 改动文件：
- 构建验证：
- 实机验证：
- 回滚备份：
- 遗留问题 / 下一步：
```

---

### 2026-12-16 11:45 - 飞机座位/视角试错（Trimotor、双翼机）

- 类型：试错 / 修复
- 现象：Trimotor 驾驶舱视线偏低，尝试抬高；双翼机需要净视线 +0.25 格。
- 根因/过程：
  - 先把 Trimotor 驾驶位坐姿抬高 0.25 格，实机观察脑袋顶到舱顶并穿模。
  - 双翼机采用数据包：座位 +0.25，移除负镜头偏移，净视线 +0.25。
  - 用户确认 Trimotor 驾驶舱已无空间，最终恢复原版坐姿与视线。
- 改动文件：世界数据包 `maidtweaks-aircraft-tuning`（非模组源码）；双翼机 override 保留座位 +0.25、无 `cameraOffsetY`。
- 构建验证：数据包 JSON 校验通过；世界加载加载启用。
- 实机验证：用户确认 Trimotor 恢复后正常；Hina 头部顶舱顶说明无空间。
- 回滚备份：`aircraft-roam-fix2-backup-20261216_120524`、`navlights-trimotor-revert-backup-20261216_121327`
- 遗留：不要再次抬高 Trimotor 坐姿/视线。

### 2026-12-16 12:00 - 空闲女仆边界掉头修复（第一版，后续发现回归）

- 类型：试错 / 修复
- 现象：女仆走到边界就掉头回主人。
- 根因：先前人工 idle leash 与随机目标越界被 `MaidAwaitTask` 擦除；TLM 1.5.4 `hasRestriction` 只在家园模式返回 true，旧动态游荡圆心失效。
- 改动文件：`MaidFollowOwnerTaskMixin.java`、`MaidFollowHandler.java`、`MaidBrainStrollMixin.java`、`MaidAwaitTaskMixin.java`
- 构建验证：本地 `compileJava` 成功；live jar overlay 后加载无 mixin 错误。
- 实机验证：后续暴露过度收紧回归（见下一条）。
- 回滚备份：`aircraft-roam-fix2-backup-20261216_120524`
- 遗留：接下来修复 follow/swim/teleport 回归。

### 2026-12-16 12:30 - 跟随/远距传送/游泳全部失效（回归定位与修复）

- 类型：试错 / 修复
- 现象：主人移动/传送/载具时女仆站桩；远距传送不生效；游泳不跟随；主人静止时仍有旧主人目标。
- 根因：
  - 过度收紧：`MaidFollowHandler.tickFollow` 开头 `if (!ownerMoving) return;`，且 `MaidFollowOwnerTaskMixin` 在主人静止时直接取消 TLM 跟随任务。
  - 服务端玩家 `getDeltaMovement`/`walkAnimation` 在传送、载具、水中不可靠，导致移动判定恒 false。
  - 既有 `WALK_TARGET`（EntityTracker owner）在主人停止后残留。
  - `MaidSwimFollowHandler` 在主人也在水中时仍强制找岸。
- 改动文件：
  - `MaidFollowHandler.java`：新增 `PlayerTickEvent.Post` 每 tick 位置差跟踪（0.0004 阈值 + 10 tick 宽限）；远距/出视野传送移到移动判定前；`isOwnerMoving` 兼容载具与水中；`clearOwnerTarget`；`maintainFollowTarget`。
  - `MaidFollowOwnerTaskMixin.java`：远距优先；水中/游泳分支；静止清旧目标；gait 调整。
  - `MaidSwimFollowHandler.java`：主人水中保持主人目标；主人在岸才找岸；家园模式只回岸。
  - `MaidIdleRoamHandler.java`、`SchedulePosMixin.java`、`MaidAwaitTaskMixin.java`、`MaidBrainStrollMixin.java`、`MaidSleepHandler.java`：空闲游荡、家园睡眠旁路与清理。
  - `MaidSummonUtil.java`、`ServantBellMixin.java`、`ServantBellSummonQueue.java`：摇铃到达清状态、跨维度 NBT 迁移、最新时间戳与 60 秒超时。
- 构建验证：本地 `compileJava` 成功；仓库 `./gradlew build` 成功（后续同步时）。
- 实机验证：世界正常进入，无 Mixin/FML 错误；用户确认「不再随时被拽回主人身边」；空闲女仆位置采样出现位移。
- 回滚备份：`maid-bell-swim-fix-backup-20261216_123932`、`maid-follow-tracker-backup-20261216_125346`
- 遗留：上岸水边抽搐另见后续条目。
### 2026-12-16 12:45 - 摇铃传送后走回原位 / 全图摇铃非 100%

- 类型：修复 / 实机启动验证（功能待用户确认）
- 现象：摇铃传送后女仆走回原位置；跨维度或未加载区块摇铃失败。
- 根因：
  - `MaidSummonUtil.arrive` 未清 `WALK_TARGET`/`PATH`/回床/骑乘状态。
  - TLM 1.5.4 的 `EntityMaid.changeDimension` 仅当前维度随机传送并返回 null，跨维度路径失效。
  - `MaidWorldData` 追加重复记录，队列取第一条可能过期；600 tick 超时偏短；乘客/睡眠未先处理。
- 改动文件：`MaidSummonUtil.java`、`ServantBellMixin.java`、`ServantBellSummonQueue.java`、`MaidSleepHandler.java`
- 构建验证：本地 `compileJava` 成功；仓库 `./gradlew build` 成功。
- 实机验证：世界进入、无 Mixin/FML 错误；跨维度/未加载队列功能待用户实机确认。
- 回滚备份：`maid-bell-swim-fix-backup-20261216_123932`
- 遗留：若 TLM WorldData 完全无记录，未加载女仆无法定位（已知限制）。

### 2026-12-16 12:50 - 家园睡眠优先与载具右键背包 GUI

- 类型：功能实现
- 需求：家园模式进入 REST 无视家园/跟随边界直接走床（不传送）；载具右键打开女仆背包 GUI。
- 实现：
  - `MaidSleepHandler.isHomeRestSleepBypass` + `resetForSummon`；`SchedulePosMixin`/`MaidAwaitTaskMixin`/`MaidBrainStrollMixin` 在 REST 旁路；床路径限制扩为 `max(64, 距离+8)`。
  - `MaidVehicleInteractHandler`：空主手右键女仆乘客直接开 GUI；右键载具且骑乘/潜行/载具已满时打开最近自有女仆背包；保留正常上车。
- 构建验证：本地与仓库构建成功。
- 实机验证：世界加载无错误；具体交互待用户确认。
- 回滚备份：`maid-bell-swim-fix-backup-20261216_123932`
- 遗留：如用户希望站起来时普通右键也开背包，需要再调整触发边界。

### 2026-12-16 13:00 - Mixin 加载崩溃导致材质包再次丢失

- 类型：试错 / 修复
- 现象：游戏卡加载界面，材质包看起来又掉了。
- 根因：`ServantBellMixin` 中新增了 `public static summonMaid` 辅助方法；Mixin 校验失败，模组加载阶段崩溃，`ResourcePackLock` 尚未运行。
- 改动文件：`ServantBellMixin.java`、`MaidSummonUtil.java`
- 修复：把辅助方法移到普通类 `MaidSummonUtil`；Mixin 里只保留 private 注入方法和 private `@Shadow`。
- 构建验证：本地与仓库 `./gradlew build` 成功。
- 实机验证：世界重新进入；日志 `resource pack lock active (12 packs)`、`keybind guard active (258 golden bindings)`；`options.txt` 中 12 个材质包 + fabric 恢复。
- 回滚备份：`maid-bell-swim-fix-backup-20261216_123932`（崩溃版本前）
- 经验：Mixin 类禁止非 private 静态辅助方法；加载失败先查 `Mixin apply ... failed`。

### 2026-12-16 13:05 - 跟随范围 64 → 32 格（2 区块）

- 类型：配置变更
- 需求：跟随模式 64 格范围过大，改为 32 格。
- 改动：live `config/maidtweaks-common.toml` 的 `followWalkDistance` 64→32；仓库 `MaidConfig.java` 默认值 64→32（范围 16–128 保持）。
- 构建验证：仓库 `./gradlew build` 成功。
- 实机验证：保存世界后重启并进入世界；配置生效；资源包锁与键位保护正常。
- 回滚备份：`follow-range32-backup-20261216_125753`
- 遗留：远距传送阈值同步为 32；规则文档同步更新。

### 2026-12-16 13:10 - 空闲女仆站桩修复：猫频率游荡

- 类型：修复 / 实机验证 / 用户确认
- 现象：跟随或家园模式下，空闲女仆仍可能长时间站桩。
- 根因：TLM `MaidRunOne` 权重含 `DoNothing(30-60)` 与多种观察目标，RandomStroll 不保证触发；家园边界过滤可能 16 次全失败；陈旧 `WALK_TARGET` 使 absent 条件永远不满足。
- 改动文件：新增 `MaidIdleRoamHandler.java`；`MaidBrainStrollMixin.java`、`MaidAwaitTaskMixin.java`、`MaidFollowHandler.java`、`MaidSwimFollowHandler.java`
- 实现：参考原版猫 `WaterAvoidingRandomStrollGoal`（`RandomStrollGoal.DEFAULT_INTERVAL=120`，`Goal.reducedTickDelay(120)=60` → 约 60 tick / 3 秒一次，10×7，猫速度 0.8）；女仆用 0.4 步速、50–70 tick 调度，跟随与家园模式均运行，家园边界内选点+高度图兜底，idle 任务 20 tick 导航不动则清陈旧目标。
- 构建验证：本地 `compileJava`、仓库 `./gradlew build` 成功。
- 实机验证：进入世界后连续采样，非家园空闲女仆坐标持续变化、家园女仆也有小范围位移；用户确认女仆不再被随时拽回主人身边。
- 回滚备份：`idle-roam-fix-backup-20261216_130407`
- 遗留：工作类任务目标仍优先于空闲游荡，符合预期。

### 2026-12-16 19:30 - 上岸水边抽搐修复

- 类型：修复 / 实机启动验证（功能待用户确认）
- 现象：游泳跟随上岸时，女仆在水边来回抽搐。
- 根因：水中直接以主人为目标，TLM water/ground 导航在水边反复切换；跳上岸瞬间重新设主人目标；`wantToSwim` 残留让 `MaidMoveControl` 继续施加游泳速度；旧岸点可能远离水边或过高。
- 改动文件：`MaidSwimFollowHandler.java`、`MaidFollowOwnerTaskMixin.java`（仓库同步）
- 修复：
  - 主人在岸时，水中女仆先以相邻水岸方块为目标（空气/实体地面/上方无方块，水平相邻有水，按距离+高度差选最近）。
  - 离水立即 `setWantToSwim(false)`，保留岸点直到 `onGround && !wet`。
  - 到岸后若仍是 water navigation 则 `resetNavigation` 切回 basic，清 `WALK_TARGET`/`PATH`，再恢复地面跟随/家园限制。
  - 主人也在水中时仍直接跟随主人。
- 构建验证：本地 `compileJava` 与仓库 `./gradlew build` 成功。
- 实机验证：保存世界后重启进入世界正常；资源包锁 12 packs；游泳上岸行为待用户实机确认。
- 回滚备份：`swim-edge-fix-backup-20261216_192918`
- 遗留：无。

### 2026-12-16 19:45 - 文档、仓库同步与固定流程建立

- 类型：发布前整理
- 内容：新增 `docs/DEV_HANDOVER.md`、`docs/VALIDATION_LOG.md`；同步 12/16 通用女仆修复、摇铃、载具 GUI、资源包锁、航标灯等源码到仓库；`./gradlew build` 成功；更新 README/KNOWN_ISSUES/CHANGELOG/RELEASE_NOTES。
- 构建验证：仓库 `./gradlew build` 成功。
- 实机验证：文档不含本机绝对路径、UUID、令牌、第三方资源。
- 回滚备份：本地最终交接备份目录。
- 发布验证：提交 `d4af795` 已推送到 `maidtweaks-aircraft`；GitHub Actions Build 成功（run 49787120267）；本地最终交接备份目录已生成。
- 后续：每次改动继续追加本日志。

### 2026-12-16 19:50 - 上岸改为原版狗逻辑

- 类型：用户要求 / 修复 / 实机启动验证（功能待用户确认）
- 现象：上一版水岸方块扫描仍不够自然，用户要求参考原版狗。
- 原版狗调研：
  - `Wolf` 使用 `FollowOwnerGoal(wolf, 1.0, 10.0F, 2.0F)` + `WaterAvoidingRandomStrollGoal(wolf, 1.0)`。
  - `FollowOwnerGoal.start` 把 `PathType.WATER` 寻路惩罚设为 0，`tick` 每 10 tick `navigation.moveTo(owner)`。
  - 狗使用 `GroundPathNavigation`（`WalkNodeEvaluator.canFloat=false`）；`PathNavigation.canUpdatePath()` 在 `isInLiquid()` 时为 true；`MoveControl` 在目标高于可跨高度时 `jump()`；`LivingEntity` 水中跳跃调用 `Mob.jumpInLiquidInternal`，因为 `navigation.canFloat()==false` 直接 `deltaMovement += (0, 0.3, 0)`，从而跳上岸。
  - 狗在水中随机目标用 `LandRandomPos(15, 7)`，不在岸边扫描。
- 改动文件：`MaidSwimFollowHandler.java`（dog landing 状态机）、新增 `mixin/MaidNavigationManagerMixin.java`、`mixin/MaidFollowOwnerTaskMixin.java`、`maidtweaks.mixins.json`
- 实现：狗模式期间保持 basic ground navigation、`wantToSwim=false`、WATER 惩罚 0；非家园直接以主人为目标并每 10 tick `moveTo(owner)`；家园用 `LandRandomPos(15,7)`；离水且 onGround 退出并恢复地面跟随/家园限制。
- 构建验证：本地 `compileJava`、仓库 `./gradlew build` 成功。
- 实机验证：部署后进入世界 `12138` 正常，资源包锁 12 packs、键位 258；上岸行为待用户确认。
- 回滚备份：`dog-landing-backup-20261216_195037`
- 遗留：无。

### 2026-12-16 20:00 - 跟随停止后的收尾拉回一次、看一眼再游荡

- 类型：需求细化 / 修复 / 实机启动验证（功能待用户确认）
- 预期：主人不离开时女仆像猫一样在附近做自己的事不打扰；主人离开时女仆跟上来；主人再次停下时女仆凑过来看一眼，然后继续在旁边安静游荡。
- 实现：
  - `MaidFollowHandler` 新增 `FOLLOW_ARMED`、`RECALL_UNTIL`、`LOOK_OWNER_UNTIL`。
  - 跟随真正触发（主人移动且距离 > startDistance=4）时置位 `FOLLOW_ARMED`；主人停下后 `handleOwnerIdle` 发起一次收尾拉回，最多 100 tick。
  - 到达 stopDistance=2 后 `finishRecall`：清行走目标、`LOOK_TARGET` 指向主人 30 tick、调用 `MaidIdleRoamHandler.delayRoam(30)` 暂停游荡；然后恢复猫频率游荡，直到下一次主人移动触发。
  - `MaidIdleRoamHandler.isFollowActive` 识别 recall pending，避免收尾阶段被随机游荡抢占。
- 改动文件：`MaidFollowHandler.java`、`MaidFollowOwnerTaskMixin.java`、`MaidIdleRoamHandler.java`
- 构建验证：本地 `compileJava` 与仓库 `./gradlew build` 成功。
- 实机验证：部署后进入世界正常，资源包锁/键位保护正常；行为待用户确认。
- 回滚备份：`recall-once-backup-20261216_195407`、`recall-look-backup-20261216_195711`
- 遗留：若用户希望收尾使用传送而非走路，可再改；当前为走路收尾，>32 仍走远距传送。


### 2026-12-16 22:55 - 载具右键背包最终简化为单一规则（最终交付）

- 类型：需求收敛 / 修复 / 实机启动验证
- 现象/反馈：此前加了空手、潜行、骑乘、满座、载具目标查找等多层判定，规则互相嵌套；用户明确只需要座位视角解除后转身右键女仆乘客打开背包，右键载具本身保持原版。
- 根因：过度设计。飞机储物本身按 E，与女仆背包无关；载具右键原本无飞行中交互，不应被接管。
- 改动文件：`MaidVehicleInteractHandler.java`（删除所有载具目标和额外条件，只保留直接右键女仆乘客打开 GUI）；文档同步。
- 原则：如无必要勿增实体；最终交付优先，不做算法炫技。
- 构建验证：本地 `compileJava` 成功（仓库构建随本次提交执行）。
- 实机验证：部署后进入世界 `12138` 正常；资源包锁 12 packs、键位 258；右键交互待用户回家测试。
- 回滚备份：`vehicle-interact-direct-backup-20261216_225033`
- 遗留：无。

### 2026-12-17 09:10 - 夜间站桩修复、犯困台词、游泳不传送与 80% 泳速

- 类型：日志诊断 / 需求实现 / 实机启动验证（功能待用户确认）
- 现象：白天女仆活跃且跟随，晚上站桩不跟随也不回床；另要求能游到主人时不要传送上岸，并把女仆游泳速度提高到玩家游泳速度的 80%。
- 日志诊断：
  - 00:00-08:31 Hina 累计 97 次 `follow teleport reason=distance`；00:36 柚鸟夏、02:11 Hina 有成功 `walks to bed` 到 `goes to sleep` 记录；08:41:32/08:41:55 夜间出现 `walks to bed`；08:41:46 `/time set 1000` 同秒恢复跟随；08:41:55 `/time set 18000` 立即进入回床。证明主体逻辑正常，问题在时间门控。
  - 根因：REST（dayTime 16000-24000）时 `isSleepTimeAtHome` 让跟随/游荡全部停止；跟随女仆只看女仆离家距离而非主人；无床/不可达时没有释放行动，整夜站桩。
- 改动文件：`MaidSleepHandler.java`、`MaidFollowHandler.java`、`MaidIdleRoamHandler.java`、`MaidFollowOwnerTaskMixin.java`、`MaidSwimFollowHandler.java`、`MaidHomeArea.java`、`assets/maidtweaks/lang/zh_cn.json`、`en_us.json`
- 实现：
  - 睡眠时间：`isSleepEligible` 只负责 REST 尝试；只有 `isSleepingOrGoingToBed`（sleeping 或 GOING_TO_BED）才让路；旧 `isSleepTimeAtHome` 保留为兼容别名但改为实际睡眠状态。
  - 跟随模式：家园外无床保持跟随；有可达床或回到家园范围（`MaidHomeArea.isNearHomeArea`，床 32 格或 Civillis）就回床；失败或超时由 `giveUpWalkToBed` 释放；`findNearbyBed` 在家园附近以 home 为中心。
  - 家园模式：无床时不再被 REST 锁死，可在 home 范围游荡；`isHomeRestSleepBypass` 仅在真的去睡或睡着时生效。
  - 犯困台词：跟随模式夜间 REST 且无床时，actionbar 不定期显示（首次 60-140 tick，之后 240-480 tick 随机）8 条 `maidtweaks.sleepy.0..7` 中英台词；纯台词，不修改行动。
  - 游泳不传送：`MaidFollowOwnerTaskMixin` 水中分支提前到距离传送之前；`MaidFollowHandler` 在 `waterToLand` 时先狗式上岸并检查 `canReachOwnerOnLand`，可达不传送；仅不可达或出视野才传送，传送前 `cancelDogLanding` 清理标志。
  - 80% 泳速：`MaidSwimFollowHandler.applyMaidSwimSpeed` 每 tick 用玩家实际水平位移 EMA 测游泳速度（基准 0.10 格/tick），设定女仆目标 80%（0.08 格/tick，clamp 0.04-0.5），仅在 TLM `wantToSwim` 状态生效，保留垂直 delta。
- 构建验证：本地 `compileJava` 成功；仓库 build 见下。
- 实机验证：部署后世界 `12138` 正常加载；资源包锁 `12 packs`、键位保护 `258`；无 Mixin/FML 错误；玩法待用户确认。
- 回滚备份：`sleep-time-fix-backup-20261217_085317`、`sleep-swim-fix-backup-20261217_085654`、`swim-speed80-backup-20261217_090618`
- 备注：曾发现 `jar uf` 对多资源路径覆盖失败导致 language key 未更新；改用 Python zipfile 重写 staging 并校验 `zh_cn.json`/`en_us.json` 含 8 条 sleepy key 后部署。
- 补充（09:17）：用户实测发现双方都在水中时仍会 `follow teleport reason=unreachable`（6-14 格）；根因是 `waterToLand` 只覆盖主人在岸。已加 `maidWet` 总分支：水中不做 unreachable 地面路径传送，Mixin 仅对非水中状态执行远距传送，`tryTeleport` 对可游泳到达主人时返回 false；备份 `swim-bothwet-backup-20261217_091647`；重新部署后世界 `12138` 加载正常、资源包锁 12、键位 258、无 Mixin/FML 错误。

### 2026-12-17 09:36 - 水中猫式游荡、泳装皮肤适配与单格水规则

- 类型：需求实现 / 模型适配 / 实机启动验证（玩法待用户确认）
- 用户规则：水中也遵循猫式游荡；锚点始终是主人，游荡不能粗暴直接拉回；主人游荡边界、水沟和传送阈值统一 32 格；超过 32 两种皮肤都传送；先适配所有现有模型；泳装可在一格深水里漂浮，一格水算陆地游荡范围，两格以上不行；每次调整留交接文档。
- 现有模型扫描（`config/yes_steve_model/custom` 共 25 个 `.ysm`）：
  - 泳装 4 套：`BA_空崎日奈：泳装.ysm`、`BA_圣园未花：泳装.ysm`、`BA_桐藤渚：泳装.ysm`、`BA_百合园圣娅：泳装.ysm`。
  - 其余常服/睡衣/礼服/魔法/机械/女仆等模型不命中；已在 `SWIMSUIT_MODEL_IDS` 写入 4 个精确 ID，并保留宽泛中英日词库。
- 改动文件：`MaidSwimFollowHandler.java`、`MaidIdleRoamHandler.java`、`MaidFollowHandler.java`、`Mixin/MaidFollowOwnerTaskMixin.java`、`Mixin/MaidNodeEvaluatorMixin.java`
- 实现：
  - 泳装识别：显式 YSM ID 列表 + 宽泛词库扫描 YsmModelId/YsmModelTexture/YsmModelName/model_id/自定义名/Tags。
  - 锚点与游荡：非家园空闲游荡选点限制在主人 32 格内，靠近/越界时选锚点内自然返回点；陆地主人静止游荡不再远距传送，跟随中或女仆在水且超过 32 才传送。
  - 水中规则：主人岸上静止、女仆水中且不超过 32；泳装且恰好一格深水则漂浮或小范围游泳（`pickWaterIdleTarget` 只选单格水）；泳装但水深两格及以上不漂浮，狗式游上岸；非泳装立即游上岸；主人移动或离岸则触发跟随游泳上岸；跟随模式 32 格内允许 WATER 寻路跳跃过河，超过 32 或不可达传送。
- 构建验证：本地 `compileJava` 成功；仓库 build 见下。
- 实机验证：部署后世界 `12138` 正常加载；资源包锁 12、键位保护 258、无 Mixin/FML 错误；水中行为待用户确认。
- 回滚备份：`water-idle-swimsuit-backup-20261217_092745`、`shallow-water-backup-20261217_093221`

### 2026-12-17 09:50 - 复查「仍不会游上岸」并修复 ownerWet 遗漏

- 用户反馈：仍然不会游上岸，要求检查日志并确认是否改过。
- 确认部署：live jar 的 `MaidSwimFollowHandler`、`MaidFollowHandler`、`MaidIdleRoamHandler` 类与最终构建逐字节一致，包含 `isInOneBlockDeepWater`、`shouldWaterIdle`、`SWIMSUIT_MODEL_IDS` 等；确实是改过的版本。
- 日志证据：09:42:06 3 次、09:42:31、09:42:57 出现 `reason=unreachable`（6-28 格）；该 reason 只来自 `MaidFollowHandler.tickFollow` 的末尾 `createPath(owner)` 地面检查。源码只跳过了 `maidWet`，遗漏 `ownerWet`（女仆在岸上、主人在水中时仍然执行地面不可达检查并传送）。
- 修复：`MaidFollowHandler` 在 `maintainFollowTarget` 后若 `maidWet || ownerWet` 直接返回，不执行 unreachable 地面判定；`MaidSwimFollowHandler.applyMaidSwimSpeed` 现在也作用于狗式上岸状态（速度 80%，避免狗式上岸仅约 0.028 格/tick 慢到像站着）；`enableDogMode`/`finishDogLanding` 与 teleport 日志加入湿身/狗模式诊断字段。
- 改动文件：`MaidFollowHandler.java`、`MaidSwimFollowHandler.java`
- 构建验证：本地 `compileJava` 成功；仓库 build 见下。
- 实机验证：部署后世界 `12138` 加载正常；资源包锁 12、键位 258、无 Mixin/FML 错误；待用户再次测试。
- 回滚备份：`dog-swim-ownerwet-backup-20261217_094547`

### 2026-12-17 10:00 - 改用原版猫狗 GroundPathNavigation + MoveControl 上岸

- 用户反馈：女仆在水里乱飘就是不上岸，要求原版猫狗怎么跟随主人上岸就用那套算法。
- 根因确认：TLM `MaidPathNavigation.createPathFinder` 调用了 `nodeEvaluator.setCanFloat(true)`，与 vanilla `GroundPathNavigation`（canFloat=false）不同；dog 模式仍使用 TLM 导航/移动控制和 80% 速度覆写，所以 `Mob.jumpInLiquidInternal` 不加 +0.3，且路径节点是浮水而非原版狗式地面水路。
- 实现：新增 `Mixin/MobAccessor.java` 与 mixins.json 注册；`MaidSwimFollowHandler` 在 dog landing 开始时保存并替换 `Mob.navigation` 为原版 `GroundPathNavigation`、`Mob.moveControl` 为原版 `MoveControl`，设置 WATER malus 0，并按 `FollowOwnerGoal` 方式 `moveTo(owner, speed)`、10 tick 重算；退出时恢复 TLM 导航与移动控制；`applyMaidSwimSpeed` 不再作用于 dog landing（只用于 TLM wantToSwim 的 80% 泳速）。
- 改动文件：`MaidSwimFollowHandler.java`、新增 `mixin/MobAccessor.java`、`maidtweaks.mixins.json`
- 构建验证：本地 `compileJava` 成功；仓库 build 见下。
- 实机验证：部署后世界 `12138` 正常加载；资源包锁 12、键位 258、无 Mixin/FML 错误；等待用户再次测试水中上岸，日志新增 dog landing start/finished 与 wet 状态诊断。
- 回滚备份：`vanilla-dog-nav-backup-20261217_095441`

### 2026-12-17 10:20 - 回滚手工岸点游泳 + 新规则 + 跟随锚点滞回/强弱加载范围

- 用户反馈：当前女仆水里转圈抽搐；要求回滚旧游泳上岸方案并加新规则；主人稍微一动女仆就被立刻拉回，询问强弱加载范围如何配合。
- 实现：
  - 删除 `MobAccessor.java`、`MaidNavigationManagerMixin.java` 与 mixins.json 中对应项；彻底退出原版狗导航/`MoveControl` 换装。
  - 重写 `MaidSwimFollowHandler.java`：恢复旧岸点方案（SHORE_SEARCH_RADIUS=32、缓存 60tick、`SWIM_TO_LAND`、`ensureSwimTarget`、`handleReachedLand`），岸点评分优先靠近主人方向；保留泳装识别、一格水漂浮（仅未开始岸游时）、两格以上不上浮、主人水中跟随、80% 泳速、统一 32 格/出视野传送等新规则。
  - `MaidFollowHandler` 新增 `OWNER_IDLE_ANCHOR`、`isOwnerLeaving`（移动至少 `followStartDistance=4` 才触发跟随/召回）、`strongLoadRadiusBlocks`（simulationDistance×16，强加载内禁止 unreachable 传送）、`weakLoadRadiusBlocks`（视距×16，弱加载外硬传送）；`tryTeleport`/mixin/`MaidIdleRoamHandler`/`shouldWaterIdle` 改用 `isOwnerLeaving`。
  - `MaidFollowOwnerTaskMixin` 水中分支改回 `ensureSwimTarget`，狗模式引用清除。
- 构建：本地 `compileJava`、仓库 `build` 均成功。
- 实机：live jar 190980 字节，世界 `12138` 正常加载；资源包锁 12、键位 258、无 Mixin/FML 错误；mixins.json 已确认不含 `MobAccessor`/`MaidNavigationManagerMixin`。
- 回滚备份：`shore-rollback-newrules-backup-20261217_101518`

### 2026-12-17 10:32 - 空手右键女仆打开物品栏（双事件 + 客户端载具忙手兜底）

- 用户反馈：空手对准女仆右键仍不能打开女仆物品栏；并强调所有改动必须备份在不影响运行的安全位置以便回滚。
- 备份：改前备份 `H:\BA-Local\notes\maid-interact-prechange-backup-20261217_102559`（live jar 190980 + 双份源码）；部署备份 `H:\BA-Local\notes\maid-interact-deploy-backup-20261217_102649`。
- 根因：旧 `MaidVehicleInteractHandler` 只监听 `EntityInteract` 且限定 `maid.isPassenger()`；另外驾驶载具时 `LocalPlayer.isHandsBusy()` 为 true，`Minecraft.startUseItem()` 直接返回，客户端不会发送实体交互包。
- 修复：
  - `MaidVehicleInteractHandler`：同时处理 `EntityInteract` / `EntityInteractSpecific`，HIGHEST 优先级；空主手、存活未睡眠、自有女仆即可 `openMaidGui`；1 tick 去重；不要求乘客。
  - 新增客户端 `client/MaidInteractClientHandler`：`InputEvent.MouseButton.Pre` 原始右键按下时，如果主手空且准星/女仆专用实体射线命中自有清醒女仆，主动发送 `ServerboundInteractPacket` 并取消鼠标事件。
- 构建：本地 `compileJava` 成功；live jar 194916 字节，包含 `client/MaidInteractClientHandler.class`；世界 `12138` 正常加载、资源包锁 12、键位 258、无 Mixin/FML 错误；待用户实机右键确认。

### 2026-12-17 10:37 - 用户确认跟随/游泳正常；稳定归档与加载范围核对

- 用户确认跟随和游泳暂时正常；创建稳定归档 `H:\BA-Local\notes\maidtweaks-stable-follow-swim-archive-20261217_103530`（live jar 194916，SHA256 `8F8CBA2FAADAE7FC2EF2208A5FA45BEAED906EE5F0A8FE705119F640A1303E41`）及回滚索引 `ROLLBACK-INDEX.md`；未改动代码。
- 当前 options：`renderDistance:12`、`simulationDistance:5`、`entityDistanceScaling:0.5`。强加载=5×16=80 格（高空可降到 4/1 chunks 即 64/16 格）；弱加载=12×16=192 格（取 requestedViewDistance）；实际跟随/游荡/水漂边界=`followWalkDistance=32` 格。

### 2026-12-17 11:05 - 成功运行代码归档、微信输入法设置与飞机门调研

- 用户确认跟随/游泳正常；归档 live jar 194916（SHA256 8F8CBA2FAADAE7FC2EF2208A5FA45BEAED906EE5F0A8FE705119F640A1303E41）与源码/配置/调研到 `H:\BA-Local\notes\maidtweaks-successful-code-archive-20261217_110409`。
- 微信输入法：在 输入 页关闭 符号自动转换（当前 toggle 已灰/关，打印窗口截图确认）；Microsoft Pinyin 注册表改动已还原。未改模组代码。
- 飞机门调研写入 `docs/AIRCRAFT_DOORS_RESEARCH.md`：官方 IA 无门；Man of Many Planes/Immersive Machinery 无门；IA Steampunked Buzzard 固定门盒、reach6.0、12tick自动关门；Civilian Aviation per-model 门盒、reach3.0、DoorMessage 8格校验、上机/引擎启动自动关门；未改飞机部分。
- 女仆范围单位纠正为格数；未做区块 ticket 或环境加载改动，等待三档行为确认。

### 2026-12-17 11:22 - 女仆范围 12/24/32 格落地；移除自研飞机门交互

- 女仆：MaidFollowHandler 固定 12/24/32 格，不再从服务端 simulation/view 距离推导；weak-load 回传仅用于主人离开/水中，陆地静止 24-32 仍自然游荡返回；tryTeleport 与 MaidFollowOwnerTaskMixin 同步用 recallRadiusBlocks。
- 飞机门：删除 AircraftDoorBoardHandler.java 及本地 build 残留；staging 从 live jar 重写时显式剔除旧 AircraftDoorBoardHandler.class；恢复 Civilian Aviation 原版右键开门（DoorMessage / 3格门盒射线），不自研统一状态机。
- 构建：本地 compileJava 成功；staging 195003 字节，jar 内无 AircraftDoorBoardHandler；MaidFollowHandler/MaidFollowOwnerTaskMixin 与构建匹配；世界 12138 加载正常、无 Mixin/FML 错误。
- 备份：改前 pre-remove-aircraftdoor-backup-20261217_111527；部署 remove-aircraftdoor-deploy-backup-20261217_111606。

### 2026-12-17 测试版收尾 - 全部成功改动合并 GitHub 与留档

- 版本保持 1.0.3-beta 测试版后缀；README/CHANGELOG/RELEASE_NOTES/KNOWN_ISSUES/DEV_HANDOVER 同步最终行为：女仆相对范围 12/24/32 格、手工岸点游泳、锚点滞回、空手右键女仆背包、飞机门不自研。
- 代码状态：MaidFollowHandler 固定 12/24/32 格；MaidFollowOwnerTaskMixin 使用 recallRadiusBlocks；MaidVehicleInteractHandler + MaidInteractClientHandler 保留；AircraftDoorBoardHandler 已删除。
- 发布检查：本地 compileJava 成功；仓库 build 产出 maidtweaks-1.0.3-beta.jar；live 将使用仓库构建的 1.0.3-beta 产物并移除旧 1.0.2-beta 文件名；世界 12138 加载正常、无 Mixin/FML 错误；GitHub Actions success。


### 2026-12-17 飞机上右键女仆开背包修复（女仆分支 maidtweaks）

- 现象：乘客在飞机驾驶舱内空手右键旁边女仆无法打开背包。
- 修复：新增 MaidOpenRequestPayload + MaidInteractNetwork（MOD 总线注册 playToServer）；客户端改用驾驶舱相机射线并在乘客状态增加同载具/手长范围视线兜底；服务端 MaidVehicleInteractHandler 统一校验后打开 GUI。
- 分支：按用户要求，本次修复与最终收尾文档提交到女仆分支 `maidtweaks`，不提交到 `maidtweaks-aircraft`；版本保持 1.0.3-beta。
- 验证：本地 compileJava 成功；仓库 build 产出 maidtweaks-1.0.3-beta.jar 且包含新增 payload/network 类；用户实机确认成功：飞机上空手右键旁边女仆打开背包 GUI，可在空中管理女仆武器配置（2026-12-17）。


### 2026-12-17 实机确认：飞机上右键女仆开背包成功

- 用户在飞行中的飞机上右键旁边女仆，成功打开女仆背包/装备界面；确认可在空中管理女仆武器配置。
- live jar：maidtweaks-1.0.3-beta.jar（201905 字节，SHA256 34480C7A0B3895610731F586BC3AF15C08EA2AA66ABE9C9C57279766FA92D86A）；本次仅补记验收文档，不改代码、不重启。

### 2026-12-17 12:45 - 地面睡眠灵活判定 + 同班次同步 + 家园跟随找床

- 改动：MaidSleepHandler 弹性睡眠窗口/同伴信号/宽限、findNearbyBed 家园跟随及移除主人床边限制、跟随 restriction 恢复；MaidBrainStrollMixin 保护回床；新增 MaidClearSleepTaskMixin 并注册 mixins.json。
- 构建：本地 compileJava 成功；repo build 成功（maidtweaks-1.0.3-beta.jar 204398 字节），jar 内含 MaidClearSleepTaskMixin 且 mixins.json 注册。
- 实机：time set 12960 后自然时间越过 13000，日志 [maidtweaks] maid e34a... walks to bed at 223,79,307 -> goes to sleep 12:43:01；maid 0cdf... walks to bed 228,79,309 -> goes to sleep 12:43:09。
- 备份：pre-groundsleep-flex-backup-20261217_123637 / groundsleep-flex-deploy-backup-20261217_123843。

### 2026-12-17 17:04 - 跟随算法与找床算法冲突修复

- 修改：MaidSleepHandler（isInHomeAreaForSleep/findHomeCenterForSleep、findNearbyBed 跟随兜底与原 restriction 恢复、putToSleep 清跟随记忆并硬切目标、hasBedWalkTarget 恢复、isPeerRestingInValidWindow、assignOwnBed 跟随模式）、MaidFollowHandler.clearFollowIntent。
- 构建：local compileJava 成功；repo build 成功；live 205666 字节（1.0.3-beta）。
- 实机测试（world 12138，Hina 跟随模式 MaidIsHome=0 / 其余两女仆家园模式）：time set 6000 无午间误睡；time set 12960 后自然越过 13000，三女仆全部自动回床：圣娅 307、Hina 308、柚鸟夏 309；Hina 17:04:16.925 walks -> 17:04:26.038 goes to sleep，无 bell、无手动刷新、无 gave up。
- 额外排查：16:57:58 用户空手右键直接命中女仆 id=7，打开 BigBackpackContainerScreen；容器界面打开时无法放方块，已用 Esc 关闭（status screen=none）；非找床/跟随代码问题。
- 备份：pre-follow-bed-priority-backup-20261217_130110 / follow-bed-final2-deploy-backup-20261217_165938。

### 2026-12-17 17:36 - 高程飞行地平线可见性调整

- 修改：AltitudeOptimizerConfig.java、AltitudeServerOptimizer.java、client/AltitudeVoxyOptimizer.java；voxy-client.toml / voxy-config.json sectionRenderDistance=8；config/maidtweaks/altitude-optimization.json preserveFlightChunkLoading=true, flightVoxySectionRenderDistance=10, pauseBackgroundWorkAtCloudBase=false。
- 构建：repo build 成功；live 205886 字节（1.0.3-beta）。
- 实测：启动 VSS Voxy horizon configuredSections=8.0 effectiveBlocks=4096 / VoxySeedGen reach 256 ch；Y=420 altitude optimizer Voxy distance=10 subdivision=183.1 server view=12 simulation=3；后台摄取未暂停；返回地面后恢复 Voxy distance=8 subdivision=96.0。
- 女仆在机日志：17:23 飞行时 Hina 与玩家同高度/同飞机位置伴随，无 maid/vehicle 错误；17:35 重启后玩家落地，Hina 在身旁地面。
- 备份：pre-flight-horizon-backup-20261217_172503、flight-horizon-deploy-backup-20261217_172639、pre-voxy-horizon256-backup-20261217_173154。

### 2026-12-17 18:09 - 启用 VoxySeedGen 持续跟飞填充

- 配置修改：voxyseedgen.json continuous=true, fillRadius=256, threads=6, trees=false, foliage=false, waterFeatures=true, structures=false, realChunks=false；altitude-optimization.json flightVoxySectionRenderDistance=8；Voxy sectionRenderDistance=8。
- 代码：AltitudeOptimizerConfig flightVoxySectionRenderDistance 默认 10 -> 8。
- 验证日志：Voxy SeedGen is keeping up with you ... Filling 256 chunks around you with 6 threads；fill started radius 256 kept up around you, 3327 tiles, 6 threads；done 212,928 chunks in 36.4s；模拟 300 格位移后 renderListSections 200-226 / draws 428-475 / chunkBounds 168-643 / topNodes 394（此前远距离会掉到 8-20 sections / chunkBounds 0）。
- 备份：pre-voxyseedgen-continuous-backup-20261217_175332、pre-voxyseedgen-keepup-backup-20261217_180306、voxyseedgen-keepup-deploy-backup-20261217_180346。


### 2026-12-17 用户确认：VoxySeedGen continuous 持续跟飞生效

- 用户实机确认：开启 VoxySeedGen continuous=true / fillRadius=256 / 6 线程后，已加载区块与粗 LOD 能跟随飞行/传送持续补齐，高空与云层以上也能持续看到脚下地形，不再掉成虚空。
- 本次仅补记验收，不改代码、不重启；live 保持 maidtweaks-1.0.3-beta.jar（205886 字节，SHA256 E649A05464F0BE120D28CF479BB49ABA79AD5E20F3A1F1C17A40F03463F8DB7F）。


### 2026-12-17 20:13 - AlekiShips 船载具桥接（maidtweaks-ships）

- 构建：repo build 成功（maidtweaks-ships，基于 7e3dcb2；live 214141 字节）。
- 船模本地构建：aleki's Nifty Ships 2.0.0 dev/1.21，MC 1.21.1 NeoForge 21.1.197+，22,605,536 字节；世界 12138 启动加载成功，无 alekiships 致命错误/注册崩溃。
- 第一次登船（无位置 mixin）：日志 ship board maid=c3b1a7a2 seat=13 ship=9 dist=6.9；Hina Y=132.08（船 Y≈66），确认开发版 non-player positionRider 把世界 Y 双重叠加。
- 加入 AlekiShipSeatPositionMixin 后重启：Hina Pos=[294.985,65.98,314.689]（甲板 Y=66），位置正常；玩家下车后 handler 日志 ship dismount target=(294.26,66.625,315.52)；重新 ride 上车后 0.7s 日志 ship board maid=c3b1a7a2 seat=18 ship=7 dist=6.4，Hina Pos=[295.735,65.98,315.54]。
- 清理：测试 Oak Rowboat 已 kill，vehicle_part 无残留；Hina 回地面 [292.73,66,317.47] 跟随玩家；世界 save-all flush。
- 未验证项：真正海上航行中的长时间跟随、客户端视觉/背包 GUI 实机点击（右键链路沿用飞机同款）；需用户实机验收。

### 2026-12-18 17:07–17:19 - 拼装船：统一乘员稳定层（第一项）

- 代码（maidtweaks-ships worktree，未提交/未 push）：新增 `ShipHullLerpAccess`、`ShipRiderStability`、`EntityShipHullNetworkMixin`、`AlekiShipHullStabilityMixin`、`AlekiShipRemoteTickMixin`、`AlekiShipCompartmentLerpMixin`、`AlekiShipPassengerSeatMixin`；删除仅限女仆的旧 `AlekiShipSeatPositionMixin`。
- 构建：`gradle.bat compileJava --offline` BUILD SUCCESSFUL；`jar` 产物 `build/libs/maidtweaks-1.0.3-beta.jar` 223,153 bytes，SHA256 `C50F7A65750B904F71254FD428067869373A14159BF00F60581882858C0EB7B9`。
- 部署：先 termbridge `quit` 正常保存退出（日志 Saving chunks 完整）；旧 live jar 已在本地 notes 备份（214,141 bytes，SHA256 FFCEBA82…）；覆盖 live 后重启并 `open 12138`，17:12:42 世界进入 screen=none；mod 列表含 Maid Tweaks 1.0.3-beta。启动及运行日志无本项目混入类/mixin 注入失败；已有其它模组（vss/voxy 等）的无关 mixin 警告不计入。
- 实机命令验证（termbridge `cmd` + scoreboard `execute store result score` 读取 `data get entity … Pos[1] 1000000`，测试实体全部带 `mt_test_*` 标签，位于空中测试点，未动存档建造）：
  - `summon alekiships:rowboat 987.5 110.0 -470.5 {NoGravity:1b,Tags:["mt_test_ship"]}` → 1 tick 后自动生成 6 VehiclePart/6 compartment（compartment 实体 `alekiships:compartment_empty`）。
  - 牛（bb 0.9×1.4，座位宽限内）自动被空舱吸收：所在 compartment Pos[1]=110.100000，牛 Pos[1]=109.980000，x/z 与 compartment 对齐，compartment `Passengers` 计数 1；静置多次采样 Y 恒为 109.980000，不再出现旧逻辑的 world-Y 叠加（约 220+）。
  - 鸡（bb 0.4×0.7，小体型分支）`/ride` 上座：所在 compartment Y=110.100000，鸡 Y=109.780000（=110.1−0.57+0.45−0.2），多次采样恒定。
  - `tp` 船体到 990.5 / 992.5：牛、鸡随船同步平移且 Y 不变，证明由 compartment 链统一驱动。`tp` 船体 yaw 0→90：牛、鸡按旋转后的座位偏移重新落位，Y 不变，生物 yRot 被夹在船体 ±105° 内（牛相对角 −90 合法，故世界 yaw 保持 0）。
  - 清理：`kill` 测试牛/鸡/船 → 掉落物 3 个已清、scoreboard `mt_test` 已删；恢复游戏 tick 后复查测试点 30 格内 `alekiships:compartment_empty`、`vehicle_part`、`minecraft:item`、非玩家实体均为 0；世界回 screen=none。
- 验证边界：以上为同进程集成服务端的数值验证；客户端远程插值路径在两次传送包与整段运行中无异常，但“肉眼不抖/不粘滞”的连续帧观感、真实海上长航、本地玩家驾驶/乘客两种视角、多人远程客户端、女仆本人上座与旧修正对比仍属**未完整实机验证**，等待 sensei 验收。

### 2026-12-18 19:42–19:49 - 拼装船：第二项 女仆相对甲板动画 + 落水兜底

- 代码（基于 ec1f170）：新增 `ShipMaidAnimation`、`EntityMaidShipAnimationMixin`（mixins.json 注册；仅客户端对乘船 `EntityMaid` 注入 `LivingEntity#updateWalkAnimation`，以 compartment 局部水平位移驱动原版 `WalkAnimationState`）；`ShipRiderStability.positionRider` 摆放女仆后记录局部样本；`MaidShipHandler` 新增 `LAST_ABOARD(shipId,gameTime)`、100 tick 宽限、32 格水平召回、绕过普通跟随过滤的 `overboard-recovery`，正常下船/换船/死亡清记忆。
- 构建：`gradle compileJava --offline` BUILD SUCCESSFUL；`jar` 产物 228,058 bytes，SHA256 `A52ECB86AC4BFFEA2C5DFC14C9A935238A7F899454CE263FAE123A5027563B90`。
- 部署：termbridge `quit` 正常退出；上一测试 live jar（223,153 bytes，SHA256 C50F7A65…）备份留档；覆盖 live 重启并 `open 12138`，19:48:39 `status screen=none level=minecraft:overworld … world=12138`，启动/进入世界无本项目 mixin/类加载异常。
- 验证边界：**仅编译与启动冒烟**。行走周期改由局部样本驱动、女仆动画在真实移动船上是否完全不抖不滑步、停步过渡、上下船清理、TLM 各模型（Bedrock/Jecko/YSM 女仆）表现、以及真实把女仆从移动船甩落/落水后的 overboard-recovery 日志与恢复效果，都还需 sensei 在有女仆上船的实机场景验收；本轮未改存档、未召唤测试实体。
