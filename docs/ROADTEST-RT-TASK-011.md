# RT-TASK-011：原版 shears 剪羊毛真实产出验收（2026-12-19 05:15–05:17）

## 结果

在完整整合环境 Maidguard beta.5、MaidTweaks follow-only-idle、TermBridge fulllevel 下，临时女仆执行原版`touhou_little_maid:shears`，**真实把一只未剪毛的白色羊变成Sheared=1并拾取1个白色羊毛**。任务保持shears/work，没有游荡/睡眠/跟随抢走。范围仅单羊、石台、白天、主手实际剪刀；不覆盖多羊/染色羊/耐久耗尽/背包自动换工具/复杂牧场。

## 过程与证据

- live clean重启ready05:15:04。平台9x9单层stone81 x246..254/z304..312/y120，玩家creative旁观248.5,121,308.5。
- 临时owned无名默认女仆 `7c337997-4e9d-4079-acd0-a622d28da821` spawn(251,121,308) Health20/Silent/PersistenceRequired；raw NBT `MaidInventory:{Items:[{Slot:0b,id:"minecraft:shears",count:1b}]}` 给背包剪刀。临时普通羊 `mt_shear_sheep` at(246.5,121,308) NoAI/Silent/PersistenceRequired Health8（羊正常最大Health8，未受伤）。Agent设 home=false、schedule=ALL、task=`touhou_little_maid:shears`。
- 初段约33秒：live task shears/work/Health20，但主手空，背包snapshot有shears，羊Sheared查询result0。说明用手写raw NBT塞的工具没有被TLM自动装备；这是非标准夹具限制（未携带正常命令生成物品的完整组件），不能据此直接判真实玩家工具失效。
- 改用vanilla `/item replace entity … weapon.mainhand with minecraft:shears 1`给带标准组件的主手剪刀，命令成功result1，Agent live立即读到mainHand `minecraft:shears count1`，女仆移动到羊旁 `(247.24,121,308.65)`。
- 3秒后 `execute if entity @e[type=minecraft:sheep,tag=mt_shear_sheep,nbt={Sheared:1b}]` 返回 **result=1**：羊确实被剪毛。Agent live `task=shears, nonCore=work, mainHand shears, Health20`。当时附近minecraft:item数量0（羊毛已被拾取/不在地面）。
- 等心跳+Agent save后离线账本：`periodic=3, MaidTask=touhou_little_maid:shears, HandItems=[["minecraft:shears",null],null], MaidInventory=[Slot0 minecraft:shears count1, Slot1 minecraft:white_wool count1]`。**女仆背包新增1个白色羊毛**，与Sheared状态互证真实剪毛产出并拾取；主手仍为正常剪刀。账本未暴露可读的耐久Damage键（null），故不声称量化了耐久-1，只记录TLM原版代码执行hurtAndBreak而本次仪表未量到。
- 背包多出的一把shears是测试前raw NBT夹具原物，未参与主手剪毛；测试物件全部丢弃清理。

## 清理

- 杀临时女仆/墓碑、羊、清单层81平台；玩家恢复 `(238.92,74,302.79)` creative Health20/Food20。回收时发现玩家在基地附近意外拾取环境掉落 leather2与rotten_flesh2到空快捷栏7/8；已用vanilla item replace清空slot7/8，确认hotbar恢复原始7件物品（compass,servant_bell,TACZ gun,spyglass,oarlock,orange_bed,crafting_table），8/9空、主手空。
- 真实三hina女仆e34a/0cdf/c3均在线idle/guardfalse Health40/40/104。环境原有3只白羊不是夹具未动。停服移出测试UUID自动备份到notes artifacts，其他四真实；污染账本归档删除并重启clean。证据notes `RT-TASK-011-observed.txt`、`RT-TASK-011-after-archive.json`、`RT-TASK-011-PASS-latest.log`。
