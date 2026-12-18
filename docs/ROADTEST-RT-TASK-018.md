# RT-TASK-018：原版 trident_attack 真实多段伤害/击杀，附TLM投射分身上游行为观察（2026-12-19 06:24–06:26）

## 结论

TLM原版 `touhou_little_maid:trident_attack` 在当前环境**真实命中并击杀20血僵尸**（约3.333伤害×6段），任务保持trident_attack/work、原三叉戟仍主手。与此同时发现TLM自身投掷实现每次复制投射物、原主手不shrink，产生多个pickup=CREATIVE_ONLY的三叉戟实体；这属于上游实现行为/资源开销观察，不是MaidTweaks/Maidguard代码复制，也不是本次把实体数当成伤害的误读（vanilla selector独立确认4个不同UUID）。工具边界：未测试附魔忠诚/激流/引雷、移动敌、护卫打断、长期实体上限/despawn精确寿命。

## 环境与夹具

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…/harness8c977a2；world06:24:39ready。平台stone81 x246..254/z304..312/y120；玩家creative旁观248.5,121,308.5。
- 临时owned无名默认女仆 `3a6ff02b-9fa5-49c8-8d65-e41f5b747595` at251,121,308 Health20/Silent/PersistenceRequired；vanilla item replace mainhand `minecraft:trident 1`，无附魔。Agent home=false、ALL、task=`touhou_little_maid:trident_attack`。
- 普通NoAI/Silent/PersistenceRequired僵尸 tag mt_trident_z at244.5,121,307 Health20，无Invulnerable，无主人受击/Guard。

## 实测伤害（约0.5s×36采样）

| 时间 | 僵尸Health | 观察 |
|---|---|---|
| t0.61 | 20.0 | task=trident_attack/work、主手trident、target指向僵尸5c80e4b6…，无投射物列表 |
| t1.27 | **13.333334** | 首段后下降约6.667（可能近距命中多次，不把每步强行对应一发） |
| t4.21 | **6.666668** | 再次下降约6.667 |
| t6.18 | **1.9073486e-06** | 几乎归零；t9.21实际0.0、target=null、t10后实体消失 |
| t9.21..35.21 | 无目标 | 女仆继续trident_attack/work、主手trident、Health20，在平台周围移动 |

- 命中期间主手字段始终读到 `minecraft:trident`（原实体不消失）；target死亡后清空。心跳后账本 `periodic=2, MaidTask=touhou_little_maid:trident_attack, Schedule=ALL, HandItems=[["minecraft:trident",1,null],null], MaidInventory=[], maidguard_active absent`，无guard残留。
- 该任务真实伤害/击杀通过。由于单次伤害约6.667而普通单发Java三叉戟约8~9且步长不固定，可能与近距离/多次命中/伤害调整有关；本测试不宣称精确每发伤害公式，只以僵尸Health稳步下降至0为实产出。

## 附加发现：TLM自己生成多个临时投射本，不是Agent重复计数

- Agent采样期间附近 `minecraft:trident` 投射实体数逐步：t1.27=1、t4.21=2、t6.18=3、t9.21..35.21=4。
- 在采样结束、t≈35s后独立用vanilla `execute if entity @e[type=minecraft:trident]`返回 **result=4**，Agent type=minecraft:trident列出**4个不同UUID**，位置都在僵尸附近(246.5,121.05,307.43)，removed=false。因此不是state返回重复同一个对象。
- 反编译TLM `TaskTridentAttack.performRangedAttack`：`shooter.getMainHandItem().copy()`，若 Loyalty 则去掉附魔，`new ThrownTrident(shooter.level, shooter, tridentItem)`，`setNoGravity(true)`、`pickup=AbstractArrow.Pickup.CREATIVE_ONLY`、`shooter.level.addFreshEntity`，然后原主手只`hurtAndBreak(1)`而**没有shrink原物**。所以原主手保留、每次实际新增独立投射物，是TLM上游任务实现（非我方创建ThrownTrident）。
- 清理时06:26:12命令 `kill @e[type=minecraft:trident,x=244,y=121,z=307,distance=..12]` 返回0，随后Agent fulllevel TRIDENTS=[]；说明这些实体在约几十秒内已自然despawn（从首发射到清理约半分钟以上；没有精确定位despawn tick）。因此不声称永久残留/永久复制；记录的是**攻击窗口内临时投射物累积，每发+1，pickup仅创造可拾取**。是否应优化或向upstream报告由项目决定，未修改上游。
- 若创造玩家拾取这些CREATIVE_ONLY副本，可能得到额外三叉戟；本次未执行创造拾取/库存复制，不声称对生存经济有持久复制。

## 清理

- 原版selector确认4投射后，最终自然despawn为空；杀临时女仆/墓碑、测试僵尸已死(kill0)、fill air81、tp回238.92,74,302.79 creative Health20/Food20主手空；hotbar原7件完整slot7/8空。Agent fulllevel三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40，无墓碑/tridents。
- 停服TLM备份仅四真实（短测无新增），污染账本归档删，重新拉起clean。证据 `RT-TASK-018-samples.json`、`-after-archive.json`、`-trident-count.txt`、`-PASS-latest.log`。
