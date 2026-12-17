# 女仆微调 (Maid Tweaks) 开发交接手册

> **Beta 提示**：本分支为测试版，不保证稳定运行。任何实机部署前必须备份存档；不要直接用于长期存档。

本文档是后续会话/维护者的固定入口。所有验证和试错都必须留下可交接记录，不能只写在聊天里。

## 0. 文档与记录规则（强制）

1. 每次改动、试错、实机验证后，必须在 `docs/VALIDATION_LOG.md` 追加一条记录，使用该文件顶部的模板。
2. 每次发布/同步前必须更新本手册中的「当前状态」「已知限制」和 `CHANGELOG.md` / `KNOWN_ISSUES.md`。
3. 仓库只允许包含代码、构建脚本、配置模板、说明文档；禁止提交：
   - 存档、世界数据、玩家 UUID/名称、密钥、token、私人路径
   - 第三方模组 jar、第三方贴图/模型/音频、客户端资源包
   - 本机绝对路径（文档中统一使用仓库相对路径或 `config/`、`saves/` 占位）
4. 本机部署与回滚备份放在本地 notes/backup 目录，不进入 Git；在交接记录的本地副本中登记路径即可。
5. 任何结论必须标注是「编译通过」「实机启动验证」还是「用户实机确认」，不要混写。

## 1. 当前状态（2026-12-16）

- 分支：`maidtweaks`（女仆主分支，含载具联动与通用女仆修复；2026-12-17 起女仆与飞机有关的改动都在此分支提交）；`maidtweaks-aircraft` 仅保留旧飞机实验快照，不再追加女仆/载具联动改动。
- 版本：`1.0.3-beta`，不保证稳定。
- 构建环境：Minecraft 1.21.1 + NeoForge 21.1.235 + Java 21；TLM 1.5.4。
- 最近一次仓库构建：`./gradlew build` 成功。
- 最近一次实机验证：世界正常进入；资源包锁 `12 packs`；键位保护 `258 golden bindings`；空闲女仆已观察到实际游荡位移；用户确认女仆不再随时被拽回主人身边。
- 待用户实机确认项：摇铃跨维度/未加载区块、跟随远距传送、游泳跟随、载具右键背包 GUI、航标灯实际点亮闪烁。
## 2. 固定成功流程（必须按顺序执行）

### 2.1 源码改动

1. 先读本手册和 `docs/VALIDATION_LOG.md` 最后 3 条记录。
2. 在完整源码仓库修改（Git 仓库的 `src/main/...`），不要在只有部分源码、依赖旧 `.class` 的工作副本上做正式构建。
3. 修改前记录备份名；只改必要文件，避免一次混入多个主题。
4. 修改后立即运行完整构建：

```bash
./gradlew build --no-daemon --console=plain
```

5. 构建失败必须当场修复；不允许把失败构建推到 GitHub。
6. 构建通过后在 `docs/VALIDATION_LOG.md` 先写「待实机验证」条目。

### 2.2 本机实机部署（需要同步 live jar 时）

> 部分重建工作副本可能缺少历史 `.class` 源码。该类工作副本**绝对不要执行 `gradle clean`**，只做 `compileJava`，再用 `jar uf` 把新编译类覆盖到 live jar。

固定步骤：

1. **先保存世界**：通过 termbridge 发送 `cmd save-all flush`，等待至少 5 秒。
2. 发送 `quit`，等待 Minecraft Java 进程完全退出。
3. 备份：live jar、当前源码、`config/maidtweaks-common.toml`、`config/maidtweaks/`、世界数据包目录。
4. 把 live jar 复制到 staging；用 `jar uf` 覆盖 `build/classes/java/main` 与 `maidtweaks.mixins.json`。
5. 复制 staging 到 `mods/` 下正式 live jar 文件名。
6. 启动游戏；等待 termbridge 输出 `termbridge loaded`。
7. 写入 `open <存档目录名>`，等待 `opening world`。
8. 进入世界后至少等待 60–90 秒，确保资源包/键位/客户端 Mixin 完成加载。

### 2.3 实机验证清单（每次至少检查）

- 日志中无 `Mixin apply ... failed`、`InvalidInjection`、`Mod loading has failed`、`ExceptionInInitializerError`。
- 日志出现 `resource pack lock active (12 packs)`，且 `options.txt` 中 `resourcePacks:` 仍包含原有包。
- 日志出现 `keybind guard active (258 golden bindings)`。
- termbridge `status` 显示 `screen=none level=minecraft:overworld world=<存档>`。
- 按改动主题做最小功能验证并记录实际结果（位置采样、日志、用户确认）。
- 若加载失败：优先查 Mixin 校验错误；恢复备份后再改，不要在崩溃状态上继续叠改动。

### 2.4 发布与同步 GitHub

1. 更新 `docs/VALIDATION_LOG.md`、`CHANGELOG.md`、`KNOWN_ISSUES.md`、本手册的当前状态。
2. 检查 `git diff`：不得含存档、UUID、私钥、token、绝对本机路径、第三方 jar/资源。
3. 提交并推送当前分支；本机推送需要按环境设置代理，并使用 GitHub 凭据助手。
4. 等待 GitHub Actions `Build` 通过；失败则修复后再推。

### 2.5 本地备份（不进入 Git）

每次验证/部署结束创建时间戳备份目录，至少包含：

- live jar
- 完整源码仓库的 `src/` 与 `docs/`
- `config/maidtweaks-common.toml` 与 `config/maidtweaks/`
- 世界数据包 `saves/<world>/datapacks/maidtweaks-aircraft-tuning/`（若改动）
- 本次 `DEV_HANDOVER` / `VALIDATION_LOG` 本地副本

本地备份路径只写进本地交接副本，不写进 GitHub 文档。

## 3. 当前固定行为与参数

### 3.1 跟随 / 游荡
- `followWalkDistance` 默认 **32 格（2 区块）**；超过即传送（即使主人静止、传送或骑乘载具）。
- 远距/出视野传送独立于主人是否移动；出视野阈值 = `renderDistanceChunks * 16`。
- 主人移动判定：服务端每 tick 记录玩家位置差（阈值 0.0004，约 0.02 格/tick）+ 10 tick 宽限；同时兼容载具位移、水中状态、旧的速度/行走动画判定。
- 主人静止且距离 ≤32（非游泳回岸）：清除残留的主人 `WALK_TARGET`/`PATH`/`LOOK_TARGET`，不强行拉回。
- 跟随收尾：主人从移动转为停止时，如果本次移动触发过跟随，女仆会向主人收尾拉回一次；到达 `followStopDistance`（2 格）后看向主人约 30 tick，并暂停游荡 30 tick，然后恢复安静游荡，直到下一次主人移动再触发。
- 跟随启动距离 4 格；停止距离 2 格；8 格切小跑（0.5）；14 格切跑步动画；步速 0.4。
- 空闲游荡：参考原版猫 `WaterAvoidingRandomStrollGoal`（基础 interval 120，`Goal.reducedTickDelay` 折半随机检查 → 期望约 60 tick / 3 秒，搜索 10×7）。女仆保持 0.4 步速，由 `MaidIdleRoamHandler` 每 50–70 tick 调度一次，跟随/家园两种模式都启用；家园目标限制在家园范围与 `radius-2` 内，带兜底取点与 20 tick 卡死目标清理。
- 主人/女仆都在水中：保持主人目标，不强制找岸；主人在岸、女仆在水中：启用「狗式上岸」。
- 狗式上岸：使用基本地面导航（`MaidPathNavigation`，`canFloat=false`）+ `PathType.WATER` 寻路惩罚 0；`MaidNavigationManagerMixin` 在狗模式期间抑制 TLM 两栖水导航并把 `wantToSwim` 保持 false；非家园直接以主人为目标（每 10 tick `navigation.moveTo(owner)`），家园用 `LandRandomPos(15,7)` 选岸上目标；离水并 `onGround` 后退出狗模式、恢复地面跟随/家园限制。

