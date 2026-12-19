# 胶片床边复活与默认死亡不掉落（已并入 MaidTweaks 主线）

> 当前状态：最终代码已随 **MaidTweaks 1.0.3-beta.3**主线发布；原`maidtweaks-maid-respawn`仅保留历史，不再单独安装。以TLM官方胶片/事件实现“保留原版死亡、胶片右键床免费复活、默认不掉落”。该链当前仍以代码审计、编译和启动冒烟为主，真实死亡到完整返还尚未全链实机验收，不是Stable。文中旧分支名仅用于说明来源。

## 设计原则

- **尽量不动模组原版逻辑**：不取消 TLM `MaidDeathEvent`，不加睡眠/死亡 Mixin，不改 `ItemFilm`、`AltarRecipe`、`BlockShrine`、不改第三方 jar。TLM 死亡仍会照常产生墓碑、胶片与掉落；祭坛/神龛/护符/原生复活路径全部保留。
- **无繁文缛节、无额外成本**：不需要青金石、祭坛搭建、神龛、扣血、等待或仪式。玩家只需要从墓碑取出该女仆的胶片，拿回家右键一张床。
- **生活感而非工具感**：她不是需要维护的装置；朋友去世后带她的照片回家、在床边唤回她。保留原版胶片的数据规则（人回来，物品还在墓碑）。

## 实现

`MaidFilmBedReviveHandler`（`@EventBusModSubscriber`，游戏总线 `PlayerInteractEvent.RightClickBlock`，`HIGHEST` 优先级）：

1. 条件：总开关与 `maidRespawn.enabled` 开启；玩家非旁观；触发手（主/副手均可）拿着 `ItemFilm`；点击方块被识别为床。
2. 床识别 `resolveBed`：原版/染色床或 `BedBlock` 子类；TLM 的 `touhou_little_maid:maid_bed`（不是 `BedBlock` 子类，用注册名识别）；两者读取标准 `part`/`facing` 属性，点到脚部则找头部并确认同块。其它非 `BedBlock` 且非女仆床的自定义“床”即使 `isBed` 为真不在本版范围。
3. 取消这次方块交互（`setUseBlock(FALSE)`、`setUseItem(FALSE)`、`setCancellationResult(SUCCESS)`、`canceled=true`），防止拿着胶片右键床时意外睡觉/设置重生点/误用床；只服务端执行复活，客户端只取消预测。
4. `findSafeStand` 用 `BedBlock.findStandUpPosition(EntityType.PLAYER, level, headPos, facing, playerYaw)`：玩家尺寸能站下的床边点对更小的女仆也安全；找不到 → 快捷栏提示 `maidtweaks.bed_revive.no_space`，胶片不消耗、不生成实体。朝向按原版起床逻辑由床边点指向床外的反方向计算。
5. **核心调用**：`ItemFilm.filmToMaid(held, serverLevel, anchor, player)` ——直接复用 TLM 原版胶片复活 API。因此：
   - TLM 自己读取 `MAID_INFO` 数据、校验 `id`、发布 `MaidAndItemTransformEvent.ToMaid`；
   - 创建并加入新的 `EntityMaid`，由 TLM 播放原版出生粒子/音效；
   - `film.shrink(1)` 消耗这一张胶片（创造模式也按 TLM 原行为消耗）；无数据/非法数据由 TLM 自己给出提示。
6. **摆位**：TLM 的 `filmToMaid` 固定 `setPos(pos.getX(), pos.getY(), pos.getZ())`，只接受整数方块坐标、不会自动居中。我们在调用前记录床周围已有女仆实体 ID，调用后只挑出新增的那一只，把它 `moveTo` 到 `findSafeStand` 的精确床边坐标、清速度/摔落、设 `Pose.STANDING`、头/身朝向床外、`invulnerableTime=40` 作为刚复活短暂保护。只改这一个新生成实体的落点，不动旧女仆或数据。
7. 反馈：主人动作栏提示 `maidtweaks.bed_revived`（zh: “%s 在床上睁开眼，回到了你身边” / en）；日志 `[maidtweaks] bed revive player=<uuid> maid=<uuid> bedHead=<pos> dim=<dim> pos=(...)`。

