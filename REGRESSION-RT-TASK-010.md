# RT-TASK-010：隔离双威胁护卫接管、目标切换、真实射杀与恢复（2026-12-19 05:09–05:11）

## 环境与边界

- live Maidguard beta.5 `1FB798AE…`、MaidTweaks follow-only-idle `57FE2F3E…`、TermBridge完整已加载实体枚举 `482D8D08…`。仅覆盖两只NoAI静立僵尸、单只弓女仆、开放远场；不覆盖会移动/远程还击的多威胁、多女仆争抢同一目标、友方误伤、持续波次或高并发性能。

## 夹具

- 独立远场高空平台y149 x398..406/z398..406 81石头，距真实基地远。临时将真实c3b1 homeMode=true防跟随（结束恢复false；e34a/0cdf仍true）。玩家survival TP `(400.5,150,404.5)`。
- 临时 owned无名默认女仆 `1252f1d5-7e2f-4a7e-b808-7202e6af4b6a`，spawn带箭32支、单弓主手，Agent home=false、ALL、task=idle、Health20。只有护卫接管才自动攻击。
- 两只普通僵尸NoAI/Silent/PersistenceRequired/Health20：z1 `mt_multi_z1` at(397.5,150,400.5)，z2 `mt_multi_z2` at(405.0,150,405.0)。对主人执行mob_attack1 by z1触发。

## 实测（每次约0.55s采样，共42次直到t41s）

- 日志唯一女仆 `enters guard (task=touhou_little_maid:ranged_attack, weapon=minecraft:bow/null/ammo=null, dist=5)`；无真实守卫在场日志。
- t0.1s：guardActive=true、task ranged_attack/work、主手bow，targetUuid=z1的UUID f4a31ecc…，z1 Health18.0、z2 Health20.0。
- z1 Health序列：18.0(t0.1)→13.666667→8.5→3.3333335(t3.09)→0.0(t4.1)，t5.06实体消失。
- t3.09时z2也开始受伤18.0；t4.1 maid的targetUuid切换到z2的51b32a11…，此时z1已0.0、z2=17.0；t5.06 z1消失、z2=16.0。
- z2后续Health：14.0(t7.08)→10.5(t8.09)→7.0(t9.05)→3.5(t10.06)→0.0(t11.07)，t12.08实体消失；t11.07女仆targetUuid已null但guardActive仍true，处于警戒保持。
- t13.09起guardActive=false、task idle、主手null、Health20；此后到t41s持续idle/false/无目标/Health20。日志 `leaves guard -> touhou_little_maid:idle, mainhand=minecraft:air`。双目标均被击杀，无永久卡战斗/护卫标记。
- 心跳后账本：`MaidTask=idle, Schedule=ALL, HandItems=[null,null], MaidInventory=[Slot0 arrow count24, Slot1 rotten_flesh count2, Slot2 bow count1], maidguard_active absent`。起始弓1+箭32 → 仍弓1，箭32→24实际消耗8支，拾取2腐肉。两敌各被杀且总共约8箭合理，无复制/无残留。通过：双威胁下护卫目标选取→击杀首目标→切到第二目标→击杀→警戒窗结束→恢复原idle、单弓、耗箭与拾取。
- **仪表观察**：t6.07单次采样 maidTask/guard/main/target均null（可能该瞬态实体未出现在该次Agent列表；未记录entityCount无法确定），但同一时刻z2 Health15、下一t7.08正常返回ranged_attack/guard true并继续命中，账本最终一致。此单帧不影响实机日志/血量连续证据，不当作产品卡死/丢失；提示后续Agent统计应包含entityCount并区分“missed sample”和“field missing”。

## 清理

- gamemode creative、杀临时弓女仆及墓碑、两僵尸已自然死亡(kill返回0属预期)、清81方块、玩家回 `(238.92,74,302.79)` creative Health20/Food20主手空；c3b1 homeMode恢复false。Agent稳定后返回三只真实hina均idle/guardfalse Health40/104/40，Health源数据/日志无异常。停服移出测试UUID备份、其他四真实；污染账本归档删除并重启clean。证据本地notes `ROADTEST-EVIDENCE-20261219/RT-TASK-010-*`。
