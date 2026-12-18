# Terminal Bridge (termbridge) · 本地开发调试桥

> ## 状态：🔧 开发工具 · 自用可用（不是游玩模组，也不是给普通玩家的稳定版成品）
>
> - **性质**：Minecraft 1.21.1 NeoForge 的**客户端开发/自动化辅助模组**，自 2026-12-15 起用于本地单人整合包的自动化验证（包括拼装船座位数值实测）。它不改变玩法内容，单独安装不会增强女仆/船/飞机等模组。
> - **分支来源**：独立 orphan 分支 `termbridge`（无父提交），源码与 Gradle 工程来自本地自研 `termbridge` 目录；不来自任何第三方模组，也不从 maidtweaks 分支切出。主仓 `main` 仅登记入口。
> - **解决的问题/改进**：原先操控后台运行的 Minecraft 需要切焦点；本工具让本地终端通过 `config/termbridge/command.txt` 排队命令，无需抢占前台即可查询客户端状态、打开单人世界、执行服务端指令或请求正常退出。0.1.0 后续加固了轮询与异常日志，使命令结果写回 `status.log`。

## 命令格式

在游戏实例的 `config/termbridge/command.txt` 中写入（每行一条，模组每 10 客户端 tick 轮询一次并消费文件）：

| 行 | 行为 |
|---|---|
| `open <存档目录名>` | 在标题界面打开单人世界；若世界尚在加载则排队 |
| `status` | 把当前 Screen、维度、玩家坐标、integratedServer/world 状态追加到 `status.log` |
| `cmd <指令>` | 在 integrated server 执行原版/模组服务端指令（支持不带 `/`）；结果 `ok/result` 写入日志 |
| `ccmd <指令>` | 以本地玩家身份通过客户端连接发送指令（仅当已有玩家/连接） |
| `quit` | 请求 `Minecraft.stop()`；由游戏正常保存退出 |

输出位于 `config/termbridge/status.log`，同时写日志 `[termbridge]`。

## 构建

需要 MC 1.21.1 / NeoForge 21.1.235 / Java 21；本地用 Gradle 8.11 离线 `jar` 构建。仓库内 `dist/termbridge-0.1.0.jar` 为按分支源码重新构建的留档包；本机 live 正在运行的 7,505 字节构建与它在解包后逐文件 SHA-256 相同（仅 zip 元数据不同）。

## 安全边界与潜在问题（请认真看）

- **这是执行器型开发工具**：任何能写 `config/termbridge/command.txt` 的本地进程都能触发服务器指令或让游戏退出。**不要装在公共服客户端、共享电脑或不受信任的环境**；它只面向本机单人开发/测试。没有网络端口、没有认证或权限提升，但也不应暴露给不可信本地用户。
- 仅客户端安装；只支持**单人 integrated server**（`getSingleplayerServer()`），不适用于专用服务器/普通多人。
- 命令按文本行解析，不支持复杂多行/引号转义；`open` 只在无世界/标题界面有效，加载中会排队但不会跨界面强抢焦点。
- **执行 `quit` 前请确保游戏已保存或允许正常停止**；强制结束进程/崩溃不在工具保障内。测试脚本应自行清理临时实体。
- 轮询周期为 10 客户端 tick，`server.execute`/`mc.execute` 异步，写回顺序可能晚于写入下一命令；自动化脚本需读取 `status.log`/日志确认结果而不是盲发。
- 版本与 MC/NeoForge 映射绑定（1.21.1 / 21.1.235 联测）；升级后客户端事件/API 可能需要适配。非面向普通玩家，不承诺跨版本兼容。

## 0.2.0 开发中：结构化 Agent API（无画面自动化测试）

除人读的 `command.txt/status.log` 外，TermBridge 现在提供机器可读的本地文件协议，供测试脚本/芹娜直接模拟玩家行为并断言服务端结果。**它仍只属于本地开发工具，不进入任何玩法模组的正式包。**

- 请求：写 `config/termbridge/agent-request.json`（UTF-8 JSON，单请求单响应）。
- 响应：轮询读取 `config/termbridge/agent-response.json`（临时文件原子替换）。`id` 原样回传，`ok` 布尔，成功时 `data`，失败时 `error`。
- 一次只处理一个请求；客户端每 10 tick（约 0.5 秒）检查请求，真正的动作在 integrated server 线程执行。脚本需等待响应出现/更新，不要盲发下一请求。

请求示例：

```json
{"id":"smoke-1","action":"state","radius":8,"type":"touhou_little_maid:maid","tag":"optional"}
```

支持动作（0.2.0 首版）：

| action | 参数 | 行为 |
|---|---|---|
| `state` | 可选 `radius`(默认8)、`type`、`tag` | 只读返回 tick、玩家 UUID/名/维度/坐标/朝向/血量/模式/选中快捷栏/主副手/快捷栏9格/护甲/脚下方块，以及范围内实体 UUID、类型、tags、位置、血量、主人 UUID、手持/护甲。 |
| `select_slot` | `slot`: 0..8 | 设置玩家当前快捷栏选择，返回主手。 |
| `look_at` | `x`,`y`,`z`（可省默认玩家自身） | 计算 yaw/pitch 并通过 ServerPlayer 连接同步观察方向。 |
| `use_block` | `x`,`y`,`z`,可选 `face`(默认up)、`hand`(main/off) | 调用 `ServerPlayerGameMode.useItemOn`，走真实方块右键/`PlayerInteractEvent.RightClickBlock` 服务端入口；返回 consumesAction/result/选择后手持。 |
| `use_item` | 可选 `hand` | 调用 `ServerPlayerGameMode.useItem`，走真实物品右键 use 入口；返回结果与手持。 |
| `use_entity` | `uuid`,可选 `hand` | 调用 `ServerPlayer.interactOn(entity, hand)`，走实体交互入口。 |
| `attack` | `uuid` | 调用玩家真实攻击。 |
| `save` | 无 | `server.saveEverything(false,true,true)`，用于把账本等 SavedData 落盘后离线核对。 |
| `maid_tasks` | 无 | 通过软反射调用当前运行环境 TLM `TaskManager.getTaskIndex()`，列出原版及所有附属注册的 `IMaidTask` UID 与实现类。0.2 路试扩展；TLM 变更时返回错误而非使 TermBridge 崩溃。 |

