# RT-TASK-017：原版 crossbow_attack 真实装填/发射/伤害/耗箭/击杀（2026-12-19 06:19–06:21）

## 结论

先前完全未实跑的原版弩术 `touhou_little_maid:crossbow_attack` 在最终修复组合下**真实击杀20血僵尸**：6次命中每次约3.333伤害，箭32→26恰好6发，弩留主手、任务一直crossbow_attack/work、无护卫残留。真实原版工种产出从7项增至8项。范围仅普通箭、单静态目标、开放石台、白天/ALL、无护卫打断/无附魔/无烟花多彩弩/无移动目标/无长时性能。

## 环境/夹具

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…/harness8c977a2；clean世界06:19:52ready。平台stone81 x246..254/z304..312/y120，玩家creative248.5,121,308.5。
- 临时owned无名默认女仆 `f95d832c-7580-4fd2-8a3f-9ad50a117485` spawn251,121,308 Health20/Silent/PersistenceRequired；spawn NBT `MaidInventory:{Items:[{Slot:0b,id:"minecraft:arrow",count:32b}]}`提供标准32箭；vanilla item replace mainhand `minecraft:crossbow 1`成功，Agent mainHand弩。Agent home=false、schedule=ALL、task=`touhou_little_maid:crossbow_attack`。
- 普通NoAI/Silent/PersistenceRequired僵尸 tag mt_crossbow_z Health20，位于约(244.5,121,307)，无Invulnerable；不是靠主人被袭击触发guard。

## 实测（约0.5s×32采样，`RT-TASK-017-samples.json`）

- t0.36：女仆在(246.47,121,307.64)，task crossbow_attack/work、主手crossbow、targetUuid指向僵尸 b59dd7ca…，z20；t1.37仍20（装填期）。
- 僵尸Health阶梯：**20→16.666668(t2.33)→13.333335(t4.35)→10.000002(t8.35)→6.666669(t11.33)→3.3333359(t13.85)→0.0(t15.83)**，随后t16.84实体消失。每发约3.333伤害，符合弩普通箭伤害；约每3秒左右一发（实测间隔2~4秒，可能受装填/AI节奏影响）。
- 女仆整个攻击期task保持`touhou_little_maid:crossbow_attack`、nonCoreActivity=work、主手crossbow、Health20；目标死亡后targetUuid=null，女仆在平台继续工作漫游，无guardActive/标记。
- 击杀后等心跳Agent save离线账本：`periodic=1, MaidTask=touhou_little_maid:crossbow_attack, Schedule=ALL, HandItems=[["minecraft:crossbow",1,null],null], MaidInventory=[Slot0 minecraft:arrow count26], maidguard_active absent`。
- **32→26恰好消耗6支，对应6次命中；弩仍主手1把、任务不断、无复制/丢失**。真实装填/发射/命中/耗材/击杀互证。

## 清理

- 杀临时女仆/墓碑、测试僵尸已自然死亡(kill0正常)、fill air清81平台、玩家回238.92,74,302.79 creative Health20/Food20主手空；hotbar原始7件完整slot7/8空。fulllevel三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40无墓碑。
- 停服TLM备份仅四真实（短测无新增目录），污染账本归档删除，重新拉起clean。证据`RT-TASK-017-*`及`RT-TASK-017-PASS-latest.log`。无代码改动。
