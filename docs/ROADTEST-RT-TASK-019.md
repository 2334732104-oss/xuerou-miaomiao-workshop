# RT-TASK-019：原版 danmaku_attack 弹幕真实命中/击杀（2026-12-19 06:30–06:31）

## 结论

最后一个未实跑的原版战斗工种 `touhou_little_maid:danmaku_attack` 通过真实输出验证：主手博丽御币的临时女仆对20血僵尸实际造成多段伤害并击杀，出现 `touhou_little_maid:danmaku` 投射实体；任务/武器保持，无guard残留。至此TLM原版22注册任务均至少有直接实跑记录（等级各异，绝非全部深验）。范围仅无附魔基础御币、单静态目标、开放石台/白天ALL/短窗；未验不同御币附魔/弹幕形态/伤害公式/连续射击资源、多敌、误伤、护卫中。

## 环境/夹具

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…/harness；clean世界06:30:09ready。平台stone81，玩家creative旁观248.5,121,308.5。
- 临时owned无名默认女仆 `06fa9b68-d83c-43e5-a3d8-4e384ab9ac90` spawn251,121,308 Health20/Silent/PersistenceRequired；vanilla item replace mainhand `touhou_little_maid:hakurei_gohei 1`成功，Agent读作博丽的御币。Agent home=false、schedule=ALL、task=`touhou_little_maid:danmaku_attack`。
- 普通NoAI/Silent/PersistenceRequired僵尸 tag mt_danmaku_z Health20 at244.5,121,307，无Invulnerable、无主人受伤/Guard。

## 实测（约0.5s×36采样）

| 时间 | 僵尸Health | 观察 |
|---|---|---|
| t0.36 | **16.666668** | 首次采样已受伤；task=danmaku_attack/work、主手御币、target指向僵尸6b4e95dc…，女仆Health20 |
| t1.37 | 13.333335 | 继续受伤 |
| t2.38 | 13.333335 | 附近出现1个 `touhou_little_maid:danmaku` 投射实体（弹幕短命，后续多数采样已消失） |
| t3.34 | **8.333335** | 再下降 |
| t4.35 | **5.000002** | 再下降 |
| t5.37 | **1.6666689** | 再下降 |
| t6.38 | **0.0** | targetUuid=null，击杀；t7.34僵尸实体消失 |
| t7.34..35.35 | 无目标 | 女仆持续task danmaku_attack/work、主手御币、Health20，在平台周围移动，无Guard |

- 心跳后Agent save账本：`periodic=1, MaidTask=touhou_little_maid:danmaku_attack, Schedule=ALL, HandItems=[["touhou_little_maid:hakurei_gohei",1,null],null], MaidInventory=[], maidguard_active absent`。
- 真实弹幕投射物出现 + 僵尸多段Health下降至0 + 击杀结果与任务/御币保留互证。御币自身能量或耐久机制本轮未单独测量（快照Damage null），不声称零消耗；实际伤害步长不强行对应单发公式。

## 清理

- 杀临时女仆/墓碑、测试僵尸已死(kill0正常)、fill air81、tp回238.92,74,302.79 creative Health20/Food20主手空；hotbar原始7件完整slot7/8空。Agent fulllevel三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40无墓碑、无残留danmaku实体。
- 停服移出测试UUID备份到notes artifacts，其他四真实；污染账本归档删除，重启clean。证据`RT-TASK-019-samples.json`、`-after-archive.json`、`-PASS-latest.log`。
