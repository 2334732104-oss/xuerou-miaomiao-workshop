# RT-TASK-020：原版 snow 工种真实清除16层薄雪（2026-12-19 06:36–06:37）

## 结论

TLM原版 `touhou_little_maid:snow` 在完整当前修复组合下**实际寻址并清除预置16层 snow[layers=1]**：初始fill放置result16，约20秒后独立审计同区域已无snow层（result0），任务保持snow/work、无工具主手空、Health20。另获一个真实方块清除产出工种，实际效果实证从10增至11项。

## 环境/夹具

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…；clean世界06:30后保持运行/06:35审计ready。高空平台stone81 x246..254/z304..312/y120，玩家creative248.5,121,308.5旁观。
- `fill 247 121 306 250 121 309 minecraft:snow[layers=1]` 返回 **16**，实际放4×4薄雪层。
- 临时owned无名默认女仆 `898a2d8a-309f-470c-ba33-a885ee6f0e7f` spawn252.5,121,310.5，Health20/Silent/PersistenceRequired；无工具主手空。Agent home=false、schedule=ALL、task=`touhou_little_maid:snow`。

## 实测

- 约20秒后Agent live：女仆移动到 `(251.36,121,305.48)`，位于平台雪区附近；`maidTask=touhou_little_maid:snow`、brainActivities=[core,work]、nonCore=work、主/副手空、Health20；附近minecraft:item实体0。
- 心跳后账本：`periodic=1, MaidTask=touhou_little_maid:snow, Schedule=ALL, HandItems=[null,null], MaidInventory=[]`，任务保持snow/work，无guard标记。
- 独立方块审计 `fill 247 121 306 250 121 309 minecraft:air replace minecraft:snow` 返回 **result=0**：原16格薄雪已全部清除。真实清除16/16与世界状态吻合。
- TLM `TaskSnow`为IFarmTask：canHarvest仅SnowLayerBlock，harvest按工具情况destroyBlock；本次无工具空手，观察到全部雪层消失但女仆/附近无雪球掉落、账本库存空，符合空手清雪可能不掉落或无拾取；不声称雪球收益。只测snow[layers=1]开放石台单次，不覆盖自然积雪群系/多层堆雪/铲子耐久/雪球回收。

## 清理

- 杀临时女仆/墓碑，附近item kill0确认无掉落残留，清平台81方块（雪已清空），玩家回238.92,74,302.79 creative Health20/Food20主手空；hotbar原7件完整slot7/8空。
- Agent fulllevel三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40，无墓碑；环境自然积雪未被触碰（只在测试平台fill/replace）。停服移出测试898a…备份，archive污染归档删，重启clean。证据`RT-TASK-020-observed.txt`、`-after-archive.json`、`-PASS-latest.log`。
