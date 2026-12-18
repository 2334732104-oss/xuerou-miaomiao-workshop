# 女仆灵魂账本 / 网道传送（Maid Soul Archive）

> 女仆微调的独立研发分支 `maidtweaks-soul-ledger`（Beta 开发中，从 `maidtweaks` `08358f0` 切出；不混入主线直到验收）。目标：像联网游戏的隐藏账号 + 角色存档一样，以持久化 NBT 为权威副本，让摇铃召回不依赖区块加载/实体检索。

## 数据模型

`MaidSoulArchive extends SavedData` 存于主世界 `data/maidtweaks_soul_archive.dat`，跨维度可读：

- `Accounts`：玩家 UUID → **隐藏 Account UUID**（首次登录或首次镜像时随机生成并持久化，不发给客户端、不占界面）。
- `Maids`：女仆 UUID → 记录：`Owner`、`Account`、`Generation`（单调代号）、`State`（0 ACTIVE / 1 DEAD）、`Updated`、`Dim/X/Y/Z`、`Snapshot`（`maid.saveWithoutId` 完整 NBT：背包、装备、饰品、任务、AI、模型、好感度、所有 TLM 数据与 `NeoForgeData`）。
- 女仆 `NeoForgeData` 写入 `maidtweaks:soul_generation`、`maidtweaks:soul_account`。

## 生命周期（服务端事件，不取消原版死亡）

- `PlayerLoggedInEvent`：为玩家分配隐藏 Account ID。
- `MaidTickEvent`（TLM 每 tick）：维护内存弱索引 `UUID → EntityMaid`；先校验代号，低于账本权威代号的旧副本立即 `discard()` 并取消该 tick（从旧区块加载出来也不会复活成第二只）；每 20 tick 镜像一次活女仆完整 NBT。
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

- **仅编译/启动冒烟与代码审查，尚未实机摇铃验证**：未测试真实绑定铃铛从已加载/未加载/跨维度召回、代号淘汰旧副本、账本 `.dat` 重载、死亡回滚快照恢复入口（死亡回滚数据已记录，但主线尚未接入自动/手动 rollback 操作，胶片分支另行实验）。
- 旧存档中在安装本功能前就未加载、且从未被镜像的女仆没有账本记录：铃铛查不到记录会失败，不会退回强制加载。需要该女仆首次加载被登记（或未来从 TLM 备份做一次性迁移种子）后才可网道召回。
- EntityLeave 快照只在 NeoForge 确实触发该事件时有效；若某卸载路径不触发，则离线快照可能落后至最近 20 tick 镜像。服务器强杀/回滚到较旧 SavedData 与实体存档可能产生代号/快照不一致，需要在下次加入时按代号规则修正。
- TLM 相机/智能石板把女仆收进物品再放置也会 `discard` 原实体；账本不会自动识别该物品内的副本，可能出现账本仍 ACTIVE 而同 UUID 也在照片/石板里。首版未支持同时使用其它收纳道具。
- 玩家手动复制存档/实体或其它模组生成同 UUID 假副本不在防御范围；只按代号淘汰旧副本。
- `MaidWorldData` 旧位置索引可能残留多条旧条目（TLM 原版定位类物品可能显示旧位置）；新实体后续 tick 会写新位置，未主动清理旧索引。

## 本地五份自动轮转备份

- 关键数据 = 灵魂账本的全部 `Accounts + Maids（含每个 Snapshot）`。`MaidSoulArchiveEvents` 在账本变化后置 `backupPending`；`ServerTickEvent.Post` 每 200 tick 检查一次，满足至少间隔 600 tick（30 秒）就写一份快照；服务器 `ServerStoppingEvent` 若仍有未备份变化再写最终一份。镜像/新账号/死亡快照/摇铃召回后都会标脏；启动只登录也会生成新隐藏账号从而触发首份备份。
- 位置：当前世界根目录 `maidtweaks/soul_ledger_backups/slot-0.dat` … `slot-4.dat`（与主数据分离的 gzip NBT；不是运行目录，不进 .minecraft 公共模组区）。
- 轮转：每次选第一个不存在槽；五槽都满时选 `lastModified` 最旧的槽覆盖。因此磁盘上最多这 5 份备份，不会无限增长。写 `.tmp` 后原子替换（不支持原子移动则回退普通替换），中断不会破坏原有效槽。清理本次备份成功后才 `clearBackupPending`；失败会重新挂起下次重试并写 warn。
- 备份内附 `BackupSlot / BackupTick / BackupEpochMillis` 元数据便于人工找回；恢复时停服后用对应 slot 的 `Accounts/Maids` 替换 `data/maidtweaks_soul_archive.dat`（或交给后续内置恢复界面）。账本是逻辑权威，若主数据比旧备份新，直接回滚会丢掉备份后的变化，这是正常的恢复点取舍。
- **仅编译通过，尚未实机等 30 秒看备份落盘/五槽轮转/重启恢复**；首次实机验收时应检查世界目录出现 `slot-0.dat` 并在多次变更后文件数始终 ≤5。
