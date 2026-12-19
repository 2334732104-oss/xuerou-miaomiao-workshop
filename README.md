# 迷上城建 × Sinytra Connector 跨加载器兼容方案

**MishangUC Connector Compatibility · NeoForge 1.21.1**

> 🧊 **已归档的历史兼容层原型 · 不再维护、不再推荐部署。** 本仓库现转入**原生 NeoForge 移植**路线，不再继续开发或依赖 Sinytra Connector/Forgified Fabric API 兼容层。这里保留的是此前官方 MishangUC 1.6.6 经 Connector 在真实 326 模组 NeoForge 1.21.1 整包中完成全量登记、代表性交互与保存重载自动验收的**历史记录、指纹清单和只读校验工具**；不是 Stable，人工终审未完成，也不含或再分发第三方 jar。已有部署可作技术参考，新项目请优先选择上游原生 NeoForge 版本或本仓库的原生移植。

## 这个分支解决什么

Mishang Urban Construction / 迷上城建（作者 SolidBlock，上游 `SolidBlock-cn/mishanguc`，LGPL-3.0-only）的 1.21.1 发布包是 Fabric 模组。本分支记录并工具化了一条**不在本地重写整个模组**的可用路线：

**NeoForge 1.21.1 + Sinytra Connector + Forgified Fabric API + 官方 MishangUC Fabric jar（原样安装）**

也就是说，模组的方块、BlockItem、BlockEntity、配方、物品栏分类、自定义工具和网络注册由 Connector 在加载期适配，使用者安装的是上游官方发布物，而不是本仓库重新打包的 jar。

本分支提供的是：**经过真实整合包实测的版本组合、安装/回滚步骤、精确指纹清单、只读校验脚本和脱敏验收记录**。

## 已验证组合

