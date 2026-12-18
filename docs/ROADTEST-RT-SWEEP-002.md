# RT-SWEEP-002：18个已安装附属非战斗工种状态级隔离扫描（2026-12-19 04:51–04:53）

## 结论与边界

- live MaidTweaks follow-only-idle `57FE2F3E…`、Maidguard beta.5 `1FB798AE…`、TermBridge hardened `FE25B4B6…`。
- 临时 owned无名默认女仆 `66a9ea52-eadb-46c6-88d2-44111c3c5c49`，高空单层90石台，无工具/无材料/无工作站，homeMode=false、schedule=ALL。逐项 Agent `set_maid_task`，1.3s后读取before，主人TP约7格触发isOwnerLeaving，1.7s后读取after。
- **18/18被选中后保持对应UID、进入nonCoreActivity=work、仍Y121、Health20，0错误、0超时**。证明我们的跟随/游荡/睡眠没有把这些附属任务改掉或传送走；**没有真实工作站/原料，绝不把进入WORK冒充实产出或真实寻路完成**。
- 枚举注册45项：TLM22 + 附属23。本批覆盖18个附属非战斗项；另5个附属战斗项 `maidspell:spell_combat_melee`、`maidspell:spell_combat_far`、`touhou_lost_maid:attack_player`、`bow_attack`、`gun_attack`故意未放入无武器安全扫描，不能算通过。插件战斗实际伤害/误伤/敌我识别仍未验收。

## 通过状态扫描的18项

- maid_restaurant：`chef`（TaskChef）、`waiter`（TaskWaiter）。
- maidsoulkitchen 9：`compat_melon`（TaskCompatMelonFarm）、`berries_farm`、`fruit_farm`、`feed_animal_t`、`furnace`、`fd_cooking_pot`（TaskFdCookPot）、`fd_cutting_board`、`fd_skillet`、`cd_cuisine_skillet`（TaskCdCuisineSkillet）。
- maid_useful_task 3：`maid_tree`（MaidTreeTask）、`locate`（MaidLocateTask）、`revive_player`（MaidRevivePlayerTask）。
- maid_storage_manager：`storage_manage`（StorageManageTask）。
- kaleidoscope_compat 3：`chopping_board`、`millstone`、`pressing_tub`。

每项before/after UID、实现类、activity、Y、health逐条在本地 `ROADTEST-EVIDENCE-20261219/RT-SWEEP-002-results.json`，stdout `RT-SWEEP-002-observed.txt`。所有实现类由运行时Agent返回，不是按显示名称猜测。

## 覆盖账本（防止虚报）

- 45注册工种中：原版非战斗15项完成owner-move状态扫描；原版idle另做真实移动正向观察；原版 ranged_attack完成正常真实击杀耗箭与隔离护卫真实击杀耗箭；原版 attack经护卫任务恢复链验证(含剑不复制)；gun_attack真实女仆多次实际护卫（未隔离弹药消耗账）；maid_restaurant/kitchen等18附属非战斗项仅状态扫描；附属furnace另有深链护卫恢复+工位隔离；maidspell far只见接管选择一次，未证实际伤害。其余原版战斗/附属战斗不冒称通过。
- 尚无本轮新缺陷；已有修复均保留在此构建中。

## 清理

扫描后gamemode creative、杀mt_sweep2及测试墓碑、清单层90平台、玩家回238.92,74,302.79 creative Health20/Food20主手空；真实三hina女仆在线 idle/guardfalse Health40/104/40；Agent save。停服TLM备份仅四真实，无新增测试目录；污染账本归档删除；重新拉起clean。原生日志 `RT-SWEEP-002-PASS-latest.log` 已归档。