**路试可观测扩展（2026-12-19 03:04）**：对 TLM `EntityMaid`，`state` 的每个 maid 额外软反射输出 `maidTask`、`maidTaskClass`、`maidSchedule`、`maidHomeMode`、`maidPickup`、`brainActivities`、`nonCoreActivity`、`sleeping`、`passenger`、`guardActive`、可用时 `targetUuid/targetType`；玩家与所有 LivingEntity 输出 `effects:[{effect,duration,amplifier}]`。真实环境实测 `maid_tasks` 返回45项（22个TLM内置 + maid_restaurant2、maidsoulkitchen9、maid_useful_task3、maid_storage_manager1、maidspell2、kaleidoscope_compat3、touhou_lost_maid3）；基线三只真实女仆均 task=idle、schedule=DAY、activities=[core,rest]、nonCore=rest、sleeping=true（当时游戏时间深夜），e34a/0cdf homeMode=true、c3b1 homeMode=false/pickup=false。完整枚举留档于 maidtweaks notes `ROADTEST-EVIDENCE-20261219/task-registry.json`。这些是可观测性验证结果，尚无任务×逻辑冲突矩阵通过结论。


**回归证据（2026-12-19 02:00）**：通过下述客户端实际执行 `use_item`（手持有 UUID 组件 `touhou_little_maid:sakuya_bell_uuid` 的仆人铃）完成已加载召回、传送到 4200 格卸载后召回、传送到下界后跨维召回；死亡后对同一铃铛 `use_item` 没有生成实体且日志记录 `bell refused: maid ... is DEAD; revival hint shown to owner`；把 tombstone 内胶片放入空快捷栏后 `use_block` 右键测试红床成功，日志记录 `bed revive` 且同一 UUID 从 `DEAD Gen=4 → ACTIVE Gen=5`，手持钻石剑/铁胸甲/钻石头盔恢复。所有测试实体/平台/临时物品/TLM 自动备份/临时账本记录随后清理，干净重启后账本仅 4 只真实女仆。

**其余动作验证（2026-12-19 02:46，Round 8）**：临时猪（tag mt_agent_pig，Health10）作为无害夹具，Agent `look_at (243.5,74.8,303.5)` 后 `state` 朝向从 yaw0/pitch0 变为 yaw -81.19/pitch10.03；空快捷栏8放胡萝卜选择后 `use_entity` 返回 `consumesAction=true/SUCCESS`（创造模式不消耗胡萝卜）；`attack` 返回 `attacked=true/targetHealthAfter=9.0`，随后状态读到猪 Health9.0。测试猪已 kill、胡萝卜槽清空、玩家恢复 `(238.92,74,302.79)` yaw0/pitch0。至此 state/select_slot/look_at/use_block/use_item/use_entity/attack/save 全部至少各有一次真实验证；完整自动化回归脚本见 maidtweaks-soul-ledger `tools/soul_ledger_regression.py`（48断言）。当前仍是测试开发工具，不应在用户主存档随意运行破坏性动作。

标准库 Python 客户端位于 `tools/agent_client.py`（无第三方依赖）：

```text
set TERMBRIDGE_DIR=<实例>\config\termbridge
python tools/agent_client.py state --radius 8 --type touhou_little_maid:maid
python tools/agent_client.py use_item --hand main
python tools/agent_client.py use_block --x 248 --y 121 --z 305 --hand main
```

## 许可

MIT。

**并发轮询稳健性（2026-12-19 Round17）**：任务矩阵连续轮询时实测 Windows 上客户端短时持有 `agent-response.json` 导致服务端 `Files.move(tmp,target,ATOMIC_MOVE)` 抛 `AccessDeniedException`，原实现直接丢失响应使 `state` 超时。现已对 FileSystemException 进行最多25次×10ms重试；动作本身仍只执行一次，仅重试响应文件发布。新构建20,447 bytes SHA256 `FE25B4B6799AF6BA87A9D554157B8D829BC02E3AE9B28A07BDE8007FDC62BB8E`，已部署live；原失败日志归档ROADTEST-EVIDENCE-20261219/RT-SWEEP-001-agent-response-race-latest.log。

**完整已加载实体枚举（2026-12-19 Round25）**：RT-TASK-009观察到 `state` 半径查询偶发只返回三只真实女仆中的两只，而 vanilla selector/离线账本证明全部 ACTIVE。原实现用 `player.level().getEntities(player,box)` 的玩家附近即时集合，现 `ServerLevel#getAllEntities()` 枚举当前维度所有已加载实体并按AABB/type/tag过滤，跳过removed；客户端fallback保留。新构建20,593 bytes SHA256 `482D8D081052D681650B33BF03B537F968E8DF78E25807C6246255F1E3FC8A56`，部署live重启。连续20次 `state radius=1000 type=touhou_little_maid:maid` 每次均返回3只真实女仆（e34a/c3b1/0cdf），0次缺失；之前旧实现会随移动每采样缺不同一只。完整UUID采样证据notes ROADTEST-EVIDENCE-20261219/AGENT-STATE-FULLLEVEL-validation.json。仅提升已加载实体观测完整性，不宣称可枚举未加载区块。
