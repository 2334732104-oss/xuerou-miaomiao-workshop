# RT-TASK-008：护卫远程真实输出 + 发现并修复 beta.4 弓耐久变化导致复制（beta.5）

- 日期：2026-12-19 04:30–04:42；环境：完整单人整合包12138、TLM1.5.4、MaidTweaks follow-only-idle 57FE2F3E…、TermBridge hardened FE25B4B6…。Maidguard由beta.4升级beta.5。
- 结论：隔离场地中护卫接管 `touhou_little_maid:ranged_attack` 确实造成目标生命逐次下降并击杀，实际消耗箭矢；同时发现 beta.4 在弓使用后耐久/组件变化时把护卫前完整副本与战后弓都存回，导致**一弓变两弓**的 Major 复制缺陷。beta.5修复后复测单弓仍为单弓，任务回idle、目标清空、耗箭正确。

## 1. 第一次近场测试（不计为可归因输出）

初始临时女仆540e7422…在旧测试台，真实三只女仆也在护卫半径内；目标被迅速击杀且临时女仆箭数32未变。检查未过滤日志发现真实三只TACZ gun_attack也进入guard。因此这次击杀不能归因给临时弓女仆，也不计作弓输出证据；仅证明真实守卫同场会抢先击杀，目标干扰设计需要隔离。

## 2. 隔离远场，beta.4 实际输出并抓到复制

- 把测试移到独立高空远场平台（398..406 x/z，Y149单层81石头，远离真实女仆>48），临时将真实c3b1 homeMode=true阻止跟随（测试后恢复false，基线e34a/0cdf仍true）。主人TP `(400.5,150,404.5)`。
- 新临时 owned无名默认女仆 `3df5d8e2-87ea-450f-9476-107f31a30898`，spawn带箭32支、主手单把弓，Agent设 home=false、ALL、task=idle，确保只有guard接管才攻击。
- 生成普通NoAI/Silent/PersistenceRequired靶标僵尸 tag mt_rt8_far_target，Health20，对主人mob_attack1触发。只有此临时女仆出现 enters/leaves 日志，真实守卫不在场。
- 日志 `enters guard (task=touhou_little_maid:ranged_attack, weapon=minecraft:bow/null/ammo=null, dist=4)`。
- Agent每~0.5秒实测靶标Health：`20(初)→17.0→11.666666→8.166666→5.666666→4.666666→1.333333→0.333333→0.0→实体消失`；guardActive持续到约16.85s结束，随后task idle、guardActivefalse、主手清、Health20。日志 `leaves guard -> touhou_little_maid:idle, mainhand=minecraft:air`。
- 但心跳后账本snapshot：`MaidTask=idle, HandItems=[null,null], MaidInventory=[arrow27, rotten_flesh2, bow1(slot2), bow1(slot3)]`。开始时只有一把弓；箭32→27耗5支持确实由她射击。出现两把弓。
- 根因：beta.4在武器原在主手 (`weaponInv==null`) 时保存current进背包，然后用 `isSameItemSameComponents(previousMain,current)`比较是否还要恢复护卫前主手。射箭令弓耐久组件发生变化，两者不再全组件相同，于是把战前完整副本也存回→复制。若主手剑承受耐久损伤同理可能复制，是普遍装备完整性问题。

## 3. beta.5 修复与隔离复测

- 修复：对 `weaponInv==null` 且当前与战前为同种物品 (`ItemStack.isSameItem`忽略耐久/组件) 的情况，当前栈就是原主手栈的使用后状态，只入背包一次；仅当战前主手原本是不同物品类型时才额外恢复prev。weaponInv!=null（从背包某槽取用）仍将current回原槽，并按既有逻辑恢复原主手不同栈。
- 构建 `maidguard-1.0.3-beta.5.jar`：30,872 bytes，SHA256 `1FB798AE946B524972627F1A661FF1BC23DDCD9C26C2E310A4EBC963E3C6C897`，live部署重启。
- 同隔离场复测：临时 `3f1e222a-00f8-45ec-97ee-abb2aec7aca8`，单弓+32箭、idle/homefalse/ALL。日志 `enters guard (task=touhou_little_maid:ranged_attack, weapon=minecraft:bow/null, dist=5)`。只有此临时女仆日志，无真实守卫介入。
- 靶标Health实测：`20→18.0→12.0→8.666667→8.666667→6.0→5.0→0.0→实体消失`；t≈3.7s归零，guardActive保持到t≈12.33s结束，随后task idle/guardfalse/主手null/Health20；日志 `leaves guard -> touhou_little_maid:idle, mainhand=minecraft:air`。
- 心跳后账本：state0 gen1 periodic1 `MaidTask=idle, Schedule=ALL, HandItems=[null,null], MaidInventory=[Slot0 arrow count28, Slot1 bow count1], maidguard_active absent`。**32→28实际耗4箭，弓只有1把，无复制**；目标已死，任务/装备正确收回，无残留标记。此次未出现腐肉拾取（与beta4不同时机/位置未拾取，不作为缺陷）。
- 通过范围：Maidguard接管选择原版 TaskBowAttack 的真实射击伤害、耗箭、结束回idle、单弓不复制。MaidSpell远战此前RT-TASK-006仅见接管选择，尚未证明其实际伤害/耗蓝等；不把本次原版弓结果代替法术验收。

## 清理

- 玩家恢复 `(238.92,74,302.79)` creative Health20/Food20 主手空；真实c3b1 homeMode恢复false，e34a/0cdf true保持；三真实hina均idle无护卫 Health40/104/40。
- 临时女仆、测试墓碑、靶标(已击杀)清理，远场81方块平台及旧90方块台清空；停服TLM测试备份移到notes artifact；污染账本归档删除；重新拉起clean。
- 证据本地 notes `ROADTEST-EVIDENCE-20261219/RT-TASK-008-*`（近场干扰记录、FAR beta4伤害序列与复制账本、BETA5序列与单弓账本、原始通过日志）。