### 3.2 家园模式睡眠优先
- 家园模式 + 日程 REST + 睡眠启用：`MaidSleepHandler.isHomeRestSleepBypass` 生效。
- 期间 `SchedulePos` 不回中心、`MaidAwaitTask` 不擦除目标、随机游荡暂停；限制临时扩到 `max(64, 与床距离+8)`，直接步行到床，不传送。
- 到床 3 格内入睡；中断/起床恢复家园限制。

### 3.3 摇铃召唤
- 已加载女仆：搜索全部 `ServerLevel`；跨维度用 NBT 转移（`MaidSummonUtil.transfer`），绝不调用 TLM 的 `changeDimension`。
- 未加载区块：从 `MaidWorldData` 取同一 UUID **时间戳最新**的 `MaidInfo`；强制加载区块，最多等待 1200 tick（60 秒）。
- 传送前停止睡眠、下车；传送后清空 `WALK_TARGET`/`PATH`/`LOOK_TARGET`/`ATTACK_TARGET`/回床/游泳/疾跑标记，重置家园与日程到玩家位置。
- 摇铃后转为跟随状态；主人静止时自由游荡，主人移动时跟随，远距按 32 格传送。

### 3.4 载具右键女仆背包（单一规则）
- 直接右键**女仆乘客**（可在座位上转身对准副驾驶/前后座女仆）即打开她的背包 GUI。
- 不对载具本身做任何接管：飞机储物按 E，飞行中右键载具保持原模组行为，机外右键载具仍按原版交互。
- 不做空手/潜行/骑乘/满座等额外判断；如无必要勿增实体。

### 3.5 飞机座位与航标灯
- 座位/视角优先用世界数据包覆盖（`datapacks/maidtweaks-aircraft-tuning`），不改第三方模组 jar。
- Trimotor 驾驶舱顶部空间不足：**不再抬高驾驶位或视线**；双翼机净视线 +0.25 格（座位 +0.25，无负镜头偏移）。
- Civilian Aviation 的 `RenderType.eyes` 光锥/光斑继续停用；`AircraftLightBlockHandler` 用临时 `minecraft:light` 方块在原版光照引擎中发光。
- 航标灯照度：红/绿常亮 8、尾白常亮 6、白色频闪 15（48 tick 周期内双闪）、红色信标 12（32 tick 周期亮 8）、着陆灯 14 / 滑行灯 10（发动机开启且近地）。
- 仅灯光开关开启、发动机运转、玩家 128 格内时放置；关灯/飞机消失/服务器停止时清理。原版 light 方块只能发白光，颜色由灯罩模型体现。

### 3.6 客户端保护
- `ResourcePackLock`：每 40 tick 及 `Options.save` 前补齐材质包；材质包界面期间尊重用户编辑；基准 `config/maidtweaks/resourcepacks-golden.txt`。
- `MaidKeybindGuard`：基准 258 条；编辑界面可改；外部 options 键位图数量明显少于基准时拒绝覆盖基准。
## 4. 关键代码地图

### 4.1 女仆跟随 / 游荡 / 睡眠
- `MaidFollowHandler.java`：服务端跟随监督；位置差移动检测（`PlayerTickEvent.Post`）、远距/出视野传送、`isOwnerMoving`、`clearOwnerTarget`、`maintainFollowTarget`。
- `mixin/MaidFollowOwnerTaskMixin.java`：替换 TLM 跟随任务起点；步态、游泳分支、markFollowTriggered、主人静止时交给 `handleOwnerIdle` 做收尾/游荡切换。
- `mixin/MaidAwaitTaskMixin.java`：保留主人目标/回床目标/范围内游荡目标，避免 TLM 边界擦除。
- `mixin/MaidBrainStrollMixin.java`：替换 TLM RandomStroll 为 0.4/10×7 边界感知游荡；家园模式目标必须落在限制内。
- `MaidIdleRoamHandler.java`：独立空闲游荡调度器；参考猫的约 60 tick 节奏，跟随/家园模式都工作；清理 20 tick 卡死目标；家园兜底取点。
- `MaidSwimFollowHandler.java`：狗式上岸（dog landing）状态机；主人水中时跟主人，主人在岸时用狗式地面导航上岸，离水落地清状态。
- `mixin/MaidNavigationManagerMixin.java`：狗式上岸期间跳过 TLM `MaidNavigationManager.tick`，保持 basic ground nav 与 `wantToSwim=false`。
- `MaidSwimManagerMixin.java`：泳姿稳定；只在 `wantToSwim && wet && !onGround` 时显示游泳姿态。
- `MaidSleepHandler.java`：自动找床/回床/睡眠；`isHomeRestSleepBypass`、`resetForSummon`、临时扩大家园限制到床。
- `mixin/SchedulePosMixin.java`：回床/睡眠/游泳期间跳过 TLM SchedulePos 回中心。
- `mixin/EntityMaidRestrictionMixin.java` + `MaidHomeArea.java` + `CivilHomeCompat.java`：混合家园判定（32 格 + Civillis）。
- `MaidVehicleInteractHandler.java`：仅处理直接右键女仆乘客打开背包，不拦截载具本身。

### 4.2 摇铃
- `mixin/ServantBellMixin.java`：即时摇铃入口、全维度已加载女仆搜索、跨维度 gate。
- `ServantBellSummonQueue.java`：未加载区块队列；`MaidWorldData` 选最新时间戳；force chunk + 60 秒超时。
- `MaidSummonUtil.java`：NBT 跨维度 transfer、`summonMaid`、`arrive` 清空旧大脑/导航/回床状态。

### 4.3 飞机 / 渲染 / 客户端
- `AircraftLightBlockHandler.java`：原版 `minecraft:light` 航标灯；读取 Civilian Aviation 灯定义与 bbmodel 灯位；照度/闪烁/清理。
- `mixin/CivilianAviationLightMixin.java`：停用 TLM 异常光锥/光斑渲染。
- `mixin/EntitySeatAttachmentMixin.java`、`VehicleSeatRotationMixin.java`、`WarshipSeatRotationMixin.java`、`VehiclePassengerDismountMixin.java`、`AircraftWaterDismountMixin.java`、`BuzzardBoardFixMixin.java`、`CivilianAnyPlayerControlMixin.java`：载具座位/下机/视角/交互兼容。
- `MaidVehicleSyncHandler.java`：女仆载具状态与主人同步。
- `client/ResourcePackLock.java` + `mixin/OptionsResourcePackMixin.java`：材质包锁与保存前补齐。
- `client/MaidKeybindGuard.java` + `mixin/OptionsKeybindMixin.java`：键位保护与可编辑基准。
- `AltitudeOptimizerConfig.java`、`AltitudeServerOptimizer.java`、`client/AltitudeVoxyOptimizer.java`、`client/BackgroundWorkPauser.java`、`client/ShaderCompat.java`：高海拔 Voxy/服务端 LOD 优化。
- `CreativeTabFilterHandler.java`：隐藏指定创造栏条目。

