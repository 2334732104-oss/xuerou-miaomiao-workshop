# 女仆微调 / Maidguard 路试覆盖总账（Round41建立，截至Round54更新）

> 本表是**证据分级账本**，不是“通过率”。任何 `state-only` 只说明任务被选中后进入WORK/移动测试未把任务改掉；不等于真实生产、寻路、伤害、耗材或视觉通过。没有 `Stable Release`；以下未验项保持开放。

## 一、45个运行时注册工种（TLM22 + 附属23）

### 原版 TLM 22项

| 工种 UID (`touhou_little_maid:`) | 当前最高证据 | 边界/备注 |
|---|---|---|
| idle | 正向移动烟测 + 功能回归 | 36次采样32个不同位置、平台67格路径、未掉台/未改任务；TLM自带idle游走使移动不能单独归因自研handler |
| attack | 护卫接管/恢复+单剑回归 | 剑可进入guard并恢复farm；TACZ同场目标瞬死，不单独证明剑DPS/耐久 |
| ranged_attack | **真实输出** | 正常射杀20血僵尸、32→27箭、拾取腐肉；隔离护卫射杀20→0、32→28箭、单弓不复制；双威胁连杀两敌、32→24箭、拾取2腐肉、恢复idle |
| crossbow_attack | **真实输出（Round42）** | 主手弩+背包32箭真实攻击20血僵尸：Health 20→16.667→13.333→10→6.667→3.333→0，约15.8s击杀；约每3秒一发、每发3.333伤害；32→26箭恰6发；弩留主手、task保持crossbow_attack/work、无guard。仅单静态目标/普通箭 |
| danmaku_attack | **真实输出（Round44）** | 无附魔博丽御币真实击杀20血僵尸，Health序列降至0、附近出现短命danmaku投射实体，task/御币保持、无guard；御币耐久/能量消耗本轮未量，未测附魔/多敌/误伤 |
| trident_attack | **真实输出（Round43）** | 普通三叉戟真实将20血僵尸多段打到0并击杀，主手/任务保持、账本trident1；观察TLM每次复制CREATIVE_ONLY投射本并不shrink原物，临时投影1→4（vanilla selector确认4不同UUID），后自然despawn；未验附魔/护卫/创造拾取/耐久耗尽 |
| gun_attack | 部分运行观察 | 真实三只TACZ女仆多次在护卫日志进入并击杀测试敌；未隔离弹药消耗/枪种全矩阵 |
| farm | owner-move状态扫描 + farm护卫恢复 | 进入work、移动保持、剑恢复后回farm；未做真实收割/翻地/播种 |
| sugar_cane | **真实世界/库存效果（Round50干净重测023C）** | 有支撑沙+邻水+4株两节8块全部预验证、无旧掉落；约52s窗口收3列顶节，背包sugar_cane3恰对应产出，4株底节全保留，第4列顶节仍在未收3/4；未测再生/长期产能。Round49无效/污染试跑拒计留档023-ABORTED |
| melon | **真实世界/库存效果（Round47）** | 人工attached_melon_stem旁4个melon，约20秒收完3个：女仆主手melon_slice12、背包melon_seeds7、task melon/work/Health20；第4个未收完由清理移除(result1，不计产出)；未测生长循环/长时间/种植 |
| cocoa | **真实世界农业效果（Round48）** | 人工jungle_log+初始3个成熟cocoa[age=2]，女仆无携带豆；约20s后主手/背包空、task cocoa/work、地面无掉落，但独立世界计数清理得到9个cocoa。仅本身3株掉落才能扩种→真实采收/再种植；无中间帧，未声称精确收获量/长期产能 |
| honey | **真实库存/世界效果（Round52装瓶+Round53剪刀）** | 人工满级beehive：装瓶分支主手玻璃瓶3→2、副手honey_bottle1、蜂巢level5→0；独立剪刀分支副手honeycomb×3、主手剪刀保留、蜂巢5→0；均task honey/work/Health20，无蜜蜂实体，Damage null不声称工具磨损/未测连续多瓶/耐久耗尽/自然巢 |
| grass | **真实世界效果** | 16株short_grass全被清除(放置16→审计残留0)，任务保持grass/work；未验花/高草/双格/掉落入女仆包 |
| snow | **真实世界效果（Round46）** | 预置16层snow[layers=1]经约20秒全部清除，初始fill result16→独立残留审计result0；任务snow/work/Health20，空手无掉落/女仆库存空；仅开放石台，未测自然积雪群系/多层/铲子耐久/雪球收益 |
| feed | **部分真实互动** | Health10半血时熟牛排7→4、玩家Food0→8→20、Health回升至10..20；原版女仆工作餐会自治吃样品已隔离；满血低饱食窗口未证明，不再列为疑似缺陷 |
| shears | **真实世界/库存效果** | 白羊Sheared=1、女仆背包新增white_wool1；标准主手剪刀；raw NBT塞背包未自动换主手只记夹具限制 |
| milk | **真实库存转换** | 成年牛未伤，bucket4→3、milk_bucket0→1，任务milk/work |
| torch | **真实世界/库存效果** | 午夜黑暗平台，背包16→10，独立方块审计实际6个torch与耗6一致 |
| feed_animal | **真实互动** | 成年牛Health10未伤、主手小麦16→15、服务端NBT InLove=40，task feed_animal/work |
| fishing | owner-move状态扫描 + NIGHT/ALL/homeMode护卫恢复 | 深夜DAY正确休息、ALL工作；护卫后fishing/原schedule/target清、账本心跳+剑入包；未真实验证钓鱼上钩/鱼获 |
| extinguishing | **真实世界/实体效果** | survival主人站真实火方块，Health降到16.57后t3出现extinguishing_agent并停损/回血，火方块审计消失；仅owner着火分支，未测耐用度/其它目标 |
| board_games | state-only | 未做棋局/对局行为 |

