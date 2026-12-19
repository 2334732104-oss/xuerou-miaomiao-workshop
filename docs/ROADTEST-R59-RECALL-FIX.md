# R59/R60：未加载铃召回远端持久副本复活缺陷修复与跨重启验证

## 缺陷

R56重复回归发现未加载召回后出现额外同tag女仆。R58带日志诊断探针确认召回函数单次只创建一个目标UUID，但远端保存实体在以后重新加载时复活。归档账本坐标可能滞后，因此只用recorded X/Z清投影失败；须同时取live/dormant弱句柄实际chunkPosition hints。

## 修复 `3666811`

`MaidSoulArchive.recall`新增`purgeRecordedStoredCopies`：在transfer保护下用recorded坐标及live/dormant实际chunk hints调用完整`getChunk`，扫描同UUID的已加载/从盘加载实体并discard；创建新权威副本add后`destination.save(null,true,true)`持久化。原二进制备份保留，不影响正常TLM其他UUID实体；不在真实女仆列表上做粗暴批量删除。

## 验证

- 候选jar SHA-256 `F18BA1B5793DFE14A2188ECFB49A262D5ADD55372583B8D0A16FEC3B14FC2085`，已部署live。
- `soul_ledger_regression.py`完整重跑：**exit0，48/48 PASS，runtime remnants=0**。日志两次`retired 1 stored projection(s)`；vanilla tagged=0、total=3。
- 召回后传送玩家至4200.5重载远端：vanilla tagged=**0**；Agent列出真实c3b1及三只tag空`touhou_lost_maid:attack_player`敌对生物（与EntityMaid同类型，不应当作副本或误删）。
- 正常退出保存、污染archive归档删后重启；07:57:13 ready，live hash仍F18…；vanilla tagged=**0**、total=**3**。Agent fulllevel三真实e34a/0cdf/c3b1 idle/DAY，home true/true/false，guardfalse，Health40/104/40；无墓碑。玩家基线creative20/20 main空slot7/8空。Agent save离线账本Accounts1/Maids3，三真实State0 Gen1。未再出现测试UUID或复活副本。

## 残余与发布状态

修复解决了本轮可复现的远端持久副本复活；仍有独立观察：R56污染期间Agent列表漏列vanilla已计数的tagged实体，候选通过阶段的查询正常但未据此断言该问题永久修复；跨维度旧副本复活专测、损坏/离线区块恢复、多人并发召回仍未做。Stable仍HOLD；候选为修复构建，发布前需继续门禁回归。此前R55就绪报告中的旧MaidTweaks hash57FE…已被本候选F18…取代，其余三产物hash不变；原57FE备份可回滚。

## Round64 追加：跨维度旧位置重载复核

R62强化回归正常重启后（08:05 ready，overworld tagged0/total3），在候选F18…上对跨维召回测试曾使用的下界坐标做独立重载：`execute in minecraft:the_nether run forceload add 100 100`成功，等待后 `execute in minecraft:the_nether if entity @e[type=touhou_little_maid:maid,tag=mt_agent_reg]` 返回 **result=0**；该维度全体EntityMaid计数4(含不带测试tag的自然/敌对实体，未把它们当测试副本)。随后 `forceload remove 100 100`成功，主世界全体仍result3。故跨维召回后旧下界位置强制重载未复活测试副本；仍未模拟损坏区块/多人并发。