### 4.4 配置与外部数据
- `config/maidtweaks-common.toml`：主配置；`followWalkDistance` 默认 32。
- `config/maidtweaks/resourcepacks-golden.txt`：材质包基准。
- `config/maidtweaks/keybinds-golden.txt`：键位基准。
- `config/maidtweaks/altitude-optimization.json`：高海拔优化参数。
- `saves/<world>/datapacks/maidtweaks-aircraft-tuning/`：飞机座位/视角数据包覆盖（不修改第三方 jar）。

## 5. 错误与经验目录（必须保留）

### 5.1 飞机座位与视角
- 现象：Trimotor 驾驶位抬高后脑袋穿模、顶到舱顶。
- 根因：Trimotor 驾驶舱顶部可用空间不足；抬高坐姿会直接穿模。
- 结论：**Trimotor 坐姿与视线保持原版**；双翼机净视线 +0.25 格（座位 +0.25、镜头偏移 0）。飞机参数优先走世界数据包，不改第三方 jar。
- 经验：任何抬高都要按 0.05 格验证；用户确认顶头后不要继续尝试视线偏移。

### 5.2 女仆边界 / 跟随 / 游泳
- 现象 1：空闲女仆走到人工边界就掉头。
  - 根因：跟随任务在主人静止时按固定距离拉回；随机游荡目标越界后被 `MaidAwaitTask` 擦除。
  - 修复：删除人工 idle 边界；`MaidAwaitTaskMixin` 保留目标；家园目标边界内选点；主人静止时清除旧主人目标。
- 现象 2：远距传送、游泳跟随全部失效，女仆站桩。
  - 根因：修边界时加了 `if (!ownerMoving) return;` 且主人静止直接取消 TLM 跟随任务。服务端玩家速度/行走动画在载具、传送、静止时不可靠，导致跟随完全停摆。
  - 修复：远距/出视野传送移到移动判定之前；新增 `PlayerTickEvent.Post` 位置差跟踪（0.0004 阈值 + 10 tick 宽限），兼容载具与水中；水中视为有效跟随；主人静止仅清除旧主人目标。
- 现象 3：主人静止时女仆仍然以主人为目标、被往回拉。
  - 根因：旧的 `WALK_TARGET`（EntityTracker owner）留在脑中，TLM 任务取消后没人覆盖。
  - 修复：`MaidFollowHandler.clearOwnerTarget` 清 `WALK_TARGET`/`PATH`/`LOOK_TARGET` 并停止导航。
- 现象 4：主人也在水里时女仆反而去岸上。
  - 根因：`MaidSwimFollowHandler` 无条件优先找岸。
  - 修复：主人水中时保持主人目标；主人在岸时才游泳回岸；家园模式仍只回岸。
- 现象 5：上岸时水边抽搐。
  - 根因：水中直接以主人为目标，TLM water/ground 导航在水边反复切换；跳上岸瞬间又被重新设主人目标；`wantToSwim` 残留使 `MaidMoveControl` 持续施加游泳速度；岸边点可能不在水边/过高。
  - 修复：水中且主人在岸时**先以相邻水岸方块为目标**（要求空气、实体地面、上方无方块、水平相邻有水，按距离+高度差选最近）；离水即 `setWantToSwim(false)`，只有 `onGround && !wet` 才清 `SWIM_TO_LAND`；到岸后若仍在 water navigation 则 `resetNavigation` 切回 basic，清 WALK_TARGET/PATH，再恢复地面跟随；主人也在水中则仍跟主人。

### 5.3 摇铃 / 传送
- 现象：摇铃传送后女仆头也不回走回原位。
  - 根因：`MaidSummonUtil.arrive` 没清 `WALK_TARGET`/`PATH`/回床状态/骑乘；旧家目标残留。
  - 修复：`MaidSleepHandler.resetForSummon` 清空大脑、回床、疾跑、游泳、fallback、床目标等；`arrive` 停止睡眠/下车/清零速度并重置家园到玩家。
- 现象：全图/跨维度摇铃不是 100% 生效。
  - 根因：TLM 1.5.4 重写了 `EntityMaid.changeDimension`，只做当前维度随机传送并返回 null；`MaidWorldData` 对同一 UUID 追加重复记录，队列取第一条可能得到过期坐标；坐载具/睡觉时直接 `teleportTo` 可能失败；600 tick 队列超时偏短。
  - 修复：跨维度用 `MaidSummonUtil.transfer` NBT 迁移；队列按时间戳取最新记录；超时 1200 tick；传送前 stopSleeping/stopRiding；旧实体移除后清理 `MaidWorldData` 残留。

### 5.4 空闲游荡
- 现象：空闲女仆站桩，不游荡。
  - 根因：TLM `MaidRunOne` 权重含 `DoNothing(30-60)` 与多种观察目标，RandomStroll 不保证触发；家园边界过滤可能 16 次全失败；陈旧 `WALK_TARGET` 让 `absent(WALK_TARGET)` 条件永远不满足。
  - 修复：新增 `MaidIdleRoamHandler`，参考原版猫 `WaterAvoidingRandomStrollGoal`（interval 120，`Goal.reducedTickDelay` 折半到约 60 tick / 3 秒，10×7），女仆用 0.4 步速、50-70 tick 调度；跟随/家园模式都运行；家园目标边界内 + 高度图兜底；idle 任务 20 tick 导航不动则清陈旧目标。

### 5.5 Mixin / 构建 / 资源包
- 现象：模组加载崩溃，材质包看起来又掉了。
  - 根因：`ServantBellMixin` 里放了 `public static` 辅助方法；Mixin 拒绝非 private 静态方法，加载阶段崩溃，`ResourcePackLock` 还没运行。
  - 修复：辅助方法移入普通类 `MaidSummonUtil`；Mixin 中只保留 private 注入方法与 private `@Shadow`。
  - 经验：先看日志 `Mixin apply ... failed`；任何加载崩溃导致的材质包丢失，先修崩溃再重启，资源包锁会恢复 12 个包。
- 构建风险：部分源码重建工作副本缺少历史类，依赖 `build/classes/java/main` 旧 `.class`。该工作副本**禁止 `gradle clean`**，只 `compileJava` 后 overlay 到 live jar；正式仓库用完整源码 `./gradlew build`。
- 键位保护：外部 options 键位数量明显少于 258 基准时拒绝覆盖基准，避免残缺 options 污染 golden。

### 5.6 航标灯
- 原版 `RenderType.eyes` 光锥在 Iris/Photon 下出现暗罩/白球，已停用。
- 新做法：读取 Civilian Aviation 灯定义 JSON 与 bbmodel 灯位，使用临时 `minecraft:light` 方块在原版光照引擎中发光；仅灯光开关开、发动机开、玩家 128 格内放置；关灯/实体消失/服务器停止清理。
- 注意：原版 light 方块不能染色；硬崩溃可能残留不可见光源，正常退服会清理；这是已知限制。
## 6. 验证记录模板与交接检查表

每次验证/试错在 `docs/VALIDATION_LOG.md` 追加一条，至少包含：

```markdown
### YYYY-MM-DD HH:mm - 标题
- 类型：试错 / 修复 / 实机验证 / 发布
- 现象：
- 根因：
- 改动文件：
- 构建验证：`./gradlew build` 成功/失败（附摘要）
- 实机验证：世界是否进入、日志关键行、功能观察、是否用户确认
- 回滚备份：本地备份目录名（不写绝对路径）
- 遗留问题 / 下一步：
```

下一次会话开始时（交接检查表）：

