# 女仆微调 · 当前版本更新说明

> 当前：**1.0.3-beta.3 主线整合测试版**；非Stable。请先备份并在测试存档验证。详细发布边界见[docs/RELEASE-NOTES-v1.0.3-beta.3.md](docs/RELEASE-NOTES-v1.0.3-beta.3.md)。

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
