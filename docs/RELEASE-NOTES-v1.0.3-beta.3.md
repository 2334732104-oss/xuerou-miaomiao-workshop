# 女仆微调 1.0.3-beta.3 · 整合测试版（2026-12-19）

> 状态：**可测试的 Beta 预发布，不是 Stable。** 本版整合女仆微调主线、灵魂账本修复、胶片床边复活/女仆死亡不掉落，并把Voxy飞行专用调整拆至独立模组。

## 来源/整合

- 维持分支：`maidtweaks`，本版快进整合原`maidtweaks-soul-ledger`工作与已包含的`maidtweaks-maid-respawn`历史。
- 已包含`ffc2744`→`e905b93`→`5075b37`的最终形态：女仆死亡后由胶片携带备份，玩家用TLM胶片右键床边完成免费召回复活；`MaidFilmBedReviveHandler`复用TLM官方`itemFilm.FilmToMaid`，不再使用早期回床/祭坛设计。`MaidKeepInventoryHandler`默认将女仆携带的背包/装备等纳入胶片快照，避免死亡复制；配置`[MaidRespawn] enabled`、`[MaidKeepInventory] enabled`默认true（见docs/FILM_BED_REVIVE.md）。
- 保留`3666811`远端持久召回副本退役、`a1513d5`不跟随工作锚、idle游荡0.36、末影腰包默认false等前版内容。

## Voxy 飞行分离

- `99b00f0`、`299c894`、`7e3dcb2`的**飞行专用**调整不再编入女仆微调：移除`preserveFlightChunkLoading`、`flightVoxySectionRenderDistance`及保留原始服务端视距/拉高Voxy section距离的飞行分支。
- 三份高度优化器源文件回退到飞行调整之前的`5d55186`版本；女仆微调保留其原通用高度优化底盘，不含新独立模组的飞行视野功能。
- 独立分支/模组为`voxy-flight-view`，mod id `voxyflightview`，版本`0.1.0-beta`；见其README，独立版仅静态构建审计、未单独实机飞行，不混入本包。

## 构建与验证边界

- `jar`离线编译成功；新产物`maidtweaks-1.0.3-beta.3.jar`，241,497字节，SHA-256 `0FC1E33D59F5F49D90493DEF5AF6F022BB59CC9BDF046D5E963A237FB29CD32A`。
- 静态`javap`核对新Jar不再含`preserveFlightChunkLoading`/`flightVoxySectionRenderDistance`；独立Voxy草稿构建为`voxyflightview-0.1.0-beta.jar`，13,085字节，SHA-256 `6006FF6B78862F076E6484C35A4EB15BC9DFBFEAF1EFE20C90FE88C7E64BDACE`，包内仅独立模组类与元数据，无maidtweaks/touhou资源。
- beta.2的真实家园九项、farm换班睡眠链、TermBridge 53/53等证据保留在对应版本/报告；**beta.3仅完成代码整合与构建级核对，尚未把beta.2的全部实机结果冒称在新哈希上重跑。** 上线后应先做单实例加载/世界基线冒烟再扩大测试。
- 战斗医疗、濒死无敌脱战、队友互救换岗、玩家战斗低血急救/脱战掩护、Civilis家园守卫仍仅提案留档，未实现。
- 不发布Stable；Voxy独立版飞行实测、多女仆床竞争、其它工种、高伤害、长时活跃TPS等未关闭。
