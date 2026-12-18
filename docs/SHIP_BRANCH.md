# Ships 独立研发分支（maidtweaks-ships）

> 状态：实验分支，**未经完整实机验证**（服务端上下船/坐姿高度仅做过局部测试；真正长时间海上航行、客户端视觉与背包 GUI 点击、Sloop 回归、多人多女仆座位与船体损坏场景尚待完整验收）。已从 `maidtweaks` 7e3dcb2 切出；船相关的后续研发只在本分支进行。

## 分支规则

- `maidtweaks`：女仆主分支，保持既有稳定功能，不接收船只实验改动。
- `maidtweaks-aircraft`：旧飞机快照分支，不再追加任何改动。
- `maidtweaks-ships`：船载具与海上女仆生活体验的独立研发分支。
- 船模 jar（aleki's Nifty Ships dev/1.21 2.0.0）是可选运行依赖，只放在本地环境，不提交到仓库或归档代码；代码通过 `AlekiShipsCompat` 反射隔离，没装船模时自动失效。
- 不修改第三方船模 jar；需要兼容修正时使用 `@Pseudo` 可选 mixin，并标注适用的开发版行为。
- 每次改动先备份、可回滚；live jar 保持 `1.0.3-beta` 后缀，归档放本地 notes。

## 当前研发方向

目标：让船成为女仆和 sensei 的海上移动小家，而不是硬核航海模拟。

### 已落地（第一版桥接）

- 跟随且开启「可骑乘」的女仆自动登上非驾驶空舱；不抢驾驶位，不改操控/驾驶舱/相机。
- 主人下船后女仆安全下船并恢复地面跟随；不会卡在船体里。
- 修复 dev 版 `EmptyCompartmentEntity#positionRider` 对 TLM 女仆的竖直位置双重 Y 叠加。
- 船上空手右键女仆打开背包沿用飞机同款链路。

### 下一阶段候选（按需选择，不盲目堆功能）

1. **海上生活体验**：确认 Sloop/Rowboat 在真实航行、靠岸、抛锚、下船时的长期稳定性；水上下船落到水面/浅滩的体验打磨。
2. **甲板/客舱生活**：女仆在船上仍能像在家一样放松；后续再评估船舱床铺、歌厅/茶座等，不破坏“睡眠必须走回床、不传送”的底线。
3. **不抢操控的甲板帮手**：在不改船帆/锚/舵控制权的前提下，探索女仆在甲板上的陪伴/钓鱼/搬运等轻量交互，遵守“复杂实现藏进简单无感操作”。
4. **体验验收**：实机确认客户端坐姿、背包点击、船体碰撞、多人多女仆座位分配，以及船被破坏/卸载时的安全下船。

## 回滚

- 回退到主女仆分支运行：使用 `maidtweaks` 主分支归档中的 205886 版 jar，并移除本地 `alekis-nifty-ships-2.0.0-dev-mc1.21.1.jar`。
- 完整部署/配置/世界备份见本地 handover 与 ROLLBACK-INDEX。


## 原版问题清单与自研改进（不等上游）

原则：不改第三方船模 jar、不把第三方 jar/贴图传进仓库；所有修正作为 `maidtweaks-ships` 分支内的可选 `@Pseudo` mixin / 反射桥实现，缺少船模时自动静默；必要时只读本地船模源码定位原因。

### 已在自己分支修复

- [x] 非玩家乘客竖直位置：dev 2.0.0 的 `EmptyCompartmentEntity#positionRider` 把世界坐标 Y 当局部 Y，TLM 女仆会飞到甲板上空；已在 `AlekiShipSeatPositionMixin` 修正（目前只动 EntityMaid，玩家/其他生物不动）。
- [x] 船主离开后女仆安全下船、重新登船与背包右键复用：`MaidShipHandler` + 现有 `MaidInteractClientHandler`。
- [x] 统一乘员稳定层（第一项，2026-12-18）：玩家与所有生物共用的确定性座位几何 + 船体网络插值恢复。详见下方“统一乘员稳定层”与 `docs/VALIDATION_LOG.md`。

## 统一乘员稳定层（2026-12-18，已部署 live，局部验证）

> 状态：代码已编译并部署到 live，服务端座位几何与服务端跟随已做实机命令验证；客户端视觉（是否肉眼完全不抖）与长航仍需 sensei 实机验收。整条船分支依然是实验分支。

### 根因与改动

1. **玩家每隔一帧被抬高 5 cm（周期 2 tick）**：`EmptyCompartmentEntity#positionRider` 用乘客上一 tick 的世界眼位与 compartment 本 tick 的 Y 比较来加 `localY`。对静止 Sloop 座位，这个反馈环的稳态是 `localY = 0.05 ↔ 0` 交替；对玩家眼睛高度 1.62 恰好 ±0.05 格。船体起伏/加速时还会单向累积、不回弹。
   - 改为无记忆的确定性几何：`ShipRiderStability.positionRider` 只使用当前 compartment 变换与乘客自身眼高/附件；Sloop 座位稳定抬升 0.05（与旧代码“抬起”相位一致），Rowboat 座位沿用原高度。
