# RT-TASK-021：原版 melon 工种真实破坏西瓜方块/收获瓜片与种子（2026-12-19 06:41–06:42）

## 结论

TLM原版 `touhou_little_maid:melon` 在最终当前构建下实际工作：约20秒窗口内将预置的4个成熟melon中**3个破坏**，女仆主手持有12片melon_slice、MaidInventory slot1为7个melon_seeds，任务持续melon/work、Health20。第4个melon在20秒快照仍未收完，由清理命令移除(result1)，所以本报告只声称已收3个，不冒称4/4或完整产能。

## 环境/夹具

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…；clean世界06:41:08ready。平台stone81 x246..254/z304..312/y120，玩家creative旁观(246.5,121,310.5)。
- `fill 247 121 308 253 121 308 minecraft:melon`首次放7个；随后在x248/250/252/254各`setblock ... attached_melon_stem[facing=west]`，其中三个setblock替换了同格melon，最终为**4个melon(247/249/251/253) + 每个东侧一幅朝西的attached_melon_stem**。不是自然长出的瓜，仅给TaskMelon的canHarvest条件：成熟瓜块相邻attached stem。
- 临时owned无名默认女仆 `6e599c6f-a283-4a2c-a8ab-108822249eb4` spawn(250.5,121,310.5) Health20/Silent/PersistenceRequired，主手空无工具。Agent home=false、schedule=ALL、task=`touhou_little_maid:melon`。

## 实测

- 约20秒后Agent live：女仆移动到 `(248.79,121,309.79)`，在瓜地旁；`maidTask=touhou_little_maid:melon`、brainActivities=[core,work]、nonCoreActivity=work、**主手 minecraft:melon_slice count12**、Health20；附近地面minecraft:item实体0。
- Agent save心跳后离线快照：`periodic=1, MaidTask=melon, Schedule=ALL, HandItems=[["minecraft:melon_slice",12],null], MaidInventory=[Slot1 minecraft:melon_seeds count7], maidguard_active absent`。女仆没有guard，继续瓜类工作。
- 独立世界审计：`fill 247 121 308 253 121 308 minecraft:air replace minecraft:melon` 返回 **result=1**，即当时仅剩1个melon；从最终初始4个计，**已真实收获破坏3个**。此清理动作移除最后1个未收完的瓜；不会把它们计为女仆产出。
- 12片melon_slice与7粒melon_seeds可合理对应3个西瓜的掉落并被女仆取得（主手12片、背包种子7）；未逐粒追踪原始掉落数/自动拾取顺序，不宣称精确掉率。空手无附魔/精准采集分支。
- 范围：人工放置stem+melon满足canHarvest的短窗；未测播种/生长/收割循环、自然农田寻路、长时间产能、种植物收益、其它工具附魔。

## 清理

- gamemode creative、杀临时女仆/墓碑、附近item kill0确认无掉落、清平台81（包括stems/剩余瓜已移除）、玩家回238.92,74,302.79 creative Health20/Food20主手空；hotbar原始7件完整slot7/8空。
- Agent fulllevel三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40无墓碑。停服测试备份6e59…移到artifacts，其他真实4；archive污染归档删；重启clean。证据`RT-TASK-021-observed.txt`、`-after-archive.json`、`-PASS-latest.log`。
