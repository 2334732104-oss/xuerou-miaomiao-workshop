# 女仆灵魂账本 / 网道传送（Maid Soul Archive）

> **当前状态（1.0.3-beta.3）**：原研发分支`maidtweaks-soul-ledger`已与`maidtweaks`主线同步整合并随Beta.3发布，不再是需要单独安装的“开发中分支”。强化回归在当前桥与召回修复组合上**53/53通过**，覆盖已加载/未加载/跨维召回、旧远端保存副本加载退役和正常重启；死亡胶片床边复活已并入主线，但这不等于灵魂账本的每个理论边界或最终新哈希全量重测。目标仍如旧述：以持久化NBT为权威副本，让摇铃召回不依赖搜索/强制加载源区块实体。

> **接入范围硬规则**：灵魂账本只管理**已被驯服、有主人（`maid.getOwnerUUID() != null`）的女仆**。野生/无主女仆不分配隐藏账号、不抓快照、不写代号、不进在线弱索引、不成为摇铃召回对象，也绝不被 Join 校验取消或拦截；`acceptJoin` 对无主女仆直接放行。旧女仆备份迁移同样只接受备份 `Owner` 等于已登录主人 UUID 的记录，TLM 备份索引按玩家隔离只是第一道筛选。

## 数据模型

`MaidSoulArchive extends SavedData` 存于主世界 `data/maidtweaks_soul_archive.dat`，跨维度可读：

- `Accounts`：玩家 UUID → **隐藏 Account UUID**（首次登录或首次镜像时随机生成并持久化，不发给客户端、不占界面）。
- `Maids`：女仆 UUID → 记录：`Owner`、`Account`、`Generation`（单调代号）、`State`（0 ACTIVE / 1 DEAD）、`Updated`、`Dim/X/Y/Z`、`Snapshot`（`maid.saveWithoutId` 完整 NBT：背包、装备、饰品、任务、AI、模型、好感度、所有 TLM 数据与 `NeoForgeData`）。
- 女仆 `NeoForgeData` 写入 `maidtweaks:soul_generation`、`maidtweaks:soul_account`。

## 生命周期（服务端事件，不取消原版死亡）

- `PlayerLoggedInEvent`：为玩家分配隐藏 Account ID。
- **性能优先（不再监听每女仆每 tick 的 `MaidTickEvent`）**：生命周期事件即时处理。`EntityJoinLevelEvent` 校验代号并登记内存弱索引；低于权威代号的旧副本立即 `discard()` 并取消加入。`EntityLeaveLevelEvent` 抓住最后快照（即使卸载时 `isRemoved()` 已为真，只要 `isAlive()` 仍尽量序列化）。单个全局 `ServerTickEvent.Post` 每秒只过一道廉价闸门（20 tick 取模），仅对到期的在线女仆调用心跳镜像；单女仆心跳上限 10 秒一次（200 tick），不是每 tick/每秒。
- **去重提交**：在线心跳仍可能序列化用于比较，但 `Generation/State/LastPeriodic/LastPeriodicWall/Snapshot` 与账本完全一致时不替换记录、不 `setDirty()`；只有真实变化或定期档到点才提交 SavedData。
- `EntityJoinLevelEvent`：新加入的女仆若代号低于账本 → 判为旧投影，`discard()` + 取消加入；若是死亡后经胶片/备份重新回来的活女仆 → 代号晋升并重新镜像。
- `EntityLeaveLevelEvent`：区块卸载/离开世界前抓最终完整快照（被传送/召回主动丢弃期间由 `IN_TRANSFER` 保护，不覆盖账本）。
- `MaidDeathEvent` LOWEST（只观察，绝不取消）：死亡前抓完整快照，账本标 `DEAD`，供死亡回滚/胶片复活未来直接读取；TLM 原版死亡、墓碑、护符仍照常。

## 摇铃召回（ServantBellMixin 改写）

