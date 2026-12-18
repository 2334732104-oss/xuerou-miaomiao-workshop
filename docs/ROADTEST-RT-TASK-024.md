# RT-TASK-024：原版 honey 工种真实玻璃瓶→蜂蜜瓶转换，蜂巢honey_level5→0（Round52，2026-12-19 07:07–07:08）

## 结论

TLM原版 `touhou_little_maid:honey` 在最终修复组合下完成真实采集：给临时女仆主手3个空玻璃瓶，预置蜂巢 `honey_level=5`；约15秒后主手 **glass_bottle 3→2**，副手新增 **minecraft:honey_bottle×1**，独立方块状态验证蜂巢 level **5→0**，任务保持honey/work、Health20、无guard。仅用装瓶分支，未验剪刀取蜜脾/3瓶连续/蜜蜂群蛰咬/自然蜂巢POI；没有把空巢人工等级当成自然蜜蜂酿造实证。

## 环境/夹具

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…/harness8c977a2；同轮RT-PERF-002后world clean仍运行07:04:47ready。平台stone81 x246..254/z304..312/y120，玩家creative旁观246.5,121,310.5。
- 测试区先kill item result0。`setblock 249 121 308 minecraft:beehive[honey_level=5]`返回oktrue1，随后 `execute if block … beehive[honey_level=5]`返回1；人工全满蜂巢，无蜜蜂实体参与/无自然蜂巢。
- 临时owned无名默认女仆 `901508ad-20ef-4a2e-91fa-3f41e2ddc9b0` spawn251,121,308 Health20/Silent/PersistenceRequired；vanilla item replace mainhand `minecraft:glass_bottle 3`，Agent读玻璃瓶3。Agent home=false、ALL、task=`touhou_little_maid:honey`。

## 实测

- 约15秒后Agent live：女仆位于 `(249.41,121,312.43)` 在平台工作；`maidTask=touhou_little_maid:honey`、brainActivities=[core,work]、nonCore=work、**主手minecraft:glass_bottle count2**、Health20。
- Agent save后心跳离线快照：`periodic=1, MaidTask=honey, Schedule=ALL, HandItems=[["minecraft:glass_bottle",2],["minecraft:honey_bottle",1]], MaidInventory=[], maidguard_active absent`。原主手空瓶少1，副手添加1个蜂蜜瓶；保留2空瓶在main，任务保持work。
- 独立方块状态：`execute if block 249 121 308 minecraft:beehive[honey_level=0]` **true**；`[honey_level=5]` **false**。蜂巢已由满级5归零，与TLM `MaidCollectHoneyTask.collectHoneyBottle`消耗空瓶、插入HONEY_BOTTLE并resetHoneyLevel一致。
- 真实瓶转换+蜂巢重置双证据；无复制/丢瓶/任务卡死。范围：一个满巢、3空瓶起步、无剪切工具、无蜜蜂实体、开放石台、单次短窗；未测蜜脾3个/剪刀耐久、连续多次/空瓶耗尽自动停、蜂群攻击/营火烟雾、自然POI与群系、长期产能。

## 清理

- 杀临时女仆/墓碑、附近item kill0、`fill 245 120 304 256 124 312 minecraft:air replace`清82块（平台81+beehive），tp回238.92,74,302.79；复读玩家creative Health20/Food20 main空、hotbar原7件完整slot7/8空。三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40无墓碑。停服TLM测试备份无新增、仅四真实；archive污染归档删除，重新拉起clean。证据`RT-TASK-024-observed.txt`、`-after-archive.json`、`-PASS-latest.log`。
