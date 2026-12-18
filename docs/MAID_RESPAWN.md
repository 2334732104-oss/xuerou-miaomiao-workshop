# 女仆床上重生（maidtweaks-maid-respawn）

> 状态：⚠️ 新功能测试分支（Beta）。基于 `maidtweaks` `08358f0`，独立分支，不改第三方 jar。

## 行为

1. **记录床位**：`EntityMaidSleepRecordMixin` 在 TLM `EntityMaid#startSleeping` 返回后，仅服务端把 `maid.getSleepingPos()` 写入该女仆的 `NeoForgeData` 持久标签（`maidtweaks:last_bed_dim/x/y/z`）。若传入的是方块床的脚部，会规范到头部。TLM 自己的 `MaidBedTask` 与本模组 `MaidSleepHandler`/`MaidBedTaskMixin` 的发睡入口都会经过这个方法，所以两边睡过的床都会被记录。女仆每次真正睡下都会覆盖为最新那张床；醒来/换床不会清掉上次记录。
2. **致死拦截**：`MaidBedRespawnHandler` 监听 TLM 官方可取消事件 `MaidDeathEvent`（`LOWEST` 优先级）。TLM 额外生命/不死图腾类饰品在事件之前触发时仍然优先，不会传送到床。其它监听器先取消事件时本功能不介入。
3. **解析落点**：
   - 读取持久标签对应维度，若维度存在则加载目标区块；
   - 目标方块仍是床（NeoForge `isBed`）且有 `BedBlock.FACING` 时调用原版 `BedBlock.findStandUpPosition(maid.getType(), level, headPos, facing, maid.getYRot())`；
   - 床边可站立时返回该坐标，并像原版女仆起床一样朝远离床头的方向计算朝向。
4. **重生/清理**：若女仆还在睡先 `stopSleeping()` 释放床占用；若在乘船/骑乘先下座；清除火焰、冰冻 tick、所有药水效果、摔落距离、速度、受伤硬直与冲刺状态；生命设为当前最大生命（若 TLM 好感度 DEATH 惩罚已先调整最大生命，则使用调整后的当前上限）；姿态复位 STANDING；传送到床边；给予 60 tick 受伤无敌帧；发送少量传送门粒子；通知在线主人（可本地化文本 `maidtweaks.maid_respawned` / `_world_spawn`）；取消这次死亡。
5. **没有记录**：从未在本分支生效后睡过床的女仆 `resolveTarget` 直接返回 null，不取消死亡，行为与 TLM 原版一致。不会把 `SchedulePos.sleepPos`（日程休息锚点）误当成真实睡过的床。
6. **记录失效**：有记录但维度不存在/方块不再是床/周围找不到安全站位时：
   - `maidRespawn.fallbackToWorldSpawn=true`（默认）：回主世界共享出生点附近找 2 格高、非流体、有实心地板的安全落脚点；
   - `false`：不干预，让 TLM 按原版处理死亡。
7. **跨维度**：使用 `Entity#teleportTo(ServerLevel, x, y, z, Set<RelativeMovement>, yaw, pitch)`；同维度移动同一实体；不同维度由原版创建同 UUID/数据的新实体并移除旧实体（TLM `restoreFrom` 路径），日志仍按原 UUID 输出。

## 为什么取消死亡而不是“死亡后生成克隆”

TLM 的女仆是普通 LivingEntity，没有玩家式客户端重生 UI；一旦真正 `super.die` 完成，实体进入死亡/移除流程并可能触发掉落与数据丢失。直接克隆备份会带来复制 UUID/背包/好感度、覆盖较旧备份、重复掉落等风险。官方 `MaidDeathEvent` 明确支持取消，因此在最终死亡前将其救回是保住同一只女仆、同一份养成数据的最保守方式。代价是：某些其它模组挂在死亡事件上的副作用可能仍执行或认为女仆没有真正死亡；本功能不保证与原版死亡结算逐项一致。

## 配置

`config/maidtweaks-common.toml` 新增：

```toml
[maidRespawn]
    # 女仆床上重生功能开关（默认 true）
    enabled = true
    # 床失效时是否像玩家一样退回主世界出生点；false 则原版死亡（默认 true）
    fallbackToWorldSpawn = true
```

全局 `general.enabled=false` 时本功能不生效。记录逻辑只在服务端执行且只是写 4 个小 NBT 标签，不依赖配置开启。

## 已知边界与潜在问题

