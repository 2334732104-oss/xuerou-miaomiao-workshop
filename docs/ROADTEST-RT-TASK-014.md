# RT-TASK-014：原版 grass 工种真实清除16株矮草（2026-12-19 05:53–05:54）

## 目的与范围

给原版 `touhou_little_maid:grass` 提供真实可清除植被，验证女仆实际寻址并破坏方块，而非只进入WORK。仅 `minecraft:short_grass` 16株、开放干燥石台、白天/ALL/一主一仆短窗；未覆盖花、高草/双格植物、耕地/野生农田、复杂地形、种子入女仆背包、掉落概率或长期产能。

## 夹具

- live：Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle 57FE2F3E…、TermBridge fulllevel482D8D08…/harness8c977a2；重启后05:53:14ready，daytime查询16857。玩家creative旁观 `(248.5,121,308.5)`。
- 平台x246..254/z304..312/y120 stone81。其上 `fill 247 121 306 250 121 309 minecraft:short_grass` 返回 **16**：放置4×4共16株矮草，空气上方留空。
- 临时owned无名默认女仆 `4710c268-b812-4b0f-95fe-1e782849d01b` spawn(252.5,121,310.5) Health20/Silent/PersistenceRequired，无工具主手空。Agent设homeMode=false、schedule=ALL、task=`touhou_little_maid:grass`。

## 实测

- 约20秒后Agent live：女仆已经移动到 `(247.51,121,309.0)`，正处于草地区域边缘；`maidTask=touhou_little_maid:grass`、`brainActivities=[core,work]`、nonCoreActivity=work、主/副手空、Health20；附近minecraft:item实体数0。
- 账本心跳后：`periodic=1, MaidTask=touhou_little_maid:grass, Schedule=ALL, HandItems=[null,null], MaidInventory=[]`，任务仍保持grass/work，没有转游荡/睡眠/其它工种。
- 清除后独立方块审计：`fill 247 121 306 250 121 309 minecraft:air replace minecraft:short_grass` 返回 **result=0**，即原16株矮草位置已无任何short_grass残留。从初始放置16到审计0，**真实清除了全部16株**，非仅目标字段变化。
- `TaskGrass` TLM原版：`canHarvest`接受矮草/花/双格植物，`harvest`调用`maid.destroyBlock(cropPos)`；无工具主手空。本次实际clear与代码路径吻合。
- 掉落观察：女仆账本MaidInventory为空，但清理回基地时玩家快捷栏slot7出现 `minecraft:wheat_seeds×2`。玩家测试期间在草地区域旁，可能拾取了矮草掉落；只能记录为环境出现2种子、来源很可能是本次清草，不把女仆自动拾取或掉率当已验证。

## 清理/副作用

- 杀临时女仆、墓碑；确认附近无minecraft:item；清平台81方块；玩家回 `(238.92,74,302.79)` creative Health20/Food20。玩家在基地附近另误拾环境红色床×1到slot8，与本次草测试无明确关系；连同slot7小麦种子2一起用vanilla `item replace hotbar.7/hotbar.8 air`清回基线。复查hotbar原始7件完整、slot7/8空、主手空。
- Agent fulllevel三真实hina e34a/0cdf/c3b1均idle/guardfalse Health40/40/104，无墓碑。停服移出测试UUID备份到artifacts，archive污染归档删除；重启clean。证据notes `RT-TASK-014-observed.txt`、`RT-TASK-014-after-archive.json`、`RT-TASK-014-PASS-latest.log`。
