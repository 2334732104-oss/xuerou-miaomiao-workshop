# RT-TASK-016：原版 feed 喂主人真实饥饿恢复，附一次早期耗材未立即升饥饿值的待查观察（2026-12-19 06:03–06:05）

## 结论

TLM 原版 `touhou_little_maid:feed` 在当前完整环境能把熟牛排喂给生存主人：**食物0→8→20，Health最低10后逐级回升到20，女仆主手熟牛排由7→6→4**。真实消耗/喂食/回血路径成立。**但初始阶段总熟牛排8→7时，采样窗口内玩家Food仍为0并继续挨饿一段时间，之后才出现明显喂养；早期那1块去向/延迟原因未定位，列为待查观察，不把整条写完无瑕疵。**

## 环境与夹具

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…；06:03:41ready。平台stone81 x246..254/z304..312/y120；玩家survival在248.5,121,308.5（有意临时生存测试，结束恢复）。
- 临时owned无名默认女仆 `975b568a-dd7b-410b-aa8e-939365ff1b0e` at250,121,308 Health20/Silent/PersistenceRequired；vanilla item replace mainhand `minecraft:cooked_beef 8`标准组件。Agent homeMode=false、schedule=ALL；先不设feed任务。
- 饥饿夹具：先短时长hunger未降食物；随后survival下 `effect give @a[limit=1] minecraft:hunger 12 255 true`。Agent每约0.5s读到Food 14→8→1→0，Health在尾部开始20→19→18；约6秒墙钟后hunger effect消失。随后Agent set task=`touhou_little_maid:feed`。

## 初始阶段：早期一块消耗但未见食物值回升（待查）

- 第一轮24次Agent采样（约0.3s间隔，总墙钟因RPC长约十几秒）：t0已见 `maidTask=feed, nonCore=work, main cooked_beef count7`（初置8）。但玩家 `food=0` 持续全部24帧，Health由17逐级降到14（饥饿继续扣血）。此阶段没有结论“喂食成功”；只记录一块熟牛排从主手消失而食物值未在采样中上升。
- 可能涉及喂食触发/使用动画延迟、游戏内饥饿效果/同步、或首个物品被别路径消耗；未设置足够隔离对照定位，不断言是复制/吞物bug，也不掩盖。

## 后续明确成功阶段

间隔后第二轮12次采样（约0.5s间隔）及账本：

- t0：Health10.0、Food0、main cooked_beef7、task feed/work。
- t1：**Food0→8，main count7→6**，Health10。
- t2：**Food8→20，main count6→4**（连续两次8营养喂养到上限），Health11。
- t3..t7：Health13→15→17→19→20，Food保持20；女仆task始终feed/work，主手仍cooked_beef count4并离开玩家身边继续工作。
- Agent save后心跳账本：`MaidTask=touhou_little_maid:feed, HandItems=[["minecraft:cooked_beef",4],null], MaidInventory=[]`。最终熟牛排8→4共消耗4块；后段3块与0→8→20（ cooked beef每块营养8，前两块+16第三块封顶）吻合；早期1块未对应采样内升幅待查。
- 范围：只测一个主人、一种熟牛排、Hunger人工诱导短窗，未测低血/不同食物/坏效果拒绝/饮料饮用/多主人/性能。

## 安全恢复/清理

- 测试故意让玩家survival短时饥饿/挨饿，Health最低观测 **10.0**（未死亡）；喂食后自然回升20。随后立即gamemode creative、instant_health saturation恢复并确认Health20/Food20/creative/主手空，effects仅原water_breathing200环境基线。
- gamemode creative、杀临时女仆/墓碑、fill air81、tp回238.92,74,302.79；hotbar原始7件完整slot7/8空，无墓碑。Agent fulllevel三真实hina e34a/0cdf/c3b1均idle/guardfalse Health40/40/104。
- 停服移出测试UUID备份到notes artifacts，archive污染归档删；重新拉起clean。证据 `RT-TASK-016-samples.json`、`RT-TASK-016-followup.json`、`RT-TASK-016-observed.txt`、`RT-TASK-016-PASS-latest.log`。无代码改动；是否需修复/产品变更待后续对照复现。

## Round38 受控复现：早期单块消耗不在真实喂食时同步发生；饥饿任务在满血低饱食时不再喂

- 新临时女仆 `ee4bc426-e58e-4e8d-ac36-6d4f0e36b390`（Round37用的975…已清理），初置主手cooked_beef count8并确认Agent读8；暂保持idle。用`gamemode survival`、`effect hunger 6 255 true`诱导：hunger消除后连续3帧均 `hungerActive=false, Food=1, Health=20`（pre-feed稳定），此阶段只查玩家没查女仆数量。
- Agent设`task=touhou_little_maid:feed`后30帧约15秒：wall0.52即 `maidTask=feed, nonCore=work, mainCount=7, Food=1, Health=20`，hunger全程false；至wall15.02始终 count7、Food1、Health20，女仆在平台漫游，任务feed/work无变化。也就是**初置8→开启feed后首帧已7，且持续15秒未把Food从1提高**；单块消失的具体时刻未能确定（可能pre-feed阶段），但并非观察到的成功喂养，也不再测试满血低饱食时继续消耗。
- 随后将任务切回idle，24帧约12秒：main始终cooked_beef count7，Food1/Health20不变，说明该阶段idle没有继续消耗，也没有发生成功喂食。此前Round37只在Health降到10（约半血）后才看到7→6→4、Food0→8→20、Health回升；结合TLM `MaidFeedOwnerTask`源码中`dying = health/max <0.5`仅影响LOWEST优先级、一般LOW仍应可喂，实际行为与源码意图存在差异/或另有消耗路径，本轮不把它定成我方缺陷；归为上游TLM/集成待查行为。对真实玩家而言：**半血以下确能喂起来，但满血低饱食是否应自动喂食及那1块消失原因需后续隔离/向upstream报告**。
- 清理：立即creative+instant_health/saturation恢复，Agent确认Health20/Food20/creative/手空/effects仅water_breathing200原基线；杀ee4…/墓碑、clear81、tp回基地。hotbar原始7件完整slot7/8空；三真实hina idle/guardfalse Health40/104/40无墓碑。停服备份ee4…移到artifacts，archive污染归档删；重启clean。证据`RT-TASK-016B-*`及`RT-TASK-016B-followup-latest.log`。