1. 铃铛只提供绑定女仆 UUID；从账本按 UUID O(1) 查记录并校验 Owner == 摇铃玩家、Account 一致、State ACTIVE。
2. 若内存在线弱索引有活实体：当场 `saveWithoutId` 取最新快照，随后允许 `discard()` 旧实体（不走死亡、不掉落）。
3. 若源女仆在未加载区块/其它维度：直接用账本里最后完整快照，**不调用 `level.getEntities`、不遍历 `getAllLevels`、不 `setChunkForced`、不 `teleportTo` 跨维度、不等待区块/实体出现**。旧 `ServantBellSummonQueue` 强制加载队列不再被铃铛调用（类保留仅兼容历史）。
4. 给快照 `NeoForgeData` 写入新代号、重新填 `id`；用原版 `EntityType.create(tag, destination)`（与 TLM 相机照片/智能石板同一 NBT 反序列化思路）在**主人当前维度身边**创建新 `EntityMaid`。
5. `addFreshEntity` 成功 → `MaidSummonUtil.arrive` 清旧住所/导航/睡眠并重置主人的新锚点 → 账本写入新代号、新维度位置、新快照并 `setDirty`；旧代号实体以后从区块加载会被代号淘汰。失败则返回 null，不修改账本权威代号（若已移除旧活体属极端失败窗口，需后续事务化）。
6. 原版铃铛音效、冷却由混入处理；`BELL_CROSS_DIMENSION=false` 时若源活体在其它维度会拒绝（默认 true 任意维度）。

## 已知边界 / 待验证

- **已实测与未实测分开**：已通过强化回归/实机验证的包括绑定铃铛已加载/未加载/跨维召回、旧远端持久副本退役（含旧区重载）、账本离线Accounts/Maids持久核对、正常重启不复活。仍待测：异常硬崩溃/服务器回档造成的账本-实体代次错配、离线损坏区块、多人并发召回、与其它收纳物/胶片并发极端窗口；死亡胶片复活走TLM官方`ItemFilm.filmToMaid`官方事件，不是“灵魂账本自动取消死亡”或通用回档UI，真实死亡全链仍未完整实机签收。
- **新旧女仆统一接入**：旧女仆只要实际加载过一次，`EntityJoinLevelEvent → acceptJoin` 就自动发隐藏账号、代号并纳入账本；安装前长期未加载的旧女仆走 TLM 官方备份做一次性种子迁移（见下）。两项都没有、TLM 也从未成功备份过的极端老女仆仍无完整数据可导入，铃铛不会退回强制加载。
- EntityLeave 快照只在 NeoForge 确实触发该事件时有效；若某卸载路径不触发，则离线快照可能落后至最近一次 10 秒心跳镜像。服务器强杀/回滚到较旧 SavedData 与实体存档可能产生代号/快照不一致，需要在下次加入时按代号规则修正。
- TLM 相机/智能石板把女仆收进物品再放置也会 `discard` 原实体；未专门验证与其它收纳物品的并发替代。最终胶片床边复活已有主线处理与死亡快照，但真实死亡→墓碑→胶片→床返还仍待完整实测；不要将历史“另行实验”当作当前不存在该功能。
- 玩家手动复制存档/实体或其它模组生成同 UUID 假副本不在防御范围；只按代号淘汰旧副本。
- `MaidWorldData` 旧位置索引可能残留多条旧条目（TLM 原版定位类物品可能显示旧位置）；新实体后续 tick 会写新位置，未主动清理旧索引。

## 每个女仆的五份存档：一份即时快照 + 四份定期存档

