# 不跟随家园工作任务：床自动绑定抢占工作锚的根因、修复与初步实测（R78–R82）

## 现象/根因

用户报告不跟随（家园模式）女仆指派farm不收小麦。旧live候选实测：home=true、ALL、taskfarm、iron_hoe、12株age7成熟小麦，约29s maid坐标完全不变，activity=work、成熟残留12。

日志显示自研`MaidSleepHandler.maybeBindHomeBed`在idle/unconfigured阶段用大范围搜索选中真实远处床`(228,79,309)`，`assignOwnBed`同时写Work/Idle/Sleep为该床并Configured=true。之后farm的MaidMoveToBlockTask围绕该错误工作点搜索，农田不在附近，所以看任务字段正常却不动。不是TLM农夫不会收小麦。

中间候选91580D33仅禁止非idle绑床：在预先局部temp bed配置后works；但fresh home farm仍可能先idle绑远床。34242E63只加非idle当前位置锚仍失败：race下仍绑远床228并跑到225卡住。最终方案同时堵住错误绑床和无配置锚。

## 最终修复（提交a1513d5已push）

- `maybeBindHomeBed`仅允许`isHomeIdleMaid`；工作女仆永不被自动绑床改工作点。
- 自动床绑定仅接受与女仆距离≤8格的局部床；远处无关床不能成为工作锚。
- 新增home worker anchor初始化：家园模式、非idle、schedulePos未配置的在线女仆，在周期检查时把Work/Idle设为当前blockPosition()并Configured；不占床、不依赖主人先手切换跟随/家园。
- 未改TLM原版任务代码；修复的是自研睡眠便利逻辑的越界写入。

## 已实测（最终候选C952F80A…）

| home=true不跟随任务 | 结果 | 边界 |
|---|---|---|
| farm | 全新未配置无预放床，自动anchor(247,121,308)；约29s 12株成熟小麦最终age7残留0，任务farm/work持续、hoe保留；离线实际wheat8/seeds14 | 初轮仍可能延迟，不把库存8武断等同12株完整预期产出；未测多种作物/工具耗尽/长期 |
| milk | 自动anchor(248,121,308)；前20s未见奶，延到约45s最终主手bucket3→2、库存milk_bucket1、cow Health10未伤、taskmilk/work | 延迟来源未隔离；未测多牛/长期 |
| shears | 自动anchor(248,121,309)；约18s vanilla `Sheared=1b`、sheep Health8、task shears/work、shears保留；当时背包empty，再等5s离线Slot0 white_wool1 | 掉落拾取延迟；未测多色羊/工具耐久/耗尽 |

配置类回归：live配置实际`roamWalkSpeed=0.36`、`enderPocketEnabled=false`；`followWalkSpeed=0.4`/`followJogSpeed=0.5`为原live配置值，本轮完全未写跟随或玩家速度字段。MaidSpell EnderPocket由软Mixin默认拦截列表/远程打开，新jar正常加载并生成配置；GUI实际点击开/关尚未专测。MaidIdleRoamHandler与MaidBrainStrollMixin仅idle游荡读取0.36（旧0.40降10%），可配置0.1–0.6。

清理：每个home任务临时夹具已清；最终重启09:57:25后三真实idle DAY guardfalse，玩家/快捷栏基线，离线账本三真实。观察：离线周期快照c3 Health100 vs live104，可能快照滞后/历史值，未当回血/丢失结论。

## 未完成/不外推

- 不跟随复杂矩阵仅3项真实证据；其余原版非战斗、战斗、附属生产/特殊任务均待做，不能由farm/milk/shears外推全通过。
- 需覆盖已配置/未配置锚、床近/远/无床、主人近/远/移动、DAY/ALL/NIGHT/REST、睡眠唤醒返回、守卫打断恢复、区块重载、工具材料缺少/耗尽、多女仆竞争、跨附属重载等组合。
- 新功能家园守卫×文礼Civilis文明区边界、限深驱离/弹性部署/返岗尚未实现；本报告不宣称。
- 原完整53项回归、性能长时/多人/视觉等未在本新候选上全量重签，Stable继续HOLD。

## 追加（R86–R102）：换班睡眠与测试污染纠正

- R86 新临时不跟随 DAY farm home=true 在午夜18000立即sleeping=true，实际goes to sleep在临时床；只证明全新临时贴床场景。
- R94/R97先工作后夜间出现rest不睡，当时误疑路径/资格故障；诊断日志显示临时女仆loose候选仅远处(228,79,309)。离线历史账本追溯到根因：真实follow-mode c3b1在前序临时床测试中SleepPos被写成临时床(244,121,305)，后续新女仆因床占用/归属被跳过。R94/R97不作为已确认普通单宅产品缺陷，仅保留为交叉污染夹具失败证据；需要测试床隔离、莫再写真实女仆SleepPos。
- R100用vanilla data merge恢复c3b1历史原值 Work/Idle(228,79,308), Sleep(228,79,309),Configured1；移除诊断源码/恢复非诊断C952候选，清污染archive/测试备份/index；重启仅三真实。早晨5602三真实均sleeping=false、idle、Health40/104/40。
- R101干净条件重跑同临时女仆ad95a6c0…：早晨先工作约22s taskfarm/work/home true；time18000后约4s activity=rest、sleeping=true、日志goes to sleep at(244,121,305)；time5291早晨4s后sleeping=false、taskfarm/work/home true。离线存档实际wheat12/seeds22，任务保持。测试污染已归档/清账/移备份/重置索引并单main重启。只签孤立床场景工作→睡→醒回岗通过；多女仆抢同床/无床/床远/跨重载持续睡仍未全验，Stable HOLD。
