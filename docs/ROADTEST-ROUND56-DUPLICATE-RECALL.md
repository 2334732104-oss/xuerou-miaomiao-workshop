# Round56 自动化重跑发现：未加载召回后出现额外同标签女仆副本，回归中止（OPEN，未修复）

## 结论

在未改二进制的 live 组合重跑 `soul_ledger_regression.py`，此前通过的路径暴露新问题：**未加载/远距召回后，除绑定 UUID 的目标外，世界里实际多出3只同 owner/tag 的女仆副本；自动断言失败，不能宣称当前稳定。** 本轮未完成修复/重建，不发布Stable。

## 证据

- live哈希仍 MaidTweaks57FE…238133、MaidGuardbeta5 1FB798AE…30872、TermBridge482D…20593。world clean07:21 ready后运行脚本；exit1 elapsed约68.7s，输出 `ROUND56-SOUL-REGRESSION-stdout.txt`，11条PASS后FAIL `unloaded recall recreated same UUID near owner`。脚本运行时不再清理（finally未走到），测试铃留player hotbar7、测试区域/女仆留存。
- Agent loaded recall PASS Gen1→2；temp `mt_agent_reg` 被tp4200等31s；Agent use bell `consumesAction=true`；0.8s后Agent state未列出目标→断言失败。
- 随后独立vanilla `execute if entity @e[type=touhou_little_maid:maid,tag=mt_agent_reg]` **result=4**；全女仆selector **result=7**（三真实+四tagged）。Agent state此刻只列三真实，说明“没列到”不等于实体不存在；测试脚本/Agent列表不能作为无副本的充分证明。
- 保存后的polluted archive副本 `archive-after-ROUND56-duplicate-recall-polluted.dat` 有原3真实+seed+4个tagged：
  - `54b2577f-73b6-4e5f-9ae8-643d2263125e` 是测试铃实际绑定UUID，State0 Gen3，snapshot pos(248.23,309.73)，说明目标确实被archive recall到Gen3。
  - 额外 `87d231ba…`、`c2cc2b80…`、`d36866a0…` 均State0 Gen2、同owner、tag mt_agent_reg、周期快照约(249.5,306.5)，说明它们是真实live实体并被自动入账，不是旧archive残留（开跑前离线读出Maids4）。
- 清理时kill tagged返回**4**、随后tombstone清理4；日志逐个对这四个UUID记录soul archive death rollback/keepInventory，进一步确认四个实体都活过。
- 初步根因范围：`MaidSoulArchive.recall`/`MaidSummonUtil`/TLM bell兼容路径，可能涉及召回增加实体/UUID重生成或重复触发；尚未做完隔离插桩，不能把责任武断推给TLM或定为某一not yet精确行。此前Round32 48/48只验证目标存在/Gen与最终world cleanup；当时没有在召回后立即用vanilla count核对多余副本，因此可能漏检。此项是实际回归价值，不是已知旧缺陷文案。

## 清理/恢复

- kill四tagged、清四墓碑/测试掉落；清脚本平台90+beds等方块；player hotbar7恢复air、creative/tp回238.92,74,302.79，主手空/hotbar原7件。
- 停止后归档failed latest.log/status/index-before-prune；移出测试备份目录54b…/d368…到 `tlm-test-backups-ROUND56`。发现TLM owner backup index累积15个历史测试UUID键（此前仅移目录未重写index），本轮重建为四真实UUID条目并保留原始字节；旧index已归档。
- 删除污染ledger并重启。07:29:31 clean ready；Agent/vanilla实查仅三真实e34a/0cdf/c3b1 idle/guardfalse Health40/104/40，无墓碑；player基线正常。重启后自动账本Accounts1/Maids3（三真实重新登记），原dormant seed1ee2未再自动登记，目录仍保留于备份；不掩盖这个恢复差异。污染test ledger未恢复，真实三女仆血/装/任务状态完整。

## 发布影响

**BLOCKER**：远距/未加载召回要求恰好绑定的一只，当前实际四只同tag副本。不修复不发布Stable。下一轮优先隔离loaded与unloaded两条，插桩EntityJoin/recall次数与UUID、修后以vanilla count=1及离线账本无额外mt tag回归。Goal保持active。