| 组件 | 验证版本 | 来源 / 许可 | 说明 |
|---|---|---|---|
| Minecraft / NeoForge | 1.21.1 / 21.1.235 / Java 21 | Mojang / NeoForge | 真实整合包运行环境 |
| Mishang Urban Construction | `1.6.6+mc1.21.1` | [Modrinth](https://modrinth.com/mod/mishang-urban-construction) / LGPL-3.0-only | 官方 Fabric jar，6,314,065 bytes，SHA256 `4EB5EDD9…A8A70BB` |
| Sinytra Connector | `2.0.0-beta.17+1.21.1` | [上游 GitHub Release](https://github.com/Sinytra/Connector/releases/tag/2.0.0-beta.17%2B1.21.1) / MIT | 翻译层；完整验收使用整包原有已安装副本 |
| Forgified Fabric API | `0.116.15+2.3.4+1.21.1` | [Modrinth](https://modrinth.com/mod/forgified-fabric-api) / Apache-2.0 | 与 NeoForge 21.1.235 配套；不能用 2.3.6 直接替换 |
| Photon | v1.4 | 第三方光影包 | **只是整车验收环境**，不是依赖、未随分支分发 |

完整文件名、大小、SHA256、官方下载 URL 与验证范围见 [`manifest.json`](manifest.json)。

### 重要版本边界

- **FFAPI `0.116.15+2.3.6+1.21.1` 不可直接用于本测试环境**：其内部模块要求 NeoForge `21.1.262+`，在 `21.1.235` 会在预加载阶段失败。本分支验证的是 `2.3.4`。
- Connector 的真实整车验收使用的是整合包内**原有已安装副本**：4,573,244 bytes，SHA256 `CA70B57D…5564F0`。上游 GitHub 正式资产为 4,573,245 bytes，SHA256 `270B2D38…D08A986`，曾用于干净加载器启动核验，未在完整 326 模组包中重跑。换用不同打包来源前请保留来源并用校验脚本确认，不要静默混用。
- 本方案不修改第三方 jar；不要把多个 Connector/FFAPI/MishangUC 版本同时堆进 `mods`。

## 如何使用

以下以 Windows NeoForge 1.21.1 实例为例；**先备份 `saves`、`config`、`mods` 和光影设置**。

1. **完全退出游戏**，确认任务管理器里没有残留 Minecraft/Java 客户端。
2. 在实例的 `mods` 目录保留与上表匹配的 Connector 与 Forgified Fabric API；若从全新环境安装，只从官方发布页取得对应版本，不用来源不明的重打包。
3. 从 Modrinth 官方页面下载 `mishanguc-1.6.6+mc1.21.1.jar`，原样放进 `mods`。不必解包、改文件或加自制桥接 jar。
4. 建议先跑只读校验：

   ```powershell
   python tools/verify_stack.py --mods-dir "<你的实例>\.minecraft\mods"
   ```

   看到 `RESULT PASS` 只说明**文件指纹与配套组合相符**，不等于游戏已经实机运行。
5. 先备份要试的存档，再用**一个**客户端启动游戏，进入一个测试世界确认加载。不要把未备份的主存档直接用于首次验证。
6. 在日志中检索：
   - `Using shaderpack: photon_v1.4.zip`（仅当你启用该光影）
   - `mishanguc` / `Sinytra Connector`
   - `RPC Serializer for registry mishanguc:`
   - 不存在 `requires neoforge 21.1.262 or above`、MishangUC 相关 `FATAL/ERROR`
7. 退出游戏即可停用：从 `mods` 移出官方 MishangUC jar、还原测试存档备份。不要通过删除原版/Connector 依赖来处理单个模组问题。

脚本也可以直接运行在已经装好的实例上；它只读取 jar 并计算哈希，不下载、不复制、不删除、不启动游戏。

## 实测证据（2026-12-20 最终复跑）

以下全部在**同一套真实整合包**（326 个原模组 + 临时加入的官方 MishangUC）、原有配置、现有超平坦存档、Photon v1.4 启用、仅一个游戏窗口的条件下完成。没有用精简环境或克隆包的结果替代真实整车结果。

| 项目 | 结果 | 说明 |
|---|---:|---|
| 启动与进入现有存档 | PASS | 唯一客户端、Photon 实际启用、integrated server 进入现有超平坦；MishangUC 与 Connector 真实加载 |
| 运行日志 | PASS | 重启前 33,228 行 + 重启后 9,690 行；FATAL 0、MishangUC 相关 ERROR 0；全包原有无关告警不作“全包零告警”宣传 |
| 全量物品登记 | 1134 / 1134 实注册物品 | 对上游 jar 的 1161 个 item 模型名逐个实测；27 个是工具状态变体图标，不是独立注册 ID |
| BlockItem `setblock` | 1112 / 1112 | 所有非工具、实际注册的方块物品 |
| 方块状态文件对应 ID | 1732 / 1732 | 全部通过实际 `setblock`，随后清回空气并读回；不等于对每个 state 组合做完整玩法矩阵 |
| 内置配方 | 1228 / 1228 | `take`/`give` 验证真实注册可授予；直接 `give` 对已解锁配方返回 0，不能误判为缺失 |
| 运行烟测 | 114 / 114 | 42 类物品实际持有、30 类方块写入/读回/清理、8 项生存真实右键放置 |
| 生存放置与物耗 | 8 / 8 | 道路、自动标线、染色混凝土/纯色块、玻璃栏杆、灯、立牌；全部 16→15、Health 20、预期 MishangUC 方块存在 |
| 自定义工具 | 7 / 7 | `road_tool` 画自动标线/再解析回普通路；对非道路拒绝；`id_checker_tool` 真实执行 |
| BlockEntity / 旋转工具 | 5 / 5 | 染色混凝土生存落地自动取色，NBT `color=8368696`；`rotating_tool` 将染色楼梯朝北→朝东 |
| 同包正常重启持久化 | PASS | 染色方块、颜色 NBT、旋转后的朝向、玩家生存模式与手持旋转工具均保留 |
| REI 可检索 | PASS | REI 搜索 `road_block` 可显示“道路方块 / `mishanguc:road_block` / 6 个组件 / Mishang Urban Construction`。纯文本 `mishanguc` 在该版本不作为命名空间匹配；早期“REI 未收录”误判已撤回 |
| 真实存档还原 | PASS | 407 文件 / 155,601,799 bytes，逐文件 SHA256 与跑前备份零差异；临时包移出，原 326 模组恢复 |

更细的验证范围、纠错记录和未验边界见 [`VALIDATION.md`](VALIDATION.md)。原始日志与截图含作者私有整合包环境，不随公开分支发布。

## 可以据此声称什么

**可以**：这条 Connector + FFAPI 路线在本配套 NeoForge 1.21.1 整包上，已经证明能承接官方 MishangUC 的**方块/物品/BlockEntity/配方注册与代表性真实运行交互**；不是“只能加载一个空壳”。

**不可以**：
- 不代表任意 Fabric 模组、任意 Minecraft/NeoForge/Connector 版本都自动兼容；
- 不代表本仓库从零实现了跨加载器，或完成了完整原生 NeoForge 重写；
- 不代表已穷举所有客户端视觉、全部工具/状态组合、专用服务器与多人场景；
- 自动化尚未完成真实手动左键长按挖掘/掉落拾取链路的终审，人工外观、手感、配方浏览与长时间稳定性仍由作者回机判断。

## 回滚与安全

- 改动前备份 `mods` 与存档；版本不对时整包回滚，不用“再多装一个 jar”掩盖冲突。
- 本分支不提供可执行 jar、不接管游戏进程、不写入账号凭据、不改动第三方包。
- 若出现启动失败：先完全退出唯一客户端 → 移出临时 MishangUC jar → 确认 Connector/FFAPI 版本未被升级到不匹配组合 → 还原存档备份后重启。
- 自动实机验证通过 ≠ Stable。本分支没有 GitHub Release，也不提供第三方二进制下载。

## 来源与许可

- Mishang Urban Construction：SolidBlock，上游 `SolidBlock-cn/mishanguc`，本项目未修改或重新分发其 jar；许可 LGPL-3.0-only。
- Sinytra Connector：Sinytra 项目，MIT；Forgified Fabric API：Sinytra / FabricMC，Apache-2.0。
- 本分支原创的说明、清单和只读校验脚本沿用仓库 MIT 许可（见 [`LICENSE`](LICENSE)）。第三方名称仅用于说明兼容对象，不代表其作者对本分支的认可或背书。
