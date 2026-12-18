# RT-TASK-009：原版点火把 torch 工种真实放置/消耗产出验收（2026-12-19 05:01–05:03）

## 目的

补上 RT-SWEEP-001 只证明torch进入WORK的空白：给女仆真实火把与黑暗环境，验证TLM原版`TaskTorch`实际寻址、放置方块、消耗背包物品，而不只看任务字段。环境MaidTweaks follow-only-idle 57FE2F3E…、Maidguard beta.5 1FB798AE…、TermBridge FE25B4B6…。

## 夹具

- 记录测试前 `time query daytime`=11148；之后 `time set midnight`=18000，结束恢复11148。
- 高空受控平台：石头单层81块 `(x246..254,z304..312,y120)`；玩家creative在`(248.5,121,308.5)`旁观。
- 临时 owned无名默认女仆 `b10d3fa3-5cc7-4db7-b449-0867e3c9bb13`，spawn `(250,121,308)`，Health20/Silent/PersistenceRequired，通过spawn NBT `MaidInventory:{Items:[{Slot:0b,id:"minecraft:torch",count:16b}]}` 提供16支火把。
- Agent设 homeMode=false、schedule=ALL、task=`touhou_little_maid:torch`。不拿火把在主手，确实验证TLM从背包取用；无外部提供照明/替换物品。

## 实测证据

- 等待22秒后Agent live：位置 `(254.3644697,121.0,310.4983495)`，`maidTask=touhou_little_maid:torch`，brainActivities=[core,work]，nonCore=work，主手/副手空，Health20，sleeping=false。她从出生点移动到平台边缘附近，实际处于torch工作任务中，没有去睡。
- 同时Agent save后离线账本快照：`state=0 gen=1 periodic=1 MaidTask=touhou_little_maid:torch, HandItems=[null,null], MaidInventory=[Slot0 minecraft:torch count10]`。**16→10，实际消耗6支火把**。TLM `MaidTorchPlaceTask.start` 只有找到暗处目标并 `world.setBlock` 后才shrink(1)，因此代表放置6次，而非普通丢弃（主副手均空、背包保留10）。
- 独立方块计数：清场命令 `fill 246 121 304 254 123 312 minecraft:air replace minecraft:torch` 返回 **result=6**，在平台上方指定区域实际找到并移除6个火把方块，与16→10完全一致。真实产出/耗材/放置互证。
- 范围：仅原版TaskTorch在开放高空石台、午夜黑暗、ALL日程、无主人干扰的短窗实际产出通过；不等同所有地形/已有光源阈值/库存不足/多女仆争放/白天/睡眠冲突已验收。

## 清理/副作用

- 已先移除6火把、恢复time=11148（玩家白天基线），gamemode creative，杀临时女仆/墓碑，fill air清平台81及上方，回玩家`(238.92,74,302.79)` creative Health20/Food20主手空。午夜期间真实e34a曾按TLM日程尝试走床，日志有多条 walks to bed；恢复白天后日志gave up back to idle，并持续被vanilla selector/账本确认ACTIVE。
- 观察局限：Agent `state`用当前level半径查询，本次真实女仆在基地附近游荡/跟随时偶发一次只返回其中两只且不同采样缺失对象变化；vanilla `execute if entity e34a…`返回1，离线账本显示e34a/c3b1/0cdf全部ACTIVE Health40/104/40、位置均在基地范围。因此不把Agent列表瞬态缺失当女仆丢失；若后续要把Agent作为唯一签核仪表，应扩展为持久化账本交叉校验或全维已加载实体查询。
- 停服无新增测试备份目录/仅四真实，污染账本归档删除；重新拉起clean。证据notes `RT-TASK-009-observed.txt`、`RT-TASK-009-torch-count.txt`、`RT-TASK-009-after-archive.json`、`RT-TASK-009-PASS-latest.log`。
