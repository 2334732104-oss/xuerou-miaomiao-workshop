# 迷上城建 NeoForge 原生实验切片（0.1.1-alpha）

> 🧪 **仅供试验/留档的部分原生移植，不是完整 Mishang Urban Construction**  
> 非官方、非上游发布；原作者 SolidBlock，上游 [`SolidBlock-cn/mishanguc`](https://github.com/SolidBlock-cn/mishanguc) `v1.6.6`（commit `625c9e6264ab9c5417362e598c765ce531a2ac2d`），LGPL-3.0-only。本分支的修改由 Serina 制作，未获上游背书。

## 这个分支是什么

把上游的 **三个普通整块道路** 用 NeoForge `DeferredRegister` 原生注册到 Minecraft 1.21.1 / NeoForge 21.1.235，方便想在 NeoForge 里只铺基础道路的人先行试用：

- `mishanguc:road_block`：普通沥青道路方块；
- `mishanguc:road_filled_with_white`：填满白色的道路；
- `mishanguc:road_filled_with_yellow`：填满黄色的道路。

三者是简化实现：普通 `Block` + `BlockItem`，加入原版“建筑方块”创造标签，复用上游对应 blockstate、方块/物品模型、三个原始贴图与配方/掉落物/语言条目。**不是把上游完整 `RoadBlock`/连接状态接口、自动标线、染色、告示牌、灯、栏杆、工具或方块实体迁过来了。**

> 想体验官方完整内容，请看本仓库的 [`mishanguc-connector`](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/mishanguc-connector) 分支：用现有 Sinytra Connector + FFAPI 原样加载官方完整 Fabric jar。那是另一条路线，与本分支的原生三块切片不要混装。

## 下载物与对应源码

| 项目 | 内容 |
|---|---|
| 试验 jar | [`dist/mishanguc-1.6.6-neoforge.0.1.1-alpha.jar`](dist/mishanguc-1.6.6-neoforge.0.1.1-alpha.jar) |
| 大小 / SHA256 | 75,979 bytes / `50E3C12725C2C2EFB0C00003B8FEC927024DE58DE75AA4D18FB0FF5C86B067AB` |
| 对应源码 | 本分支的 `src/`、`build.gradle`、`gradle.properties`、Gradle wrapper；jar 由该树构建 |
| 许可 | LGPL-3.0-only，完整文本见 [`LICENSE`](LICENSE)；保留上游版权/归属 |

本分支公开源码的目的之一就是满足 LGPL 对对应源码的要求：拿到 jar 的人可以在同一分支取得用于构建它的完整修改后源码与许可。构建环境：Java 21、Minecraft 1.21.1、NeoForge 21.1.235（Gradle wrapper，离线构建依赖缓存需自备）。

## 已实测范围（历史本地验收）

测试只在一套现有超平坦世界备份上进行，未使用主线长期存档；测试后已恢复备份并移除生产 `mods` 中的候选 jar。

- 同 jar 在 Minecraft 1.21.1 / NeoForge 21.1.235 加载并进入世界；三个方块 ID 均能 `setblock` 并被 `execute if block` 命中，白/黄物品实际进入快捷栏/背包并可清理。
- 真实生存右键放置：白色道路使手持数量 16→15，落在世界；黄色道路同样 16→15，生命保持 20。
- 保存退出、用同一个 0.1.1-alpha jar 重新启动后，两个已放置道路方块仍存在并匹配预期 ID。
- 另一次 0.1.0-alpha 单普通沥青路切片曾验证真实创造/生存放置、配方识别与破坏后掉落实体；本分支分发的版本是 **0.1.1-alpha 三块切片**。

**未验/边界**：真实持续左键挖掘耗时与拾取、工作台 GUI/配方书视觉、创造标签截图、专用服务器/多人、与其他 NeoForge 模组的完整矩阵；长时间/大规模存档稳定性未验。不要直接用于未备份的重要存档，不标 Stable。

## 安装与回滚

1. 完全退出游戏并备份 `mods` 与测试存档。
2. 将本分支 `dist/mishanguc-1.6.6-neoforge.0.1.1-alpha.jar` 放入 NeoForge 1.21.1 / 21.1.235 实例的 `mods`。
3. 只启动一个测试客户端，用**超平坦测试世界**确认三个方块可用。
4. 卸载：退出游戏移出 jar；测试污染的世界用跑前备份恢复。不要用它覆盖官方完整 Fabric 版本或 `mishanguc-connector` 方案。

## 开源与归属

- 上游 Mishang Urban Construction：SolidBlock，LGPL-3.0-only；本分支保留 [`LICENSE`](LICENSE) 与源文件中的原作者归属，修改部分同样按 LGPL-3.0-only 提供。
- 本分支只含实现三个普通整块道路所需的有限上游源码数据/贴图与配方，不是完整上游发布包，也未在本分支重新分发官方完整 jar。
- 如果你需要的是“市面可用的完整 1.21.1 功能”，优先使用 `mishanguc-connector` 的官方包兼容方案；本分支的价值是提供一个可编译、可测试、来源透明的原生 NeoForge 小切片起点。
