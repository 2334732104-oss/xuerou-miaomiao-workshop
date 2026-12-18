# 分支 / Fork 项目登记表

仓库主页：https://github.com/2334732104-oss/xuerou-miaomiao-workshop

本文件是「项目分栏」的详细登记表，也是以后 fork / 新增 MC 分支挂主页的规则。

## 当前登记

| 分栏 | 分支 | 类型 | 状态 | 入口 / 说明 |
|---|---|---|---|---|
| 女仆微调 (Maid Tweaks) | `maidtweaks` | 主模组分支 | ⚠️ Beta / 部分验证 | [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks)；1.0.3-beta，含睡眠/跟随/游泳/飞机兼容/Voxy 视野 |
| 女仆护卫 (Maid Guard) | `maidguard` | 独立模组分支 | ⚠️ Beta / 核心已用 | [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidguard)；独立护卫，TACZ 可选 |
| 船载具研发（拼装船适配） | `maidtweaks-ships` | 独立研发分支 | 🧪 实验 / 未经完整实机验证 | [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-ships) · [研发说明](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-ships/docs/SHIP_BRANCH.md)；服务端上下船/坐姿仅局部测试，长航/客户端 GUI/Sloop 待验收 |
| 模组汉化包 | `maidtweaks-lang-zh` | 独立 orphan 资源包分支 | 📦 可用（机器翻译补全） | [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-lang-zh) · [成品 zip](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/maidtweaks-lang-zh/dist/MaidTweaks-ModChinese.zip) |
| 光速船 (Lightspeed Boat) | `lightspeedboat` | 独立模组分支 | 🚧 WIP / 未经实机验证 | [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/lightspeedboat)；NeoForge 1.21.1 移植骨架；驱动/转向/同步/实机验证未完成，不发布 jar |
| 苦力怕微调 (Creeper Tweaks) | `creepertweaks` | 独立模组分支 | 🚧 WIP / 未测试 | [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/creepertweaks)；Creeper Overhaul 联动 |
| 飞机兼容旧快照 | `maidtweaks-aircraft` | 只读快照 | 🧊 冻结 | [分支](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidtweaks-aircraft) |
| 仓库主页/索引 | `main` | 索引与愿望单 | 当前页 | 仅 README / BRANCHES 等门面内容，不放模组源码 |

## 以后 fork / 新分支挂主页规则

1. 新 fork/新方向单独建分支，不混入 `main` 与其它模组分支。
2. 在默认主页（`main` 的 `README.md`）「项目分栏」新增一行，并同步本表。
3. 写清方向、状态（✅/⚠️/🧪/🚧/📦/🧊）、入口链接和版本/说明。
4. 发布模组遵守「中文名 (English Name)」命名约定，源码/构建/Release 放各自分支。
5. 不上传第三方 jar、贴图、存档、玩家数据、Token、密钥或私人绝对路径；第三方兼容只通过事件/反射/可选 mixin，不改 jar。
6. 改动先备份、可回滚，并保留交接/验证文档。
