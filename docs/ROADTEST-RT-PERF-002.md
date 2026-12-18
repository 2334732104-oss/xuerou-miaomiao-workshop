# RT-PERF-002：真实3女仆两分钟稳态采样（2026-12-19 07:04–07:07，Round51）

## 结论

在干净重启后的实时整合服，用现有harness对三只真实hina女仆做一次更长稳态只读采样：**120/120次Agent state成功、每次均列出3只女仆、平均TPS约20.01、整段约117秒**。这比此前5.5秒烟测更长，但仍只是**两分钟基线烟测**，不能替代数小时/密集战斗/多人/泄漏鉴定，也不发布Stable。

## 运行条件

- live固定产物同上轮：Maidguard beta.5 1FB798AE…、MaidTweaks follow57FE2F3E…、TermBridge full482D8D08…/harness8c977a2；world12138在07:04:47干净ready。
- 真实三女仆 e34a/0cdf/c3b1；玩家回基地原baseline creative Health20/Food20；没有新临时夹具、没有额外合成负载、无其它玩家。
- 命令 `roadtest_harness.py bench --samples 120 --interval 0.5 --radius 1000 --out …`。工具自身标注 `kind: short-window-smoke-only`；虽然请求interval0.5s，实际含RPC/节奏后总wall117.0s≈0.976s/次。完整120行在 `RT-PERF-002-baseline60s.json` / `.txt`。

## 观测

- `samples=120, ok=120`；每帧 `count=3`，未见Agent timeout/返回缺女仆/动作失败（只读state）。
- 首行游戏tick221，末行tick2562，差值2341；harness汇总 `tick_delta=2341, wall_seconds=117.0, average_tps=20.01`，约20.01 ticks/s。
- `average_rtt=0.481`（harness字段；包含1秒节奏/轮询延迟，不是纯网络延迟，也不据此比较构建快慢）。
- 客户端Java进程PID11792工作集约 **15695MiB→16475MiB（+780MiB）**，一次Refresh前后粗测；可能含JIT/渲染缓存/GC未回收堆/Voxy等，未采样heap/GC日志，不判为泄漏也不声称内存稳定。
- 这117s并无死亡/重启/异常日志检查的单独断言；最新日志已归档`RT-PERF-002-baseline60s-latest.log`。全程只读state，无实体/方块/物品变更，玩家/hotbar保持原基线。

## 边界与后续

仅证明当前组合在两分钟基线空闲较短窗口Agent稳定返回三只真实、tick平均约20。未覆盖：长时间数小时/GC压力/内存曲线、50+密集AI、多女仆同时战斗/寻路/射弹、多人专服、跨维度区块卸载/载入、客户端帧率/视觉。继续开放，Stable仍HOLD。
