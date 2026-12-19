# 女仆微调 (Maid Tweaks) · 1.0.3-beta.5

> **状态：⚠️ Beta 测试版，不是 Stable。** 当前主线是整套女仆附加子系统的主体模组。`beta.5`修复回床及清醒移动时打不开栅栏门/典型手开门：beta.4已验证关闭橡木栅栏门/橡木门/铜门到床真睡复关、铁门负向；beta.5把同一有限协助扩展到醒来回岗等清醒移动。先备份、测试存档验证。

## 本版是什么

**一个主线 jar 已包含**工作/日程睡眠、不跟随家园工作锚、跟随/游泳、胶片床边复活、女仆默认死亡不掉落、灵魂账本、召回旧副本退役等。原`soul-ledger`与`maid-respawn`是已并入的开发历史，**不要再叠加安装它们的旧jar**。与独立可选战斗模组 **MaidGuard** 通过TLM/NBT协作；与TermBridge测试桥、汉化/互通配套层分工见[仓库主页联动关系](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/blob/main/README.md)。

- 下载：`maidtweaks-v1.0.3-beta.5`（回床＋醒后回岗门修复）；[beta.4历史预发布](https://github.com/2334732104-oss/xuerou-miaomiao-workshop/releases/tag/maidtweaks-v1.0.3-beta.4) 保留前一轮回床实测。
- 附件：`maidtweaks-1.0.3-beta.5.jar`，244,743字节，SHA-256 `F475A9C94CE3DFEC3F508721F02673A353C88811441989161D6E746ABEC8BD6B`。
- 环境：Minecraft 1.21.1 / NeoForge 21.1.x / Java21 / Touhou Little Maid [1.5.4,1.6)。客户端服务端行为分工与历史模组兼容见[KNOWN_ISSUES](KNOWN_ISSUES.md)。
- 当前版说明：[RELEASE_NOTES.md](RELEASE_NOTES.md)；版本记录：[CHANGELOG.md](CHANGELOG.md)。

## 当前新特性/修复

### 灵魂账本与胶片复活

- **灵魂账本**：隐藏玩家+女仆UUID的完整快照档案，存即时与定期回滚快照，胶片复活有账可查。
- **召回旧副本退役**：按账本历史和活/休眠区块弱引用清理旧远端同UUID投影，再保存新权威副本，修复“召回后旧保存副本重新加载复活/多出女仆”。
- **胶片床边复活**：拿TLM胶片右键床边/女仆床，经官方`ItemFilm.filmToMaid`免费召回复活；无祭坛/额外素材/扣血，初版自动回世界床设计已废弃。详见[FILM_BED_REVIVE.md](docs/FILM_BED_REVIVE.md)。
- **默认死亡不掉落**：女仆死亡时由官方事件把携带背包、装备、饰品、任务/炉罐等数据写入胶片并清墓碑重复格，默认配置`true`以尽量保留家当；不取消TLM原生死亡/墓碑/祭坛/神龛。

### 工作、睡眠、跟随与安全

- **回床/清醒移动自动开玩家可开的门（beta.4→beta.5）**：去床或清醒移动时临时打开附近未供能栅栏门、玩家可徒手开的门（木/铜等由`canOpenByHand()`判断），睡下/离开/取消后关上；静止门边不刷门，铁门/仅红石门不越权。详见[beta.5说明](docs/RELEASE-NOTES-v1.0.3-beta.5.md)。
- 按班次弹性睡眠：白班DAY从世界时间13000允许小睡，夜班NIGHT在0–8000，ALL不主动自然睡；同班32格内看到同伴去睡也有同步/宽限，日出/恢复窗口会醒。
- **不跟随家园工作锚修复**：仅idle家园女仆可自动绑床且限局部8格；非idle未配置的工作女仆以当前位置初始化Work/Idle，不再被远处床覆盖工作点。局部床归属/占用/其他女仆竞争分离处理，测试不得再污染真实女仆SleepPos。
- **仅idle自研游荡**步行速度默认0.36（旧0.40降10%），可配置0.1–0.6；不改跟随速度、玩家速度或其它移动。
- 跟随范围仍以固定格数管理，空闲猫式游荡、停步后召回/看向主人、家园/跟随找床协调；游泳保持手工岸点、泳装识别、80%玩家实测泳速、落水/不可达地面不传送等既有行为。
- 空手右键自有清醒女仆打开背包（站立/载具乘客链路）；飞机门走原版，机舱内可右键邻近女仆背包；航行/船只专项另见实验ships分支，不在本主线jar承诺。

### 末影腰包/其它

- MaidSpell末影腰包入口软门默认关闭`general.enderPocketEnabled=false`；jar可加载并生成配置，GUI真实点击开/关仍待专测，不宣称其它法术全兼容。
- 原有键位保护、资源包锁、空手/载具背包入口、临时航标灯等随主线保留；使用前查[KNOWN_ISSUES](KNOWN_ISSUES.md)看限制。

## 验证到了哪里

- 前版beta.2实际live候选：TermBridge双视图枚举桥强化回归**53/53**；离线/原版计数三真实女仆、无测试投影；farm、milk、shears、feed_animal、torch、grass、snow、melon、cocoa九项不跟随家园实际产出/世界变化实测；孤立床同女仆DAY实际工作→夜间sleeping=true→早晨醒回工作；c3b1测试床误写已恢复并重启核对。
- beta.3：完成分支整合、编译/静态检查和**新jar单实例启动+旧世界加载冒烟**；不能把beta.2旧哈希结果冒称beta.3全量重跑。
- **仍开放**：胶片右键床真实死亡全链、默认不掉落物品逐类返还/不复制、灵魂账本与死亡胶片重复场景；多女仆抢同床/远床/无床、其余工种/附属任务、资源耗尽、真实高伤害、长时活跃性能、多人并发与视觉等。详细边界见[KNOWN_ISSUES](KNOWN_ISSUES.md)。**Stable HOLD。**

## 女仆附加子系统导航

仓库根目录主页维护所有模块的安装/联动说明。主要分支：`maidtweaks`女仆主体；`maidguard`独立战斗同伴；`maidtweaks-ships`可选载具实验；`termbridge`自动化测试工具；`maidtweaks-unification`/`maidtweaks-lang-zh`配套；`maidtweaks-aircraft`/`maidtweaks-maid-respawn`旧历史快照。**Voxy Flight View 0.1.0-beta 已拆为独立orphan分支`voxy-flight-view`/mod id `voxyflightview`，非女仆模块、不编入本jar。** 旧beta.2曾携带当时Voxy飞行调整，与独立版同装可能重复调节，不推荐。

## 历史

早期1.0.0–1.0.2-beta、主线旧`1.0.3-beta`及beta.2已被新预发布取代；git历史/旧归档保留供追溯。正式产物只认Releases中明确标注版本和哈希的附件。