- **即时快照**：记录里的 `Snapshot` 是最新已提交的一份。生命周期事件（加入/卸载/死亡/召回）立即刷新；在线女仆由全局低频调度做至多每 10 秒一次的心跳刷新，内容没变不重复提交；卸载/离开世界前再抓最终快照；摇铃召回时若源活体会先抓摇铃瞬间状态再刷新；死亡前观察快照覆盖为 `DEAD` 回滚点。摇铃正常召回始终使用这份即时快照（活体时取更新鲜的现场值），不用旧定期存档。
- **四份定期存档**：记录里的 `Periodic` 是一个最多 4 项的列表，每项 `{Snapshot(完整 NBT), Gen, Time(tick), WallTime(epoch millis)}`。女仆已加载且存活时每 `PERIODIC_SNAPSHOT_INTERVAL_MILLIS = 60000` 毫秒（约 60 秒）在即时镜像时顺便把当前即时快照复制进定期列表；调度以 **wall-clock + `LastPeriodicWall`** 为准，不再依赖服务器 `tickCount` 跨重启保持连续（tick 每次重开从 0 数，旧实现会导致定期档卡住）。旧档缺 `WallTime/LastPeriodicWall` 时升级后首个心跳到期补一份。新女仆首次登记会建立第一份。列表超过 4 项时 `remove(0)` 丢弃最旧定期档，最新一份追加在末尾，多余的自动刷新覆盖。
- **总数上限**：每个女仆的 `Maids[uuid]` 记录只有 `Snapshot` 1 份 + `Periodic` ≤4 份 = **最多 5 份存档**。不是全局文件轮转；不同女仆各自拥有五份。死亡/召回更新即时快照，四份定期历史保留；召回后新代号即时快照重建，旧定期档保留为历史恢复点（未来回滚集成时恢复旧定期档需把代号升到高于当前权威值，避免旧快照被淘汰）。
- 全部 5 份都存在灵魂账本的持久 SavedData 中，随存档保存/读档；重启后仍在。旧版本单快照记录没有 `Periodic` 时按空列表兼容，下次镜像自动开始补齐。
- 备份不另写世界外部散文件（上一版全局 `soul_ledger_backups/slot-0..4.dat` 的试行方案按 sensei 新定义废弃，不再生成/轮转）。主 `.dat` 由原版 SavedData 机制负责落盘；当前代码只在内存中轮转各档，并 `setDirty()` 让世界保存。
- **阶段性运行证据**：2026-12-19 凌晨实机确认旧记录升级后立即补一份 wall-clock 定期档，原先 tick 字段保留作调试；满 4 份后的最旧覆盖与从旧定期档恢复仍留待后续自动回归。此前已观察同一女仆 `Periodic` 1→2→3、重启读回、死亡/召回保留历史；见交接记录。

### 老女仆一次性接入（TLM 备份种子）

- 玩家登录时 `onPlayerLogin` 只读 TLM `MaidBackupsManager.getMaidIndexMap(player)` 轻量索引；账本里没有记录的 maidId 才加入内存 `LEGACY_QUEUE`（玩家 UUID、女仆 UUID、TLM 返回的最新备份文件名）。不遍历世界实体、不加载区块。
- 现有每秒一次的全局维护闸门顺带处理队列，**每次至多一个旧备份文件**；玩家下线则丢弃对应项。读文件只用 TLM 公开的 `getMaidBackupFiles/getMaidBackFile`，校验备份非空、`Owner` 等于登录玩家、`id` 为空或 `touhou_little_maid:maid`，才用 `seedLegacyBackup` 登记为 `Gen=1, State=ACTIVE, Source=TLM_BACKUP` 的临时权威即时档；写 `NeoForgeData` 代号/账号。定期列表初始空，之后由正常心跳补齐。已是现有账本记录的女仆不会被备份覆盖（账本最新优先）。
- 旧真实实体第一次加载时没有我们的代号标签；对 `Gen=1` 临时种子，`acceptJoin → mirrorLive` 晋升为 `Gen=2` 并用现场真实 NBT 覆盖临时备份数据。若旧女仆此前已被摇铃从种子召回为 `Gen=2` 带标签新实体，则旧区块里无标签实体加载时会被 `entityGen==0 && state==ACTIVE && recGen>1` 判为旧投影并丢弃，不会反向覆盖新本体。
- **风险边界**：TLM 自动备份只是最近一次周期备份（默认每180秒在线保存、最多3份文件），不是死亡瞬间状态；TLM 备份文件不保证在死亡后删除。因此从未加载过的旧女仆从备份种子复活时，可能是“最近备份状态”，甚至可能把一个其实早已死亡但备份仍在的旧女仆当成可召回。未实机验证备份根 tag 结构/旧存档迁移；真实老女仆首次加载路径会立即校正为现场状态。没有 TLM 备份且从未加载的旧女仆无法凭空恢复，需要至少加载一次。

## 与原版胶片复活/女仆微调胶片床边复活的分工规则（待合并落地）

