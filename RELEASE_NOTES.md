# 女仆微调 · 当前版本更新说明

> 当前：**1.0.3-beta.5 主线整合＋回床/醒后回岗门修复测试版**；非Stable。请先备份并在测试存档验证。当前详细说明见[docs/RELEASE-NOTES-v1.0.3-beta.5.md](docs/RELEASE-NOTES-v1.0.3-beta.5.md)。

## 1.0.3-beta.5（2026-12-19）

在beta.4实际验证的关闭栅栏门回床基础上，把同类有限协助扩展到清醒、未睡、正在移动的女仆：仅附近3格、仅未供能栅栏门/`canOpenByHand()`手开门、静止不刷、铁/红石不碰、离开/取消/超时关回。醒后回岗诊断A414实测开同一橡木栅栏门穿回内侧并自动关门。`maidtweaks-1.0.3-beta.5.jar`244,743bytes，SHA-256 `F475A9C94CE3DFEC3F508721F02673A353C88811441989161D6E746ABEC8BD6B`。详见beta.5说明；beta.4文档保留历史回床实测。

## 1.0.3-beta.4（2026-12-19）

**修复**：不跟随家园farm女仆夜间知道要睡却卡在关闭栅栏门内直到人工开门。严格可达床探测失败不再丢弃全部候选；回床途中只对`GOING_TO_BED`女仆附近3格临时打开未供能栅栏门与玩家徒手可开的`DoorBlock`（木/铜），睡下/离开/取消/超时关回；铁门/红石不越权。实测关闭oak_fence_gate、oak_door、copper_door均到床真睡且门复关，iron_door负向不睡保持关闭。产物244,305bytes，SHA-256 `71965BD4B9C7F9A4D35E4BF22B21E4CD5F1FECA8C3CB94AE8E8D4AD29DCF6A26`，详见beta.4说明。前一节beta.3以下为历史归档。

## 1.0.3-beta.3（2026-12-19）

**下载**：[GitHub预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta.3)；`maidtweaks-1.0.3-beta.3.jar` 241,497字节；SHA-256 `0FC1E33D59F5F49D90493DEF5AF6F022BB59CC9BDF046D5E963A237FB29CD32A`。

### 新整合

- 主线`maidtweaks`快进到`e993614`，**灵魂账本**与原soul分支同提交，不再是“开发中独立功能”。
- **胶片床边复活 + 女仆默认死亡不掉落**最终实现并入主线；TLM胶片右键床边经官方API复活，默认携带背包/装备/饰品/经验等随胶片保存并清墓碑重复；原独立respawn包不再需要。
- 保留远端旧召回副本退役、账本多快照、不跟随工作锚/局部床修复、仅idle游荡0.36、MaidSpell末影腰包默认false。

### 拆分

- 本jar不再含Voxy飞行专用`preserveFlightChunkLoading`/`flightVoxySectionRenderDistance`等增量，已独立为`voxy-flight-view`实验分支（`voxyflightview`），不属于女仆子系统必需依赖。旧beta.2才含当时飞行调整。

### 验证到哪

- 已通过：离线编译、jar静态核对、新哈希单实例启动+12138旧存档加载冒烟、现有菜单/三真实女仆状态可读。
- 继承但未在本新哈希重签：beta.2九项家园实际产出、孤立床work→sleep→wake、TermBridge桥53/53。
- 仍待测：胶片真实死亡→右键床全链、物品完整/不复制；多女仆床竞争；其它原版/附属工种；高伤害/长时活跃性能/多人/视觉。不要当Stable。

## 历史归档

- **beta.2（C952F80A…）**：工作可靠性实测归档，含旧Voxy飞行；已不作为当前live或推荐叠加包。
- **1.0.3-beta及更早**：历史睡眠/跟随/游泳/交互基础说明已由当前README/KNOWN_ISSUES/CHANGELOG取代；git历史保留。MaidGuard更新见独立`maidguard`分支，不混入本包更新日志。
