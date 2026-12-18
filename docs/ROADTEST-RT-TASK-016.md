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