- **未安装灵魂账本 / 账本无该女仆记录**：完全以原版 TLM 胶片 `MAID_INFO` 为准，祭坛、神龛、女仆微调床边复活都按原版流程从胶片数据生成；账本首次见到新实体后自动登记账号/代号并开始镜像，不破坏老胶片/老存档。
- **已安装且账本有记录**：UUID 为权威索引；胶片只当钥匙/凭证，身体数据取账本即时快照（普通复活取 `DEAD` 死亡前完整快照；显式回滚取指定 `Periodic` 槽并抬代号）。死亡时账本完整快照与胶片保持同步（`maidToFilm` 阶段用同一份账本快照写入胶片，取代独立临时快照来源）；成功复活后账本更新 `ACTIVE, Gen+1` 并镜像新实体；复发/过期胶片 preflight 拒绝且不扣胶片/祭品；所有入口串行事务避免并发重复。
- **死亡后摇铃**：`MaidSoulArchive.isRecordedDead` 为真时，`ServantBellMixin.trySummon` 不召回、不搜索、不加载、不落回 TLM 原版摇铃，也不播放成功铃声；只给主人动作栏提示 `maidtweaks.bell.maid_dead`（中文：铃铛没有回应——她已经离开了。带上她的胶片，去家里的床边右键把她唤回来吧），并进入短冷却返回 handled。已死女仆不是可召唤单位；只有胶片复活/回滚成功后才重新 ACTIVE 响应摇铃。该提示与床边复活功能合并后语义完整；当前分支单独安装时提示会指向尚未并入的床边功能。

## 2026-12-19 02:00–02:07 Agent API 真实用户入口回归（最终 wall-clock 构建 12FC3670…）
- 使用 TermBridge 0.2.0 文件 Agent API + `tools/agent_client.py`，未用 CUA/画面。测试女仆为命令生成的 Owner=本地玩家、无自定义名、默认模型、标签 `mt_agent_1`，空快捷栏8放临时绑定铃/胶片，结束后全部清理。
- 自动登记：UUID `f81912fd-9115-4d6b-a4fe-92d711c0195c`，隐藏 Account 一致，ACTIVE Gen1，Periodic 自动建立。装备主手钻石剑、铁胸甲、钻石头盔。
- loaded recall：`use_item` 真实触发仆人铃 `use`→mixin→archive.recall；Agent 返回 `SUCCESS/consumesAction=true`，实体同 UUID 到主人身边、Health20、剑仍持有，Gen1→2。
- unloaded recall：命令传送到(4200,121,4200)等待30s，Agent state 范围内0只；`use_item` 后同 UUID 回主人处，Gen2→3。跨维：传送到 the_nether 后 `use_item`，同 UUID 回主世界主人处，Gen3→4。无 precheck/拒绝日志。
- 死亡：命令 `damage ...1000 generic`；日志 `stored death rollback snapshot`、`keepInventory embedded 9 ... left 3 carried stacks ... removed duplicates`；保存后记录 DEAD Gen4，Periodic3保留，快照含剑/铁胸甲/钻石头盔。
- 死亡后摇铃：Agent `select_slot8`+`use_item` 返回服务端 SUCCESS/消耗动作 true，但 Agent state 实体数0、铃仍持有、账本仍DEAD；日志 `bell refused: maid f819... is DEAD; revival hint shown to owner`。不复活、不吞铃、不落回原版实体搜索。
- 复活：命令把 tombstone 唯一胶片复制进空快捷栏8（测试夹具），Agent state 确认主手 film count1；Agent `use_block x248 y121 z305 hand main face up` 返回 consumesAction=true/SUCCESS，主手清空；日志 `bed revive player=... maid=f819... bedHead=(248,121,306) pos=(249.500,121.000,306.500)`。Agent state同UUID、Health20、主手钻石剑、胸前铁甲、头盔钻石；保存账本 `DEAD Gen4 → ACTIVE Gen5`，Periodic3保留，snapUUID同原UUID。
- 复活后再摇铃：给空快捷栏重新放绑定同 UUID 的测试铃，Agent `use_item` 成功，同UUID回到主人身边，账本继续 ACTIVE。证明死亡拒绝仅对DEAD，不永久拉黑。
- wall-clock定期档：真实在线女仆实机记录 `LastPeriodicWall` 在重启后立即到期补档，之后约每60s新增；达到4档后下一次自动删除最旧，实例三只均稳定 Periodic=4、时间递增。旧档升级时缺字段自动补一份（无迁移阻断）。验证后清理再启，干净账本中在线真实女仆重新以 wall-clock 开启 Periodic1。
- 清理：测试期间 TLM 自动备份也曾写入 `mt_agent_1`/遗留 c5 的备份目录；已再次移出测试 UUID 目录并重写 index.dat 只保留真实4只，删除被测试污染的 archive 后干净重启。最终 Agent state：玩家(238.92,74,302.79)、主手空、快捷栏7/8空、原装备保留；附近只有真实 hina 标签女仆；离线解析账本 Accounts1/Maids4，无任何 mt_agent/mt_auto UUID。

