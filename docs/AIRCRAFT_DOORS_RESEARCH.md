# 沉浸飞机官方与附属模组：飞机门与上机交互调研（2026-12-17）

来源：本机 `.minecraft\versions\1.21.1-NeoForge_21.1.235\mods` 实际 jar 反编译（CFR）；副本在 `H:\BA-Local\notes\aircraft-door-research`。
本轮仅调研，未改飞机/沉浸飞机/附属模组，也未改 maidtweaks 飞机相关代码。

## 1. 官方 Immersive Aircraft 1.7.0+1.21.1

- jar 内无任何 door/hatch 类、字段或交互分支。
- 上机入口 `VehicleEntity.interact(Player, InteractionHand)`：
  1. 受损且（潜行或 `requireShiftForRepair=false`）且未在机上 → 修理，返回 CONSUME。
  2. 维度不允许 → FAIL。
  3. `player.isSecondaryUseActive()`（潜行/副手交互）→ PASS。
  4. 服务端 `player.startRiding(this)`，成功 CONSUME；客户端若已是乘客 PASS，否则 SUCCESS。
- `InventoryVehicleEntity.interact`：
  - 满血、服务端、潜行、且不在同一载具：0号座位有人→让其下机；否则打开储物GUI；返回CONSUME。
  - `getPassengerSpace()==0` 且服务端 → 打开储物GUI；其余回退 `super.interact` 上机。

- 座位：VehicleData.passengerPositions 列表，每项 PassengerPositionDescriptor(x,y,z,yaw,pitch,roll,posture,cameraOffsetX/Y/Z)；PassengerPosture 为 SEATED/STANDING/CROUCHING，默认 SEATED；getPassengerSpace() 等于座位数。
- canAddPassenger：乘客数小于座位数且飞机不在水中；Player 从 0 号座位找空位，非玩家从 1 号开始；getControllingPassenger() 只返回 0 号座位（飞行员）。
- 结论：官方底座没有机舱门概念，普通右键直接登机。

## 2. 附属模组

### 2.1 Man of Many Planes 0.2.3
- ScarletBiplaneEntity、EconomyPlaneEntity 直接 extends AirplaneEntity；jar 内无 door/hatch 类、字段或语言键命中；继承官方直接登机，无门。

### 2.2 Immersive Machinery 0.2.1
- 非机舱门实现；只有 hatch_open.ogg、hatch_close.ogg 音效，无 door 类/字段；不提供飞机门交互。

### 2.3 IA Steampunked 1.0.0（BuzzardEntity）
- BuzzardEntity 有 DOOR_OPEN 同步布尔值。
- 门交互盒固定在飞机本地坐标：X 0.3~0.9，Y 2.05~2.95（closed cab 时上限 3.65），Z -0.7~0.3；开关只改动画不改盒。
- isLookingAtDoor(player)：射线长度 6.0 格，把眼/终点变换到本地坐标；要求本地眼 X>=0.3；clip 固定门 AABB；门距离需小于等于最近机身形状距离+0.5 格。
- interact：先处理喷漆/染料；若 !hasPassenger(player) && !player.isSecondaryUseActive() && !player.isPassenger() && isLookingAtDoor(player) → 服务端切换 DOOR_OPEN，返回 sidedSuccess；否则 super.interact 上机。
- 注意：门盒不随开关移动，第二右键仍瞄准同一位置会再次切换关闭；需瞄准非门区域再右键上机。
- 服务端 tick：乘客数增加→doorCloseTimer=12；倒计时到0且有人→关门；乘客减少→doorCloseTimer=0 且开门。客户端 doorAnim 以 0.0667/tick 趋近；动画变量 steam_door；音效 DOOR_OPEN/DOOR_CLOSE。

### 2.4 Civilian Aviation 1.0.3
- CivilianAircraftEntity extends AirplaneEntity：左/右主门 DOOR_L_OPEN、DOOR_R_OPEN。
- HelicopterEntity extends CivilianAircraftEntity：主左/右门+侧左/右侧门 SIDEDOOR_L_OPEN、SIDEDOOR_R_OPEN，共4门；hasDoors()默认false，Bell206等覆写true。
- 门几何：每个子类覆写本地坐标的关闭中心/开启中心及半尺寸 hw/hh/hd（示例均为0.2）：
  - Bell206：左门关 (1.03,1.563,1.398)、开 (1.613,1.563,1.607)，右门对称；getOnMountCloseSide()=LEFT，上机自动关左门。
  - Comanche：右门关 (-0.937,1.84,-2.82)、开 (-1.74,1.84,-2.54)；onMountCloseSide=RIGHT。
  - E500Red / Pzl37Los / Skyhawk / SkyhawkPr / Vulcanair 等各有门中心与开启位置；onMountCloseSide 多为 RIGHT。
  - 无门（继承默认false）：Bell47g、Pzlp11、Trimotor 及对应变体。
- 客户端 interact：若 hasDoors() && !player.isSecondaryUseActive()：从眼沿视线取 getDoorReach()（默认3.0格），clip 当前活动门 AABB（直升机含侧门），取最近命中；命中→发送 DoorMessage(entityId,side) 并返回CONSUME；否则 super.interact 上机。
- 服务端 DoorMessage.receiveServer：目标必须 hasDoors()；player.distanceToSqr(aircraft)<64.0（8格内）；LEFT/RIGHT/SIDE_* 直接 toggleDoor；CLOSE_ALL 仅当玩家在机上才 closeAllDoors。
- 门盒从关闭位置切到开启位置，所以第一右键命中门→开门；第二右键若不再命中开启后的门盒则落到 super.interact 上机；若仍命中会再次切换。并非严格状态机。
- 自动门：addPassenger 上机后按 getOnMountCloseSide() 关对应侧门（直升机 addPassenger 直接 closeAllDoors）；服务端 tick enginePower 从<0.05升到>=0.05→closeAllDoors；客户端飞行员启动引擎发送 CLOSE_ALL。进度步进0.1/tick；音效 PZL37用HATCH_OPEN、E500用CAR_OPEN/CLOSE、其他PLANE_OPEN/CLOSE、直升机PLANE_OPEN_B/CLOSE_B。

## 3. 对 第一次右键开门、第二次右键上飞机 的判断
- 官方 Immersive Aircraft 没有门，无法在不加附属模型/门定义的情况下实现开门动画；只可改交互。
- Civilian Aviation 与 IA Steampunked 都已自带右键门切换，但行为不一致：Civilian 开门后门盒移动，第二次若射线落到机身才上机；Buzzard 门盒固定，第二次点同一门会关门，需点机身才能上机。
- 要做成统一的 第一次右键门→开门，第二次右键（哪怕还瞄着门）→上机，需要在 maidtweaks 里加一层门状态/交互重定向：识别目标飞机门命中→先走原模组开门；检测到门已开且同一次点击仍落在门区→拦截并调用上机（官方 startRiding 或原版交互）而不是再次 toggle。
- 这需要区分官方/附属实体、门命中盒和已有开状态；不能直接改沉浸飞机 jar。建议等确认要支持哪些机型/是否只支持带门附属（Civilian Aviation、ia_steampunked Buzzard）后再实现；官方无门机型若要开门需另做模型/资源，不符合 如无必要勿增实体。
- 交互手长：Civilian 门交互射线 3.0 格，Buzzard 6.0 格；主人正常右键上机由服务端 canInteractWithEntity 限制在实体交互距离内。后舱乘客本就无法远程点到；我们的女仆右键射线约 3 格内，同样只覆盖手长范围。