- **必须是本分支生效后真实睡过的床**：旧存档里女仆过去睡过的床没有历史记录，需要她再睡一次才会写入。首次测试请让她在目标床上睡一觉，日志会打印 `maidtweaks maid <uuid> remembered bed <pos> in <dim>`。
- 只测试过/设计为方块床（含继承 `BedBlock` 的箱床/女仆床）；非 `BedBlock` 的自定义床即使 `isBed` 为真也会因缺少 `FACING` 走失效回退。
- 床被拆/被堵/在不可用维度：默认回主世界出生点，不再回原本的死亡地点或玩家床边；不想这样请设 `fallbackToWorldSpawn=false`。
- 保留背包/装备/经验/养成数据，与玩家“默认掉物品”的规则不同；这是有意的女仆保命设计。
- 清除所有药水效果（与玩家重生相似）；若依赖某些长效饰品 buff，重生后需重新获得。
- 不会清除其它模组单独存储的“死亡状态/任务状态”；若某模组自己监听死亡并禁用 AI/掉落，可能与取消死亡交互。
- TLM 的 `MaidDeathFavorability` 可能在事件总线里照常记录 DEATH 惩罚；本功能只负责把人安全送回床边，不撤销其它监听器已经执行的副作用。
- 60 tick 无敌只防普通伤害；`/kill` 或绕过无敌的伤害/连续致死环境中若同一 tick 多次触发，依赖事件处理顺序，未压力测试。
- 多人：通知只发给在线的 `getOwner()`；主人离线或女仆无主时不发消息只写日志。专用服务器未实机测试。
- 区块加载/跨维度传送可能在主线程造成一次性卡顿；床维度被模组移除、出生点所在区块无法加载时可能失败并记录 warn。

## 验证记录（2026-12-18 20:01–20:09，live 单人存档 12138）

- **构建**：`gradle compileJava --offline`、`jar` BUILD SUCCESSFUL；`maidtweaks-1.0.3-beta.jar` 214,525 字节，SHA256 `9703DF3A9AEA474B4EE8C2A00AA0BE074A60F1A07F5825FC2ADC50C9CC494359`。
- **部署/启动**：正常退出保存后替换 live `mods\maidtweaks-1.0.3-beta.jar` 重启。20:05:51 `status screen=none level=minecraft:overworld pos=238.53,74.00,303.08 integratedServer=true world=12138`；无本项目 mixin 注入失败/类加载异常；`config/maidtweaks-common.toml` 自动生成 `[maidRespawn] enabled=true fallbackToWorldSpawn=true`，`EntityMaidSleepRecordMixin` 正常加载。游戏现在保持运行本分支构建。
- **受控测试**（一次性测试实体/方块全部位于高空临时点，测试后已移除；未对存档原有女仆/建筑/床做任何操作）：
  1. 临时放置两张测试床构成的坐标 `(260,121,320..321)`，用 `/summon touhou_little_maid:maid ... {NoAI:1b,NoGravity:1b,Tags:["mt_respawn_test"]}` 生成无主测试女仆，初始 `(265.5,122.0,318.5)`、Health=20.0。
  2. 受控注入 `NeoForgeData`：`maidtweaks:last_bed_dim=minecraft:overworld`、坐标 `(260,121,321)`（因为无法用命令直接调用真实 `startSleeping`，本项测的是致死→重生路径，不冒充自然入睡记录测试）。`/damage @e[tag=mt_respawn_test,limit=1] 10000 minecraft:generic` 后：测试女仆位置 `(260.500,121.563,321.500)`、Health=20.0、DeathTime=0、yaw≈-90°，日志 `maid respawn uuid=6e617e66-… reason=last-slept-bed`。床占用/实体行为正常，无异常。
  3. 清除两张床方块后再致死：测试女仆被传到主世界出生点附近 `(-79.500,75.000,176.500)`、Health=20.0，日志 `reason=world-spawn-fallback`；验证默认回退生效。
  4. 删除该测试女仆的床记录 NBT 后再施加致命伤害：日志 `maid 6e617e66-… died without a usable respawn bed; normal death`，随后 `@e[tag=mt_respawn_test]` 查询为 0，验证“从未睡过床/记录已失效且关闭回退”不阻止原版死亡。
- **清理复查**：`mt_test` 临时计分板已删；测试点 (260,120..122,320..321) 恢复 air；全图 `@e[tag=mt_respawn_test]` 为 0；日志无本功能相关异常。主人通知/粒子在无主测试体中不触发主人消息，粒子仅客户端观感，未单独截图验收。
- **仍未验证**：自然入睡经 mixin 写 NBT 的实际运行路径、同 UUID 在真实已驯服女仆身上的完整 NBT/背包保持（受控测试同一实体存活，Health/位置/DeathTime已确认，UUID来自日志与同实体；未逐项比对背包）、其他模组死亡事件交互、TLM 额外生命饰品、跨维度传送、专用服务器、实际游戏里被怪物打死的体验。
