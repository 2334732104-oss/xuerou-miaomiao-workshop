# TermBridge (termbridge) · 本地自动化测试桥

> **状态：🔧 自用开发工具，非游玩模组、非Stable成品。** Minecraft1.21.1/NeoForge21.1.235/Java21联测；它不改玩法，单独安装不会增强女仆、船或飞机。

## 这是什么

TermBridge是女仆附加子系统自动化路试的**开发观测/执行工具**，不参与玩家运行依赖。它有两种本地文件协议：

1. `config/termbridge/command.txt` → `status.log`：查询/`open`单人世界/执行服务端`cmd`或客户端`ccmd`/`quit`。
2. **Agent API**：`agent-request.json` UTF-8单请求 → `agent-response.json`单响应，无网络端口，供Python脚本模拟输入与读取状态。

当前归档产物是**20,755字节、SHA-256 `8EC1B32AE66A22FED87D1385BEECA48880C9FC677FC177C42AD036C5986E44F7`**的0.2.0构建（内含后续观察/Agent修复）；可在[`termbridge-v0.2.0` 预发布归档](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/termbridge-v0.2.0) 或本分支 `dist/termbridge-0.2.0.jar` 取得，并可从本分支源码重建。GitHub旧`termbridge-v0.1.0`附件（7,423 bytes）为早期归档，不等同此哈希。

## 当前新修复（不是旧版说明）

- **实体枚举并集+UUID去重**（提交`1511406`）：旧版只用玩家AABB即时集或`getAllEntities()`各能漏掉不同视图中的实体。现同时枚举`getAllEntities()`与玩家AABB `getEntities`，按UUID去重，只读仍限于**已加载当前维度**，不能枚举未加载区块。
- 强化回归在union桥+持久召回修复组合上 **53/53 PASS**；连续30次半径1000 `state`每次三真实女仆e34a/c3b1/0cdf；重启核对无投影/测试污染。注意历史Agent仍曾漏报额外tagged实体，验收以vanilla选择器计数+离线NBT账本为准，不单信Agent。
- 响应发布遇Windows客户端并发读锁时对`FileSystemException`最多25次×约10ms重试，动作只执行一次，仅重试原子响应文件发布，避免偶发丢响应超时（历史Round17加固保留）。
- `maid_tasks`软反射枚举TLM与附属注册任务：实测45项（22 TLM内置 + restaurant2、maidsoulkitchen9、maid_useful_task3、maid_storage_manager1、maidspell2、kaleidoscope_compat3、touhou_lost_maid3），注册UID可枚举不等于已实测/兼容各任务。
- Agent `state`软反射附加观测：`maidTask/maidTaskClass/maidSchedule/maidHomeMode/maidPickup/brainActivities/nonCoreActivity/sleeping/passenger/guardActive/targetUuid/targetType`；不是TLM完整背包NBT，核对库存须`save`后离线读账本/存档。字段滞后、暂停时tick冻结与world失焦均可能影响断言，需看实际行为和raw结果。

## Agent动作（当前live）

| action | 关键参数 | 用途 |
|---|---|---|
| `state` | radius/type/tag | 已加载实体的只读观测：玩家/女仆/生物状态、手持/护甲/位置等 |
| `select_slot` | slot0..8 | 选快捷栏同步返回手持 |
| `look_at` | x/y/z可省 | 服务端玩家朝向同步 |
| `use_block` | x/y/z/face/hand | ServerPlayerGameMode真实方块使用入口 |
| `use_item` | hand | 真实物品使用入口（铃铛/胶片等） |
| `use_entity` | uuid/hand | 服务端实体交互入口 |
| `attack` | uuid | 真实玩家攻击 |
| `save` | 无 | server.saveEverything落盘，用于随后离线读账本；可能超时但正常quit仍保存，需重启核实 |
| `maid_tasks` | 无 | 枚举TLM及附属任务注册 |
| `maid_...`测试夹具setters | uuid等 | 直接调TLM任务/日程/家园flag供路试；只作自动化测试辅助，不代表玩家常规操作 |

另外`tools/agent_client.py`是无第三方依赖标准库客户端；`tools/soul_ledger_regression.py`为强化自动回归（当前53断言）。驱动规则：一次一个请求等响应；`state`返回`{id,ok,data/error}`；测试脚本必须清理临时实体、备份、污染账本并在正常退出后确认单实例，不盲发破坏性动作到真实存档。

## 命令桥格式

`command.txt`每行一条，每10客户端tick轮询：`open <存档目录名>`只在标题/无世界有效，加载中会排队；`status`追加状态；`cmd <服务端指令>`结果`ok/result`写`status.log`/日志；`ccmd <指令>`经玩家连接发；`quit`请求`Minecraft.stop()`正常保存退出。异步执行回包可能晚于下一写入，要读`status.log`确认。

## 安全与注意事项

- **本地执行器边界**：能写`command.txt`/`agent-request.json`的本机进程即可执行指令、模拟玩家或退出游戏。不要用于公共/共享机器/不受信任本地用户/普通多人服务器；没有网络端口或远程认证。
- 仅客户端安装、仅单人integrated server。测试`save`可能30秒超时，不把超时当成功回包；以正常退出、保存文件与重启为准。
- 文件文本协议无复杂引号/多行转义；不要暴露密钥、玩家UUID/私人路径进公开材料；测试后恢复创造、清测试怪/弹幕/墓碑/掉落/临时床，关闭临时生成并核对三真实女仆与玩家基线。
- Agent及vanilla command不是绝对真理：历史漏报已修复但验收仍用vanilla选择器+离线账本；暂停时tick不变不能做性能/AI结论；一次只允许一个Minecraft客户端。
- TLM/NeoForge版本变更可能使软反射字段失效；工具返回错误/超时并不代表被观察模组已通过。不是Stable游玩成品，不承诺跨版本。
- 归属：独立orphan`termbridge`分支，自研；与MaidTweaks/MaidGuard/VoxyFlightView无运行依赖关系。

## 构建

MC1.21.1 / NeoForge21.1.235 / Java21，Gradle8.11，可离线`gradle -p <repo> jar --offline`。工具产物不作为普通玩家模组分发。MIT。
