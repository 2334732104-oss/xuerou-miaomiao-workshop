# RT-TASK-001 路试缺陷：护卫结束丢失专业工种 / 残留攻击目标 / 手持武器掉地

- 日期：2026-12-19 03:09–03:28；环境：完整单人整合包 12138 / TLM1.5.4 / TermBridge Agent API `/maidguard`测试构建。
- 严重级别：**Major（专业工种被静默重置）**；关联缺陷：**Major（错误攻击记忆残留）**、**Moderate（手上武器回背包失败时掉地）**。均已修复并实机复测。

## 复现夹具

命令生成 owned、无自定义名、默认模型的可丢弃女仆（Silent/PersistenceRequired/Health20），主手钻石剑；Agent API `set_maid_home(false)`、`set_maid_schedule(ALL)`、`set_maid_task(touhou_little_maid:farm)`。Agent state 确认 `maidTask=farm, schedule=ALL, homeMode=false, brainActivities=[core,work], nonCoreActivity=work`。随后生成 NoAI/Invulnerable 靶标僵尸并对主人施加 `mob_attack` 1 点，触发护卫；等宽限/警戒/最小护卫时间结束观察。

## 版本结果

### 1.0.3-beta（修复前）
- 护卫时 `maidTask=attack`，日志进入攻击；结束后 Agent state `maidTask=idle`，**原 farm 工种丢失**。
- 日志始终写“leaves guard -> idle”，但实际无法区分原任务；NBT 标记 `maidguard_active` 开始前/护卫中都未设置（只删除）。

### 1.0.3-beta.2（恢复原任务第一版）
- 修复 `restore` 优先 `state.previousTask`（无才回 idle），`startGuard` 写 `maidguard_active=true`。
- 复测：任务回到 farm、schedule ALL/homeMode false 保留、guardActive true→false；但保存快照显示 **targetUuid 仍是僵尸**，数秒后仍残留。Maidguard 的 `EntityMaid#getTarget()` 读 Brain `ATTACK_TARGET`，仅 `setTarget(null)` 未清记忆。

### 1.0.3-beta.3（清攻击记忆）
- 增加 `maid.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET)`；日志改显示真实恢复后的 task uid。
- 复测：farm 恢复、目标 null、guardActive false；但发现若护卫开始时武器本来就在主手，`state.weaponInv==null`，restore 的 `returnToInventory(null,current)` 把钻石剑**掉到地上**，背包/主手均空（现场遗留风险；测试用钻石剑为临时夹具，清理检查未残留用户物品）。

### 1.0.3-beta.4（最终通过）
- restore 在 `weaponInv==null` 且当前武器非空时改用 `storeItem(maid,current)`，优先插入女仆背包，只有背包全满才自然掉落到地面；其余 `previousMain` 逻辑保留。
- 最终实机：临时女仆 `07f7cf54-c980-4d40-a140-d9266f06ed98`；进入护卫 `maidTask=attack, guardActive=true, target zombie, main hand diamond_sword`；结束后+2s Agent state `maidTask=farm, schedule=ALL, homeMode=false, activities=[core,work], nonCoreActivity=work, guardActive=false, targetUuid=null, mainHand empty, health20`。等灵魂账本心跳落盘后快照：`MaidTask=farm, ScheduleMode=ALL, HandItems=[null,null], MaidInventory slot0=diamond_sword count1, maidguard_active absent`。日志 `leaves guard -> touhou_little_maid:farm, mainhand=minecraft:air`。三只真实女仆同场进入护卫并正常恢复，未受伤。
- 产物 `maidguard-1.0.3-beta.4.jar`：30,779 bytes，SHA256 `570FDEAB33345F43FB27A842B7764F3AD1DB3AAAA1996AF1E44589FC24E0407D`，live 已部署并干净重启运行；旧版备份保存在 notes。

## 证据留档

- `RT-TASK-001-BEFORE-FIX-*`（初版失败日志/污染账本）
- `RT-TASK-001-beta2-after-guard-stale-target.json`、`RT-TASK-001-BETA2-BEFORE-MEMORY-FIX-latest.log`
- `RT-TASK-001-BETA3-*`（任务恢复但掉剑）
- `RT-TASK-001-BETA4-*`（最终通过：observed.txt、before/after、archive snapshot、原始 latest.log）
- 均在本地 notes `ROADTEST-EVIDENCE-20261219`；污染账本和临时女仆 TLM 自动备份已移出，真实四备份/账本保持干净。

## 诚实边界

- 本轮只覆盖「专业任务 farm × 近战护卫打断 × schedule ALL/home false」这一条冲突链；尚需对其余工种/日程/睡眠/远程武器/多威胁/异常恢复逐一实跑。因此本修复是 **1.0.3-beta.4 路试修复构建**，未宣称完整量产稳定，未在本轮发布 Stable GitHub Release。
- 测试夹具准备时曾错误使用三维 fill 石填充（450方块），使玩家短暂受窒息伤害至10；立即恢复 creative、清空、传送、instant_health+saturation 恢复到 Health20/Food20，真实女仆无损。已改为单层 y120 的90方块，最终通过测试为修正后场景。
