# RT-GUARD-003：真实三女仆TACZ护卫进入/恢复观测与弹药字段边界（Round72）

## 结论

真实主人受到source=zombie tag mt_tacz_audit的`mob_attack`后，三只真实女仆均在保护窗口进入`touhou_little_maid:gun_attack` guard，随后全部恢复`idle`、`maidguard_active`清除、Health与基线一致。**未取得可归因开火次数或TACZ载弹下降：e34a背包两组tacz:ammo仍40/60，另两只只有ammo_box未变化；不能把本次观察算作独立弹药消耗验收。**

## 夹具与实测

- live修复组合 MaidTweaksF18…、MaidGuardbeta.5、TermBridge union8EC1B32A…，clean world08:17 ready。临时NoAI/Silent/PersistenceRequired zombie tag `mt_tacz_audit` spawn(240.5,74,302.5)Health20；首次检查时Health已16、三真实guardfalse。SAVE后e34a仍ammo40/60，无消耗证据。
- 玩家临时survival，`damage @a[limit=1] 1 minecraft:mob_attack by @e[type=minecraft:zombie,tag=mt_tacz_audit,limit=1]`返回oktrue1。随后约每0.25s×24采样：第一帧t0.41目标zombie实体已不在列表；三真实均`guardActive=true`、`targetUuid=null`、`maidTask=touhou_little_maid:gun_attack`，分别位置 e34a(222.8,320.7)、c3b1(236,312.3)、0cdf(205.5,312.3)。玩家Agent Health维持20.0 survival，damage事件是否实际扣血不可由该值验证，立即creative+instant_health/saturation收尾。
- MaidGuard日志08:18:33.100/.105/.109实际进入：
  - 0cdf `gun_attack, tacz:modern_kinetic_gun/bluearchive:natsu, ammo=tacz:9mm`
  - e34a `gun_attack, .../cyber_armorer:3516, ammo=cyber_armorer:bullet_pistol`
  - c3b1 `gun_attack, .../bluearchive:hina, ammo=tacz:762x39`
- 约15.8秒后08:18:48.893–.895三只均日志`leaves guard -> touhou_little_maid:idle, mainhand=minecraft:air`。随后Agent三只guardfalse,targetnull,taskidle,Health40/104/40，无effects；离线快照e34a tacz:ammo40、60、ammo_box×1、gun×1；c3b1 ammo_box×1/gun×1；0cdf同。**计数未变**。伤害/击杀瞬间可能在其他武器/自然伤害前已发生，本探针没有逐tick伤害归因或开枪日志，不能声称是本三只TACZ击杀，也不能据背包计数未变断言没开火——TACZ弹匣/ammo_box内部状态未解析。
- 玩家收尾creative Health20/Food20、主水呼吸200基线；主手空、hotbar原7件完整slot7/8空。位置因自动吸附掉落漂移约(237.1,74,303.12)，不在危险状态；环境远处自然item未清。无墓碑/测试tag。样本 `R72-TACZ-AMMO-samples.json`。

## 分类影响

gun_attack仍为“真实参战/可进入实际枪护卫”的partial，不升级为独立实际耗弹或可归因DPS；覆盖计数仍16/45。TACZ需读取枪械弹匣/ammo_box复合NBT与射击事件才能做精确验收，避免凭物品堆计数误判。