## 2026-12-19 02:12–02:18 自动回归脚本实跑 41/41 PASS + 胶片 preflight 守卫
- 新增 `MaidRevivalGuard` + `ItemFilmMixin`（文件见 src/main/java/com/serina/maidtweaks/，mixin 注册 maidtweaks.mixins.json，消息 zh/en）。账本无记录→100%放行原版老胶片；账本有记录→ACTIVE 拒绝且不消耗胶片（动作栏 already_alive）；DEAD 时胶片无 generation 或低于账本权威 Gen→拒绝 stale；同代/更新才允许原版 TLM 继续。日志 `film revival refused: maid=<uuid> reason=...`。`ItemFilm.filmToMaid`（神龛/床边）走守卫；不拦截 TLM 祭坛直接 new EntityMaid 的绕过路径（尚待后续）。
- `MaidKeepInventoryHandler.onMaidToFilm` 优先读取 `MaidSoulArchive.record(uuid).Snapshot`（State DEAD）作为嵌入胶片的权威字段来源；无账本/无记录时才用本地 DEATH_SNAPSHOTS 后备。使死亡胶片与账本同源。
- `tools/agent_client.py`（stdlib）与 `tools/soul_ledger_regression.py` 纳入本分支 tools；后者用 Agent API 真实右键/摇铃/状态/保存与命令夹具，finally 自动清临时实体/槽位/平台并归位真实随从。执行命令：python tools/soul_ledger_regression.py --termbridge-dir <...\config\termbridge> --archive <...\saves\12138\data\maidtweaks_soul_archive.dat> --log <...\logs\latest.log>。
- **实跑结果：41/41 checks PASS；临时 maid UUID c2cc2b80-2fc0-45ec-92a0-044c86cd9af7。** 覆盖自动登记 ACTIVE Gen1、隐藏 Account/同快照UUID/装备读取；Agent select_slot 绑定测试铃（UUID组件int-array）后 use_item ACTIVE loaded Gen1→2；传4200等待31s卸载后 use_item 同UUID Gen2→3；下界跨维 use_item 同UUID回主世界 Gen3→4；致死 DEAD Gen4 保留 Periodic+死亡剑；死后再 use_item 无实体、铃不消耗、账本仍DEAD、日志 bell refused；tombstone胶片入空手 count1 后 Agent use_block 红床 SUCCESS/消耗为0、同UUIDHealth20剑甲头盔恢复、日志 bed revive、账本 ACTIVE Gen5 Periodic保留；复活后再 use_item 铃成功 Gen5→6。**新增重复胶片守卫实测**：从仍存在 tombstone 再取一份电影，在账本 ACTIVE Gen6 时 Agent use_block 床；胶片仍 count1 未消耗、无新实体/代次不变、日志 `film revival refused ... already_alive`。运行结束脚本清临时实体/墓碑/快捷栏7/8/天空平台并归位玩家与真实随从。
- 运行后已再次停服清理：测试 UUID c2cc… 的 TLM 自动备份目录移入 notes artifacts、重写 index.dat 仅4真实项；删除被污染的 archive 留档于 notes/soul-ledger-test-artifacts-20261219_005951；完整 latest.log 留档 latest-after-automated-regression-020x.log。重新冷启动复核只重新迁入4真实女仆（下一步确认）。
- 尚未测：TLM祭坛 stale film、神龛真实方块流程、旧世代胶片 stale 分支、TLM相机/照片/智能石板同UUID冲突、旧备份迁移死女仆风险、多玩家/专用服务器、图形/粒子/动作栏视觉（脚本只验日志/状态）。

