# 统一配方 / 物品互通补丁 (MaidTweaks Unification Patch)

> ## 状态：✅ 自用稳定（本地实机验证 · 数据存档兼容补丁；只面向本机 1.21.1 整合包）
>
> - **它不是玩家玩法模组**：没有 Java 类、没有新增物品/方块/贴图/音效，只是一个 **NeoForge data-only 全局模组**，通过数据标签与 `recipe_modifier add_alternative` 让不同模组里的同名可用材料/木材/工具在配方输入里互通，并恢复被第三方空文件覆盖的 4 个原版配方。新存档/旧存档都会自动生效（全局代码层加载）。
> - **当前归档版本**：`2.0.0`。成品 `dist/maidtweaks-unification-2.0.0.jar`，106,888 字节，SHA256 `9139d28081658c5f3c3c717a8b29629a5a36ff90e79770a7e0270a6c90aaa753`，与本地 live 运行包逐字节一致（见 `reference/manifest.json`）。
> - **分支来源**：独立 orphan 分支 `maidtweaks-unification`（无父提交）。由本机整合包静态审计脚本与通用引擎 v2 演化而来；不属于 `maidtweaks` 女仆代码分支，也不改任何第三方模组 jar。早期人工版 v1.0.0 已被本自动引擎版 v2.0.0 取代（旧版仅本地备份，不再发布）。
> - **解决的问题/改进**：基于「同名跨模组类 + 通用材料词表 + 已有 canonical 标签推导/合成 + 配方输入替代」统一去重，不写按模组硬编码分支。接受 265 个等效类、生成 177 组/384 条有序 `add_alternative`、给已有标签补 26 个/66 个值、新建 125 个合成标签/253 个值、恢复 4 个原版配方；运行时探针自动剔除 3 个未注册幽灵 ID。原先 `c:crops/tomato`、`c:tools/knife` 等标签/直引缺失造成的同名物品不互通由此缓解。
> - **本机实机验证**：Minecraft 1.21.1 / NeoForge 21.1.235 客户端多次启动并进入存档 `12138`；日志确认本模组 2.0.0 加载、Loaded 19587 recipes（较基线 +4，4 个空配方错误消失）、Found 182 recipe modifiers、Applied 3545371 modifications in 3.244s、本模组 tag/recipe 错误 0、世界正常进入。

## 潜在问题 / 局限（务必阅读）

- **仅本机整合包环境实机验证**：生成物包含该整合包 318 个模组语境下的物品 ID/标签/配方假设；换整合包、删改模组、升级模组版本后可能出现悬空引用、覆盖或目标变化，不保证通用整合包开箱即用。重新生成需先做运行时探针与日志验证。
- **自动版范围更大**：v2 自动算法覆盖含 123 个 woodset 等价类，比手工版广；启动比基线多约 2.1–2.2 秒（生成/校验与 177 modifier 应用）；纯服务端/客户端都要安装同版数据模组才能一致生效。
- **只统一配方输入，不改输出、不删物品**：不会让两个模组的同名物品自动变成同一个物品；存储/交换/标签消费端若不读这些标签，仍可能不互通。
- **未处理的已知问题**：重复木箱/木桶等产出冲突（如 cratedelight 与 farmersdelight 的多组同配方输出）需要人工拍板保留方案；第三方模组自带损坏 lang JSON 不属于本补丁范围；策略词表/黑名单仍可能漏判或误判某些同名物（例如泛化名/特殊工具）。
- **数据行为不可回滚物品堆叠**：回滚方式是删除/替换 live `mods` 中本 jar；已因替代配方做出的物品不会自动还原。
- 本 jar 只重新分发我们生成的标签/配方修改 JSON 与 mod 元数据，不包含第三方 jar 或美术资源；物品注册名归各模组作者。

## 仓库内容

| 路径 | 说明 |
|---|---|
| `dist/maidtweaks-unification-2.0.0.jar` | 与 live 一致的可直接安装归档成品 |
| `engine/unification_engine.py` | 通用引擎公开归档版（已去私人路径；可运行见下） |
| `engine/ghosts.json` | 运行时探针确认并剔除的未注册 ID |
| `reference/REPORT.md` | 算法流程、统计与验证说明 |
| `reference/equiv_classes.json` | 265 接受类、142 跳过类及候选标签推导记录 |
| `reference/manifest.json` | 标签/合成/替代类清单与 jar 校验（路径已相对化） |
| `reference/generated/` | 332 个生成的数据文件（标签/recipe_modifier/恢复配方） |

## 重新生成（面向开发者）

公开分支不携带审计输入（它们由本地整合包扫描/第三方模组数据派生，体积大且属本地）。若已有同类输入，可设环境变量后运行，输出全部写到 `UNIFY_WORK_DIR`（默认 `engine/work`，脚本会重建该目录，不会删自身）：

```bash
set UNIFY_AUDIT_DIR=<静态审计目录，含 item_same_name_enriched.json 与 item_tag_overlap_groups.json>
set UNIFY_RESTORE_DATA=<恢复配方数据目录，含 minecraft/recipe/*.json>
set UNIFY_WORK_DIR=engine/work
python engine/unification_engine.py
```

校验边界：归档前用公开脚本对同一原始输入重跑，输出 jar 同为 106,888 字节、333 个条目逐文件 SHA256 与成品一致（仅 zip 时间元数据导致整包哈希不同）；本机装的是归档成品包。修改策略词表/黑名单/恢复配方集合后必须重新探针实测，不要直接覆盖稳定用的 jar。
