# 女仆微调 · 胶片床边复活 + 女仆死亡不掉落 (Maid Tweaks: Film Bed Revival & Keep Inventory)

> ## 状态：⚠️ 新功能测试分支（Beta）· 已编译并 live 启动冒烟；右键床与真实死亡携带物品的完整游戏内流程待实机验收
>
> - **版本与来源**：基于女仆微调主线 `1.0.3-beta`（`08358f0`）的独立功能分支 `maidtweaks-maid-respawn`，不并入主线直到另行完整验收。主线已有的睡眠/找床、跟随、游泳、飞机兼容、Voxy 高空视野等全部保留；主线 Beta 边界同样适用。
> - **设计原则**：尽量不动模组原版逻辑，不搞繁文缛节。女仆应该像陪玩家一起生活的朋友，而不是需要精心维护的工具。初版曾尝试“致死瞬间拦截自动回床”，已按 sensei 的设计**整段废弃并移除**；当前不取消/不改写 TLM 的死亡、墓碑、胶片生成、祭坛、神龛、护符逻辑，不改第三方 jar，也不新增任何 Mixin。

## 功能一：拿着死亡女仆的胶片右键家里的床，免费接她回来

1. TLM 原版死亡照常发生并生成墓碑，墓碑里有她的胶片。
2. 玩家只要把胶片带回家，**主手或副手拿着这张胶片右键家里的床**（各色原版床、继承 `BedBlock` 的模组床、`touhou_little_maid:maid_bed` 女仆床都可以；点到床脚会自动找头）。
3. `MaidFilmBedReviveHandler` 在 `RightClickBlock` 事件拦截这次用床，不会变成睡觉、设置重生点或误用方块。用原版 `BedBlock.findStandUpPosition`（玩家尺寸）找床边安全落脚点和朝向；床边被完全堵住时只提示“没有足够安全空间”，**不消耗胶片**。
4. 核心复活直接调用 TLM 自己的 `ItemFilm.filmToMaid(...)`：原版读取胶片数据、发布 `MaidAndItemTransformEvent.ToMaid`、生成女仆、播原版粒子/音效、按原规则消耗这一张胶片。**不需要祭坛、神龛、仪式建筑、青金石、额外素材、扣血或等待。**
5. 原版 API 只接受整数坐标会把新女仆放在方块角；本模组只找出刚生成的这一只女仆，把她精确挪到床边安全点、面向床外、站姿、清速度/摔落，并给 40 tick 短暂保护。动作栏轻轻提示：“%s 在床上睁开眼，回到了你身边”。
6. 原版祭坛/神龛/护符路径全部保留，玩家想用仪式方式也照旧可用。

## 功能二：女仆默认开启死亡不掉落（Keep Inventory）

> `[maidKeepInventory] enabled = true`（**默认开启**）。全局 `general.enabled=false` 时连同其它功能一起停用。

- TLM 原版死亡会把女仆背包/装备/饰品/经验/背包内物品抽出来放进墓碑，并从胶片数据中剥离这些字段，所以原生胶片复活只带回“人”。
- 本分支通过 TLM 官方事件 `MaidDeathEvent`（只观察、**绝不取消**）在死亡前保存活着的女仆 NBT 快照；TLM `ItemFilm#maidToFilm` 发布 `MaidAndItemTransformEvent.ToItem` 时，把被抽走的物品数据写回那张胶片的 `MAID_INFO`；`MaidTombstoneEvent` 时把墓碑里已被抽出的重复物品格清空，只留下**装有全部家当的胶片**。
- 结果：死亡照常发生、墓碑照常出现（里面只有胶片），但**没有任何东西丢失或复制**。用胶片复活（我们的右键床免费路径，或 TLM 原生神龛/祭坛）时，女仆带着原背包、装备、饰品、经验、背包内物品一起回来；不需要再去墓碑东拼西凑或担心爆装。
- 保留的数据组：`MaidBackpackType`、`MaidInventory`、`MaidBaubleInventory`、`MaidHideInventory`、`MaidTaskInventory`、`MaidExperience`、`ArmorItems`、`HandItems`、`MaidBackpackData`（熔炉/储罐等内容随快照保留）。
- 置 `false`：完全恢复 TLM 原版——物品单独散放在墓碑里，胶片只带女仆本人；本模组不干预墓碑内容。
- 这不是全局 `keepInventory` 游戏规则，不影响玩家/其它生物；也不取消死亡事件或复活护符。TLM 对死亡的好感度记录等其它原版副作用保留。

