# RT-GUARD-002：中立生物不触发误伤（2026-12-19 04:57–04:58）

## 目的与边界

验证 Maidguard 的敌我过滤：牛（中立、非 Monster）攻击主人、以及主人先攻击牛时，带钻石剑的护卫候选女仆不应进入护卫或攻击牛。仅覆盖 `minecraft:cow` 一个中立物种及直接 `mob_attack`/`player_attack` 场景；不覆盖村民/驯服狼/猫/马、附属友方召唤物、玩家间误伤、敌对生物伪装中立、区域攻击溅射等。

## 环境与夹具

- live Maidguard beta.5 `1FB798AE…`、MaidTweaks follow-only-idle `57FE2F3E…`、TermBridge hardened `FE25B4B6…`。
- 高空单层90石台。临时 owned无名默认女仆 `53fa7bb7-bfb6-4d4a-993a-e98e763ec284`，主手钻石剑，home=false、schedule=ALL、task=idle，Health20；有攻击能力但未进入护卫。
- 临时 Cow tag `mt_neutral_cow` 在约2格处，NoAI/Silent/PersistenceRequired，先Invulnerable防止意外死亡。玩家survival。

## 结果

1. **牛对主人造成 mob_attack 1**：命令返回result1。随后16次Agent采样（约9秒）玩家Health显示20.0（可能吸收/快速恢复，不能从显示证明扣血幅度，但攻击源命令成功），Cow Health保持其牛最大Health10不变；临时女仆始终 `task=touhou_little_maid:idle`、`guardActive=false`、`target=null`、主手仍钻石剑，Health20。`ANY_GUARD=false ANY_TARGET=false`；未见此女仆 enters/leaves guard 日志。牛未被护卫攻击。
2. **主人攻击牛**：先 `data merge Invulnerable:0b`，对牛执行 `damage ... 1 minecraft:player_attack by player`，返回result1。牛Health实测10→9（确实受伤）。随后12次采样（约6.5秒）临时女仆仍 idle、guardActive=false、target=null；`ANY_GUARD=false ANY_TARGET=false`，日志无此女仆护卫记录。牛Health稳定9，未被任何护卫连锁攻击。玩家主动攻击中立不等同主人被敌对威胁，不应自动开火符合设计。

证据：本地notes `ROADTEST-EVIDENCE-20261219/RT-GUARD-002-neutral-attack.json`、`RT-GUARD-002-owner-hits-cow.json`、`RT-GUARD-002-observed.txt`、`RT-GUARD-002-PASS-latest.log`。无代码改动，本轮属负向过滤验收通过。

## 清理

gamemode creative、杀临时女仆/墓碑/牛、fill air单层90、回玩家 `(238.92,74,302.79)` creative Health20/Food20主手空。最终查询确认三真实hina女仆 e34a/0cdf/c3b1均在线idle/guardfalse Health40/40/104（Agent getEntities在真实c3跟随传送过渡帧偶尔只返回两只，稳定数秒后radius1000能看到三只且真账本均ACTIVE，不误报丢女仆）。环境另有真实牛群与touhou_little_maid:fairy，不是夹具，未清理。停服移出测试UUID自动备份到notes artifacts，其他四真实；污染账本归档删除并重启clean。