2. **除女仆外所有生物坐骑世界 Y 被算两遍**：旧 mixin 只对 `EntityMaid` 事后纠正。新 `AlekiShipPassengerSeatMixin` 在 `positionRider` 入口统一接管玩家、女仆、普通生物、盔甲架与加农炮 helper，局部 Y 只取“座位附件 + 乘客脚部附件”。女仆结果与旧修正公式一致；牛/鸡等原版生物不再飞上天。
3. **船体远程呈现没有插值**：`AbstractVehicle` 有 `tickLerp()` 与 `lerpSteps/lerpX…` 字段，但从未覆写 `lerpTo()`，继承的 `Entity#lerpTo` 直接瞬移。新增 `EntityShipHullNetworkMixin` + `AlekiShipHullStabilityMixin`：仅对实现了 `ShipHullLerpAccess` 的船体把网络目标写入原有字段，`tickLerp` 以 1/steps 指数插值，并实现 `lerpTarget*()` 以便连续相对移动包平滑叠 target；本地预测接管时清空全部 lerp 残余。
4. **远程客户端二次模拟**：非本地控制的船体在客户端仍跑风/浮力/控制并叠加 synced `deltaRotation`。`AlekiShipRemoteTickMixin` 在远程呈现时停掉客户端 float/wind/control 外推；`Entity#move` 对远程呈现的船体不再本地位移。`tickLerp` 对 yaw 预减 `deltaRotation`，抵消 `AbstractAlekiBoatEntity#tick` 末尾无条件的 `+deltaRotation`，保证本 tick 最终 yaw 就是插值结果。本地驾驶员自己的预测客户端不受影响；Sloop 空闲 10 秒交还服务端权威的机制保留（本地有驾驶员时不取消 `tickControlBoat`，让输入轮询仍可把空闲计时清零）。
5. **compartment 的 lerp 残余**：`AlekiShipCompartmentLerpMixin` 对骑在 `VehiclePart` 上的 compartment 停用其独立网络 lerp 并清零残余；位置只由 `VehiclePart#positionRider` 每 tick 统一摆放。

### 设计取舍 / 潜在风险（待验收）

- 低通阻尼采用船模原本意图的指数插值（每 tick 向最新 target 收敛 1/steps），没有在权威位置之上再叠二阶滤波，避免额外滞后和“粘滞感”。`partialTick` 渲染仍由原版以各实体 `xo/yo/zo → x/y/z` 线性插值完成；修正后各级实体历史锚点均由同一船体变换生成。
- 远程呈现客户端不再本地跑船的物理；若其他模组依赖客户端本地船的 `deltaMovement/status` 做特效，可能需要观察。
- 玩家眼高按当前 pose 取；若玩家在船上处于非 STANDING 姿态导致眼高异常，座位高度可能随之变化。
- 未改动第三方船模 jar；保留 `AlekiShipsCompat` 缺船模静默禁用。

### 待逐项处理（已知/源码可见）

- [ ] **建造中船只吞材料**：手持蓝色锤子给建造中船体补材料时，可能删除整组物品却只记 1 个材料（上游 MR 88 有此修复但未合并进 dev/1.21；我们不等，自己用 mixin 跟进）。
- [ ] **建造中船只 Tooltip 崩溃**：WAILA/Jade 读取建造中船体时可能抛异常（同上，上游 MR 中有相关修复）。
- [ ] **停靠船自动吸纳附近生物过主动**：`EmptyCompartmentEntity` 会把碰到的非玩家小生物直接收进空舱；对女仆应只由 `MaidShipHandler` 在船主在船上时主导登船，避免主人只是路过停靠的船就把女仆吸走。
- [ ] **乘客姿态/朝向细节**：源码存在 `getRidingPose()` 的 TODO、`clampRotation` / 头部朝向累加等待验证点；优先保证女仆坐姿自然、不摇头晃脑或穿模。
- [ ] **水上下船与靠岸生命周期**：真实航行、急停、抛锚、船被破坏/卸载时女仆安全落点与恢复跟随。
- [ ] **开发版本地化/提示**：源码仅含部分语言文件，中文名与操作提示可以后续用资源包/翻译层补齐（不修改船模 jar）。
- [ ] **Sloop 大船回归**：25 个乘客位、多女仆座位分配、不同船型的登船距离与甲板高度。

> 欢迎 sensei 把自己实机遇到的原版问题继续往这个清单里加；我们按“先保命/防吞物品，再舒适体验”的顺序一项项做。
