# 苦力怕微调 (Creeper Tweaks)

> ## 🧪 未经实机验证（WIP 骨架，仅供 ideas 参考与留档）
>
> 本项目仍是开发中的早期版本：代码已写出初版骨架并可通过仓库 CI 构建检查，但**未在游戏内实机验证**，不发布 Release jar，也不建议直接用于正常存档。这里先公开归档思路与源码，等实机测试通过后才改标可用。
>
> - **分支来源**：2026-12-06 从当时仓库早期主页索引（`main` 的 `605e76c`）切出的独立 WIP 分支，与新女仆/船分支源码无继承关系。
> - **计划改进**：让原版苦力怕不主动锁敌、被攻击后再报仇；雪原变体和平化与右键喂食；通过实体注册名与事件兼容 Creeper Overhaul，不复制其代码。
> - **潜在问题**：全部行为尚未实机验证，事件拦截可能被其他模组绕过或与其他 AI 模组冲突；喂食/冷却/整组喂食可能吞物品或误触交互；未与 Maid Guard 联动；上游改实体名会失效。详见 [KNOWN_ISSUES.md](KNOWN_ISSUES.md)。

Creeper Overhaul（苦力怕革新）联动扩展，同时调整原版苦力怕行为：

- **原版苦力怕中立化**：不主动锁定玩家；被打一次后才追击并自爆
- **雪原苦力怕和平化**：不攻击、不爆炸，可当宠物养
- **雪原苦力怕喂食**：右键喂任意物品，潜行右键喂整组；不繁殖、无副作用
- **兼容 Creeper Overhaul**：通过实体注册名识别变体，不复制其代码

## 兼容性

| 组件 | 要求 |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.x |
| Creeper Overhaul | 可选（雪原苦力怕功能需要） |
| Maid Guard | 可选（后续联动远程击杀） |

## 配置

`config/creepertweaks-common.toml`

```toml
[creeper]
vanillaCreeperNeutral = true
snowyCreeperPeaceful = true
snowyEatAnything = true
snowySneakFeedsStack = true
snowyFeedCooldownTicks = 10
```

## 行为说明

### 原版苦力怕

- 默认不锁定玩家，不靠近、不膨胀
- 被玩家/女仆打中一次后标记激怒，开始追击并自爆
- 被火打火石主动点燃时仍按原版爆炸

### 雪原苦力怕

- `creeperoverhaul:snowy_creeper` 视为和平宠物
- 不攻击、不膨胀、不爆炸
- 任意物品可喂；物品被消耗，不产生药水/状态效果
- 不会繁殖，不会长大

## 构建

```bash
./gradlew build
```

产物：`build/libs/creepertweaks-0.1.0.jar`

## 许可与第三方声明

- 本项目：MIT，见 [LICENSE](LICENSE)
- 第三方声明：见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- 上游参考：[Creeper Overhaul](https://modrinth.com/mod/creeper-overhaul)
- 相关项目：[Maid Guard](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/tree/maidguard)

本项目不复制 Creeper Overhaul 的源代码，仅通过实体注册名与事件进行兼容。
