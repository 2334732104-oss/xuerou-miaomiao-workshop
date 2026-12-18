# RT-ROAM-001：idle 自研游荡真实运动观察（2026-12-19 04:45–04:47）

## 目的与范围

positive smoking test：在原版专业工种连续 WORK 的状态扫描之外，观察默认 idle 女仆在自研游荡启用环境中的实际移动、平台边界保持、任务/生命稳定性。**限制：TLM 原版 idle 自身也具备随机漫步/看向行为；仅凭位移不能把每一步唯一归因给我们的 `MaidIdleRoamHandler`。** 本测试证明完整环境里 idle 确实在动且没有掉台/改任务/掉血/入睡/进护卫；不冒充纯 handler 隔离对照，也不覆盖其它工种下的游荡冲突（已有 RT-SWEEP-001 与 RT-TASK-005 的状态/跟随证据）。

## 环境

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle 57FE2F3E…、TermBridge hardened FE25B4B6…，干净世界12138。
- 高空受控平台：石头单层169块 `(x244..256,z303..315,y120)`；玩家 creative 位于 `(248.5,121,308.5)` 静止旁观（视角yaw180 pitch24）。
- 临时 owned无名默认女仆 `ec1bbffe-1fb4-4589-abb9-001db5b48f62`，spawn `(251,121,308)`，Health20/Silent/PersistenceRequired。Agent：homeMode=false、schedule=ALL、task=`touhou_little_maid:idle`。无工具、无武器、无测试怪、无攻击/睡眠需求。

## 观测结果

Agent state 采样36次（每轮约1s墙钟，实际由于服务端负载最后一次t=52.65s），完整逐次坐标见 `RT-ROAM-001-samples.json`：

- 唯一取整位置（0.1格精度）**32/36**，说明在持续移动而非原地抖动。
- 总水平路径长度约 **67.33格**。
- x范围 `244.61..256.31`，z范围 `303.74..313.22`；36/36采样全部位于平台外边界内且 `y=121.0` 稳定站在石面上，没有掉台/卡墙/穿地。
- 36/36 `maidTask=touhou_little_maid:idle`、`nonCoreActivity=work`、Health20.0、sleeping=false、guardActive=false。没有因自研游荡改为工种、意外进护卫或掉血。
- 首样本 `(249.63,121,307.50)`，末样本 `(244.82,121,312.10)`。观察结束后玩家回基地，真实 c3b1（home=false）也正常回召；最终三只真实hina女仆全部在线 idle/guardfalse Health40/104/40。

## 清理与边界

- 杀临时 mt_roam_1 及测试墓碑；单层平台 fill air 169方块；玩家tp回 `(238.92,74,302.79)` creative Health20/Food20主手空。停服TLM备份仅四真实（本短测未新增测试UUID目录）；污染账本归档删除；重新拉起clean。
- 未验证：handler独有行为归因、不同平台尺寸/障碍物/悬崖/深水、夜间或家中游荡、长期数小时卡死恢复、多人/专服务器、视觉动画。当前只能算 idle 移动稳定性正向观察通过，不能扩展成“自研游荡全面验收”。
