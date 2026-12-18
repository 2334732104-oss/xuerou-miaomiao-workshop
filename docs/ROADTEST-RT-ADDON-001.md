# RT-ADDON-001：附属 maid_useful_task:maid_tree 真实砍倒生成橡树，4根橡木入背包（Round54，2026-12-19 07:16–07:17）

## 结论

首个附属工种取得真实世界/库存产出实证：`maid_useful_task:maid_tree`（女仆实用任务1.4.2）在最终当前构建下，临时女仆用主手铁斧在约20秒内把 `/place feature minecraft:oak` 生成的真实橡树主干 **4根oak_log全部移除**，心跳快照女仆背包实际含 **oak_log×4**，铁斧保留主手、任务保持maid_tree/work、Health20。其余掉落物记录见污染说明，不把全部副产物都强行归因。

## 环境/夹具

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…/harness；clean世界07:16:18ready。大头平台stone323 x240..258/y120/z300..316，玩家creative旁观246.5,121,312.5。
- 在中心 `(249,120,308)`放grass_block后执行 **`place feature minecraft:oak 249 121 308` 返回result1**，由原版worldgen真实生成橡树。启动前逐格 `execute if block 249 y 308 #minecraft:logs`：y121/122/123/124均true、y125..132false，确认主干4根原木。生成后Agent粗查实体时附近已有1个minecraft:item（来源/内容未查明，见下）。
- 新临时owned无名默认女仆 `358e7830-2d2f-480c-bbce-17d2cc357e0f` spawn251.5,121,308.5 Health20/Silent/PersistenceRequired；vanilla item replace mainhand `minecraft:iron_axe 1`，Agent确认铁斧。Agent home=false、ALL、task=`maid_useful_task:maid_tree`返回True。

## 实测

- 约20秒后逐格再查x249/z308 y121..124的oak_log：**全部不再存在（remaining y列表为空）**。初始4根真实生成的橡树原木全部被移除，实际树木主干被砍倒，不是状态扫描。
- Agent live：女仆移动到 `(245.25,121,302.76)` 在平台周围工作，`maidTask=maid_useful_task:maid_tree`、brainActivities=[core,work]、nonCoreActivity=work、主手 `minecraft:iron_axe count1`、Health20；附近groundItems=[]。
- Agent save心跳离线账本：`periodic=1, MaidTask=maid_useful_task:maid_tree, Schedule=ALL, HandItems=[["minecraft:iron_axe",1,Damage=null],null], MaidInventory=[Slot0 oak_log×4, Slot1 stick×6, Slot3 oak_sapling×1, Slot4 crittersandcompanions:acorn×2], maidguard_active absent`。任务保持work，斧头主手仍1把，无guard标记。
- **oak_log×4与独立观察到的主干4根从存在→消失精确对应**，属于真实工具/寻路/破坏/掉落拾取链路产出。`stick×6/oak_sapling×1/acorn×2`可能是砍树叶/原木的掉落，但启动前附近已有一个来源未明的minecraft:item且女仆可能在约20秒中拾取，不能把这些副产物数量全部独占归因；不把acorn（来自crittersandcompanions）当原版橡树必然掉落保证。Damage null不声称工具零磨损/精确耐久。日志/掉落未逐tick采样，没有精确砍伐耗时或效率结论。

## 清理与边界

- kill临时女仆/墓碑、测试区item kill0（女仆已拾完所有附近掉落）；`fill 240 121 300 258 140 316 air replace`清理树冠/残余（result1），随后 `fill 240 120 300 258 120 316 air replace`清323块大头平台。玩家回238.92,74,302.79 creative Health20/Food20主手空；hotbar原7件完整slot7/8空，无误拾。
- fulllevel三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40无墓碑。停服TLM备份仅四真实无新增；污染archive归档删，重新拉起clean。证据`RT-ADDON-001-observed.txt`、`-after-archive.json`、`-PASS-latest.log`。
- 范围：仅原版橡树、铁斧、开放平台自然生成树、单次短窗；未测其它树种/大体积树/斧报废/工具切换/边界高度/领地/掉落全清单/长期自动种林。总账将maid_tree从state-only升为真实产出，实际产出工种15→16，附属实际生产不再为0但其余附属仍未签核。
