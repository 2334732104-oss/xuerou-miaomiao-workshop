# RT-TASK-023 sugar_cane 试跑：夹具失格与产量污染，拒计实际产出（Round49）

## 结论

本轮**不把 sugar_cane 升格为真实产出**。两次初始夹具因沙重力/缺水导致甘蔗自然破坏；第三次虽成功搭起有支撑且有邻水的成熟藤茎，但世界只观察到6→5块的有限清除，且女仆背包9根蔗被前两次自然掉落污染，不能分离出产出来源。故总账保持 `sugar_cane = state-only`，实际效果实证仍13项，不增加计数。

## 尝试1：沙放在无支撑顶层，重力落下导致夹具无效

- 首轮 `setblock x y120 z308 minecraft:sand` 替换了单层平台顶面，下面无支撑所以4块沙落下；随后甘蔗setblock返回成功但很快因无支撑自然破坏。
- 20秒后fill计数甘蔗0，但看到地面糖蔗掉落实体；这是**自然破坏**，不是女仆收获。Agent task=sugar_cane/work只能说明任务选中。发现后拒计。

## 尝试2/3：沙改放y121由y120石台支撑，但需邻水才能维持甘蔗

- 对4列x248/250/252/254，y121放sand并检查存在；直接放y122/y123甘蔗后 `execute if block … y123 minecraft:sugar_cane` 对4列均返回0：仍缺甘蔗邻水存活条件。
- 在每列北侧 `(x,121,307)`放 `water[level=0]`；x248/252/254三列重新放bottom/top后VALIDATE_TOP=true。x250 bottom setblock false/top验证false，清理该列sugar_cane返回1。因此第三次真正有效且完整的成熟藤茎为 **3列×上下两节=6块**；x250不确定/已清，不计。
- 女仆 `2ae0d524-3c77-41d1-98df-f5be91a057f2`任务sugar_cane/work，Agent约15秒后位置(246.56,121,305.01)、主手空、Health20；离线快照MaidInventory slot0 sugar_cane count9。但**前两次自然破坏的糖蔗掉落未在重试前清理**，可能被女仆拾取，所以9根不能归因于有效收获。
- 独立计数 `fill … air replace minecraft:sugar_cane` 返回 **5**：从验证的6块只剩5，期间只少了1块。未明确这1块是顶部收获还是自然波动；产出/库存污染+数量太少，不能达到本轮真实产出验收门槛，故abort。

## 清理/事故复盘

- 尝试1落下的4块测试沙定位并逐列移除：`execute if block`定位 (248,73,308)、(250,72,308)、(252,69,308)、(254,68,308)均sand，逐一setblock air成功；这些是刚落下的夹具顶层，移除恢复其下原地形，不动其它区域自然沙。
- 在加水的第三次尝试后，kill临时女仆/墓碑、清除附近所有掉落item(kill0)、用 `fill 245 120 304 256 124 312 minecraft:air replace` 移除109块（平台/沙/水/残余等）；移除了水源，残留流动水自然消退。玩家在旁误拾sugar_cane1到空slot7，用vanilla item replace hotbar.7 air清空；最终creative Health20/Food20、slot7/8空、主手空。
- Agent fulllevel三真实hina e34a/0cdf/c3b1 idle/guardfalse Health40/104/40无墓碑。停服TLM测试备份无新增目录，污染账本归档删；重启clean。日志/证据：`RT-TASK-023-observed.txt`（初次无效）、`RT-TASK-023B-observed.txt`（部分有效但污染）、`-sugar-cane-ABORTED-latest.log`。
- 教训：农业夹具必须验证支撑/水/最终blockstate并保证无先前残余掉落再测产出。以后重测可先清场→放有支撑基底→水→藤茎→逐个execute验证→确认无item实体→再启动任务。