## 2026-12-19 02:37–02:42 扩展回归 48/48 PASS（补 stale-generation 与 TLM 祭坛前置守卫）
- 新增 `BlockAltarMixin`（注册 maidtweaks.mixins.json）：TLM `BlockAltar.spawnResultEntity` HEAD cancellable，在执行扣能量/删除祭坛材料之前遍历 inventory 中 ItemFilm，调用 `MaidRevivalGuard.allowFilmRevival`；重复ACTIVE或旧代DEAD胶片整笔取消，能量/祭品/胶片不消耗。之前 ItemFilmMixin 已守神龛/床边。Mixtin 编译、启动加载无错；本次没有搭真实多方块祭坛实跑合成，祭坛成功/拒绝实物路径仍需后续实机场景（诚实边界）。
- `tools/soul_ledger_regression.py`扩为48断言并实跑 **48/48 PASS**，临时女仆 `87d231ba-5be3-4b2b-88de-836dca5fbc39`；其余与41项相同 full chain。新增7项：二次致死把账本推到 DEAD Gen6（旧 Gen4 tombstone胶片仍握在空快捷栏9）→旧代胶片仍count1→Agent use_block床安全返回不崩→胶片仍count1未消耗→日志 `film revival refused: maid=... reason=stale_film_gen=4 authority=6`→无旧代身体被复活→保存账本仍 DEAD Gen6。证明 stale 分支真正拒绝且不吞旧胶片。
- 最终构建（含祭坛守卫）jar 237,702 bytes SHA256 6D6FD34AB4F6D9F5AD9A2BCF910F62B6DD205B14C1CB8BFC0686F5993D51D8DF；live已部署重启无Mixin错误，回归日志stdout notes/soul-ledger-regression-round7-stdout.txt，完整MC log留档 latest-after-round7-stale-regression.log。运行后停服：测试UUID87d…未生成TLM自动备份目录，仅真实4目录；污染archive归档删除后重启待确认 clean。

## 2026-12-19 03:38–03:45 Round13：修复远距离移动/离开客户端追踪后心跳停更
- 现象：RT-TASK-002 homeMode女仆从玩家眼前长距离传送回基地后，live Agent状态更新但灵魂账本快照停在较早NIGHT持剑状态。原因：NeoForge `EntityLeaveLevelEvent` 不仅区块卸载触发，也会在存活实体仅因距离离开客户端追踪时触发；`onEntityLeave`此前无条件 `LIVE.remove/LAST_REFRESH.remove`，回到范围不会产生新 EntityJoin，于是心跳弱索引丢失。
- 修复（`MaidSoulArchiveEvents`）：正常存活离场不再从LIVE删除，保留弱引用并写DORMANT；真正 `IN_TRANSFER`/死亡才删除。新增 `onDormantMaidTicks(MaidTickEvent)`：仅当DORMANT非空时检查，若该女仆重新tick立即remove dormant、登记LIVE并重置LAST_REFRESH；每tick仅空Map快速返回，无NBT工作。维护循环跳过仍在DORMANT中的真正离线/非活动实体（冻结镜像），回tick后恢复心跳。
- 构建jar 237,906 bytes SHA256 CE97C972701DDD38B454578E1D885B394B96F8F47430B04B48BED6BF149519AC；live部署重启。
- 复测RT-TASK-002：临时女仆1a882e7c-f5fb-42b5-aa8c-049909146150，主手钻石剑，Agent set home true/schedule NIGHT/task fishing，女仆自动从arena Y121回家至(225..228,Y79,304..308)。等心跳Agent save离线读账本：NIGHT fishing位置228.5,79.56,308.5主手剑正确（不再停旧档）。改ALL等心跳：账本 schedule ALL、位置225.32,79,304.49、live activities[core,work] work。玩家回基地238.92,74,302.79，测试僵尸mob_attack触发；Agent先采样target null短暂后DURING target zombie，guardActive true task attack scheduleALL home true main sword；约后离开，DURING日志 enterse guard attack sword dist2，leaves guard -> fishing mainhand air。之后一次Agent请求超时12s（扩超时30s后正常，未再复现/可能与日志负担有关）。最终live AFTER: fishing/ALL/homeMode true/core+work/work/guardFalse/target null/main empty/off empty/Health20。等12s+Agent save后账本快照：state0 gen1 periodic2 snapTask fishing snapSchedule ALL snapHome1 HandItems[null,null] MaidInventory slot0=supplementaries:ash1(工作中的拾取物),slot1=minecraft:diamond_sword1, activeflag absent。**修复后账本持续更新、武器确实回背包、目标清空**。RT-TASK-002通过（任务/schedule/home/target/装备回收）。
- 清理：杀临时女仆、墓碑、僵尸；石台y120单层90方块fill air；玩家恢复238.92,74,302.79 creative health20food20 main空；三真实hina女仆idle/DAY/guardfalse health40/104/40。停服无新测试TLM备份目录，污染archive归档删除。证据ROADTEST-EVIDENCE-20261219/RT-TASK-002-FIX-*及原始log RT-TASK-002-FIX-PASS-latest.log。live重启clean。未stable release，矩阵仅2个工种链通过（farm, fishing），继续其它工种。
