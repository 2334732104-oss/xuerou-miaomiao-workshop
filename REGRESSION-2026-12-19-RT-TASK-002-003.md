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

## RT-TASK-004（2026-12-19 03:55–03:57）：睡眠女仆被护卫唤醒并恢复回床

- 临时 owned无名默认女仆 `1c14c391-6a2c-4eb6-958a-7b04f9e1e0ec`，主手钻石剑，homeMode=true、task=fishing。`time set midnight`（18000）时 `schedule=NIGHT` 仍 WORK——NIGHT 是夜班日程而非睡觉，属正确行为；改 `schedule=DAY` 后数秒自动回主人基地床 `(228.5,79.5625,308.5)`，Agent poll `sleeping=true`、`activities=[core,rest]`、`nonCore=rest`、task fishing、schedule DAY、homeMode true、Health20。测试前白天 daytime=3427，结束后恢复。
- 玩家 survival 位于临时高台 `(248.5,121,308.5)`，与睡着的女仆距离约46<警戒半径48。生成 NoAI/Invulnerable 测试僵尸 tag mt_rt4_mob，对玩家 `mob_attack` 1点。触发后采样 `sleeping=false`、task=attack、schedule=ALL、homeMode=true、guardActive=true、主手钻石剑、Health20；日志 `enters guard (task=attack, weapon=diamond_sword, null/ammo=null, dist=3)`。唤醒实际发生。
- 护卫结束后立即：`task=touhou_little_maid:fishing`、`schedule=DAY`、`homeMode=true`、`activities=[core,rest]`、`nonCore=rest`、guardActive=false、target=null、主手/副手空、Health20、sleeping=false，位置离床约 `(224.74,79,303.56)`；日志 `leaves guard -> touhou_little_maid:fishing, mainhand=minecraft:air`。
- 随后数秒内再次回床：最终 Agent `sleeping=true`、task fishing、schedule DAY、homeMode true、rest、Health20、位置 `(228.5,79.5625,308.5)`；原始日志 `[maidtweaks] maid 1c14… goes to sleep at BlockPos{x=228,y=79,z=308}`。证明一次夜间护卫不会让女仆永久失眠/卡在 attack 或消耗原工种。
- 说明：Agent采样文件 `RT-TASK-004-sleeping-before.json` 实为触发后的第一帧，已更名 `RT-TASK-004-after-trigger.json`；`RT-TASK-004-before-sleep-observed.json` 是从触发前终端轮询重建的摘要，非原始落盘。原始通过日志 `RT-TASK-004-night-latest.log`、`observed.txt`、`sleep-logs.txt` 为准。
- 清理：恢复 daytime3427、玩家 creative 回基地、杀测试 maid/tombstone/zombie、真实女仆天亮醒来并安全回到基地、清临时床与平台。最终玩家 Health20/Food20/main空，三只真实 hina 女仆 idle/DAY/无护卫/未睡、Health40/104/40。停服备份仅四真实，污染账本归档删除。此条仅覆盖单只睡眠女仆+近战护卫唤醒，不代表白天睡觉、无法到达床位、持续多威胁或其它工种恢复边界均已验收。

## RT-TASK-006（2026-12-19 04:23–04:24）：原版弓术 ranged_attack 专科被护卫接管后恢复

- 环境 live：MaidTweaks followfix 57FE2F3E… tip2a71207、Maidguard beta.4 570FDEAB…、TermBridge hardened FE25B4B6… tipc0f9b0b。
- 临时 owned无名默认女仆 `38641a5d-3949-430c-9127-5ff18c7f43df`，主手 `minecraft:bow`；尝试放箭到container.0失败（女仆非vanilla container，未成功装箭，所以本次没有验证箭矢消耗/命中）。Agent设 home=false、schedule=ALL、task=`touhou_little_maid:ranged_attack`。BEFORE：task ranged_attack、`TaskBowAttack`、ALL/home false、activities=[core,work]、nonCore=work、主手 bow、Health20。
- NoAI/Invulnerable测试僵尸 mt_rt6_mob + 对主人mob_attack 1触发：DURING `guardActive=true`，日志 `enters guard (task=maidspell:spell_combat_far, weapon=minecraft:bow/null/ammo=null, dist=3)`，Agent读到task=`maidspell:spell_combat_far`、class `SpellCombatFarTask`、schedule ALL/home false、target=测试僵尸、主手bow、Health20。说明跨附属武器评分选择了MaidSpell远战任务（不是TLM TaskBowAttack）；ammo=null，因无箭且是NoAI靶，仅作任务接管观测，不宣称实际法术/箭矢伤害生效。
- 结束后：live `maidTask=touhou_little_maid:ranged_attack`、class `TaskBowAttack`、ALL/home false、[core,work]/work、guardActive=false、target null、主/副手空、Health20；日志 `leaves guard -> touhou_little_maid:ranged_attack, mainhand=minecraft:air`。
- 心跳后账本：state0 gen1 periodic1 snapTask `touhou_little_maid:ranged_attack`、schedule ALL、HandItems [null,null]、MaidInventory slot0 bow1、maidguard_active absent。证明恢复原远程工种、弓安全入背包、无目标残留、账本更新。未验证实际射击命中/箭耗尽/远程弹药切换；属于状态与装备恢复通过，不是远程战斗全行为通过。
- 清理：杀临时女仆/墓碑/测试僵尸、单层平台fill air90、玩家恢复238.92,74,302.79 creative Health20/Food20主手空；三真实hina女仆 idle/guardfalse Health40/104/40；停服移出测试UUID备份、污染账本归档删除、重启clean。证据本地ROADTEST-EVIDENCE-20261219/RT-TASK-006-*。
