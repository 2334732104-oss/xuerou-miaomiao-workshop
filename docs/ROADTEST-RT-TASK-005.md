# RT-TASK-005 路试缺陷：跟随/召回把非回家模式的专科工种女仆从工位拽走

- 日期：2026-12-19 04:01–04:08；环境：完整单人整合包12138，TLM1.5.4，Maidguard1.0.3-beta.4，TermBridge Agent夹具。
- 级别：**Major（专业工作被自研跟随逻辑打断）**。定位并修复，实机对照复测通过；仍属路试修复构建，不是全量稳定签核。

## 复现（修复前，MaidTweaks SHA CE97C972…）

1. 临时 owned无名默认女仆 `209999d5-1b1e-42d8-a523-41487943e881` 生成于高空测试台 `(250,121,308)`，主手无特殊物品。
2. Agent：`set_maid_home(false)`、`set_maid_schedule(ALL)`、`set_maid_task(maidsoulkitchen:furnace)`。BEFORE：`x244.55,y121,z303.74`，TaskFurnace，`activities=[core,work]`，`nonCore=work`，target null，guardActive false，Health20。她距主人约47格，>32格。
3. 主人从 `(238.92,74,302.79)` TP到 `(245.92,74,302.79)`（水平7格）。1秒后 Agent读到专科女仆已经在 `(244.54,73,310.33)`，从Y121高台被拽到主人地面附近；日志：
   `[maidtweaks] follow teleport 209999d5… to owner (dist=47.0, render=12, reason=weak-load, maidWet=false, ownerWet=false, shoreFlag=false)`。
4. 后续8秒她保持 `task=furnace, activities=[core,work]` 但在地面远离测试台走动（y73→69,z310→325）。任务字段虽仍是熔炉，工作位置/工位已被破坏，属“看着有任务但没法正常在原岗位干活”的冲突。homeMode=true可绕过，但非homeMode专科女仆不应被迫二选一。

## 根因与修复

`MaidFollowHandler.onServerTick` 只用 alive/canBrainMoving/sleeping/isHomeMode/target/guard 过滤，没检查当前任务；`tryTeleport` 同样只查 homeMode。于是非home模式的专业任务在主人移动或女仆潮湿时会被 `weak-load/distance` 传送召回。

修复（同提交）：跟随/召回仅适用于 TLM `idle` 任务：
- `onServerTick` 在取得owner前检查 `currentTask != null && "idle".equals(currentTask.getUid().getPath())`，非 idle 直接continue，不做路径/距离/传送计算。
- `tryTeleport` 同步仅允许 idle，避免其它调用路径绕过。
- 睡眠、回家模式、护卫标记等原条件保留；原版战斗任务由TLM自身AI处理，不再被本跟随逻辑传送。

构建 `maidtweaks-1.0.3-beta.jar`（soul-ledger）：238,133 bytes，SHA256 `57FE2F3E9445C4B6FB155EB1F0EF0AEB5820631DCE5054C50841E41443E28B49`，live部署重启。

## 修复后实机对照（同上夹具）

- 专科女仆 `d02ccc87-1acb-4e53-b09c-f4a80187fc73`，home=false，schedule ALL，TaskFurnace，BEFORE `(246.54,121,306.38)`，work，Health20。
- 主人先TP到245.92,74,302.79，之后连续8秒每秒采样：女仆始终 `y=121.0`，TaskFurnace/work，Health20，位置一直在高空工位附近 `(244.5→247.4,121,303.5→303.6)`；未出现“follow teleport d02ccc…”日志。未再被拉下工位。
- 阴性对照：同场景另生成一只默认idle临时女仆 `3c05cbde-d599-46d3-ad04-1b01b647514f`于 `(248,121,308)`；主人再次TP到 `(252.0,74,302.79)`。原版idle临时女仆被正常跟随传送到主人附近 `(247.59,72,301.51)`，日志 `follow teleport 3c05cbde… (dist=47.5, reason=weak-load)`；同时原版idle真实女仆c3b1也正常召回（dist=26.7）。而同一次移动中专科女仆仍保持 `y=121` TaskFurnace/work，位置在工位周围小范围移动。证明不是简单把跟随全关掉，而是只拦住非idle专业任务。

## 清理

测试后恢复玩家creative、回(238.92,74,302.79) Health20/Food20/主手空；杀两只临时女仆及测试产生的墓碑、clear单层90方块平台；真实三只hina女仆idle/无护卫 Health40/104/40。停服清理测试UUID d02…的TLM自动备份到notes artifact；index/账本归档后重建干净；重新拉起游戏进行clean确认。证据本地notes `ROADTEST-EVIDENCE-20261219/RT-TASK-005-*`（BEFORE-FIX日志、observed、after JSON、FIX-PASS日志）。

## 边界

- 仅实跑附属 TaskFurnace × owner TP移动 × homeMode=false；未逐一验证所有45工种、水中召回、多主人/多人、专服、骑乘/载具、视觉动画。其它非idle任务现被一律不被自研跟随传送，是否每种原版任务本身需要主人跟随由TLM AI决定；这是有意的保守隔离，需后续工种矩阵继续验证不误伤正常行为。
