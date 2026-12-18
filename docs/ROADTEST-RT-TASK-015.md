# RT-TASK-015：原版 extinguishing 灭火器任务真实部署灭火代理、止住燃烧并清除火焰（2026-12-19 05:58–06:00）

## 目的与范围

补上extinguishing不只进入WORK的真实验证：给女仆标准 `touhou_little_maid:extinguisher` 主手，真实在生存玩家脚下放火，观察女仆部署TLM `extinguishing_agent`、玩家停止燃烧/回血、火方块消失。仅开放石台、单个主人着火、无友方驯兽/女仆着火、短窗；不覆盖多火源、火免疫敌对攻击加成、其它火焰来源、工具耐久耗尽、视觉烟雾粒子。

## 夹具与前期失败尝试

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…/harness8c977a2；clean load05:58:03ready。平台stone81 x246..254/z304..312/y120，玩家TP248.5,121,308.5。
- 临时owned无名默认女仆 `9951c6b0-d0f3-4c38-9184-6ccfcda041e2` at252,121,308 Health20/Silent/PersistenceRequired；vanilla item replace weapon.mainhand with `touhou_little_maid:extinguisher 1` 成功，Agent live mainHand灭火器count1；设homeMode=false、schedule=ALL、task=`touhou_little_maid:extinguishing`，活动work。
- 尝试1：对creative玩家 `data merge entity @a {Fire:120s}` command result0，玩家NBT未变更；不能据此测灭火。
- 尝试2：creative `damage @a 1 in_fire` result0；creative免疫使负向命令无事件，不算产品失败。
- 尝试3：切survival后 damage in_fire result1，Health瞬降19.69并回20，但24次×~0.25s采样未见灭火代理，推断该伤害只瞬时命中未让玩家持续isOnFire足够被任务捕捉；未据此下产品缺陷结论。真正有效夹具是原版放火方块。

## 有效实测

- `cmd gamemode survival @a[limit=1]` 返回1；`setblock 248 121 308 minecraft:fire` 返回1，真实在玩家站立格放火。
- Agent每约0.12s采样40帧（`RT-TASK-015-fire-place-samples.json`）：
  - t0玩家Health19.047619并持续燃烧；t1=18.047619；t2=17.047619；t3=16.571428最低。
  - t3首次出现实体 `touhou_little_maid:extinguishing_agent` UUID b699c9ac…，位置约(248.58,308.53)，TLM任务仍extinguishing/work、主手灭火器、Health20。该实体在t3..t8样本被看到，t9后消失（短命投射物）。
  - 自t3后玩家Health不再下降；t6恢复至17.571428；之后药水/自然回血稳定增长。证明部署真实灭火agent并止住持续火伤。
- `execute if block 248 121 308 minecraft:fire` 返回 **result=0**：玩家脚下火方块已不存在；之后 `setblock … air replace` result0无方块可替，双证火被清除。
- 期间女仆一直保持 `task=touhou_little_maid:extinguishing, nonCoreActivity=work, main extinguisher, Health20`，并在工作时在平台附近移动。心跳后离线账本 `periodic=2, MaidTask=extinguishing, Schedule=ALL, HandItems=[["touhou_little_maid:extinguisher",1,null],null], MaidInventory=[]`，主手工具保留一件且任务未丢；耐久Damage读数未暴露，不断言精确消耗。
- 范围：只验证owner isOnFire分支（代码中另有女仆自身/近旁驯服动物着火、火免疫攻击加成未测）；只用石台短窗。

## 安全恢复/清理

- 测试中玩家survival故意短时着火，Health最低约16.57，无死亡；灭火后立即gamemode creative、effect instant_health/saturation恢复并确认 **Health20/Food20/creative/主手空**（water_breathing200为原有环境基线），火焰已消失。
- 杀临时女仆/墓碑、清平台81、tp回238.92,74,302.79；hotbar原始7件完整slot7/8空、无灭火代理/墓碑残留；Agent fulllevel三真实hina e34a/0cdf/c3b1 idle guardfalse Health40/40/104。
- 停服TLM备份仅四真实（短测无新目录），污染账本归档删除，重启clean。证据 `RT-TASK-015-fire-place-samples.json`、`RT-TASK-015-fire-place-observed.txt`、`RT-TASK-015-after-archive.json`、`RT-TASK-015-PASS-latest.log`。
