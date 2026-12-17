# 分支 / Fork 项目登记表

本仓库默认分支 `maidtweaks` 的 README 顶部有「项目分栏」，这里保存更详细的分支登记与以后 fork 的挂主页规则。

## 当前登记

| 分栏 | 分支 | 类型 | 状态 | 说明 / 入口 |
|---|---|---|---|---|
| 女仆微调（默认主页） | `maidtweaks` | 主研发分支 | 测试版 1.0.3-beta | TLM 体验向微调：睡眠、跟随、游泳、飞机兼容、Voxy 空中视野等；见仓库主页与 [DEV_HANDOVER](DEV_HANDOVER.md) |
| 船载具研发 | `maidtweaks-ships` | 独立研发分支 | 进行中（实验） | aleki's Nifty Ships 可选适配、女仆自动登船/下船、座位位置修正；不回写 `maidtweaks`，旧 `maidtweaks-aircraft` 不追加。说明见 [SHIP_BRANCH.md](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-ships/docs/SHIP_BRANCH.md) |
| 模组汉化包 | `maidtweaks-lang-zh` | 独立资源包分支（orphan） | 可用（机器翻译补全） | Minecraft 1.21.1 模组缺失键中文补全：71 个命名空间、3,522 键；含 `pack/`、`scripts/build_pack.py`、`dist/MaidTweaks-ModChinese.zip` 与校验 workflow。见 [分支 README](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-lang-zh/README.md) |
| 飞机兼容（旧快照） | `maidtweaks-aircraft` | 只读快照 | 冻结 | 保留历史，不再追加任何女仆/飞机改动 |

## 以后 fork / 新分支怎么挂主页

1. **独立分支**：每个 fork 或新方向单独开分支，不把实验内容混进默认分支 `maidtweaks`。
2. **主页分栏**：在默认分支 `README.md` 顶部的「项目分栏」表新增一行，并在本文件「当前登记」中补全说明。
3. **写清入口**：至少给出分支链接、分支说明/README；有成品资源包就给成品链接。
4. **写清状态**：实验/进行中/可用/冻结；不把第三方 jar、贴图、存档、玩家数据、Token、私人绝对路径放进仓库。
5. **可回滚**：每次改动保留备份与说明；分支独立，不互相覆盖。
