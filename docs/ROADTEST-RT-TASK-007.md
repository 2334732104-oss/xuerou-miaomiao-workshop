# RT-TASK-007：原版弓术真实射击/伤害/耗箭/拾取实测（2026-12-19 04:28–04:30）

## 结论

TLM 原版 `ranged_attack` 在当前完整整合环境、女仆微调 follow-only-idle 修复构建 `57FE2F3E…` 下**实际完成击杀**，不是只读任务字段。但这是无护卫介入的正常攻击路径；不把此结果冒充护卫中 MaidSpell 任务实际伤害验收。

## 夹具与加载

- 临时 owned无名默认女仆 `931ee802-35c7-4adb-ad6c-175352ac0c8a`，高空单层90石台，主手 `minecraft:bow`。
- 通过 spawn NBT 提供 `MaidInventory:{Items:[{Slot:0b,id:"minecraft:arrow",count:32b}]}`（相比RT6 `item replace container.0`失败，此方式被TLM成功读取）。
- Agent：`set_maid_home(false)`、`set_maid_schedule(ALL)`、`set_maid_task(touhou_little_maid:ranged_attack)`。Health20、Silent/PersistenceRequired。
- 生成普通 NoAI/Silent/PersistenceRequired 测试僵尸 tag `mt_rt7_target`，Health20，距离约4.6格，无Invulnerable；玩家在旁边供目标有效性。

## 实测输出

每秒 Agent state 采样见 `RT-TASK-007-shots.json`：

- t=1s：女仆 `task=ranged_attack`、`nonCore=work`、主手 bow，`targetUuid` 指向测试僵尸；僵尸 Health **2.333334**（已从20被打到残血）。
- t=2s：同一任务仍 WORK、主手bow；僵尸 Health **0.0**。
- t=3s：僵尸实体已消失（被击杀），之后到14s maid始终 ranged_attack/work/bow/Health20，未卡攻击任务。
- 等心跳+Agent save 后离线账本快照：`MaidTask=touhou_little_maid:ranged_attack`、Schedule ALL、`HandItems=["minecraft:bow",null]`、`MaidInventory=[Slot0 minecraft:arrow count27, Slot1 minecraft:rotten_flesh count1]`。
- 推论与实测一致：32支箭变27支，**实际消耗5支箭**；击杀僵尸后自动拾取1个腐肉进入女仆背包 slot1；弓仍在主手、任务保持。说明原版弓术真实寻敌、射箭、造成伤害、击杀、耗弹与拾取链路正常。

## 未通过的额外尝试（不计入通过）

试加第二个 `mt_rt7_guardtarget` 想测护卫下 MaidSpell 是否真实输出伤害：因为原版弓术在2秒等待期间已经先自行击杀了新僵尸，后续轮询 targetCount=0、guardActive=false、无对应 enters guard 日志。该次没有形成护卫场景，不能写成“护卫中伤害通过”或产品失败。以后若要测MaidSpell远战实际伤害，应让待测女仆先置于非攻击任务/无箭，或同一tick触发护卫，避免正常弓术先杀目标。

## 清理

测试后恢复玩家creative、回(238.92,74,302.79) Health20/Food20/主手空；杀临时女仆、墓碑及测试僵尸（已自然死亡的target kill返回0属预期）；清单层90方块平台；最终只真实hina三只 idle/无护卫 Health40/104/40。停服确认TLM备份无测试目录、四真实；污染账本归档删除；重新拉起clean。证据本地 notes `ROADTEST-EVIDENCE-20261219/RT-TASK-007-*`。