1. 读 `docs/DEV_HANDOVER.md` 与 `docs/VALIDATION_LOG.md` 最后 3 条。
2. 检查当前分支、`git status`、live jar 与配置状态；确认没有未保存的世界操作。
3. 确认资源包锁 12 packs、键位保护 258 golden bindings 是否正常。
4. 改动前先备份；退出/重启前必须 `cmd save-all flush` 并等待至少 5 秒。
5. 改动后先仓库完整构建，再实机部署，再记录验证，再提交 GitHub，再做本地备份。

## 7. 当前已知限制（2026-12-16）

- 测试版不保证稳定；TLM 升级到 1.6+ 后需重新验证所有 mixin 目标。
- 摇铃未加载区块依赖 TLM `MaidWorldData` 记录；若记录丢失无法定位未加载女仆；队列最多等 60 秒。
- 航标灯使用临时原版 light 方块；异常硬崩溃可能留下不可见光源；不修改第三方模组 jar。
- 原版 light 方块无颜色；红绿航标色只体现在飞机灯罩模型上。
- 空闲游荡调度针对 idle 任务和允许 look-and-random-walk 的任务；工作类任务自身目标优先。
- 跟随距离 32 格（2 区块）；主人静止时自由游荡，超过 32 或出视野才传送；主人停下后仅收尾拉回一次并看一眼。
- 资源包锁/键位保护只在客户端生效；基准文件位于 `config/maidtweaks/`。
- 载具右键女仆背包只作用于直接右键女仆乘客；右键载具本身保持原模组行为。

## 8. 关键参考

- 原版猫游荡参考：`WaterAvoidingRandomStrollGoal(cat, 0.8, 1.0000001E-5f)`；`RandomStrollGoal.DEFAULT_INTERVAL = 120`；`Goal.reducedTickDelay(120) = 60` → 期望约 60 tick（3 秒）一次尝试；搜索 10×7。
- TLM 1.5.4 关键行为：
  - `EntityMaid.hasRestriction()` 仅家园模式返回 true。
  - `EntityMaid.changeDimension` 被重写为当前维度随机传送并返回 null。
  - `MaidWorldData.addInfo` 追加不清旧记录。
  - `MaidNavigationManager` 在 water/ground navigation 间切换，`wantToSwim` 驱动 `MaidMoveControl` 游泳物理。
  - `MaidSwimManager.updatePose` 原始逻辑仅看 `wantToSwim && !onGround`。
- 后续如果更换 TLM/IA/Civilian Aviation 版本：先核对 mixin 目标和上述类行为，再改代码。

### 5.7 如无必要勿增实体（最终交付原则）

- 载具右键背包曾堆叠空手/潜行/骑乘/满座/载具目标查找等判定，规则互相嵌套，反而让核心需求（转身右键女仆乘客开背包）变得不可靠。
- 最终简化为单一规则：只处理直接右键女仆乘客；载具本身行为和储物逻辑完全不动。
- 结论：优先保证最终交付和可预测行为，不做算法炫技；新增判定前先确认是否真的必要，避免一个交互叠加多层功能。


### 5.8 Apple 式人机交互原则（设计约束）

- 复杂实现藏在简单甚至无感的操作后面：玩家只需做直觉动作（如转身右键女仆乘客），不需要记额外规则、组合键或状态条件。
- 界面上不暴露多余判定：空手/潜行/骑乘/满座/座位数等复杂度留在代码或完全不做。
- 一个入口只做一件事：飞机储物仍按 E，女仆背包只由直接右键女仆触发，互不抢占。
- 优先最终交付与可预测体验，不以算法炫技或规则堆叠作为实现目标。

### 3.2.1 夜间睡眠时间修复、犯困台词与游泳速度（2026-12-17）

- 时间模型：`MaidSleepHandler.isSleepEligible` 只负责 REST 时尝试睡觉；只有 `maid.isSleeping() || GOING_TO_BED`（`MaidSleepHandler.isSleepingOrGoingToBed`）才让跟随/游荡让路。REST 时间本身不再冻结行动。
- 跟随模式：家园范围外没有床时保持正常跟随；发现可达床，或回到家园范围（`MaidHomeArea.isNearHomeArea`：床 32 格 / Civillis 混合判定），就忽略跟随边界去回床（不传送）。找不到床、不可达或超时由 `giveUpWalkToBed` 释放让路，立即恢复跟随或家园内游荡。
- 家园模式：REST 时找床；无床或不可达时允许在 home 范围内游荡，不整夜站桩。
- 犯困台词：跟随模式夜间 REST 且当前无床时，用 actionbar 向主人不定期发送（首次 60–140 tick，之后 240–480 tick 随机）；8 条中英台词位于 `assets/maidtweaks/lang/*.json` 的 `maidtweaks.sleepy.0..7`。纯台词，不修改任何移动、目标或状态。
- 游泳上岸：水中且主人在岸上时，先用 `MaidSwimFollowHandler.canReachOwnerOnLand` 检查可达；可达就保持狗式上岸导航游泳，不因 unreachable/距离传送。只有确实不可达/出视野才传送；传送前调用 `cancelDogLanding` 清理狗模式标记。
- 游泳速度：在 TLM 游泳状态（`wantToSwim`，不含狗式上岸）下，女仆目标水平速度 = 玩家游泳速度 × 80%。玩家游泳速度由每 tick 实际水平位移 EMA 测得（基准 0.10 格/tick → 女仆目标 0.08 格/tick；上下限 0.04–0.5）；保留垂直速度，不破坏 TLM 浮力/水道；玩家静止或不在水里时回退基准速度。

### 5.9 夜晚站桩：把 REST 时间误当成正在睡觉

- 现象：白天女仆很活跃也会跟随，入夜后站在原地看着不动，不跟随也不回床。
- 根因：`MaidSleepHandler.isSleepTimeAtHome` 只看 REST 时间与距离，然后让 `MaidFollowHandler`、`MaidFollowOwnerTaskMixin`、`MaidIdleRoamHandler` 全部停止；但睡眠流程不能保证找到或到达床。跟随女仆还错误地按女仆离家距离而不是主人位置判断；无床时 `findNearbyBed` 返回 null 后没有释放行动。
- 日志证据：夜间 `/time set 18000` 后立即出现 `walks to bed`；`/time set 1000` 同一秒立刻恢复 `follow teleport`；00:36/02:11 曾有成功入睡日志；白天与夜间行为切换完全由 time gate 驱动。
- 修复：拆分尝试睡觉与实际让路（GOING_TO_BED/sleeping）；只有后者暂停跟随与游荡；回床失败或超时由现有 `giveUpWalkToBed` 释放；`findNearbyBed` 在家园附近以 home 为中心；`isHomeRestSleepBypass` 仅在真的去睡或睡着时生效。

### 5.10 水中可达却传送上岸

- 现象：女仆在水里、主人在岸上时直接传送上岸，而不是游泳靠岸。
- 根因：`MaidFollowOwnerTaskMixin.start` 先判定超过跟随距离就 `tryTeleport`，后判水中分支；`MaidFollowHandler.tickFollow` 在主人移动时把地面路径不可达一律 `teleport(reason=unreachable)`，抢走了狗式上岸导航。
- 修复：Mixin 中把水中分支移到距离传送之前；`MaidFollowHandler` 在 `waterToLand` 时先 `ensureDogLanding` 并检查 `canReachOwnerOnLand`，可达则继续游泳，不做 unreachable 传送；只有不可达、出视野或超过范围且不能游到主人才传送；`teleport` 前 `cancelDogLanding` 清理标志。

### 5.11 双方都在水中仍被判 unreachable 的补充（2026-12-17 09:17）

