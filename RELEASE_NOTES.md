# 女仆微调 1.0.3-beta 更新说明

> **测试版不保证稳定运行：请先备份存档并在测试存档验证。**

> 本版为本地实机验证后的功能更新，主要加入载具联动、文礼家园范围、键位保护可编辑和更完整的跟随/回床行为。

## 新增与修复

### 键位与配置
- 按键设置界面打开期间暂停键位保护；关闭并保存后，当前键位自动成为新的基准
- 非编辑态下仍阻止模组被动覆写键位；外部更新 `options.txt` 时采用为新基准
- 新增 `swim.stabilizeSwimState`，稳定女仆在水中的泳姿切换

### 家园与睡觉
- 家园模式女仆的家园范围改为混合判定：
  - 绑定床/家园点 32 格内
  - 或绑定点位于 Civillis（文礼）城镇中心 AABB 内时的整个城镇中心范围
  - 或家园点与目标位置同属文礼高文明区（HIGH）
- 夜间找床以家园床铺为中心搜索，从家园远处也能走回自己的床
- 空闲游荡改用 TLM 原版 `RandomStroll`，参数调整为村民同款 0.4 速度、10×7 范围
- 关闭 TLM 主动爬梯寻路

### 跟随与游泳
- 跟随距离超过 64 格、目标不可达或超出视野时安全传送
- 主人移动时按距离切换走路/小跑/疾跑；回床或休息时暂停跟随
- 游泳时稳定泳姿，主人上岸后女仆寻找岸边并跟上

### Immersive Aircraft 联动
- 使用官方 `VehicleEntity` / `WarshipEntity` 类判定载具
- 女仆座位高度与玩家一致（本模组自行实现的微调）
- 解除座椅 ±105°/±85° 视角夹角锁定，保留机身跟随避免第一人称抖动
- 创造模式打掉飞机或致命损毁前，所有乘员先安全下车，不再跟着飞机消失
- 女仆载具状态跟随主人：主人不在同一载具时，女仆不会自己上机；已经上机的会被传送到下方安全地面
- 防止女仆被 Immersive Aircraft 自动上机（需在 `immersive_aircraft.json` 设置 `"touhou_little_maid:maid": false`，见可选联动文档）
- 第一人称驾驶舱关闭 Photon 动态模糊（需给 Photon 增加 uniform）
- Civilian Aviation 异常灯光锥体/光晕整体停用

### 其他
- 自动随机送礼关闭方法记录在外部配置说明（Touhou Maid Affection 的 `randomGiftBehavior.enabled = false`）
- 外部配置与 Photon 补丁片段见 `docs/OPTIONAL_INTEGRATIONS.md`

## 兼容性

- Minecraft 1.21.1 + NeoForge 21.1.x + Touhou Little Maid [1.5.4,1.6)
- 可选：Immersive Aircraft 1.7.0+1.21.1
- 可选：Civillis（文礼）2.0.1-release
- 可选：Photon 着色器（动态模糊联动）
- 许可证：MIT

---

# 女仆微调 1.0.2-beta 发布说明

> Beta 预发布：女仆床重生点已经实机验证；游泳跟随、步态、动态游荡、进食频率尚未完整实机回归。  
> 不建议直接放进长期存档，先在测试存档验证。

## 新增

### 睡觉与起床

- 女仆回床改为**走路回去**，不再从远处瞬移；走到床边 3 格内才上床
- 该睡但附近没床时，等待 200 tick 后自动切换班次：
  - 白班 → 夜班
  - 夜班 → 白班
- 切班后每 100 tick 重新找床；发现床后恢复原班次并走回床边
- 回床速度可配置 `sleep.walkSpeed`，默认 0.45
- 女仆床重生点改为调用原版 `BedBlock.findStandUpPosition`，再走 forced 重生；已在实机验证可复活

### 跟随与游荡

- 安全跟随分三档：
  - 近距离走路：`followWalkSpeed = 0.4`
  - 超过 8 格小跑：`followJogSpeed = 0.5`
  - 超过 14 格才切跑步动画/疾跑
- 主人移动时女仆主动跟上，64 格内不再瞬移，超过才允许传送
- 游荡圆心跟随主人移动：每 20 tick 检查，超过 4 格更新
- 游荡边界缓冲 `idleBoundaryMargin = 4`
- 新增游泳跟随上岸：主人上岸后，女仆从水里游向主人并在岸边跳跃

### 自主进食

- `eatChance = 0.3`：自主进食频率降到原版 30%，可改 0.5 或其他值
- 只影响女仆自主吃工作餐/家里餐，不影响玩家手动喂食

### 性能

- 进入世界时预热 REI 搜索索引，减少第一次搜索读条
- 保留创造页、物品模型、物品名称字形预热

## 修复

- 女仆床可睡觉但无法保存重生点
- 女仆回床时从远处瞬间消失
- 女仆在游荡边界立刻掉头折返
- 女仆在水里不跟随已上岸的主人

## 配置

完整配置见 `config/maidtweaks-common.toml`，新增项包括：

```toml
idleBoundaryMargin = 4
dynamicRoamCenter = true
roamCenterInterval = 20
roamCenterThreshold = 4
followWalkSpeed = 0.4
followJogSpeed = 0.5
followJogDistance = 8
followRunAnimationDistance = 14
followWalkDistance = 64
followSprintAnimation = true
swimFollowToLand = true
swimFollowInterval = 10
eatChance = 0.3
sleep.walkSpeed = 0.45
```

## 已知问题

- 游泳跟随上岸尚未实机验证，可能卡在岸边或目标被 TLM 任务擦除
- 跑步动作依赖模型自身的动画状态；不同 YSM/TLM 模型表现可能不同
- 寻路在复杂地形仍可能抽搐；动态圆心只对启用随机游荡的任务生效
- 女仆床上方被完全阻挡时，forced 重生仍可能失败
- 切班恢复逻辑在玩家手动改班次时可能覆盖玩家选择
- REI 搜索预热只处理第一次索引；后续资源重载仍可能重新构建

## 后续方向

- 游泳跟随与岸边寻路实机回归
- 护卫与女仆微调的联动配置
- 女仆工作区域与动态游荡中心的兼容处理
- 更多模型动画适配
- 苦力怕微调、光速船的独立测试与发布

## 兼容性

- Minecraft 1.21.1
- NeoForge 21.1.x（本地 21.1.235）
- Touhou Little Maid 1.5.4
- TACZ 1.1.8 可选
- 许可证：MIT