配置：

```toml
[maidRespawn]
    # 拿着死亡女仆的胶片右键床（含女仆床）直接复活开关；默认 true
    enabled = true
```

- 全局 `general.enabled=false` 时停用。
- 旧自动回床版留下的 `fallbackToWorldSpawn` 已废弃；新版没有任何世界出生点自动复活逻辑，若旧配置文件还留着该键会被 NeoForge 清理/忽略。

## 默认死亡不掉落（maidKeepInventory，实现补充）

`MaidKeepInventoryHandler`（同为 `@EventBusSubscriber`，只走 TLM 公开事件，不取消死亡、不改 TLM 类、无 Mixin）：

1. `MaidDeathEvent` `LOWEST`：若 `[maidKeepInventory] enabled=true` 且事件未被取消，调用 `maid.saveWithoutId(snapshot)` 做观察性快照（UUID→CompoundTag，只在本次死亡同步调用期间短暂存在；超过256条防御性清理）。不调用 `event.setCanceled`。TLM 护符提前取消死亡的路径不会发此事件，照原版消耗护符。
2. `MaidAndItemTransformEvent.ToItem`（TLM `ItemFilm.maidToFilm` 内，原版已剔除物品字段之后）：取出该女仆快照，把 `MaidBackpackType/MaidInventory/MaidBaubleInventory/MaidHideInventory/MaidTaskInventory/MaidExperience/ArmorItems/HandItems/MaidBackpackData` 有则复制写回事件提供的可变 `data`。TLM 随后把这份 data 设进胶片 `MAID_INFO`，原版祭坛/神龛与我们的床边右键复活都从同一胶片读取。
3. `MaidTombstoneEvent` `HIGHEST`：TLM 原版已把物品抽出插入墓碑并放入胶片后、`addFreshEntity(tombstone)` 之前，遍历 `tombstone.getItems()`，把非 `ItemFilm` 的非空槽清空，只留胶片。这样物品只存在胶片里一份，不复制；墓碑照常生成并可通过原版交互取回胶片。
4. 日志：`keepInventory embedded <n> owned data group(s) into film for <uuid>` / `keepInventory left <n> carried stack(s) inside film; removed duplicates from tombstone for <uuid>`。若 `enabled=false`，以上监听全部直接 return，恢复 TLM 原版（物品在墓碑、胶片只有人）。
5. 配置新增 `[maidKeepInventory] enabled = true`（默认开启，受 `general.enabled` 约束）。
6. 边界：只保证上述 TLM 标准字段；熔炉/储罐内容在 `MaidBackpackData` 快照里原样保留；消失诅咒不会销毁（按“什么都不掉”的有意语义）；其它模组独立死亡存储/在同事件追加的额外物品不在保证范围；**未用真实物品走完整死亡→复活实测**。

## 用起来是什么样

1. 女仆按 TLM 原版死亡：墓碑照常生成，里面仍有她的胶片与其他物品。
2. 玩家从墓碑取出胶片带回家，手里拿着胶片右键家里的床（白天/夜里/雷雨都可以；主副手都可以；不需要这张床是玩家重生点）。
3. 她在床边安全位置重生，胶片少一张；没有青金石、没有祭坛、没有扣血、没有等待。

## 潜在问题与边界

