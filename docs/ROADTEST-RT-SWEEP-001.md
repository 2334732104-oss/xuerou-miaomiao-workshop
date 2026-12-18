# RT-SWEEP-001：原版15个工种的跟随隔离批量路试 + Agent响应竞态修复（2026-12-19 04:12–04:19）

## 范围与诚实边界

- 本批不是15个工种的真实产出/寻路/物品加工功能验收，而是上一轮 RT-TASK-005 修复后的**状态级回归扫描**：每项经 `set_maid_task` 选中后，确认女仆在白天/ALL/homeMode=false下保持对应任务且进入 `work`，主人水平移动约7格触发跟随后仍保持任务和活动、仍在Y121测试台，未被自研跟随/护卫/睡眠逻辑改任务或传送。
- 工作台是空中 stone 单层90方块，没有实际农田/炉灶/牛/羊/火源等完整生产设施，因此不能把 `work` 当成“已完成农耕、挤奶、灭火、对弈”等实际产出验收。真实生产行为、工具消耗、目标选择、寻路到工位、视觉表现仍须专门场景。

## 建筑与夹具

- live MaidTweaks follow-only-idle build `57FE2F3E…` + Maidguard beta.4 `570FDEAB…` + TermBridge hardened `FE25B4B6…`。
- 临时 owned无名默认女仆 `d9ccdf43-7ade-4170-ad72-0f00b1bf970b`，高空台 spawn，homeMode=false、schedule=ALL。主人由238.92↔245.92,74,302.79来回TP，每次触发isOwnerLeaving。每项设置后隔1.4s采样，再移主人等1.9s后采样。

## 结果：15/15任务保持，15/15 work，15/15仍Y121，0错误

| UID (touhou_little_maid:*) | before task/work | after owner TP | Y | Health |
|---|---|---|---|---|
| farm | farm/work | farm/work | 121 | 20 |
| sugar_cane | sugar_cane/work | sugar_cane/work | 121 | 20 |
| melon | melon/work | melon/work | 121 | 20 |
| cocoa | cocoa/work | cocoa/work | 121 | 20 |
| honey | honey/work | honey/work | 121 | 20 |
| grass | grass/work | grass/work | 121 | 20 |
| snow | snow/work | snow/work | 121 | 20 |
| feed | feed/work | feed/work | 121 | 20 |
| shears | shears/work | shears/work | 121 | 20 |
| milk | milk/work | milk/work | 121 | 20 |
| torch | torch/work | torch/work | 121 | 20 |
| feed_animal | feed_animal/work | feed_animal/work | 121 | 20 |
| fishing | fishing/work | fishing/work | 121 | 20 |
| extinguishing | extinguishing/work | extinguishing/work | 121 | 20 |
| board_games | board_games/work | board_games/work | 121 | 20 |

逐条JSON：本地 `ROADTEST-EVIDENCE-20261219/RT-SWEEP-001-results.json`，stdout `RT-SWEEP-001-observed.txt`。这些为单次状态扫描，不是15项各多轮通过的生产稳定性签核。

## 同时发现并修复的测试基础设施竞态（TermBridge提交 c0f9b0b）

- 首次扫描轮询时 `AgentBridge.publish` 写临时 `agent-response.json.tmp` 后 `Files.move(...,ATOMIC_MOVE)` 报 `AccessDeniedException`：Windows上客户端高频读取响应文件短时占用目标，导致动作已执行但响应丢失，客户端 state 30s超时。服务器正常响应、世界未崩；属于自动化工具稳健性缺陷，不是女仆模组卡死。
- TermBridge修复：响应原子重命名遇 `FileSystemException` 最多重试25次×10ms，动作只执行一次；构建20,447 bytes SHA256 `FE25B4B6799AF6BA87A9D554157B8D829BC02E3AE9B28A07BDE8007FDC62BB8E`，live部署，源码提交 `c0f9b0b` 已推送。重启后同批量扫描0超时/0错误。
- 首次失败日志保留 `RT-SWEEP-001-agent-response-race-latest.log`，不能把失败尝试混入15/15成功统计；成功日志 `RT-SWEEP-001-PASS-latest.log`。

## 清理

扫描后gamemode creative，杀临时女仆及测试产生的两个墓碑 ca43ad52…/5e520ca8…（按精确UUID），清单层90方块平台；玩家恢复238.92,74,302.79 creative Health20/Food20主手空；真实三只hina女仆均idle无护卫 Health40/104/40。停服TLM备份仅四真实，污染账本归档删除；重新拉起干净游戏。
