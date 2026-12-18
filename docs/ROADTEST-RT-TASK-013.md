# RT-TASK-013：原版 feed_animal 喂动物真实消费/触发恋爱模式（2026-12-19 05:32–05:33）

## 目的与范围

验证原版`touhou_little_maid:feed_animal`不只进入WORK，而是真实给成年牛喂食、消耗小麦并使牛进入繁殖准备（LoveMode）。仅单女仆、单成年静立牛、开放石台、白天、ALL、主手标准小麦、短窗；不覆盖幼崽成长、两只已恋爱的动物产崽、多动物max count策略、攻击武器分支、围栏寻路或长产能。

## 结果

- live：Maidguard beta.5 1FB798AE…、MaidTweaks follow-only-idle 57FE2F3E…、TermBridge fulllevel482D8D08…，另提交roadtest_harness.py 8c977a2供后续复用。测试平台9x9单层stone81 x246..254/z304..312/y120，玩家creative248.5,121,308.5旁观。
- 临时owned无名默认女仆 `65854a6b-106e-4b68-882a-a255a01da210`，spawn251,121,308 Health20/Silent/PersistenceRequired；vanilla `item replace … weapon.mainhand with minecraft:wheat 16`给带标准组件主手16小麦（无攻击伤害武器属性）。临时普通成年Cow tag `mt_feed_cow` at246.5,121,308 NoAI/Silent/PersistenceRequired，默认Age0、正常Health10。Agent home=false、schedule=ALL、task=`touhou_little_maid:feed_animal`。
- 约15秒后Agent live：女仆`(248.5,121,308.74)`，`maidTask=feed_animal`、nonCoreActivity=work、主手 `minecraft:wheat count15`、Health20；牛Health10.0未受损。
- 心跳后账本：`periodic=1, MaidTask=feed_animal, Schedule=ALL, HandItems=[["minecraft:wheat",15],null], MaidInventory=[], maidguard_active absent`。16→15，**实际消耗1个小麦**，没有掉地/杀牛。
- 进一步由服务端读取牛NBT：`data get entity @e[type=minecraft:cow,tag=mt_feed_cow,limit=1] InLove` 返回 **40**（server log「牛拥有以下实体数据：40」），说明牛确实处于LoveMode倒计时；不是仅挥手/耗材。先前 `execute … nbt={InLove:1}` result0只是精确值不等1（倒计时在变化），不能据此说未进入恋爱。
- 对照TLM `MaidFeedAnimalTask`：成年Animal满足isFood的小麦被shrink(1)，再喂食进入繁殖准备。与库存/牛NBT一致。短窗只见证一次真实喂食，不称完整繁育产出。

## 清理

- gamemode creative，杀临时女仆/墓碑/测试牛，clear81平台，玩家回 `(238.92,74,302.79)` creative Health20/Food20主手空。杀测试牛后玩家在旁误拾 beef×2 到空slot7；vanilla item replace hotbar.7 air清回基线，slot8空、原始7件hotbar完整。
- Agent fulllevel三真实hina e34a/0cdf/c3b1均idle/guardfalse Health40/40/104，无测试墓碑。环境原有牛群不是夹具未动；停服TLM备份仅四真实、无新增测试目录，污染账本归档删除并重启clean。证据notes `RT-TASK-013-observed.txt`、`RT-TASK-013-after-archive.json`、`RT-TASK-013-inlove.txt`、`RT-TASK-013-PASS-latest.log`。
