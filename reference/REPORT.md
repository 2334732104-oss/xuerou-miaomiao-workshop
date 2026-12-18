# 统一配方/物品去重引擎 v2.0.0 报告

## 目标

用一套通用算法给整合包做配方统一与同名物品互通，不写任何按模组分叉的适配代码；所有模组走同一套等价类、标签推导和配方替代规则。

## 算法流程（全通用）

1. **候选等价类**
   - 输入：静态审计的「同名跨命名空间物品」特征（显示名、真实 ID、直接配方引用数、标签中介引用数、标签归属）。
   - 过滤：泛化/占位名黑名单（Music Disc、Banner Pattern、Smithing Template、Example Item 等）、Spawn Egg、非原料/材料/工具类词（通用词表）、少于 2 个有效跨模组成员的组。
   - 通用词表与规则全部是全局策略，不含任何模组名判断。

2. **等价类成员与形态分类**
   - 仅保留通过运行时探针验证的物品 ID；形态按名称通用词分类（woodset / item / tool 等）。
   - 输出 265 个接受的等价类；142 个候选被跳过（原因见 equiv_classes.json）。

3. **canonical 标签自动推导**
   - 对每个等价类，从通用命名空间（c:/forge:/neoforge:/common）的标签中找包含其成员的标签；
   - 排除超宽泛/分类总标签（c:foods、c:tools、c:ingots、c:eggs、c:enchantables 等）；
   - 若标签末段与类名归一化概念一致（如 Tomato→c:crops/tomato）、或包含类头部词（Iron Knife→c:tools/knife、Fried Egg→c:foods/cooked_egg）、或类成员已被该标签覆盖 ≥50%，则把缺失成员追加进该标签（replace=false）；
   - 若没有可复用的已有标签，则生成合成标签 maidtweaks:unified/<slug>。

4. **配方输入自动统一**
   - 对跨模组且实际被配方作为输入使用的等价类（usable member ≥2 且跨命名空间），给使用其中任一成员的配方添加其它成员作为 alternative（recipe_modification 的 add_alternative）；
   - 只影响输入选项，不改配方输出，不删物品。

5. **运行时探针校验（自动剔除幽灵 ID）**
   - 探测版在 mod 内附带临时 tag _validate_all 列出全部将写入的 381 个 ID；
   - 启动后由 TagLoader 自动报告未注册 ID，解析日志得到 ghost 列表；
   - 二次生成时剔除 ghost，重新计算等价类/标签/配方替代，再做最终启动验证。
   - 本轮自动抓到的 ghost：culturaldelights:ginger、expandedelight:lemon、more_engines:compressed_fuel。

## 产物与数字（v2.0.0）

- 等效类：接受 265 个；跳过 142 个（非原料/材料/工具词 130、Spawn Egg 6、泛化/占位名 5、有效跨模组成员不足 1）
- 配方 modifier 组：177 组 / 384 条有序 add_alternative；其中形态分布 woodset 123、item 51、tool 3
- 已有 canonical 标签补充：26 个标签、66 个值
- 合成 canonical 标签：125 个（maidtweaks:unified/*）、253 个值
- 合计标签文件：151 个（其中 125 个合成）
- 恢复配方：4 个（另行保留）
- 运行时校验 ID：381 个，最终 0 个缺失引用
- 成品：dist/maidtweaks-unification-2.0.0.jar，106,888 字节
  SHA256 9139d28081658c5f3c3c717a8b29629a5a36ff90e79770a7e0270a6c90aaa753
- 源脚本：unification_engine.py（本目录归档），幽灵记录：ghosts.json

## 最终运行验证（fresh launch 06:34–06:35）

- 模组列表：MaidTweaks Unification Patch 2.0.0 (maidtweaks_unification)
- RecipeManager：Loaded 19587 recipes（原 19583，+4；空配方错误消失）
- RecipeModification：Found 182 recipe modifiers（5 个原有素食乐事 + 177 个本模组）；Applied 3545371 modifications to recipes in 3.244 s
- 本模组 tag 错误：0；Error loading recipe modifier maidtweaks_unification：0
- world 12138：screen=none，正常进入。
- 对比 v1 手工版：53 组/122 条、1.02s、58 modifiers；v2 自动版 177 组/384 条、3.24s、182 modifiers。统一算法大幅扩大了覆盖，同时启动多花约 2.2 秒。

## 回滚与备份

- 全局 v1 之前备份：<本地 notes 归档目录>
- 引擎 v2 前备份：<本地 notes 归档目录>（含 v1 jar、datapacks、ROLLBACK.txt）
- 回滚：删除 mods\maidtweaks-unification-2.0.0.jar；若要回 v1，把备份里的 1.0.0 jar 复制回 mods。world 没有安装本补丁 datapack。
