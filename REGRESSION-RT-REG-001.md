# RT-REG-001：beta.5 对 RT-TASK-001 的回归复测（farm+剑护卫恢复/不复制）2026-12-19 05:43–05:45

## 先确认上一轮灵魂回归清理重建

Round32离线删污染账本/移测试备份后，重新拉起干净世界05:43:23 ready。全量Agent state列真实e34a/0cdf/c3b1均ACTIVE健康40/40/104 idle/DAY guardfalse；e34a/0cdf HomeMode true、c3 false；无tombstone。Agent save后离线账本Accounts1/Maids4全真实，证明清理后能正常重新登记，不丢真实女仆。

## RT-REG-001 beta.5 回归

- 目的：beta.5修改了同种主手武器的复制防护，复测此前RT-TASK-001（farm任务+主手钻石剑被护卫打断）不回归。
- 环境MaidGuard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D…；平台单层90石，玩家survival。
- 临时owned无名默认女仆 `35f38b51-de56-42a4-b566-4c5d5fddb643`，Agent设 home=false、ALL、task=farm，vanilla item replace mainhand diamond_sword1。
- 生成普通NoAI/Silent/PersistenceRequired Zombie tag mt_reg_mob Health20，对主人mob_attack1。实际日志四只护卫加入（真实3 TACZ + 临时剑女仆）：`35f38b51 enters guard (task=touhou_little_maid:attack, weapon=minecraft:diamond_sword/null/ammo=null, dist=3)`。
- Agent每~0.55s采样，共20次到约19秒：t0.26 guardActive=true、task=attack、主手钻石剑；该帧目标僵尸已Health0.0（目标被快速击杀，真实TACZ也在场，**不能把本次击杀单独归因给临时剑女仆**）。t19.26 guardActive=false、task=farm、主手null、target null、Health20。期间无卡攻击任务。
- 日志 `35f38b51 leaves guard -> touhou_little_maid:farm, mainhand=minecraft:air`；真实3只均回idle。
- 心跳后离线账本：`periodic=1, MaidTask=farm, Schedule=ALL, HandItems=[null,null], MaidInventory=[Slot0 minecraft:rotten_flesh count1, Slot1 minecraft:diamond_sword count1], maidguard_active absent`。**只有一把钻石剑**，farm恢复、标记清除，并拾到1个腐肉。HomeMode键省略表示默认false，live与召唤前一致。
- 诚实边界：本次目标快速死亡、真实TACZ同场；不用于证明临时剑DPS/耐久实际扣减。账本未暴露耐久Damage字段，所以beta.5“耐久变化不复制”的直接实机证据仍是RT-TASK-008隔离弓32→28耗箭+仅1弓；本条是相同恢复路径的剑/farm回归通过。

## 清理

- gamemode creative、杀临时剑女仆/墓碑/测试僵尸(已死kill0正常)、fill air90平台、玩家回238.92,74,302.79 creative Health20/Food20主手空；hotbar原始7件完整slot7/8空。fulllevel Agent三真实hina均idle guardfalse Health40/40/104无墓碑。
- 停服测试备份35f…移到notes artifacts；archive污染归档删；重新拉起clean。证据notes `RT-REG-001-samples.json`、`RT-REG-001-after-archive.json`、`RT-REG-001-BETA5-PASS-latest.log`。无新代码改动。
