# 光速船 (Lightspeed Boat) — 1.21.1 NeoForge WIP 分支

> ## 🧪 未经实机验证（WIP 骨架，仅供 ideas 参考与留档；不是可用成品，不发布 jar）
>
> 本分支是 [Lightspeed Boat](https://github.com/yezhiyi9670/lightspeed-boat)（作者 yezhiyi9670，MIT）的 **Minecraft 1.21.1 NeoForge 移植骨架**。
>
> **目前尚未完成实机验证，也没有发布可用 jar；请不要用于正常存档或长期游玩。**
>
> 当前只完成了核心摩擦 mixin 的初版近似与配置骨架；与上游 1.18.2 的行为对齐、驱动/转向限制、完整状态机、客户端/服务端同步和实机测试都还没有完成。
>
> - **归档定位**：公开发出是为了留档与收集 ideas，不要求拿来即用、不作为稳定/测试版成品推荐；仓库 CI 仅证明 Gradle 编译与打包能跑通，不等于游戏内可用。
> - **分支来源**：2026-12-06 从当时仓库早期主页索引（`main` 的 `605e76c` 一带）切出的独立 WIP 分支（`ff60692`），上游为 yezhiyi9670/lightspeed-boat（MIT，1.18.2 Architectury）；2026-12-18 补充未验证声明与 CI gradlew 权限修复（`b3f9e9f`、`b80d60e`）。与原作者无隶属关系。
> - **已写出的东西/计划改进**：NeoForge 1.21.1 工程、`LightspeedConfig` 配置骨架、`BoatMixin` 摩擦初版近似；目标是在对齐原版蓝冰船约 72.73 格/秒（约 262 km/h）行为的基础上，未来再实现半砖平滑导向、切线滑移与居中回正。
> - **潜在问题**：仅编译过、从未进入游戏；mixin 注入点与映射可能失效或导致崩溃/异常行为；摩擦近似不等价于上游；`allowPlayerDrive/Turn`、完整状态机、双端同步均缺失；半砖平滑等均为规划未实现。详见 [KNOWN_ISSUES.md](KNOWN_ISSUES.md)。

## 当前状态

- 已有：NeoForge 1.21.1 Gradle 工程、`LightspeedConfig`、`BoatMixin` 初版（台阶/气泡柱上的摩擦处理近似）
- 尚未完成：
  - 与原版光速船逐条对齐的进入条件、速度上限、摩擦与操控规则
  - `allowPlayerDrive` / `allowPlayerTurn` 配置与行为
  - 客户端/服务端同步与多人验证
  - 实机验证（台阶加速、气泡柱/活板门、速度上限、运输船、真实存档测试）
  - 文档中已规划的半砖轨道平滑上下坡、弹性居中、切线导向增强（**尚未实现**）
- 当前不发布 Release jar；分支仅作代码预览与后续开发基线

## 后续目标（规划中，尚未实现）

在保持原版光速船行为一致的前提下，把半砖轨道升级为更平滑的速滑系统：

- 连续非线性上下半砖高差，过渡时不损失水平速度
- 半砖缓弯/对角线轨道的平滑切线与自动居中
- 仍由水流/外力给初速度，默认速度上限对齐原版蓝冰船（72.73 格/秒，约 262 km/h）
- 只在船经过时触发，半砖平时仍是普通建筑方块；不额外加载远处区块

## 配置（当前骨架）

`config/lightspeedboat-common.toml`：

`§toml
[lightspeed]
threshold = 2.4
slabHeightMin = 0.4999
slabHeightMax = 0.5241
lightspeedDrag = 0.0
maxLightspeed = 72.73
requireLevitating = false
`§

## 构建（仅验证编译，不等于实机可用）

`§bash
./gradlew build
`§

产物位于 `build/libs/`；**构建成功不代表已实机验证**。

## 许可与署名

- MIT，基于原作者 **yezhiyi9670** 的 [Lightspeed Boat](https://github.com/yezhiyi9670/lightspeed-boat)（MIT）
- 本分支为 1.21.1 NeoForge 移植预览，与原作者无隶属关系
