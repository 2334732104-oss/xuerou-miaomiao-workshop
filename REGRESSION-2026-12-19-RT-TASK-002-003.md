# Maidguard beta.4 附加路试：RT-TASK-002 钓鱼/深夜回家、RT-TASK-003 附属熔炉

## 结论

- **RT-TASK-002（TLM 原版 fishing）**：通过。任务、日程、homeMode、攻击目标记忆、武器回背包均验证；同时关闭了“离开客户端追踪范围后灵魂账本心跳停更”缺陷。
- **RT-TASK-003（附属 maidsoulkitchen:furnace）**：通过。确认 Maidguard 恢复保留的是附属任务对象/类，而非只认识原版内置任务。
- 仅这两条新增链通过，不代表全部工种或 1.0.3-beta.4 已全量验收；Stable Release 未发布。

## RT-TASK-002

- 当前 live 组合：Maidguard beta.4、MaidTweaks soul-ledger 修复构建 CE97C972…（tip fe8d831），TermBridge Agent task fixture API。
- 临时 owned无名默认女仆 `1a882e7c-f5fb-42b5-aa8c-049909146150`：Agent 设 homeMode=true、NIGHT、task=fishing，主手钻石剑。NIGHT白天她自动回主人基地，live activities=[core,rest]、nonCore=rest（合理休息）；账本心跳随后正确写新位置、NIGHT、fishing、主手剑。
- set schedule ALL 后 live activities=[core,work]、nonCore=work，账本心跳也更新 ALL 与新位置。
- 玩家回基地，生成 NoAI/Invulnerable 靶标僵尸并对主人 mob_attack 1点：DURING guardActive=true、task=attack、schedule=ALL、homeMode=true、target=僵尸、主手钻石剑；随后 AFTER live task=fishing、schedule=ALL、homeMode=true、activities=[core,work]、nonCore=work、guardActive=false、target=null、主手空、Health20。
- 日志 `enters guard (task=attack, weapon=diamond_sword, dist=2)` → `leaves guard -> touhou_little_maid:fishing, mainhand=minecraft:air`。
- 等心跳+Agent save，NBT快照 `MaidTask=fishing, ScheduleMode=ALL, MaidIsHome=1, Periodic=2, HandItems=[空,空], MaidInventory slot0=supplementaries:ash1（工作中拾取）, slot1=minecraft:diamond_sword1, maidguard_active absent`。武器确实入背包。
- 说明：第一次 beta.4 测试时账本停在更早 NIGHT/主手剑状态，定位为 NeoForge EntityLeaveLevelEvent 在存活实体仅离开追踪范围时也触发，我们的心跳弱索引误删。已在 MaidTweaks `fe8d831` 修复：存活离场保留弱 LIVE 引用并标 DORMANT；只有女仆重新 tick 时清 DORMANT/恢复心跳；维护跳过 DORMANT 冻结；死亡/传送丢弃照旧移除。修复后同场景心跳持续更新。一次 Agent 请求12s超时，改30s后正常，未复现，仅记录观察项。

## RT-TASK-003（附属工种）

- 临时 owned无名默认女仆 `09f0bd4b-b699-469c-b4a9-96d26d182e3a`，通过 Agent set home=false、schedule=ALL、task=`maidsoulkitchen:furnace`（TaskFurnace，独立附属类）。
- BEFORE state：`maidTask=maidsoulkitchen:furnace`、`maidTaskClass=com.github.wallev.maidsoulkitchen.task.cook.minecraft.TaskFurnace`、schedule ALL、home false、activities=[core,work]、nonCore=work、主手钻石剑 Health20。
- 对主人 mob_attack 触发：DURING `maidTask=touhou_little_maid:attack`, `guardActive=true`, target=测试僵尸, schedule ALL, home false, 主手剑。
- AFTER live：`maidTask=maidsoulkitchen:furnace`（相同 TaskFurnace 类）、schedule ALL、home false、activities=[core,work]、nonCore=work、guardActive=false、targetUuid=null、主手空/副手空、Health20。
- 心跳后账本快照：`snapTask=maidsoulkitchen:furnace`, `snapSchedule=ALL`, `HandItems=[null,null]`, `MaidInventory slot0=minecraft:diamond_sword count1`, `maidguard_active` 不存在。
- 日志 `enters guard (task=touhou_little_maid:attack, weapon=minecraft:diamond_sword, dist=3)` → `leaves guard -> maidsoulkitchen:furnace, mainhand=minecraft:air`。证明恢复原附属任务而未降级成原版 idle/未知任务。

## 清理

- RT-TASK-003 后玩家 gamemode creative、杀临时女仆/墓碑/测试僵尸、单层90方块平台 fill air、回 `(238.92,74,302.79)`、Health20 Food20 主手空；真实三只 hina 女仆均 idle/DAY/guardfalse Health40/104/40。停服确认 TLM 备份只四真实目录；污染账本归档删除、干净重启已发起。完整日志与JSON证据保存在本地 notes `ROADTEST-EVIDENCE-20261219`（RT-TASK-002-FIX-*、RT-TASK-003-*、*-PASS-latest.log）。
