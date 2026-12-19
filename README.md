# 女仆护卫 (Maid Guard) · 1.0.3-beta.5

> **状态：⚠️ Beta测试版，核心护卫局部实机通过；不是Stable。** 女仆附加子系统的**独立可选战斗同伴模组**，不是MaidTweaks内置功能，也不要求先装MaidTweaks才能运行。先备份存档。

- 当前发布：[maidguard-v1.0.3-beta.5](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidguard-v1.0.3-beta.5)
- 产物：`maidguard-1.0.3-beta.5.jar`，30,872字节，SHA-256 `1FB798AE946B524972627F1A661FF1BC23DDCD9C26C2E310A4EBC963E3C6C897`。
- 环境：Minecraft 1.21.1 / NeoForge 21.1.x / Java21 / Touhou Little Maid [1.5.4,1.6)；TACZ等枪械为可选联动。客户端与服务端都装才生效。
- 发布边界：[docs/RELEASE-NOTES-v1.0.3-beta.5.md](docs/RELEASE-NOTES-v1.0.3-beta.5.md)；注意事项[KNOWN_ISSUES.md](KNOWN_ISSUES.md)；版本记录[CHANGELOG.md](CHANGELOG.md)。

## 这个模组做什么

- 主人或女仆被敌对目标锁定/攻击时，附近女仆被唤醒并进入护卫；中立生物未激怒不主动攻击，和平苦力怕忽略，战斗结束后安全收枪待机。
- 统一评估TACZ枪械、近战附魔、弓/弩/三叉戟、特定弹幕/法术等武器；远程优先，评分不占优时改近战；按目标类型/护甲做可配置增伤/破甲。
- 护卫结束恢复接管前的任务、活动、装备和库存状态，不只是永久停在idle；不同任务/弓弩/枪械分别做局部恢复验证，不宣称全部附属任务已覆盖。
- **beta.5关键修复**：护卫中主手武器因使用发生耐久变化时，切枪不再把原弓/武器复制或覆盖丢失；隔离弓测试验证不复制。

## 与女仆子系统其它模块怎样联动

- **MaidTweaks主体**：通过TLM/NBT标记`maidguard_active`松耦合。MaidTweaks的可选睡眠/回床逻辑能识别护卫标记不抢控制；未装MaidTweaks时只由本模组回到待机/原任务逻辑，不假定有微调功能。两者是独立jar，升级任一方后应当重新测试同场“护卫→恢复/换班”兼容组合。
- **灵魂账本/胶片床边复活/死亡不掉落**已在MaidTweaks主线内，不是护卫模组职责；不要另装旧soul/respawn jar。
- **MaidSpell/TACZ/弓弩附属**：通过武器任务/弹药/事件兼容进入护卫，TACZ内部状态和恢复有局部实测；逐发弹药/DPS/误伤归因未全验。
- **TermBridge**：开发测试桥，不是依赖。**Voxy Flight View**已拆为独立非女仆实验模块，与护卫无关。

## 已实现/尚未实现

已实现的是事件驱动护卫、安全收枪、局部任务装备恢复、beta.5防武器复制等。**尚未实现**：文礼Civilis家园边界弹性守卫/限深驱离；女仆受伤自食回血、存活且低于10%短暂无敌脱战回床、健康队友换岗、女仆互救；玩家仅战斗伤害低于20%的2–4人急救；玩家脱战时边打边退掩护+给主人回血。它们只在[docs/PROPOSALS-2026-12-19.md](docs/PROPOSALS-2026-12-19.md)留档，不在当前jar中。

## 构建

`./gradlew build` 或离线 `gradle jar`；产物`build/libs/maidguard-1.0.3-beta.5.jar`。源码整合自女仆子系统，早先从MaidTweaks拆出独立维护；MIT。