- **仍为 Beta**：仅在 live 启动并用一次性测试女仆胶片做过受控复活测试（见下）；尚未用真实已驯服的家里女仆走完“怪物击杀→墓碑生成→取胶片→回家右键床”全流程，也未逐项比对复活后与原生神龛复活的数据一致性。
- **胶片按 TLM 原规则剥离数据**：背包、Bauble、经验、护甲/手持等不在胶片里；它们（按 TLM 原版）还在死亡墓碑中，需要玩家另行取回。本功能不把墓碑/物品自动带回家，也不会复制任何东西。若使用其他模组改写了胶片数据/墓碑行为，以其为准。
- **不保留旧“自动回床”特性**：女仆不会自动复活，必须玩家手动右键床；也不再记录“上次睡过的床”，任何可用床都能作为家床。此前初版测试过的 `MaidDeathEvent` 自动拦截已删除。
- 床被完全堵住/无安全落脚位会拒绝并保留胶片；请清出床边一格空间再点。非 `BedBlock` 且非 `touhou_little_maid:maid_bed` 的其他模组自制床型可能不被识别；继承 `BedBlock` 的模组床/颜色床/女仆床支持。
- 手里拿的必须仍是 TLM `ItemFilm`（带 `MAID_INFO` 的死亡胶片）；普通纸/地图/空胶片不会触发本功能（空胶片仍由 TLM 原逻辑处理）。
- 多人/专用服务器：只服务端生成；动作栏提示只给点击的玩家；其他玩家能否同时交互、网络延迟下的客户端预测只是取消本次方块使用，服务端按事件结果为准。未做多人实机。
- 新生成实体先由原版 API 在整数方块角坐标加入世界、同一 tick 内再精确重定位；理论上若同一 tick 有其它模组从床周围直接查询实体位置可能看到瞬时角点（正常客户端渲染/下一tick前已归位）。原版 `filmToMaid` 内发出的粒子位置可能比最终床边中心偏半格以内，属观感微差。
- 复活的刚生成女仆给 40 tick 无敌保护（本新增路径的便利，不影响旧女仆/其他生成方式）；这不改变 TLM 原版神龛/祭坛复活行为。
- 不授予 TLM `shrine_reborn_maid` 成就/触发（那是神龛路径专属）；原版祭坛/神龛仍可正常使用并触发原成就。
- 无额外成本，但不会绕过死亡本身的其他代价（如 TLM 好感的死亡记录/其它模组在死亡时执行的扣除/墓碑规则）。

## 验证记录（2026-12-18 晚，live 12138）

> 采用一次性测试女仆与原版 TLM 胶片，不触碰存档原有女仆/建筑；测试物已清理。

- 初版自动回床（已废弃）：曾做过受控致死测试；按 sensei 新设计改为当前胶片右键床版本，不再作为功能或验证内容保留。
- 当前修订版（2026-12-18 21:29–21:34）：`gradle compileJava --offline` / `jar` BUILD SUCCESSFUL；最终含默认死亡不掉落修订的 jar 216,293 字节，SHA256 `6CADF99BD6AB14B8952158225839C09709B9DB1952BE3848080AD5CA035C0C1C`（此前仅胶片右键床的中间构建 212,907/544994B3… 已备份）；已备份并替换 live jar 重启，21:33:39 `status screen=none level=minecraft:overworld pos=238.67,74.00,302.95 integratedServer=true world=12138`，无本项目 Mixin/类加载异常；自动化配置修正后 `[maidRespawn]` 仅保留 `enabled=true`，旧 `fallbackToWorldSpawn` 已清除；jar 中已无旧 `MaidBedRespawnHandler` / `EntityMaidSleepRecordMixin`，仅有新 `MaidFilmBedReviveHandler`。
- **最终含 keepInventory 修订的 live 冒烟（2026-12-18 21:44）**：`mods\maidtweaks-1.0.3-beta.jar` = 216,293 bytes SHA256 `6CADF99BD6AB14B8952158225839C09709B9DB1952BE3848080AD5CA035C0C1C`；替换重启后 `21:44:47 status screen=none level=minecraft:overworld pos=238.67,74.00,302.95 world=12138`，无本项目 Mixin/类加载异常；自动配置生成 `[maidRespawn] enabled=true` 与 `[maidKeepInventory] enabled=true`，旧 fallback 键清除。归档 `maidtweaks-film-keepinv-archive-20261218_214255`。
- **尚未实测**：右键床事件在真实游戏客户端的完整点击流程、真实 TLM 死亡墓碑取胶片、胶片消耗与床边重生观感；默认死亡不掉落实机链路（真实死亡→快照→写回胶片物品→墓碑只剩胶片→复活带回全部物品/经验且无复制丢失）也未实测。本轮没有向 sensei 的真实存档/角色背包里塞测试物，也没有模拟右键点击；因此只标“编译+启动冒烟”，不冒充受控游戏内通过。建议 sensei 下次进测试存档用一只可牺牲的测试女仆按真实流程验收，或明确允许芹娜用单独测试角色/创造物品做点击自动化。
