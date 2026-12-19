# Linkart Refabricated · NeoForge 1.21.1 原生移植（Beta）

> ⚠️ **非官方原生 NeoForge 移植 / Beta**：基于 MIT 许可的 **Linkart Refabricated 6.2.0-1.21.1** 重写为 NeoForge。  
> 保留原作者归属；**不需要 Sinytra Connector、Forgified Fabric API 或任何 Fabric 运行库**。  
> 功能范围是“锁链右键连接/牵引/断开矿车”的核心闭环，尚非上游全部配置与边界功能的完整等价。

## 下载

- [`dist/linkart-6.2.0-neoforge.0.1.0-beta.1.jar`](dist/linkart-6.2.0-neoforge.0.1.0-beta.1.jar)
- 大小：**20,459 bytes**
- SHA256：`DF4D67D0A80FAD750F56235DC8E21333F3F6E778BC4535877FF2F52E7DB5B854`
- 环境：Minecraft **1.21.1** / NeoForge **21.1.235+** / Java 21。

## 怎么玩

1. 完全退出游戏，备份测试存档与 `mods`，将 jar 放入 NeoForge 1.21.1 的 `mods`（只建议先用在备份超平坦测试世界）。
2. 手持原版 **锁链 `minecraft:chain`**，用你平时的右键交互方式：
   - 第一次右键前车（作为车头/领车）：只选中，不消耗锁链；
   - 第二次右键附近另一辆矿车：它成为后车/从车，开始被牵引；生存模式消耗 1 根锁链，并把这根锁链记录在关联中用于断开时返还；
   - 想反向把后车变前车：先右键已有从车的领车选中“解挂”，再右键对应从车；成功后链条关系解除、后车停住并掉回记录的那枚锁链，生存模式这次操作消耗手持的 1 根锁链（与上游一致）。
3. 可选标签 `data/linkart/tags/item/linkers.json` 默认包含 `minecraft:chain`，可用数据包按 `linkart:linkers` 替换/扩展。

## 已验证行为（2026-12-20，真实 NeoForge 1.21.1 整合包）

测试在现有模组整合包中临时加入本 jar，使用现有超平坦备份和启用 Photon v1.4 的真实客户端；每次只开一个游戏窗口，结束后还原存档并移除测试 jar。

- **原生启动**：NeoForge 载入 `linkart`、Mixin 注入成功，无 FATAL、无 Linkart 相关 ERROR；不依赖 Connector。
- **真实运行烟测 12/12**：
  - 召唤两辆真实 `minecraft:minecart`，间距 3.0；生存玩家持有 `minecraft:chain x10`。
  - 第一次右键前车：SUCCESS、只选中，链仍 x10。
  - 第二次右键后车：SUCCESS，链 x10→x9；两车 NBT `LK-Follower` / `LK-Following` 及保存的 `LK-ItemStack` 均可读。
  - 后车被拉向前车，间距 3.0→**1.2007** 格并稳定保持，连接未断。
  - 尝试反向循环连接：第二次点击返回 PASS、不扣链、不覆盖原连接。
  - 反向解挂：第一次选中不扣，第二次成功解挂，链 x9→x8，双方关联 NBT 消失，测试点产生 1 个掉落实体（按保存的 `LK-ItemStack` 与返还实现应为锁链；自动观测未读到该物品实体的具体 item ID，也未做人工拾取验收）；移动原前车后原后车不再被拖走。
- **正常保存退出 + 同一 jar 重启**：两车及关联 NBT 保留；重启后把前车向前传送 2 格，后车实际移动 `+2.0` 格追到新间距 **1.2007**，证明持久化关联在重载后仍能驱动牵引。
- 日志：重启前 9,854 行、重启后 9,799 行，FATAL 0、Linkart 相关 ERROR 0。

详细记录保留在本地测试证据目录；公开分支只带脱敏说明与源码/jar，不带存档、日志、玩家信息。

## 当前范围 / 诚实边界

**已经实现并实测**

- `linkart:linkers` 锁链标签、右键选择前车/第二次指定后车、前置距离与反向/循环防护；
- 后车朝前车牵引约束与间距；弯道速度平滑/限幅相关 Mixin 已按 1.21.1 移植；
- 解挂、返还记录锁链、清除速度、两车避免互相推挤及轨道碰撞忽略链内对象；
- 关联 UUID、缓存解析与锁链物品 NBT 落盘并在正常重启后恢复牵引。

**本 Beta 暂未实现或未验**

- 上游 MidnightConfig 配置界面、`/linkart config reload` 命令、`velocityMultiplier`/`collisionDepth` 等运行时可调项；本版固定为上游默认值（pathfindingDistance 6、velocityMultiplier 1.0、collisionDepth 8、distance 1.2）。
- 上游可选 **chunkloading** 功能（默认 false，本 Beta 不提供）。
- 未做真实手动鼠标客户端观感、粒子/音效审美终审；真实服务端口径交互通过服务端 `use_block/use_entity` 等价入口完成。
- 未穷举所有矿车变种（箱/漏斗/熔炉/TNT等）、动力铁轨高速、陡坡/长弯/多车长编组、多人服务器、其他模组矿车及长期满载稳定性。已知矿车共继承 `AbstractMinecart`，但未逐一实测的变种不作保证。
- 上游版本是 `6.2.0-1.21.1`，本移植版本号 `6.2.0-neoforge.0.1.0-beta.1` 是独立 NeoForge 移植线，不与 Fabric 版同装。

请先用于备份测试世界；发现异常提供日志/复现步骤，不要直接用于未备份的重要存档。

## 测试纪律：任何时刻只允许一个 Minecraft 游戏实例

- **硬性规则**：实测期间同时只能运行一个真实的 Minecraft 游戏窗口/客户端实例。启动下一个实例前必须先正常退出旧实例，并检查实际游戏窗口与 Java 进程均为 0；新实例启动后检查实际游戏窗口为 1、其他游戏进程为 0。发现第二个真实游戏实例立即停止测试。
- 检查对象是 Minecraft/NeoForge 游戏客户端本身；远程桌面工具自绘的悬浮小窗、聊天软件浮层不属于第二个游戏实例。不得把它们混算，也不得用它们掩盖并行的第二个客户端。
- 每次实测记录：启动前旧实例数、新实例窗口/进程、测试期间检查结果、退出后实例数。验收结束必须恢复普通干净客户端；有存档改动时先备份、校验、再还原并逐文件核对哈希。

## 构建

Java 21，Gradle wrapper + NeoForge ModDev 21.1.235。源码与 jar 都在本分支：

```powershell
.\gradlew.bat jar
```

构建产物位于 `build/libs/`；本分支 `dist/` 的 jar 与 HEAD 源码对应。若需可复现验证，可用真实 NeoForge 1.21.1 客户端测试，但不要在装了 Fabric Linkart 的实例重复安装。

## 来源、许可与署名

- 上游：**Linkart Refabricated** `6.2.0-1.21.1`，原始 Linkart 作者 vini2003，社区续作/贡献者 Martmists、melontini、Flatkat、GeeTransit、rosellle 等；参考上游发布页与源码归档。
- 许可：**MIT**，完整许可与版权声明见 [`LICENSE`](LICENSE)。本分支为独立 NeoForge 重写/移植，保留原作者归属，不暗示原作者为本移植背书。
- 主要差异：Fabric API/MixinExtras 事件改为 NeoForge 事件总线与原版 `Player.interactOn` 路径；Yarn 名称转为 Mojang 官方映射；移除 MidnightConfig 运行时依赖，采用固定默认参数；上游配置/命令/可选区块加载不在本 Beta 范围内。