- 首版「水中不传送」只覆盖了女仆在水、主人在岸；如果主人也在水里，`waterToLand=false`，`MaidFollowHandler` 仍会走地面路径检查，`createPath(owner)` 对水中目标返回不可达，于是 6-14 格就触发 `reason=unreachable` 传送。
- 补充修复：引入 `maidWet`/`ownerWet`；只要 `maidWet`，跟随任务不做远距传送，跟随管理器不做 unreachable 地面路径传送，改为 TLM 水路导航或狗式上岸；`isSwimFollowActive` 也覆盖双方在水中；`tryTeleport` 对双方在水且 `canReachOwnerWhileSwimming` 为真时返回 false。`MaidFollowOwnerTaskMixin` 的远距传送只在 `!maidWet` 时执行。

### 3.2.2 水中猫式游荡、泳装皮肤与单格水规则（2026-12-17）

- 锚点与游荡：跟随模式空闲游荡的锚点始终是主人；陆上游荡目标限制在主人 32 格锚点内；女仆超出或接近边界时生成指向锚点内的自然返回点，不因游荡直接传送拉回。
- 统一 32 格：主人游荡边界、水沟宽度、远距传送统一为 `followWalkDistance=32`。跟随中或女仆在水中时距离超过 32 一律传送（泳装与非泳装相同）；陆地上主人静止时的游荡不传送，走或游回锚点。
- 泳装判定：`MaidSwimFollowHandler.isSwimsuitMaid` 综合 `YsmModelId`、`YsmModelTexture`、`YsmModelName`、`model_id`、自定义名与 Tags；先查显式 `SWIMSUIT_MODEL_IDS`，再用宽泛词库（泳装、泳裝、泳衣、水着、水泳、競泳水着、スクール水着、ビキニ、比基尼、死库水、海滩、夏日、swim、swimsuit、swimwear、bikini、beachwear、poolside、beach、summer、vacation、resort、tropical、hawaii、aloha 等）。
- 现有泳装模型（已显式适配）：`BA_空崎日奈：泳装.ysm`、`BA_圣园未花：泳装.ysm`、`BA_桐藤渚：泳装.ysm`、`BA_百合园圣娅：泳装.ysm`；其余已装模型（常服、睡衣、礼服、魔法、机械教、女仆等）不命中。
- 未来模型流程：以后下载或安装模型时，先检查 `.ysm` 文件名、内部 `<name>` 信息与详情页；若为泳装，将精确 YSM 模型 ID 加入 `SWIMSUIT_MODEL_IDS`，必要时补充词库，并在 VALIDATION_LOG 记录模型文件名与判定依据。
- 水中行为：
  - 主人在岸上且静止、女仆在水中且距离不超过 32：泳装皮肤且所在水域恰好一格深，留在水里漂浮或小范围游泳（一格水算作陆地游荡范围）；泳装但水深两格及以上，不原地漂浮，按狗式上岸游回；非泳装立即跟随主人游上岸。
  - 主人移动、离开岸边或超出 32 格：触发跟随，狗式上岸游泳；水中不做 unreachable 地面路径传送；只有超过 32 格才传送。
  - 过河与水沟：跟随模式且距主人不超过 32 时，允许跳入水中游泳穿越（`MaidNodeEvaluatorMixin` 在跟随模式 32 格内不把 WATER 降级为 DAMAGE_OTHER）；水沟 32 格及以上或不可达则传送。
- 水中待机目标：泳装女仆 `pickWaterIdleTarget` 只在主人 32 格内寻找上方空气、下方非水且有实体支撑的单格水水面，不会选择两格及以上的深水。

### 5.12 水上游荡与泳装判定（2026-12-17 09:36）

- 需求：女仆水中也遵循猫式游荡；锚点始终是主人但游荡不粗暴拉回；统一 32 格；超过 32 两种皮肤都传送；现有泳装模型全部适配；泳装可在一格深水里漂浮，一格水算陆地游荡范围，两格以上不行；每次调整都要留下交接文档。
- 实现：新增 `SWIMSUIT_MODEL_IDS` 与宽泛词库、`isSwimsuitMaid`、`shouldWaterIdle`、`isInOneBlockDeepWater`、`pickWaterIdleTarget`；游荡锚定主人 32 格并自然返回；`MaidFollowHandler`、`MaidFollowOwnerTaskMixin`、`MaidIdleRoamHandler`、`MaidNodeEvaluatorMixin` 对应调整；一格的浅水才允许泳装水面待机。

### 5.13 「还是不会游上岸」复查：只检查了女仆湿、漏了主人湿（2026-12-17 09:50）

- 复查确认：09:32 启动的 live jar 确实包含 73af093 的 class（`MaidSwimFollowHandler` 等与构建一致），不是没部署。
- 日志证据：09:42:06、09:42:31、09:42:57 出现 6-28 格 `follow teleport ... reason=unreachable`；`reason=unreachable` 只来自 `MaidFollowHandler.tickFollow` 末尾的地面 `createPath(owner)` 检查。该检查此前只跳过 `maidWet`，未跳过 `ownerWet`：当女仆在岸上、主人在水里时仍把主人水中位置当不可达目标，触发传送，抢走游泳过河/上岸。
- 修复：在 `maintainFollowTarget` 后若 `maidWet || ownerWet` 直接返回，完全跳过地面 unreachable 判定；水中跟随由 TLM 水路或狗式上岸处理；>32 的 distance 传送保持统一规则。
- 同时：`applyMaidSwimSpeed` 现在也覆盖狗式上岸状态（此前只在 TLM `wantToSwim` 时生效，狗式上岸速度只有约 0.028 格/tick，慢得像不动）；狗式上岸启动/完成与传送日志补充 `maidWet`、`ownerWet`、`dog` 状态，便于后续核对。

### 5.14 改用原版猫狗算法：为何之前狗式上岸不生效（2026-12-17 10:00）

- 原版猫/狗：`FollowOwnerGoal` 使用普通 `GroundPathNavigation`（`WalkNodeEvaluator.canFloat=false`），临时把 `PathType.WATER` 惩罚设为 0，每 10 tick `navigation.moveTo(owner, speed)`；`GroundPathNavigation.canUpdatePath()` 在 `isInLiquid()` 时为 true；`MoveControl` 触发 jump，`LivingEntity` 水中跳跃调用 `Mob.jumpInLiquidInternal`，因 `navigation.canFloat()==false` 直接加 +0.3 Y，从而跳上岸。
- 之前失败根因：TLM 的 `MaidPathNavigation.createPathFinder` 明确调用 `nodeEvaluator.setCanFloat(true)`；我们虽设置 dog 模式与 water malus 0，但仍在用 `MaidPathNavigation` 和 TLM `MaidMoveControl`，`canFloat()` 为 true，`jumpInLiquidInternal` 不会给 +0.3，`WalkNodeEvaluator` 也按浮水节点而非狗的地面水路处理；同时 80% 速度控制器覆盖了狗模式水平 delta，导致水里乱飘不上岸。
- 本次实现：新增 `MobAccessor` mixin（访问 `Mob.navigation`、`Mob.moveControl`）；dog landing 开始时运行期换上原版 `GroundPathNavigation`（canFloat=false）与原版 `MoveControl`，设置 WATER malus 0，按 `FollowOwnerGoal` 方式 `navigation.moveTo(owner, speed)` 并每 10 tick 重算；结束或取消时恢复 TLM `MaidPathNavigation` 与 `MaidMoveControl`。80% 泳速控制器只作用于 TLM `wantToSwim`，不再覆盖原版狗式移动。

