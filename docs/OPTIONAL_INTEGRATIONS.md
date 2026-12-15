# 可选联动与外部配置

本模组的这些功能只在对应模组存在时生效，不会强制依赖它们。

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

## Immersive Aircraft / Photon

相关联动已独立到仓库的 `maidtweaks-aircraft` 分支，包含女仆座位齐平、座椅视角解锁、飞机破坏前安全下车、载具状态跟随主人、Photon 第一人称动态模糊关闭和 Civilian Aviation 灯光修复。
