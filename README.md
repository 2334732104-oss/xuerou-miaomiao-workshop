# 女仆护卫 (Maid Guard)

> ## 状态：⚠️ 测试版（Beta）· 核心护卫实机可用，新特性仍需回归
>
> - **版本**：`1.0.3-beta`。较早的 1.0.0 / 1.0.1 / 1.0.2 稳定标签版本已从 Releases 下架，由本版本取代；历史提交保留在 git 历史中。
> - **分支来源**：从「女仆微调」拆出的独立护卫模组分支，与 Maid Tweaks 通过 NBT 标记 `maidguard_active` 松耦合；不要求同时安装 Maid Tweaks。
> - **本版改进**：事件驱动护卫（主人/女仆被锁定或受击、睡眠中唤醒）、强制 WORK 保证武器任务运行、TACZ/近战/弓弩/三叉戟/弹幕/法术统一评分与远程优先、TACZ 弹药匹配、小型目标增伤与破甲、1.0.3-beta 新增中立怪过滤、和平苦力怕忽略、安全待机收枪与可选联动重新评估回床。
> - **已知/潜在问题**：1.0.3-beta 的中立怪过滤、安全待机恢复仍需继续实机回归；中立识别依赖 TLM `NeutralMob`/苦力怕微调 NBT，其他模组自定义中立怪可能误判；和平苦力怕按类名识别，上游改类名会失效；回床联动依赖可选反射调用，未装 Maid Tweaks 时只回到 idle；同时护卫数量上限、追击距离上限、低血量撤退尚未实现。详见 [KNOWN_ISSUES.md](KNOWN_ISSUES.md) 与 [RELEASE_NOTES.md](RELEASE_NOTES.md)。
> - **构建产物**：`build/libs/maidguard-1.0.3-beta.jar`（测试版构建，使用前先备份存档）。

从「女仆微调」拆分出的独立护卫模组。主人被怪物锁定/攻击时，附近女仆切换武器反击。

## 功能

- 事件驱动：怪物锁定主人或女仆、主人被攻击时触发
- 睡觉中的女仆也会被叫醒参战
- 护卫期间强制 WORK 活动，保证枪械/近战任务真正运行
- 统一攻击评分：TACZ 枪械、近战（含 Sharpness/Smite/Bane）、弓、弩、三叉戟、弹幕、法术
- 远程优先；远程评分低于近战时改用近战
- TACZ 弹药匹配与创造弹药盒测试支持
- 小型目标额外伤害与按目标护甲的破甲追加伤害（可配置）
- 与女仆微调通过 NBT 标记 `maidguard_active` 松耦合

## 依赖

- Minecraft 1.21.1
- NeoForge 21.1.x
- [Touhou Little Maid](https://modrinth.com/mod/touhou-little-maid) `[1.5.4,1.6)`
- TACZ 可选

## 构建

```bash
./gradlew build
```

产物：`build/libs/maidguard-1.0.3-beta.jar`

## 许可

MIT。拆分自 Maid Tweaks。
