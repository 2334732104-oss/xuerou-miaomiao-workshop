# RT-PERF-001：12只额外idle女仆短窗合成负载与Agent往返延迟（2026-12-19 05:26–05:27）

## 目的与结论

在完整整合包、MaidTweaks follow-only-idle 57FE2F3E…、Maidguard beta.5 1FB798AE…、TermBridge fulllevel482D8D08…，以12只额外owned默认idle女仆做短窗合成负载，检查服务器tick吞吐与Agent调用稳定性。**观察窗仅约10秒，不能外推成长时间/生产环境性能签核。**

## 方法

- Agent state返回的server tick计数配合墙钟monotonic测吞吐；RTT为单次文件式Agent请求从写入到读取响应的总时间。
- 基线：真实3只女仆在线，玩家在基地；半径30查询type=maid返回3只。
- 负载：高空平台单层stone225块 `(x244..258,z303..317,y120)`，生成12只owned无名默认女仆（Silent/PersistenceRequired/Health20，tag mt_load）于平台不同点；未给物品/异常AI任务，默认idle。玩家保持基地creative不动。先等3秒，再采样。

## 数据

### 基线（真实3 maid，6秒窗）

`RT-PERF-001-baseline.json/txt`：7次请求；wall=0..6.422s，tick445→565，Δ120；墙钟跨度6.000s，平均 **20.00 ticks/s**。RTT分别约0.422,0.468,0.516,0.516,0.468,0.516,0.516s，均值 **0.489s**（首调用冷启动及10-client-tick轮询相位影响很大）。

### 负载（真实3 + 测试12 = 15 maid，5.5秒窗）

`RT-PERF-001-load12.json/txt`：12/12请求ok=true，每次entityCount=15（完整列出，无漏项）；tick1087→1197，Δ110；墙钟跨度5.500s，平均 **20.00 ticks/s**，没有观察到tick率下降。RTT除首个预热0.407s外约0.046~0.110s，全部均值 **0.124s**。

注意：负载RTT比基线低不能证明加女仆更快，主要是基线采样正好落在慢轮询相位/首调用及实时吞吐波动；只可说本轮没有观察到调用超时/失败或tick率下降。没有测CPU/内存分配、GC停顿、区块生成、战斗AI密集、长窗泄漏、更多数量（50/100+）或专服多人。不能把20.0短窗当作无限扩展保证。

## 清理

- `kill mt_load` result12，区域墓碑result10；随后Agent type=tombstone发现另2个在基地下方(243.5,73,301.5)/(242.5,74,303.5)，按精确UUID清除，合计12个测试墓碑。可能有的合成女仆在平台边活动/落至地面，未逐一归因；不将平台边界行为当自然地形结论。
- fill air清225块平台；玩家保留 `(238.92,74,302.79)` creative Health20/Food20主手空；最终Agent fulllevel只列出真实e34a/c3b1/0cdf三只idle Health40/104/40，无tombstone/tag mt_load残留。
- 停服TLM未新增测试备份目录（短窗未触发自动备份），仅四真实；污染账本归档 `archive-after-RT-PERF-001-polluted.dat` 后删除并重启clean。日志 `RT-PERF-001-latest.log`。