### 5.15 回滚手工岸点方案 + 新规则 + 跟随防拉回（2026-12-17 10:20）

- 用户决定：放弃原版狗导航/`MoveControl` 换装，回滚到旧的手工岸点方案，再叠加后来新规则。
- 已移除：`MobAccessor.java`、`MaidNavigationManagerMixin.java` 及其 `maidtweaks.mixins.json` 注册；不再在运行期替换 `Mob.navigation` / `Mob.moveControl`；不再有 dog landing 状态。
- `MaidSwimFollowHandler` 恢复旧岸点逻辑并增强：
  - 女仆在水中且主人岸上/家园模式：设置 `maidtweaks_swim_to_land`，`ensureSwimTarget()` 找岸上空气方块，`BehaviorUtils.setWalkAndLookTargetMemories(maid, 岸点, speed, 1)`；TLM 水路由岸点作为终点，到岸后地面移动跳出水面。
  - 岸点搜索半径 32（统一范围），评分改为优先靠近主人（`ownerDist + maidDist*0.15 + |dy|*6`），保证朝主人方向游到对岸而不是随机上近岸。
  - 岸点缓存 60 tick；主人移动超过 4 格或岸点失效时重找。
  - 女仆离水后 `wantToSwim=false`，只有 `onGround` 才 `handleReachedLand`（清标记/导航恢复/清目标/家园限制恢复/主人目标）。
  - 保留新规则：主人也在水中时以主人为水中目标；泳装 4 套识别；仅恰好一格深的水可漂浮（两格以上不上浮一直游上岸）；非泳装必须上岸；游荡锚点主人 32 格；80% 玩家泳速只作用于 TLM `wantToSwim`；统一 32 格传送；>32 或出视野/水中超距传送。
  - 泳装一格水漂浮：只有未处于岸点游泳状态时才进入；一旦开始游上岸不会中途切回漂浮（防岸边反复切换）。
- 跟随防反复拉回：
  - 新增 `MaidFollowHandler.isOwnerLeaving(owner)`：主人必须真正离开空闲锚点至少 `followStartDistance`（默认 4 格）才触发跟随；主人在 10 tick 移动宽限内轻微挪一步不触发跟随/召回；主人在水中仍直接视为跟随。
  - `onPlayerTick` 记录 `OWNER_IDLE_ANCHOR`；主人停下超过宽限后锚点重置为当前位置。
  - `MaidFollowOwnerTaskMixin`、`MaidIdleRoamHandler.isFollowActive`、`shouldWaterIdle` 均改用 `isOwnerLeaving`，避免主人一微小移动就立即把女仆从游荡/水漂中拉回。
- 主人为中心的强弱加载范围配合：
  - **强加载范围** `strongLoadRadiusBlocks(owner) = 服务端 simulationDistance × 16`（主人为中心的模拟距离；此范围内实体在 tick，女仆可正常走/游）。路径 `unreachable` 检查只有在女仆超出强加载范围时才允许传送；范围内即使短暂寻路失败也不拉回，让正常重寻路追上。
  - **弱加载范围** `weakLoadRadiusBlocks(owner) = 视距 renderDistanceChunks × 16`（主人为中心的已加载外圈）。超出弱加载范围才做 out-of-sight 硬传送。
  - 两者与跟随滞回配合：主人小幅移动留在强加载范围内 → 不触发跟随/不传送；主人真正离开 4 格锚点 → 正常跟随；超出强加载范围且路径不可达 → 单次传送回主人（回到强区后不会反复触发）；超出弱加载范围 → 硬传送。避免「稍微一动就反复拉回」。

### 5.16 空手右键女仆打不开物品栏修复（2026-12-17 10:32）

- 现象：空手对准女仆右键仍打不开女仆物品栏；之前 `MaidVehicleInteractHandler` 只监听 `EntityInteract` 且要求 `maid.isPassenger()`，覆盖不足。
- 修复（服务端 `MaidVehicleInteractHandler`）：
  - 同时监听 `PlayerInteractEvent.EntityInteract` 与 `EntityInteractSpecific`（客户端右键实体先发带位置包，再发普通交互包）。
  - 不再要求女仆是乘客：任何存活、未睡眠、属于该玩家的女仆，主手空时右键均可打开。
  - `@SubscribeEvent(priority = EventPriority.HIGHEST)` 先于其他监听器打开并取消事件；1 tick 去重避免两个包重复打开。
- 修复（客户端新增 `client/MaidInteractClientHandler`）：
  - 监听 `InputEvent.MouseButton.Pre` 原始右键按下；当屏幕为空、主手空、准星指向自有清醒女仆时，主动发送 `ServerboundInteractPacket` 并消费鼠标事件。
  - 原因：玩家驾驶部分载具时 `LocalPlayer.isHandsBusy()` 为 true，`Minecraft.startUseItem()` 直接 return，原版右键交互包根本不会发出；仅靠服务端事件永远收不到。客户端射线先用 `mc.hitResult`，否则用 `ProjectileUtil` 只对女仆做实体射线（忽略载具遮挡，贴墙截断）。
- 备份：所有改动前已备份 live jar 与源码到 `H:\BA-Local\notes\maid-interact-prechange-backup-20261217_102559`，部署后另有完整备份。

### 5.17 稳定确认与加载范围数值（2026-12-17 10:37）

- 用户确认跟随与游泳暂时正常，已做稳定归档：`H:\BA-Local\notes\maidtweaks-stable-follow-swim-archive-20261217_103530`（live jar 194916，SHA256 8F8CBA2F...303E41；含源码/配置/文档/MANIFEST），另维护 `H:\BA-Local\notes\ROLLBACK-INDEX.md`。
- 当前范围（格）：
  - `strongLoadRadiusBlocks = 服务端 simulationDistance × 16`：当前 `simulationDistance:5` → **80 格**；高空 altitude optimizer 120~183 渐降到 4 chunks（64 格）、183~663 继续降到 1 chunk（16 格）。
  - `weakLoadRadiusBlocks = renderDistanceChunks(owner) × 16`：优先 `ServerPlayer.requestedViewDistance()`，当前 `renderDistance:12` → **192 格**；不会随 altitude optimizer 的服务端 viewDistance 同步降低。
  - `followWalkDistance` 配置 = **32 格**：陆上游荡锚点/水中漂浮判定/跟随和水中超距传送边界；这是实际最近的活动范围。
  - 强/弱加载范围当前仅用于传送判定，不是本模组强制加载区块；原版 `entityDistanceScaling:0.5` 影响实体追踪/渲染，不等于 tick 模拟距离。

### 5.18 成功运行归档、微信输入法修正与飞机门调研（2026-12-17 11:05）

- 用户确认女仆跟随与游泳正常；成功运行代码归档 `H:\BA-Local\notes\maidtweaks-successful-code-archive-20261217_110409`（live jar 194916，SHA256 8F8CBA2F...303E41）。
- 输入法：实际使用微信输入法 WeType 1.4.3.9；已关闭 设置-输入 中的 [符号自动转换]（数字间部分符号处理为英文标点，例如 12：00 替换为 12:00）。误改的 Microsoft Pinyin 值已移除。截图存归档 `wetype-before.png` / `wetype-after.png`。
- 飞机门调研：详见 `docs/AIRCRAFT_DOORS_RESEARCH.md`。官方 Immersive Aircraft 1.7.0 无门，右键直接 startRiding；Man of Many Planes/Immersive Machinery 无飞机门；ia_steampunked Buzzard 与 Civilian Aviation 各自实现门盒/开关；未改任何飞机代码。
- 女仆范围：用户明确全部为格数、无区块；当前模组代码未因加载范围改动，待确认 8/16/32 或 12/24/32 格的三档含义后实施。

