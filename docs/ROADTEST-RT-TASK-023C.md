# RT-TASK-023C：原版 sugar_cane 干净重测，真实收3个顶节、3根入背包、4株底节保留（Round50）

## 结论

按Round49复盘重建无污染夹具后，TLM原版 `touhou_little_maid:sugar_cane` **真实收获成功**：4列各两节共8块存活甘蔗，女仆约开测2.5秒内收掉3列顶节，之后到52秒该3列仍只有底节、第4列顶节保留；4列底节全部仍在。离线账本 `MaidInventory=[slot0 minecraft:sugar_cane count3]`，恰好与3个顶节入包吻合。任务始终sugar_cane/work、Health20、无guard。**只收3/4列顶节、未收第4列，不宣称清场或完整产能。** Round49无效/污染尝试拒计，本报告为有效重测。

## 环境与夹具（先清场、后验证）

- live Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle57FE2F3E…、TermBridge fulllevel482D8D08…；clean世界06:58:19ready。玩家creative旁观246.5,121,310.5。
- 新建单层stone81 x246..254/z304..312/y120，先kill测试区附近minecraft:item；重新放沙于 **y121（由y120石台支撑，不替换顶石）** x248/250/252/254,z308；每列北侧(x,121,307)放water[level=0]。待水邻接后，各放y122底节、y123顶节sugar_cane。
- 启动前逐列 `execute if block`：x248/250/252/254 的 sand y121、bottom y122、top y123 **全部result1**；即初始4株×2节=8块真实存活甘蔗。Agent preItems=[]，地面无任何掉落、无历史残余。
- 新临时owned无名默认 `19ec6511-d3a6-4d3a-b8d7-0ebf8821bb30` spawn250.5,121,310.5 Health20；Agent home=false、ALL、task=`touhou_little_maid:sugar_cane`。

## 实测（每约5s，`RT-TASK-023C-samples.json`）

- 首帧t2.53：顶节存在状态 x248=false、x250=false、x252=false、x254=true（**3个顶节已被收掉**）；Agent maidTask=sugar_cane、activity=work、main空、Health20、groundItems=[]。位置(250.29,309.48)。
- t7.52..52.47共11帧：顶节分布始终仅x254=true（topCount=1），**没有再变化/补种**；其中女仆多次在附近移动（最接近末段x254.19,z309.41、t52.47 x253.35,z310.50），第4株顶节仍未收。她始终sugar_cane/work、Health20、main空、无地面掉落。
- 52秒后Agent save心跳读账本：`periodic=2, MaidTask=touhou_little_maid:sugar_cane, Schedule=ALL, HandItems=[null,null], MaidInventory=[Slot0 minecraft:sugar_cane count3], maidguard_active absent`。**3根入包恰对应3个被收顶节**，无外源/旧掉落污染。
- 再逐列验证底节y122：x248/250/252/254 **全为true**。符合TaskSugarCane只收第二层顶节、保留基部以便再生长；本轮未等自然生长/补种。第4列为何未收（任务节奏/搜索冷却/可达性等）未定，不判为缺陷，仅记录3/4完成范围。

## 清理

- kill临时女仆/墓碑、测试区item kill0、`fill 245 120 304 256 124 312 minecraft:air replace`移除111块（平台/沙/水/残余藤茎等）；水源已除，残留流动水自然消退。玩家回238.92,74,302.79 creative Health20/Food20 main空，hotbar原7件完整slot7/8空，无sugar_cane误拾。
- Agent fulllevel三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40无墓碑。停服移出19ec…备份到artifacts，其余四真实；archive污染归档删除，重新拉起clean。证据`RT-TASK-023C-samples.json`、`-after-archive.json`、`-observed.txt`、`-PASS-latest.log`。无生产代码改动。