### 附属23项

| UID | 当前最高证据 | 边界 |
|---|---|---|
| maid_restaurant:chef | state-only | harness复跑过，仍无真实烹饪/上菜 |
| maid_restaurant:waiter | state-only | 无真实送餐/服务 |
| maidsoulkitchen:compat_melon / berries_farm / fruit_farm / feed_animal_t / fd_cooking_pot / fd_cutting_board / fd_skillet / cd_cuisine_skillet | state-only（8项） | 均选中后work/移动保持；无真实厨房产出 |
| maidsoulkitchen:furnace | owner-move + 工种工位隔离 + 护卫恢复 | 运行时TaskFurnace类；guard打断后回原附属任务且剑入包；非home模式主人移动未再被拽离Y121工位；未真实熔炼产出 |
| maid_useful_task:maid_tree | **真实世界/库存产出（Round54）** | 原版worldgen真实橡树主干4根oak_log逐格确认存在→约20s全消失，女仆背包oak_log4、主手铁斧保留、task maid_tree/work/Health20；另有stick6/sapling1/acorn2但启动前有来源未明item实体，副产物全量独占归因保留；未测其它树种/工具报废/长期 |
| maid_useful_task:locate / revive_player | state-only（2项） | 无真实定位/救援行为 |
| maid_storage_manager:storage_manage | state-only | 无真实仓储搬运/排序 |
| maidspell:spell_combat_far | 仅接管选择观测 | 一次弓在场guard日志选SpellCombatFarTask(ammo=null)，未证明法术实际伤害/耗蓝 |
| maidspell:spell_combat_melee | 未实跑 | 未做附魔书/法术输出 |
| kaleidoscope_compat:chopping_board / millstone / pressing_tub | state-only（3项） | 无真实加工产出 |
| touhou_lost_maid:attack_player / bow_attack / gun_attack | 未实跑（3项） | 未做敌对目标/误伤/掉落 |

### 覆盖数量（仅为证据等级计数，不是通过率）

- **有真实世界/库存/互动效果实证：16项**（ranged_attack、crossbow_attack、trident_attack、danmaku_attack、grass、snow、melon、cocoa、sugar_cane、honey、shears、milk、torch、feed_animal、extinguishing、maid_useful_task:maid_tree）＝注册工种约35.6%。ranged_attack的护卫/多威胁/睡眠/跟随等为额外深链，不重复计任务数。
- **部分真实互动：2项**（feed 半血后成功；gun_attack 真实TACZ参战但未隔离耗材）。
- **同工种跨逻辑深链但非完整生产：4项**（attack/farm/fishing/maidsoulkitchen:furnace；含护卫恢复、工位隔离、睡眠唤醒等）。
- **仅状态级选中/WORK/移动保持：17项**（原版1 `board_games` + 附属16）。
- **仅idle游荡正向烟测：1项**。
- **仅战斗任务接管选择观测：1项**（spell_combat_far）。
- **尚无直接实跑证据：4项**（全部来自附属：spell_melee 1 + lost3 3）；TLM原版22项均至少有直接实跑记录，但证据等级不同。
- 合计16+2+4+17+1+1+4=45。任何计数都不能解释为“稳定通过率”；restart后日志证据与本次live状态均已保留，历史旧版本结果须按当时记录。

