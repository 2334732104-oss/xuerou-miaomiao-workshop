# RT-TASK-022：原版 cocoa 工种真实收获/补种，世界成熟可可果从预置3个变为9个（2026-12-19 06:45–06:46）

## 结论

TLM原版 `touhou_little_maid:cocoa` 在最终当前构建下产生真实农业世界效果：初始只预置了3个age=2成熟可可果，女仆无携带任何豆子；约20秒后她停在丛林原木旁继续cocoa/work，背包/主手为空、地面无可拾取掉落，而独立 `fill … air replace minecraft:cocoa` 实际清出/计数 **9个可可果**。仅靠初始3株成熟果的掉落才能在无外源豆条件下扩种到9株，说明发生了真实收获与补种再利用。**未逐帧记录收获/补种中间态，故不宣称精确收获次数或9个的完整转化账。**

## 环境/夹具

- live MaidGuard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…；clean世界06:45:46ready。平台stone81 x246..254/z304..312/y120，玩家creative旁观(246.5,121,310.5)。
- 人工放3根 `minecraft:jungle_log` at (248/250/252,121,308)，对应北面放 `minecraft:cocoa[age=2,facing=south]` at (248/250/252,121,307)。每处 `execute if block … cocoa[age=2]` 返回1，初始仅此3果，无其它可可。
- 临时owned无名默认女仆 `f0342e1f-edd4-4269-b292-3c031086a9a2` spawn(250.5,121,310.5) Health20/Silent/PersistenceRequired，主手空、MaidInventory空，无任何可可豆。Agent home=false、schedule=ALL、task=`touhou_little_maid:cocoa`。

## 实测

- 约20秒后Agent live：女仆位于 **`(250.69,122.0,307.69)`**，正站在中间丛林原木顶/旁工作；`maidTask=touhou_little_maid:cocoa`、brainActivities=[core,work]、nonCoreActivity=work、主/副手空、Health20；附近minecraft:item实体数0。
- 心跳后离线账本：`periodic=1, MaidTask=cocoa, Schedule=ALL, HandItems=[null,null], MaidInventory=[], maidguard_active absent`。女仆未携带成品豆，工作面在木桩周围，任务持续。
- 独立世界计数清理：`fill 246 121 305 254 121 310 minecraft:air replace minecraft:cocoa` 返回 **result=9**。该命令只替换cocoa方块，不含jungle_log/平台。
- 初始明确只有3个，外源无豆；TLM `TaskCocoa.canHarvest`为age≥2的COCOA，且任务支持补种。女仆空背包仍将世界可可数净变为9，与“采收成熟果→获得可可豆→在相邻原木新增多面补种→库存耗尽，最终9株”的农业循环一致。未保存中间帧/每株掉落数，因此只以初始3→最终9及空库存为硬证据，不把9说成纯新增收获9粒或持久产量。
- 范围：人工jungle_log/成熟cocoa、白天开放石台、单女仆短窗；未测自然丛林、生长等待、长期持续产出、工具附魔、掉落精确数值。

## 清理

- cocoa已全移除(result9)，随后kill临时女仆/墓碑/附近item0、fill air清平台81+3 logs共84、tp回238.92,74,302.79 creative Health20/Food20主手空；hotbar原始7件完整slot7/8空。
- Agent fulllevel三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40无墓碑。停服TLM备份仅四真实（短测无新增目录），污染账本归档删，重新拉起clean。证据`RT-TASK-022-observed.txt`、`-after-archive.json`、`-cocoa-latest.log`。