## Round39 追因修正：消失的单块熟牛排很可能是TLM女仆自己的“工作餐”，不是feed主人丢失

- 进一步检查 decompiled TLM 发现 `MaidWorkMealTask`：在不睡眠、`maid.getTask().enableEating(maid)` 为真且 `FavorabilityManager.canAdd("work_meal")` 可加分时，会从主手/背包找 `DefaultMaidWorkMeal.isWorkMeal(stack)` 的食物并由女仆自己吃掉，`DefaultMaidWorkMeal.onMaidEat` 给女仆好感度加WORK_MEAL点数。该类存在于原版TLM，并非我们的 MaidTweaks/Maidguard 添加。
- 这正好解释Round37/38：测试给女仆主手放的是可食用熟牛排；当她处于可eating的WORK/idle任务时，会自行消耗1块作为工作餐/好感度奖励，因此 **mainCount 8→7 与主人Food无变化可以同时发生，并非喂主人耗材未生效，也不是物品被吞**。Round38 idle-watch/count7不再减少，符合TLM工作餐加分冷却/上限（未逐项读取其内部CD数值）。我们在Round38把该单块列为“去向待查”是诚实当时信息；Round39按TLM源码路径更新为**自治工作餐解释（high confidence，未直接读好感度数值）**，撤回把它暗示成feed主人异常的因果，仅保留满血低饱食下feed未继续的实际行为观察。
- 真正主人喂食证据仍是Round37后段：Health10(<半血)、Food0、main7时，→main6/Food8→main4/Food20，3块喂养到饱并回血。早期first beef是女仆自己工作餐的可能与后续source一致。后续验证feed主人时应在喂食前临时将食物放非主手/背包且了解TLM仍可找背包，或先让WORK_MEAL加分达上限，或改用一个不可自行食用的对照，避免把女仆工作餐算成主人消耗。

## Round40 直接隔离实证：idle女仆在主人创造满饱食时自行吃掉一块熟牛排

- 为验证Round39工作餐解释，创建新临时女仆 `85a3e1a9-a8e3-4d7f-a3fa-ff10fc8faf29`，Agent设 homeMode=false、schedule=ALL、task=idle。此时主人保持 **creative、Health20、Food20，从未施加hunger effect，也没有设置feed任务**。
- vanilla status log确认 `2026-12-19 06:15:00 cmd item replace … weapon.mainhand with minecraft:cooked_beef 8` 成功result1。随后未对女仆做其它物品操作；Agent读回 **`maidTask=touhou_little_maid:idle, mainHand=minecraft:cooked_beef, count7`**。
- 这直接证明熟牛排数量8→7是女仆自行消耗，与主人饥饿/主人喂食无关；结合源码`MaidWorkMealTask`+`DefaultMaidWorkMeal`，Round37/38首块消耗归因为原版TLM工作餐好感奖励机制（高置信，已由隔离时间线证实数量自耗；未读取好感度内部点数）。不是物品丢失或FeedOwner吞耗。
- 同时对Round38“满血Food1 feed/work15秒不继续喂”的定性降级：这些采样只记录了maidX和各自food/count，没有记录MaidFeedOwnerTask closeEnoughDist=2所需的完整三维距离；女仆当时在平台游走，可能未达到≤2格，因此**不能据此断言上游满血低饱食拒绝喂或存在bug**。它只说明未在那15秒窗口观察到继续喂，原因未定（接近条件/任务节律/工作餐混合均可能），不再列为疑似上游缺陷。Round37半血后真实3块喂到Food20仍为有效正向证据。
- 探针插曲：新夹具item replace第一次即时日志未落地/Agent回包短时滞后，复读后确认命令实际成功及count7；一次Agent state请求临时30s超时，重试state正常返回。没有把超时帧当女仆异常，最终状态/命令日志清楚。证据摘要 `RT-TASK-016C-autonomous-meal-observation.json`（重建摘要非原始自动JSON）、`RT-TASK-016C-autonomous-meal-latest.log`。
- 清理：玩家creative Health20 Food20 main空 hotbar原7件slot7/8空；gamemode creative、kill临时女仆/墓碑、clear81平台、tp回238.92,74,302.79。Agent full-level三真实hina idle/guardfalse Health40/104/40无墓碑。停服TLM备份无新增测试目录，archive污染归档删，重新拉起clean。该fixture没有施加任何真实饥饿/事故。