## 二、跨任务逻辑/基础设施验收摘要

| 项目 | 级别 | 结论与限制 |
|---|---|---|
| 灵魂账本核心/召回/死亡/胶片床复活/重复与旧代拒绝 | 实机自动回归 | 当前最终组合重跑**48/48 PASS**，脚本未降标准；运行时已清，离线测试TLM备份/账本已移出并干净重建确认 |
| 追踪范围离开后账本停更 | 已修复复测 | EntityLeaveLevelEvent保留weak LIVE+DORMANT、MaidTick重arm；homeMode女仆NIGHT→ALL心跳跟随、post-guard账本一致 |
| 护卫强制idle丢专科工种 | 已修复复测 | beta2→最终beta5：farm/fishing/furnace恢复原任务；旧Gen残留记忆擦除；日志显示实际task |
| 护卫后残留攻击目标 | 已修复复测 | erase ATTACK_TARGET；最终live target=null；guardActive start写入/restore清除 |
| 护卫结束在手持武器耐久变化复制 | 已修复复测 | beta4发现一弓变两弓，beta5修；隔离弓32→28耗箭且仅1弓；beta5单剑回归仅1把（不单独归因DPS） |
| 自研跟随拽走非home专科女工 | 已修复复测 | 仅idle允许跟随/teleport；furnace留Y121工位；idle临时+真实c3仍正常召回；15原版+18附属owner-move状态保持 |
| 睡眠DAY夜间实际回床 | 正向通过 | fishing DAY 夜间睡床；护卫唤醒(guardActive marker)后恢复fishing/DAY/home、离床活动，数秒后自行回床sleeping=true |
| 护卫双威胁 | 隔离实机 | 自动目标切换、两敌逐次真实击杀、耗8箭、恢复idle、单弓、无残留标记；有一次采样瞬态字段null已记录 |
| 中立牛不误伤 | 负向通过 | 牛mob_attack主人不触发护卫/误攻；主人先打牛10→9，女仆不报复/无guard；仅牛物种，未覆盖村民/驯服宠物/友方召唤/AOE |
| fallImmunity/hazardRescue/swimBuff | 实机通过 | 真空49格坠落存活；lava伤害后救到安全处Health17；水池双方DolphinsGrace+WaterBreathing持续刷新；未测其它hazards/深水寻路 |
| TermBridge Agent动作 | 实机通过 | state/select_slot/look_at/use_block/use_item/use_entity/attack/save全各有验证，maid_tasks枚举45；set_maid_task/schedule/home测试夹具已验证 |
| Agent Windows响应发布竞态 | 已修复复测 | polling占用导致AccessDenied丢响应；重命名重试25×10ms；正式批量0错误 |
| Agent实体列表漏项 | 已修复复测 | 改ServerLevel.getAllEntities；20/20次返回三真实女仆；单次RT10瞬态字段null仍记录，不能保证每瞬态零缺失 |
| 路试harness | 工具实测 | py_compile/help/tasks45/bench失败不虚报/bench6of6/sweep实机7of7状态保持；不自动建清夹具，不替代真实产出 |
| 性能 | 仅短窗/两分钟基线烟测 | 真3+12额外idle，5.5s采样平均20.00ticks/s、Agent12/12；Round51真3基线120/120次成功约117s平均20.01tps、每帧count3、工作集+780MiB未辨别GC/JIT，详见ROADTEST-RT-PERF-002；均非生产长时，未测GC/泄漏/密集战斗/多人 |
| 构建完整性 | 静态/load审计 | Unification2.0.0 333条目/0class/generated332全hash一致/加载182 modifiers+19587 recipes；未逐类实际配方 |
| 视觉/GUI/粒子/动画 | 未验 | 终端实机数值与日志、账本；无画面截图验收；模型/粒子/音效/actionbar玩家实际可见性不声称通过 |
| 多人/专服/真实长时/跨维载具/相机照片副本 | 未验 | 仍开放；不拿单人短窗结果冒充 |

## 三、出门条结论

截至Round54：没有发布Stable GitHub Release。Maidguard beta.5与MaidTweaks soul-ledger修复构建已经过上述多轮实机；45工种有16项真实效果/互动实证（含首个附属真实伐木产出maid_tree），TLM原版22项均至少有直接实跑，但多数附属及高级战斗/载具/多人/长期性能/视觉未覆盖，且RT10单帧观测等透明边界仍在。稳定发布需继续补关键真实产出/附属/误伤/性能并逐项签核，不以状态扫描或正向烟测替代。
