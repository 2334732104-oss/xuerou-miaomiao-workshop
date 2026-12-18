# 雪柔喵喵的 1.21.1 模组杂物箱 ฅ^≥ ω ≤^ฅ♡

这里存放各种用途互不相干、各自独立维护的开源小模组。  
**每个模组 / 方向一个独立分支**；源码、构建配置、更新说明和 Release 都在对应分支下。

> 本仓库主页同时是我们的**门面、排期表和画饼愿望单**。  
> 状态标记：✅ 可用（已实机测试） · ⚠️ Beta（可用但部分待验证） · 🧪 独立研发中 · 🚧 WIP（未完成/未测试） · 📦 资源包 · 🧊 冻结快照。

## 项目分栏

| 项目 / 分支 | 方向 | 状态 | 说明与入口 |
|---|---|---|---|
| **女仆微调 (Maid Tweaks)** · `maidtweaks` | 女仆体验向微调 | ⚠️ Beta / 部分验证 | 1.21.1 NeoForge；睡眠/跟随/游泳/飞机兼容/Voxy 高空视野等。[分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks) · [Release](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.2-beta) |
| **女仆护卫 (Maid Guard)** · `maidguard` | 独立护卫模组 | ⚠️ Beta / 核心已用 | 主人被锁定/攻击时女仆切换武器反击；事件驱动、TACZ 可选。[分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidguard) · [Release](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidguard-v1.0.3-beta) |
| **船载具研发（拼装船适配）** · `maidtweaks-ships` | aleki's Nifty Ships 适配 | 🧪 实验 / 未经完整实机验证 | 女仆自动登船/下船、座位位置修正、原版问题清单；服务端上下船/坐姿仅局部测试；长航/客户端 GUI/Sloop 待验收。[分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-ships) · [研发说明](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-ships/docs/SHIP_BRANCH.md) |
| **模组汉化包** · `maidtweaks-lang-zh` | 1.21.1 zh_cn 补全 | 📦 可用（机器翻译补全） | 71 个命名空间、3,522 个缺失键；仅补缺失键资源包，含源文件/构建脚本/成品 zip。[分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-lang-zh) · [资源包成品](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-lang-zh/dist/MaidTweaks-ModChinese.zip) |
| **光速船 (Lightspeed Boat)** · `lightspeedboat` | 1.21.1 NeoForge 移植 | 🚧 WIP / 未经实机验证 | 移植骨架（配置 + 摩擦 mixin 近似）；驱动/转向、双端同步与实机验证未完成；暂不发布 jar，后续规划半砖轨道平滑导向。[分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/lightspeedboat) |
| **苦力怕微调 (Creeper Tweaks)** · `creepertweaks` | Creeper Overhaul 联动 | 🚧 WIP / 未测试 | 原版苦力怕中立化、雪原苦力怕和平宠物/喂食；待实机测试后发 jar。[分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/creepertweaks) |
| **飞机兼容（旧快照）** · `maidtweaks-aircraft` | 历史快照 | 🧊 只读冻结 | 保留历史，不再追加女仆/飞机改动。[分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-aircraft) |

> `main` 仅作本主页/索引与愿望单，不放模组源码；模组源码、构建与发布都在各自分支。  
> 以后 **fork / 新增的 MC 分支** 统一登记在 [BRANCHES.md](BRANCHES.md)，并在本表新增一行挂到主页。

## 排期与愿望单

> 排期会随实机反馈调整；愿望单是“想做的事”，不是交付承诺。

### 当前排期（近期）

- **Maid Tweaks**：1.0.3-beta 实机回归与反馈修正（睡眠/找床、跟随、游泳、飞机背包、Voxy 高空视野）。
- **Maid Guard**：中立怪过滤、安全待机、TACZ 弹药兼容继续实机测试；与 Maid Tweaks 保持 NBT 松耦合。
- **船载具研发**：AlekiShips 2.0.0 dev 适配；真实航行与 Sloop 回归；原版问题逐项自研修正（建造吞材料、Tooltip 崩溃、停靠船乱吸女仆、乘客姿态/朝向、水上下船与靠岸生命周期）。
- **模组汉化包**：机器翻译条目按实机反馈润色；新模组/新版本缺失键继续追加。
- **Creeper Tweaks / Lightspeed Boat**：补完未验证部分并实机测试，通过后按双语命名约定发布 jar。

### 远期愿望单（画饼，不承诺时间）

- **飞控 / 航电（独立分支待开）**：机场之间的定点自动导航、自动进近、下滑道建立、跑道对齐、优雅且符合直觉的自动降落；先做只读 PAPI / ILS HUD，再做姿态增稳与飞行指引，最后自动拉平与滑跑；以 KSP 社区成熟思路为参考，做 MC 本地化实现。
- **轻量 Blockbench 模型补丁工作流**：不改第三方 jar，先改别人成熟的模型；只调整 `.bbmodel` 视觉、碰撞盒与连接点，差异重封包并加载测试，不搞全量建模。
- **女仆护卫紧急救援**：类似 Apple Watch 车祸检测的救命机制——条件判定成立后自动触发，不等待人工确认；已记录原则，排期在大后面。
- **游戏内生活配套**：把只有柱子的洋馆修完让女仆住进去；机场/跑道等景观配套随飞控愿望推进。

### 新分支怎么挂主页

1. 从独立分支开发，不把实验内容混进 `main` 或其它模组分支；
2. 在本 README「项目分栏」和 [BRANCHES.md](BRANCHES.md) 各加一行：方向、状态、入口；
3. 发布模组保持「中文名 (English Name)」双语命名；
4. 不把第三方 jar、贴图、存档、玩家数据、Token 或私人绝对路径上传仓库；
5. 每次改动先备份、可回滚，并在对应分支留下交接/验证记录。

## 分支约定

- `main`：仅索引、门面、排期与愿望单。
- `maidtweaks` / `maidguard` / `creepertweaks` / `lightspeedboat` / `maidtweaks-ships`：对应模组/方向的独立源码分支。
- `maidtweaks-lang-zh`：独立 orphan 资源包分支，仅汉化包源文件/构建脚本/成品。
- `maidtweaks-aircraft`：旧快照，只读保留。

## 许可证

各模组许可证见对应分支；本仓库整体使用 MIT。