### 5.19 女仆范围定为 12/24/32 格；撤销自研飞机门交互（2026-12-17 11:22）

- 女仆加载/活动范围全部改为格数，固定三档，与游戏环境 simulationDistance/renderDistance/altitude optimizer 完全解耦：
  - 强加载/强活动半径 = 12 格：完整女仆逻辑；路径临时不可达不传送，主人小幅移动不拉回。
  - 弱加载/弱活动半径 = 24 格：跟随或游泳中，超过 24 格且主人正在离开或女仆在水中 -> 硬传送回主人（reason=weak-load）；12-24 格之间仍正常跟随/自然返回。
  - 外圈锚点 = 32 格（followWalkDistance=32）：主人陆地静止时的猫式游荡/水漂锚点上限；此状态不因 24-32 格粗暴传送，自然返回；超过 32 的移动/水中仍触发 weak-load 回传。
- 修改 MaidFollowHandler：新增 STRONG_LOAD_RADIUS_BLOCKS=12、WEAK_LOAD_RADIUS_BLOCKS=24、OUTER_ROAM_RADIUS_BLOCKS=32；strongLoadRadiusBlocks/weakLoadRadiusBlocks 返回固定格数不再读环境；新增 recallRadiusBlocks=min(followWalkDistance,24)；tickFollow 与 tryTeleport、MaidFollowOwnerTaskMixin 使用 weak-load 回传半径。
- 飞机门：按用户要求不再使用 maidtweaks 自研门交互。已删除 AircraftDoorBoardHandler.java 与所有编译残留，恢复 Civilian Aviation 原版右键行为：准星命中当前活动门 AABB（3格）即发送 DoorMessage 开关门；未命中门盒则走 super.interact 上机。带门/无门飞机均保持原版；不修改任何飞机 jar。
- 部署：live jar 195003 字节，已确认 jar 内无 AircraftDoorBoardHandler；MaidFollowHandler 与构建一致；世界 12138 已加载，无 Mixin/FML 错误。

### 5.20 测试版收尾：所有成功改动汇总与发布说明（2026-12-17）

- 版本保持测试版后缀：gradle.properties `mod_version=1.0.3-beta`，构建产物 `maidtweaks-1.0.3-beta.jar`。
- 成功改动汇总：
  - 夜间睡眠：按 REST 时段找床；无床跟随显示犯困台词（仅 actionbar）。
  - 游泳：手工岸点方案 + 朝主人方向岸点 + 泳装 4 套识别 + 1 格深水漂浮 + 80% 玩家泳速 + 岸游启动后不切回漂浮；踩水/湿身不触发 unreachable 地面传送。
  - 跟随：主人空闲锚点 4 格滞回；女仆相对主人固定 12/24/32 格（强活动/弱活动/游荡锚点）；猫式游荡、停下召回一次、自然返回；不读游戏环境。
  - 右键女仆背包：服务端 EntityInteract + EntityInteractSpecific HIGHEST，1 tick 去重；客户端原始右键兜底覆盖 handsBusy；不远程开后舱。
  - 飞机门：不自研；Civilian Aviation / IA Steampunked 带门飞机原版右键门盒，无门飞机保持原版；调研文档 docs/AIRCRAFT_DOORS_RESEARCH.md。
- 发布前确认：仓库源码与本地 live 构建一致、无自研飞机门类、文档与 CHANGELOG/RELEASE_NOTES/KNOWN_ISSUES 已同步；构建产物 beta 后缀；GitHub Actions 构建通过。


### 5.21 飞机上右键女仆开背包修复与分支规则（2026-12-17）

- 用户反馈：坐在飞机上时，空手右键旁边的女仆仍无法打开背包。
- 根因处理：原实现只依赖客户端原始右键转发的原版交互包 + 服务端 EntityInteract 事件；在驾驶舱分离相机、女仆模型/碰撞箱偏移或载具输入抑制时，射线/事件可能丢失。本次改为本模组自己的客户端到服务端 payload，不再依赖原版实体交互链路。
- 客户端 MaidInteractClientHandler：HIGHEST 优先级；先用 mc.hitResult，再用驾驶舱相机位置与 getLookVector 做实体射线；乘客状态下若仍未命中，则在同一载具/手长范围内按视线夹角择优选择自有清醒女仆；发送 MaidOpenRequestPayload。
- 服务端 MaidInteractNetwork：MOD 总线 @EventBusSubscriber 注册 playToServer；MaidVehicleInteractHandler.openMaid 统一校验：主手空、非观察者、存活、未睡眠、主人 UUID 一致、原版手长范围（canInteractWithEntity +1 格），1 tick 去重后调用 maid.openMaidGui(player)。保留原 EntityInteract/EntityInteractSpecific 入口并记录诊断日志。
- 分支规则：女仆与飞机有关的功能/修复一律提交到女仆分支 `maidtweaks`，不再提交到 `maidtweaks-aircraft`。旧飞机分支历史保留，不再追加此类改动。

- 用户实机确认（2026-12-17）：飞机上空手右键旁边女仆成功打开背包 GUI，可在空中管理女仆武器配置；本次修复验收通过，无需再改代码。

### 5.22 地面女仆睡眠互动与家园跟随找床（2026-12-17）

- 问题：游荡女仆自然到夜里不主动睡，要手动刷新时间；跟随女仆在家园范围内不找床；附近有床时仍被跟随状态拉走；同班次女仆不互相影响。
- 灵活睡眠窗口：DAY 班从 dayTime 13000（黄昏）到 24000 即可睡，不再只等 TLM REST 16000；NIGHT 班 0-8000；ALL 班只有同伴睡眠触发。
- 巡检：ServerTick 周期由 100 tick 改为 40 tick，BOUNDARIES 增加 13000；自然时间越过黄昏即触发 applySchedule，不再需要手动刷新时间。
- 同伴同步：hasSameShiftSleepingPeer 检测同 MaidSchedule、32 格内 sleeping/GOING_TO_BED 的女仆；isSleepEligible 允许同伴触发；PEER_SLEEP_GRACE 60 秒防止无限互带；reset/summon/guard wake 清理。
- 保持弹性睡眠：新增 MaidClearSleepTaskMixin，MaidSleepHandler.shouldStayAsleep 为真时取消 TLM MaidClearSleepTask 的叫醒，兼容 IDLE 脑活动的黄昏小睡。
- 家园范围跟随找床：findNearbyBed 对 homeMode 或 MaidHomeArea.isNearHomeArea 的跟随女仆使用家园中心并优先自己的床；移除 following 时主人到床 48 格限制；跟随模式路径检测后恢复原 restriction，home 模式保持原逻辑。
- 跟随让路：MaidBrainStrollMixin 在 GOING_TO_BED/sleeping 时禁止随机游荡；现有 follow mixin 继续暂停跟随。
- 实机验证：world 12138 自然补间从 12960 越过 13000 后，女仆 e34a... 与 0cdf... 自动 walks to bed -> goes to sleep；无需手动时间跳到深夜。

### 5.23 跟随与找床冲突修复（2026-12-17 17:04）

