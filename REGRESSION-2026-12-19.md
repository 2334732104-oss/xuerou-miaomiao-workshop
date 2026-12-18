# Maidguard 1.0.3-beta 自动回归记录（2026-12-19）

## 构建产物

- 分支 `maidguard` 提交 `7796979`；Gradle 8.14.2 / JDK21 `jar --offline` BUILD SUCCESSFUL。
- `maidguard-1.0.3-beta.jar`：30,630 bytes，SHA256 `46409705DB795A5D753F3AE4583862123208D2094E8F12D77F327F92B0521F81`。
- 测试环境：Minecraft 1.21.1、NeoForge 21.1.235、Touhou Little Maid 1.5.4、TACZ、MaidTweaks 实验构建、TermBridge 0.2.0 Agent，本地单人完整整合包。

## 已验证场景：护卫触发 → 自动恢复 idle

- 命令生成有主人、无自定义名默认模型的可丢弃女仆（临时 UUID `e3fa301c-018a-470d-9265-4fa524baced0`），主手钻石剑、副手盾牌、AI开启；临时切 survival，生成 NoAI/Invulnerable/Silent 测试僵尸靶标，通过 `/damage @a 1 minecraft:mob_attack by <zombie>` 触发主人受怪物伤害。
- 日志记录四只女仆进入护卫：
  - 三只真实女仆切 `gun_attack`，分别选到 TACZ `cyber_armorer:3516`（bullet_pistol）、`bluearchive:hina`（762x39）、`bluearchive:natsu`（9mm）；
  - 临时女仆 `e3fa…` 切 `attack`，武器 `minecraft:diamond_sword`，dist均3。
- 约18秒后四只均记录 `leaves guard -> idle, mainhand=minecraft:air`。
- TermBridge Agent `save` 后离线解析 MaidTweaks 灵魂账本中临时女仆快照：`MaidTask=touhou_little_maid:idle`、`MaidScheduleMode=DAY`、无 `maidguard_active`；主手空、副手盾牌保留；`MaidInventory` slot0 钻石剑 count1。三只真实女仆健康40/104/40，玩家测试伤害后恢复 Health20/Food20/creative。

## 结论与边界

**通过范围仅为上述核心护卫触发/恢复、近战装备回收以及三只真实 TACZ 远程女仆同场响应冒烟。** 未验证空手/弹药消耗/弓弩三叉戟/法术评分、睡眠唤醒、中立怪过滤、被动苦力怕忽略、安全待机收枪、回床联动、低血/多威胁、多人或专用服务器、图形表现等；“通过”不代表全部功能绝对可靠。所有临时实体、靶标、天空石台、测试快捷栏/模式已清理，污染账本已归档删除，冷启动干净。
