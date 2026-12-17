# 可选联动与外部配置

本模组的这些功能只在对应模组/着色器存在时生效，不会强制依赖它们。

## Immersive Aircraft

使用官方 `immersive_aircraft.entity.VehicleEntity` 类进行载具判定。

- 女仆坐在 Immersive Aircraft 载具上时，座位高度与玩家保持一致
- 解除座椅的 ±105°/±85° 视线夹角限制；机身跟随保留，避免第一人称抖动
- 飞机被创造模式破坏或致命损毁前，乘员（包括女仆）会先安全下车
- 女仆载具状态跟随主人：主人不在同一个根载具上时，女仆不会自己上机，已在载具上的会被下车并传送到下方安全地面；TLM 原版跟随上载具逻辑保持不变
- 第一人称驾驶舱动态模糊关闭：需要 Photon 着色器带有 `maidtweaks_motion_blur_scale` uniform（见下）
- Civilian Aviation 的动态灯光锥体/光晕在 Iris/Photon 下显示异常，默认停用其动态灯光绘制，保留机体与灯具模型本体

### 防止女仆被飞机自动吸入

Immersive Aircraft 默认会让附近的小型生物自动上机。请在其配置 `config/immersive_aircraft.json` 的 `canEnter` 中加入：

```json
"canEnter": {
  "touhou_little_maid:maid": false
}
```

TLM 自己的跟随上载具逻辑不经过自动上机规则，仍会在主人骑乘时带女仆上机。

## Photon 动态模糊联动

如果使用 Photon 着色器，可在 `shaders/program/c20_motion_blur.fsh` 中增加：

```glsl
uniform float maidtweaks_motion_blur_scale;
```

并将动态模糊强度乘以该 uniform（默认未提供时为 1.0，避免其他环境报错）。模组会在每个 Iris program 绑定后设置：

- 第一人称且位于 Immersive Aircraft 载具：`0.0`
- 其他情况：`1.0`

其他着色器包没有该 uniform 时不会受影响。

## Civillis（文礼）

家园模式女仆的家园范围为混合判定：

- 绑定床/家园点 32 格以内
- 或文礼城镇中心覆盖家园点时的整个城镇中心范围
- 或家园点属于文礼高文明区（HIGH）时的同文明区位置

无文礼模组时自动退回床 32 格与 TLM 原版限制。

## Touhou Maid Affection（可选）

该模组的 `[bondCosts.randomGiftBehavior]` 默认会在羁绊解锁后自动排队并连续向主人扔礼物。如果不需要自动送礼，可在 `config/touhou_maid_affection-common.toml` 设置：

```toml
[bondCosts.randomGiftBehavior]
enabled = false
```

此项与本模组代码无关，只是常见兼容提示。
