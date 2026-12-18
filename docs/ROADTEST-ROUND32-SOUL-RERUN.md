# ROUND32 回归：在最终路试修复组合上重跑48断言灵魂账本/胶片复活回归

## 结论

在当前 live 组合重新执行既有 `tools/soul_ledger_regression.py`：**48/48 PASS**。这是对此前多次修改（灵魂追踪心跳、仅idle跟随、Maidguard beta.5等）没有打坏核心账本/复活链的回归证明，不扩大为其它未测领域稳定性。

环境：MaidTweaks soul-ledger follow-only-idle构建 57FE2F3E…（含 soul tracking fix fe8d831）、Maidguard beta.5 1FB798AE…、TermBridge full-level482D8D08…/tip0310dcd，完整整合包单人世界12138。05:36左右干净加载后直接运行脚本，原生日志与完整stdout归档。

## 覆盖要点（48条均PASS）

- 临时owned默认女仆、标记gear、archive自动ACTIVE Gen1/隐藏账户、UUID一致。
- 绑定仆人铃放入空快捷栏、Agent选槽/使用 loaded recall同UUID/Health近主人、Gen1→2。
- 传远4200格卸载后召回、下界跨维召回；后续观察死亡记录DEAD Gen4/Periodic/装备保留、DEAD状态铃拒绝并提示。
- 墓碑胶片桥接取出；Agent use_block红床复活同UUID/Health/护甲装备恢复；胶片消耗、bed revive日志、DEAD Gen4→ACTIVE Gen5周期档保留、复活后绑铃仍有效 Gen5→6。
- ACTIVE重复胶片不消耗、already_alive拒绝、generation不变。
- 再次死亡DEAD Gen6，旧Gen4胶片不消耗、stale generation拒绝、不产生旧代身体、archive保持DEAD Gen6。
- 运行时清理测试女仆/墓碑/掉落/平台/快捷栏并恢复玩家状态；脚本末 `runtime cleanup test maid remnants=0`。

完整stdout：`ROADTEST-EVIDENCE-20261219/ROUND32-SOUL-LEDGER-RERUN-stdout.txt`，原生服务端日志 `ROUND32-SOUL-LEDGER-RERUN-latest.log`。

## 离线清理

脚本本身只清运行时；停服后发现TLM自动备份 `d36866a0-960f-4923-8e41-c82f6b31a0e5`，已移到 notes artifacts `tlm-test-backups`。重写TLM index只保留四真实女仆UUID（解析原目录含多次备份共12条，最终索引4个真实键）。污染账本归档为 `archive-after-ROUND32-SOUL-RERUN-polluted.dat` 并从游戏data删除，随后重新拉起干净游戏由真实备份/在线重新登记。运行时清理已确认玩家回238.92,74,302.79 creative Health20/Food20、快捷栏原始7件+空slot7/8、真实三只hina均健康在线，无墓碑。

## 边界

回归脚本夹具是自动生成/可丢弃女仆、单个世界与当前版本组合；不覆盖第三方相机/SmartSlab副本、多人/专服、长期性能、视觉粒子/动作栏实际可见性。任一条实际失败都会以非零/非48/48体现；本次未修改断言或降低标准。