- 日志检查：Hina（c3b1a7a2，MaidIsHome=0，跟随模式）在黄昏 13000 前后仍在外跟随/游荡，只有犯困台词；其 MaidSchedulePos 是自己旧的 [84,86,454]（Configured=0），不在当前家园范围判断内。
- 根因：跟随女仆只按自己旧家园判断 homeArea，找不到/不优先附近床；即使锁定床，跟随目标/寻路状态可能覆盖；路径检测不可达时直接返回 null 导致一直在外跟随。
- 修复：isInHomeAreaForSleep/findHomeCenterForSleep 识别相邻家园模式女仆的 32 格/文礼家园范围；findNearbyBed 对跟随模式使用可用床兜底并恢复原 restriction；putToSleep 设置 GOING_TO_BED 后调用 MaidFollowHandler.clearFollowIntent，清 WALK_TARGET/PATH/LOOK_TARGET、停导航，再写床目标；保留每轮无有效床目标时重设的恢复逻辑。
- 同伴唤醒修复：isPeerRestingInValidWindow 仅把处于有效窗口/宽限内的睡眠或回床同伴计入，防止时间跳回白天时因处理顺序短暂误睡。
- 跟随女仆睡到可用床时 assignOwnBed 会更新其睡眠点（跟随模式也适用），下次不再依赖旧家园。
- 实机验证：time set 6000（无午间误睡）-> time set 12960，自然越过 13000 后 e34a/ c3b1/ 0cdf 全部自动 walks to bed；Hina c3b1 walks 228,79,308 at 17:04:16.925 -> goes to sleep at 17:04:26.038；无摇铃、无手动刷新；其余 圣娅 307、柚鸟夏 309 均睡。

### 5.24 高空飞行地平线地形覆盖（2026-12-17 17:36）

- 现状检查：玩家 17:23 在高空 ~[4494.9,378.6,807.7] 飞行时，Hina（c3b1a7a2，跟随模式 MaidIsHome=0，DAY）在 [4417.96,378.56,815.90] 同高度伴随移动，日志无女仆/载具错误；仅有 immersive_gateways 结构缺失的无关区块警告。
- 根因：原 altitude optimizer 在云层上把 Voxy sectionRenderDistance 压到 3->1、server view 7->2、simulation 3->1，并在云层上暂停 BackgroundWorkPauser/Voxy 摄取，导致高空远景无法延展。
- 代码：AltitudeOptimizerConfig 新增 preserveFlightChunkLoading=true、flightVoxySectionRenderDistance=10，pauseBackgroundWorkAtCloudBase 默认 false；AltitudeServerOptimizer 在 preserve 模式下飞行保留 originalView（实测 12），simulation 仍可降；AltitudeVoxyOptimizer 在高空把 targetSection=max(base,10)，subdivision 继续粗化到最高 256，不暂停后台摄取。
- 配置：voxy-client.toml 与 voxy-config.json 的 sectionRenderDistance 由 5 调整为 8（8x32=256 区块/4096 格），备份在 pre-voxy-horizon256-backup-20261217_173154；altitude-optimization.json 同步 preserveFlightChunkLoading=true、flightVoxySectionRenderDistance=10、pauseBackgroundWorkAtCloudBase=false。
- 实测日志：启动 VSS Voxy horizon configuredSections=8.0 effectiveBlocks=4096；VoxySeedGen reach 256 ch；Y=420 时 altitude optimizer: Voxy distance=10, subdivision=183.1（最高粗化 256），server view=12, simulation=3；Voxy telemetry topNodes 634、render sections 持续出现。
- 备注：VSS prediction 保持关闭，未开服务器远区块生成；保持低依赖与性能。若需更远可调 flightVoxySectionRenderDistance。

### 5.25 飞行持续覆盖：启用 VoxySeedGen continuous（2026-12-17 18:09）

- 现象：高空飞行时 Voxy telemetry topNodes 长期固定 634、chunkBounds 跳 0、renderListSections 掉到个位数，地形覆盖跟不上飞行速度。
- 根因：VoxySeedGen 配置 continuous=false，SeedFill 只在启动/手动 /voxyseedgen fill 时跑一次，不会跟随玩家；fillRadius 原为 50000 也不合理。
- 修改：voxyseedgen.json -> continuous=true、fillRadius=256、threads=6、trees=false、foliage=false、waterFeatures=true、structures=false、realChunks=false、renderDistance=0；Voxy sectionRenderDistance 与 altitude flightVoxySectionRenderDistance 统一为 8 sections=256 区块（4096 格），与 fillRadius 对齐；subdivision 仍可粗化到 256。
- 实测：VoxySeedGen 日志出现 Voxy SeedGen is keeping up with you / fill started radius 256 kept up around you … 6 threads / done 212,928 chunks in 36.4s（首次铺满）；之后模拟 20 格/秒位移 300 格，Voxy telemetry renderListSections 稳定 200-226、draws 428-475、chunkBounds 保持 168-643，不再掉到个位数/0，topNodes 394。
- 注意：首次进入世界会一次性铺 256 区块粗 LOD，实测 14fps 平均/1 最低约 36s；进度保存，后续续接。已提供回滚备份。

- 用户实机确认（2026-12-17）：VoxySeedGen continuous 持续跟随与已加载区块/远景补齐生效，飞行和传送后地平线地形持续覆盖，验收通过。


### 5.26 船载具适配：aleki's Nifty Ships（实验分支 maidtweaks-ships，2026-12-17）

- 基线：从 maidtweaks 7e3dcb2 切出独立分支 maidtweaks-ships，不向 maidtweaks 或旧 maidtweaks-aircraft 追加。
- 船模：视频 BV1rf421v7Be 为 aleki's Nifty Ships；Modrinth 正式版仅 MC 1.20.1；作者 GitLab 的 dev/1.21 分支为 2.0.0 / MC 1.21.1 / NeoForge 21.1.197+，本地构建成功（22,605,536 字节），仅本地安装为可选运行依赖，不进入仓库/归档代码快照。
- 新增 AlekiShipsCompat：反射仅访问 AbstractVehicle.collectCompartments/getPilotCompartment 与 EmptyCompartmentEntity.canAddNonPlayers/getDismountLocationForPassenger，缺船模自动返回不可用。
- 新增 MaidShipHandler（ServerTickEvent，每 5 tick）：主人 root 为 AbstractVehicle 时，对跟随、isRideable、非家园、非睡眠/去睡、非战斗/守卫、非乘客的女仆选最近空闲非驾驶 EmptyCompartment；距离 <=7 格直接 startRiding(seat,true)，7-16 格设置走向 seat 的 walk target；女仆在某船上但主人不在同一艘船超过 20 tick 时调用舱位 dismount 并清理导航/路径。
- 新增 AlekiShipSeatPositionMixin（@Pseudo targets EmptyCompartmentEntity.positionRider RETURN）：仅 EntityMaid 用 (ridingPos.y - compartment.getY()) + maidAttachment.y 重算局部 Y 后 setPos；修复开发版把世界 Y 叠加两次导致 Y=132（甲板 66）。
- 交互复用：MaidInteractClientHandler seated-fallback 以 getRootVehicle() 判断同船；MaidVehicleInteractHandler 服务端校验空手/所有者/清醒/距离；船模原版驾驶舱与相机未改。
- 实机验证（live，alekiships dev 2.0.0 + maidtweaks-ships 构建）：世界 12138 正常加载；rowboat 召唤后 5 个 EmptyCompartment；玩家 ride 到前舱后 0.7s 日志 ship board maid=c3b1a7a2 seat=18 ship=7 dist=6.4；Hina Pos=[295.735,65.98,315.54]；玩家下车后日志 ship dismount target=(294.26,66.625,315.52)；重新上车后再次 board；测试用 Oak Rowboat 已清理，无 vehicle_part 残留，Hina 已回地面。
