# RT-TASK-012：原版 milk 挤奶工种真实转换/产出验收（2026-12-19 05:21–05:22）

## 目的与范围

从状态级升级为真实库存转换：原版`touhou_little_maid:milk`女仆使用空桶对成年牛实际产出奶桶。仅单女仆、单静立成年牛、开放石台、白天、ALL、短窗；不覆盖牛冷却/重复挤奶速率、多牛、多女仆、小牛/幼崽过滤、复杂围栏寻路、长时间稳定产能。

## 夹具与结果

- live clean05:21:42 ready，Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle 57FE2F3E…、TermBridge fulllevel482D8D08…。
- 平台x246..254/z304..312/y120 单层stone81；玩家creative在(248.5,121,308.5)旁观。
- 临时owned无名默认女仆 `248c9041-0bcf-4bcb-bdd6-e561b7861262` spawn(251,121,308) Health20/Silent/PersistenceRequired；spawn NBT给 `MaidInventory:{Items:[{Slot:0b,id:"minecraft:bucket",count:4b}]}`。
- 临时成年牛 `mt_milk_cow` at(246.5,121,308) NoAI/Silent/PersistenceRequired正常最大Health10；无受伤/死亡。Agent设 homeMode=false、schedule=ALL、task=`touhou_little_maid:milk`。
- 15秒后Agent live：女仆`(251.46,121,309.32)`，`maidTask=touhou_little_maid:milk`、nonCoreActivity=work、主手/副手空、Health20、sleeping=false；牛Health10.0未受损，说明不是把牛杀了取掉落。
- Agent save后离线心跳账本：`periodic=1, MaidTask=touhou_little_maid:milk, Schedule=ALL, HandItems=[null,null], MaidInventory=[Slot0 minecraft:bucket count3, Slot1 minecraft:milk_bucket count1], maidguard_active absent`。
- 对照TLM `MaidMilkTask.start`：确认成年Cow且距离<2后，从可用背包找到BUCKET并 `shrink(1)`，向同一库存插入新建 `MILK_BUCKET`，播放COW_MILK音效、挥手并清目标。实际账本 **bucket 4→3、milk_bucket 0→1**，是真实挤奶转换/产出，任务保持WORK且无护卫残留。此次15秒只观察到转化1次，不把短窗结果宣称完整产能/冷却行为。

## 清理

- 杀临时女仆/墓碑/测试牛、清单层81平台；环境原有牛群与测试tag不同未动。玩家回 `(238.92,74,302.79)` creative Health20/Food20，main空；核对hotbar原始7件物品完整、slot7/8均空，无本轮意外拾取。
- Agent fullloaded列出三只真实hina e34a/0cdf/c3b1均idle/guardfalse Health40/40/104；停服TLM备份仅四真实（无新测试目录），污染账本归档删除；重新拉起clean。证据本地 `ROADTEST-EVIDENCE-20261219/RT-TASK-012-observed.txt`、`RT-TASK-012-after-archive.json`、`RT-TASK-012-PASS-latest.log`。
