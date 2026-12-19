# Voxy Flight View（飞行视野独立实验分支）

> 状态：**独立分支的候选实验构建（0.1.0-beta），仅完成源码提取与离线构建审计；尚未单独装载实机飞行验证，不发布 Stable，也不冒充已通过性能验收。**

## 目的

将原先在 Maid Tweaks 内的 Voxy 飞行高度视野/LOD 调整独立出来，避免与女仆 AI、睡眠、账本等功能及版本节奏耦合。新模组不引用 Touhou Little Maid，也不需要先安装女仆微调。

## 功能来源

提取自女仆微调历史提交：

- `99b00f0`：高度飞行时保留地形加载与粗粒度 Voxy LOD，避免直接降低到云上最小精度。
- `299c894`：飞行剖面保留并连续维持远端区块，目标 Voxy section distance 使用配置值。
- `7e3dcb2`：相关实测记录。

移植时重命名包、模组ID、配置目录与日志前缀，去除一切女仆依赖/资源/mixin；算法主体保持同源。

## 独立身份

- mod id：`voxyflightview`
- 版本：`0.1.0-beta`
- Java 包：`com.serina.voxyflightview`
- 构建要求：Minecraft 1.21.1 / NeoForge 21.1.x / Java 21
- Voxy通过反射按可选集成处理；未安装Voxy时客户端优化捕获类缺失并退出，不改女仆或飞行物理。
- 配置：`config/voxyflightview/flight-view.json`

## 行为摘要

- 玩家处于飞行/乘客/离地状态且高于起始高度时启用高度剖面；默认起始Y=120，云基183，完全高空663。
- `preserveFlightChunkLoading=true`：空中保留服务器原始视距，同时仍可按高度降低模拟距离；客户端将Voxy sectionRenderDistance至少保持到`flightVoxySectionRenderDistance`默认8（8×32=256区块目标），细分尺寸仍可粗化以减远端绘制成本。
- 下降/落地恢复进入飞行前的服务端视距、模拟距离及Voxy基准设置。
- `pauseBackgroundWorkAtCloudBase`默认false；与保留飞行雾化视野同时开启时不会后台暂停摄取。切换到旧收缩行为需自行调整配置并验证。

## 构建/审计

- 离线 `jar` 构建成功。
- 产物 `voxyflightview-0.1.0-beta.jar`，13,085字节，SHA-256 `6006FF6B78862F076E6484C35A4EB15BC9DFBFEAF1EFE20C90FE88C7E64BDACE`。
- 已检查包内容仅独立模组类及`META-INF/neoforge.mods.toml`，依赖仅neoforge/minecraft，无maidtweaks/touhou/littlemaid资源或依赖。
- **未完成**：单模组实机启动、超平坦/现有世界高空飞行截图、长距离持续地形加载、下降恢复逐字段、与不同Voxy版本兼容、与MaidTweaks beta.3同装无冲突、性能/内存收益量化。此前母项目内的飞行观察不能冒充独立版实机通过。

## 与女仆微调关系

女仆微调从beta.3起不再携带本飞行分支改动，保留原通用高度优化底盘（若上游基线已有）。两模组可以独立更新；是否同时启用由使用者决定。旧beta.2与独立版同时启用可能重复调节Voxy，不建议。