## 配置（`config/maidtweaks-common.toml`）

```toml
[maidRespawn]
    # 拿死亡女仆胶片右键床免费复活（默认 true）
    enabled = true

[maidKeepInventory]
    # 女仆默认死亡不掉落，物品随胶片保存/带回（默认 true）
    enabled = true
```

- `[maidRespawn]` 旧自动回床版的 `fallbackToWorldSpawn` 已废弃并被 NeoForge 清理。
- 通知文本见 `assets/maidtweaks/lang/zh_cn.json` / `en_us.json`：`maidtweaks.bed_revived`、`maidtweaks.bed_revive.no_space`。

## 验证状态（诚实边界）

- **已验证**：离线 `compileJava` / `jar` 成功；live 12138 部署启动正常、无本项目 Mixin/类加载错误；旧自动回床类不在 jar；部署后配置自动生成 `[maidRespawn] enabled=true` 与 `[maidKeepInventory] enabled=true`，旧键被清理；游戏保持运行本构建。
- **尚未实测（所以 Beta）**：真实游戏右键床事件全流程（取消点击、TLM 原版 API 生成、胶片消耗 1、精准床边落点、提示/粒子观感）；真实女仆死亡后的默认不掉落实机链路（死亡→快照→胶片携带→墓碑只剩胶片→右键床/原生祭坛或神龛复活后背包装备经验完整恢复、无复制/丢失）。本轮没有自动模拟鼠标右键、没有向真实角色背包塞测试物、没有用存档原有真实女仆做死亡测试，因此不冒充“实机通过”。
- **建议验收步骤（测试存档）**：给一只可牺牲的测试女仆放几件标记物品 → 让她按原版死亡 → 确认墓碑里只有一张胶片、原物品没有另掉落 → 取回胶片 → 回家拿胶片右键床 → 确认她在床边满血站起、胶片少一张、背包/装备/经验一起回来；再用一只测试女仆走 TLM 原生神龛/祭坛确认同样带回家当。

## 潜在问题与限制

- 只识别原版/`BedBlock` 子类/`touhou_little_maid:maid_bed`；其它未继承 `BedBlock` 且注册名不是女仆床的自定义床不触发。
- 无数据/无效胶片由 TLM 原版逻辑处理；右键床取消的是这次方块使用，创造模式胶片消耗遵循 TLM 原行为（`film.shrink(1)`）。
- `filmToMaid` 先把新实体按整数方块角加入世界、同 tick 内本模组才精确居中；正常客户端看不到这一瞬，但极端同 tick 查询或原版粒子位置可能偏半格以内。
- 胶片复活数据按 TLM 胶片规则；本模组默认把背包/装备等嵌入胶片，但这只保证列出的标准 TLM 容器/经验字段。其它模组若在自己的独立存储中保存附加物品/NPC 数据，仍遵循它们自己的死亡规则；未逐一联测。
- 穿戴消失诅咒物品在快照中保留，相当于死亡不掉落；若需要原版诅咒销毁语义请关闭 `maidKeepInventory` 或手动处理。
- `MaidTombstoneEvent` 清理假定墓碑里非胶片物品都是 TLM 刚从女仆身上抽出的那一份；若其它模组在同一事件里额外放入独立物品，可能被本功能的默认不掉落清掉，建议启用时避免混用这类模组。
- 好感度死亡记录、其它模组挂接死亡事件的副作用、TLM 护符先于死亡触发等原生行为仍可能发生；本功能观察不取消死亡事件。
- 多人/专用服务器、跨维度、原生祭坛/神龛与本功能同时使用的手动回归未做；自动测试只在单人集成环境启动冒烟。
- 旧自动回床版的“记录最后睡过的床/世界出生点回退/同实体免死”已完全移除，不属于本分支功能；任何床都可作为“家里的床”。

更细的逐项说明与验证记录见 [docs/FILM_BED_REVIVE.md](docs/FILM_BED_REVIVE.md)。主线继承的通用已知问题见 [KNOWN_ISSUES.md](KNOWN_ISSUES.md)。MIT。
