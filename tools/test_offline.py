#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""tlm_maid_behavior 离线自检（1.10.11 问题15 + 传送后重算；不开游戏）。

1.8.2 的变化（用户 2026-11-06 实机2 反馈：再生结束后没继续扔，给真药后才扔）：
  - 根因：`findFriend` 用 `findThrowable(...) == null` 过滤候选人，只剩垃圾时永远选不到友方；
  - 修法：`findFriend` 同时接受“可扔的垃圾”（非 DRINK、非已有效再生、非治疗垃圾打亡灵）；
  - 统一 resolver `throwPlan`：真药优先，否则可扔垃圾（非 DRINK / 非已有再生 / 非治疗打亡灵）。

1.8.1 的变化（用户 2026-11-06 拍板：垃圾兜底也要遵守“已有再生则跳过”）：
  - `MaidPotion.isRegenerationWasted`：REGEN 且目标已有全部命中效果 → true；
  - `PotionUse.useTrash` 先判它，命中则不打、不消耗、留槽，日志 `trash-skip-regen`；
  - HEALING 垃圾不受影响；1.8.0 的真药跳过逻辑不变。

1.8.0 的变化（用户 2026-11-06 拍板：只做「哪些效果算治疗药水」，不做物品适配）：
  - `[potion].healing_effects`（默认 `minecraft:instant_health` + `minecraft:regeneration`，
    支持 `id` / `#tag`）；含列表内任一效果且无 HARMFUL 的原版药水才算治疗药水；
  - 瞬发命中 → HEALING（低血即用）；只命中持续 → REGENERATION（目标已有全部命中效果则跳过）；
  - 新增 `ai/HealingEffects`（懒解析 / 未知 id 每次配置加载 WARN 一次 / 快照随配置实例重建）；
  - `MaidPotion` 不再写死 `MobEffects.HEAL` / `MobEffects.REGENERATION`；`Found` 带命中效果；
  - `PotionUse` 日志追加 `effects=`；物品 / 形态 / 消耗 / 投掷 / 垃圾兜底全部不变。

1.7.1 的变化（用户 2026-11-06 拍板：容器一律 TLM 给 / 阻断 TLM 给垃圾容器 / 日志节流）：
  - 真实吃 / 真实喝的碗 / 瓶**只由 TLM 产生**（`MaidAfterEatEvent` → `ConvertFoodEatenEvent`、
    `PotionItemUse`）；`ExtraHandState#finish` 不再自己补 `usingConvertsTo`；
  - 垃圾吃用 `withoutContainer`（`usingConvertsTo` 置空 + 删 `CRAFTING_REMAINDER`），
    让 TLM 两个监听器看到空 after-eat 栈 → 0 容器；
  - `empty` 日志节流：一段连续「没得吃」只打首条，成功后带 `(after N empty)`；死亡 / 读档清计数。

1.7.0 的变化（用户 2026-11-06 拍板 Q1~Q9）：
  - 身上没得用时，额外手槽里的带标记垃圾当最后一手：食物吃 / 可饮药水喝 / 可投掷药水扔；
  - 垃圾不消耗、不产碗 / 瓶 / 玻璃瓶、不重新打标记；效果照常（接受无限治疗 / 无限药水）；
  - 投掷路径也留垃圾（`consume_throw = true` 投出后槽里留带标记副本；垃圾投掷不产新垃圾）；
  - 药水搜索加手来源（方案 A：主手 → 副手 → 背包，手只当来源，统一走额外手）；
  - 配置 `[meal] trash_fallback` 默认 true。

1.6.3 的变化（用户 2026-11-06 拍板：真正有新物品进槽才删，主副手有饭时不算使用）：
  - `ExtraHandMeal.tryStart` 改为「先从背包取到 1 个 → 才 settle 旧垃圾 → 填槽」；
  - 主/副手有治疗餐（`skip-hands`）与背包没吃的（`empty`）都不动槽里的垃圾；
  - 取到之后仍由 `ExtraHandState.settleSlot` 统一收口（带标记删 / 未标记回包）。

1.6.2 的变化（用户 2026-11-06：垃圾「下一 tick 就被删」，要改成下一次使用时删）：
  - 根因：`PotionUse.tick` 每 tick 无条件 `settleSlot("stale")`，`finish` 打完标记的下一 tick 就删；
  - 修正：删掉 tick 里的 settle，改到 `use()`（唯一会写额外手槽的地方），排在 `extract()` 之后；
  - 语义不变：用过的删 / 没用过的回包 / 下次填槽 · 死亡 · 读档才删。

1.6.1 的变化（用户 2026-11-06 拍板，参考 TrashSlot 21.1.8 非即时删除）：
  - 用过的物品打 `CUSTOM_DATA` 标记（`tlm_maid_behavior:extra_hand_used`）留在额外手槽里当垃圾；
  - `ExtraHandState.settleSlot`：带标记 → 删；不带标记 → 回背包（1.6.0 现状）；
  - `finish` 判定 `consumed`：消耗了 → 打标记留槽（不再 extract）；`consume_drink = false`
    的回退口径才 extract + 回包；
  - 删除时机：下一次填槽（治疗餐 / 药水）、女仆死亡、退出存档读档；
  - `BorrowReturnState` 的额外手分支（beginExtra / returnExtra / returnExtraItem / EXTRA_HAND）删除。

1.6.0 的变化（用户 2026-11-06 拍板）：
  - 喝药：`ExtraHandState.finish` 复用 TLM `PotionItemUse`（扣 1 + 空瓶）；
  - 投掷（喷溅 / 滞留）：投出即扣 1，无瓶；`throwPotion` 不再放回背包；
  - 配置 `[potion].consume_drink` / `consume_throw`（默认 true）。

1.4.6 的变化（用户 2026-11-05 反馈：1.4.4 的吃饭动画对 YSM 模型不生效）：
  - 装 YSM 时 TLM 把女仆渲染 / 动画交给 YSM，1.4.4 的 geckolib 条件 hook 不经过该路径；
  - YSM 的 `use_<hand>:<anim>` 解析器读真实手 `getItemInHand(OFF_HAND)`，副手盾赢过 eat；
  - 新增 `client/YsmUseResolverMixin`：虚拟使用中在解析器 HEAD 返回 `use_offhand:eat`
    （`@Mixin(targets = YSM 混淆类)` + `require = 0`，纯客户端；YSM 缺失 / 版本不符时静默不生效）。

1.4.5 的变化（用户 2026-11-05 拍板）：
  - 额外手使用期间隐藏真实副手物品（盾 / 武器）：两个 client mixin 各 redirect
    `Mob#getOffhandItem`，返回 EMPTY 让 TLM 跳过整条副手渲染；额外手 pass 不受影响；
  - `ExtraHandRender.hideRealOffhand` + `[meal] extra_hand_hide_offhand`（默认 true）；
  - 纯视觉：副手 stack / getOffhandItem / isBlocking / 拾取 / GUI 不变。

1.4.4 的变化（用户 2026-11-05 拍板）：
  - 方案 A：`InnerClassify` 也看到虚拟副手物品（`InnerClassifyMixin`），副手盾不再抢
    `use_offhand:eat`；`ConditionalUseMixin` 继续管 UseAnim / id / tag；
  - 拆 `ExtraHandRender.virtualUseStack`（动画条件用，不看渲染开关）与 `stack`（渲染用）；
  - 主手 hold 让路：虚拟副手使用中 `AnimationManager#predicateMainhandHold` 返回 STOP
    （`AnimationManagerMixin`）。

1.4.3 的变化（用户 2026-11-05 拍板）：
  - 修「存档女仆读档后消失」：额外手 3 个 EntityDataAccessor 的 defineId 移进
    EntityMaidExtraHandMixin 的 static{}（并入 EntityMaid.<clinit>，早于第一个
    SynchedEntityData.Builder），TAIL 只 builder.define；不再 AIOOBE / defineId 警告；
  - 额外手渲染：使用期间把隐藏槽物品以缩小 + 偏移画在副手 locator 上（不管副手有没有物品），
    纯客户端（GeckoLayerMaidHeld + LayerMaidHeldItem 两个 client mixin）；
  - 新增 [meal] extra_hand_render（默认 true）；副手 stack / getOffhandItem / isBlocking /
    拾取 / GUI 不变。

1.4.2 的变化（用户 2026-11-05 拍板）：
  - `MealBorrowState` 删除，统一为 `BorrowReturnState` + `BorrowedStack`：
    工作餐 / 治疗餐真实手与额外手共用一套借出、归还、原手/hide 还原；
  - 借入数量固定 1：真实手借入后归一为 1，多余立即回背包；玩家自己放手里的堆叠不拆；
  - 家餐不接（TLM 原版）；非食物/药水检测等药水功能接入再启用；
  - TLM `completeUsingItem` / `backCurrentHandItemStack` 不改；`isFood` 移到 `MaidFood`。

1.4.1 的变化（用户 2026-11-05 方案 B）：
  - 额外手吃食物的碎屑改由**客户端**补：`ExtraHandState.clientTick` 调
    `LivingEntity#spawnItemParticles`（服务端仍只播 eating sound，避免双声）；
  - 服务端触发条件对齐 vanilla：`elapsed > duration * 0.21875` 且 `remaining % 4 == 0`，
    顺序 onUseTick → effects → decrement。

1.4.0 的变化（用户 2026-11-05 拍板）：
  - 新增 1 格隐藏额外手（治疗餐专用；药水后续扩展）；不进拾取 / GUI / 墓碑；
  - 治疗餐优先：主/副手有治疗餐就走 TLM 原逻辑；双手都没有才从背包取 1 个（不是一组）到额外手；
  - 虚拟 offhand use：副手动画、额外手/物品不渲染、32t 动画 / 碎片 / 效果正常；吃完扣 1；
  - 残留先回背包再重新取；打断 / 死亡 / 读档回背包，平常为空；
  - 工作餐 / 家餐仍只看主副手；新增 `[meal] extra_hand` / `extra_hand_log`。

1.3.13 的变化（用户 2026-11-04 拍板）：
  - A 治疗餐：所有 TLM `MaidHealSelfTask` 边吃边远离目标 / 威胁；有危险只压跟随，
    **传送在所有治疗餐情况下都可用**；无目标 / 威胁 = TLM 原版；撤退吃阶段传送放开；
  - B 弹速：弓 / 三叉戟 / 通用战斗弩统一 3.5；TLM 原版 crossbow_attack 不变；烟花不改；
  - 新增 `[meal] kite_distance/kite_speed/kite_log`、`[general] fixed_projectile_speed/fixed_speed_log`。

1.3.12 的变化（用户 2026-11-04 拍板：去冗余 + 两个 bug）：
  - 去冗余：删死代码（WeaponMode#priority、OwnerAssistTracker#resolve、CombatRetreatState#threat、
    ShieldState 三个未用方法、MaidModePositionTask 3 参构造器、FollowDiag、AbandonRule）；
    合并 stopAll/finishRunning、FriendlyFire 的 isRanged、hasAmmo 的恒 true 参数、target drop-invalid；
  - L1：PickupRules 插入前查 EntityMaid#canInsertItem（黑名单 / 不可装容器，如潜影盒）；
  - L2：moveTo 成功 / 切目标 / 撤退开始 / 恢复目标时擦 CANT_REACH_WALK_TARGET_SINCE；
  - L3：撤退始终拦 follow / teleport（不受 follow_gate），吃治疗餐时放行；
  - L4：删 AbandonRule 过滤，门控只看 near / recent / walking。

1.3.11 的变化（用户 2026-11-04 拍板：不改行为，先诊断脱战不跟随）：
  - 新增 `[general].follow_diag_log`（默认 false）：每 20 tick 打一条 `follow-diag`，含
    ownerDist / 目标与距离 / canSee / 门控原因（off|near|recent|walking）/ navDone /
    CANT_REACH / WALK_TARGET 类型 / restrictRadius；
  - `CombatRadius.suppressionReason` 抽出门控原因（行为不变，`shouldPrioritizeAttackOverFollow`
    改为 `suppressionReason != null`）；
  - 只加日志，不改任何战斗 / 跟随逻辑（1.3.12 已删除该诊断）。

1.3.10 的变化（用户 2026-11-04 拍板：调整两个默认半径）：
  - `[general].owner_assist_radius` 默认 32 → **64**（范围 8~96）；
  - 新增 `[general].last_attack_radius` 默认 **32**（范围 8~64），用于索敌第 4 步
    「女仆上次打的怪」；以前跟随 `combat_radius`（16）；
  - 其余（自保 16、特殊/最近可见 16、保留当前 16/64）不变。

1.3.9 的变化（用户 2026-11-04 拍板：跟随门控不再看主人距离）：
  - `CombatRadius.shouldPrioritizeAttackOverFollow` 增加「交战」判定：目标离女仆 ≤ combat_radius(16)
    或最近 100 tick 内她打过 / 被打过，或 `WALK_TARGET` 正指向该目标；不再用主人的 32 格判据；
  - `MaidModePositionTask` 的 `moveTo` 失败时写 `CANT_REACH_WALK_TARGET_SINCE`，让
    `MaidGeneralClearStaleTarget` 5 秒后清掉够不到的目标（以前只有 vanilla `MoveToTargetSink` 会写）；
  - 修复：脱战后「怪还活着、在主人 32 格内、但离她很远」导致跟随被长期压制、她站着不动。

1.3.8 的变化（用户 2026-11-04 拍板：远程模式对不锁定自己的特殊目标保持武器窗口）：
  - 远程模式（非 melee）下，特殊目标 ≤8 格且 `mob.getTarget() != maid` → `ShieldState` 的
    武器窗口被**强制保持打开**（`setForcedWindow`），盾不举、弓 / 弩自由开火；
  - 该生物重新锁定女仆 → 取消强制窗口，回到「优先举盾 + 耐心到了开窗口」的旧规则；
  - 近战模式不受影响（正常按 ≤8 举盾）；最短举盾 8 tick 内不因强制窗口落盾；
  - 1.3.7 的「8 格不看锁定」只作为近战 / 锁定她时的规则保留。

1.3.7 的变化（用户 2026-11-04 拍板：把 1.3.6 的「需锁定女仆」条件撤掉）：
  - 特殊目标 ≤ 8 格举盾**不再看它打谁**；不举盾的理由只剩：正在使用远程武器（拉弓 / 蓄弩 /
    蓄三叉戟 / 蓄御币，checkExtraStartConditions 的 using-item 闸门）、弩已上弦、武器窗口开着；
  - 空手 / 近战 / 只是拿着弓没拉 → 特殊目标 ≤8 照常举盾；
  - ≤2 的普通 / 紧急规则、远程目标 5~8、举起后的保持与武器窗口都不变。

1.3.6 的变化（已被 1.3.7 / 1.3.8 取代，仅留历史）：
  - 特殊目标 ≤ 8 格举盾曾要求 `mob.getTarget() == maid`；1.3.7 撤销，1.3.8 改成「远程模式强制
    窗口、近战照常」。

1.3.5 的变化（用户 2026-11-04 拍板：修问题 11）：
  - `MealStopGuardMixin` 与 `MealLockState` 只在服务端生效（`maid.level().isClientSide()` 直接放行）；
  - 客户端女仆 UUID 与服务端相同，客户端 `stopUsingItem` 以前会打中同一张静态锁表、按客户端
    （未同步的）useItem / remaining 判成 `food-gone` / `timeout` 并清掉服务端的锁；
    1.3.4 实机 20 条 released 全部来自 `Render thread`，锁活不过 1 tick；
  - 行为不变（一次动画只吃一次 / 吃饭不打断），只是把锁的生效范围收回到服务端。

1.3.4 的变化（用户 2026-11-04 拍板：观感没问题，只补齐日志）：
  - `meal-gate` 从「每 tick 2 行」改成「每次动画最多 1 行」（`MealLockState.logGateSuppressed`，
    lock 里带 `gateLogged`）——1.3.3 实机 2797 行刷屏；
  - `meal-lock complete` 之前不打日志：`shouldBlockStop` 的 `remaining <= 0` 安全网先清锁，
    改成一个 `release(reason)` 出口，并把安全网标成 `reason=timeout`；
  - 新增 `meal-complete: completeUsingItem`（完成钩子确实跑了）；
  - 新增 `meal-lock released: reason=timeout|not-using|food-gone|hand-changed|dead`。

1.3.3 的变化（用户 2026-11-04 拍板：一次吃饭动画只结算一次；撤退吃几次先不管）：
  - 修两个 meal mixin 的注入点：`@At("TAIL")` 只匹配方法最后一个 RETURN，而 TLM 的
    `MaidHealSelfTask#start` / `MaidWorkMealTask#start` 在 `onMaidEat` 后提前 return，
    改成 `@At("RETURN")`（每个 return 都执行）——1.3.2 的锁 / 借出在实机上从未执行；
  - 门控增加「已经在使用物品就不开新饭」：一次动画只结算一次（否则 `onMaidEat` 会重复回血、
    `startUsingItem` 反复重置 32 tick）；非食物 useItem 同样不启动（问题 5 兜底）；
  - `lock_log=true` 时新增 `meal-gate: already eating, restart suppressed` 日志。

1.3.2 的变化（用户 2026-11-04 拍板：修问题 7 / 5 补充 / 6；吃饭保留时长但不打断）：
  - 修 `EntityMaid#isFood` 恒 false：统一 `MealBorrowState.isFood`（`getFoodProperties != null`）；
  - 新增 `ai/MealLockState`：开始吃饭后锁住 useItem，AI `stopUsingItem` 被取消；
  - `MealStopGuardMixin`（LivingEntity#stopUsingItem）/ `MealCompleteMixin`
    （EntityMaid#completeUsingItem）保证正常吃完 / 死亡 / 物品被拿走能放行；
  - 工作餐 / 治疗餐启动时禁止在非食物 useItem 上开始；`MealBorrowState` 手部差异兜底；
  - 战斗撤退固定远离向量 + 每 tick 重设 WALK_TARGET；撤退期间 pickup gate；
  - 新增 `[meal]`：uninterruptible(true) / lock_log(false)。

1.3.1 的变化（用户 2026-11-04 拍板：通用战斗战斗撤退）：
  - 新增 `general/CombatRetreatBehavior` / `CombatRetreatState`：只在通用战斗、非骑乘；
    敌对生物的目标是女仆且血量 <= 50% 时触发；不收武器；远离攻击者（TLM 逃跑风格，速度 0.7）；
    跑到 10 格后移动吃治疗餐；威胁消失或血量 70% 结束；
  - 新增 `[combat_retreat]` 配置：enabled(true) / health(0.50) / resume_health(0.70) /
    safe_distance(10) / speed(0.7) / eat(true) / cooldown_ticks(40) / log(false)；
  - `GeneralCombatDispatch` 在撤退期间暂停索敌 / 攻击 / 装备；
  - `MaidFollowOwnerTaskMixin` 撤退期间抑制跟随 / 传送；
  - `MaidHealSelfTaskMixin` 在安全距离前压住治疗餐，之后跳过节流并移动吃。

1.3.0 的变化（用户 2026-11-03/04 拍板：全局无限普通箭 + 空箭袋隐藏箭 + 摔落免疫 + 日志）：
  - 新增 `inventory/HiddenAmmoHandler`：隐藏 1 格普通箭，`MAX_STACK_SIZE = 1` + `CUSTOM_DATA` 标记；
  - 新增 `mixin/EntityMaidHiddenAmmoMixin`：`getAvailableInv(true)` 追加隐藏槽，死亡时不暴露；
  - 新增 `mixin/AmmoPreferenceMixin`：按 TLM 槽位顺序依次检测，跳过背包普通箭继续找特殊箭；
  - 新增 `mixin/TaskBowAttackAmmoMixin`：普通箭不扣 / 免费普通箭不可拾取 / 隐藏箭使用日志；
  - `EntityMaidProjectileMixin` 全局化（不再 `IAutoAmmoTask`）；`AutoAmmo` 只保留选弹；
  - 通用战斗弓改走 TLM `TaskBowAttack`；
  - 新增 `[general].hidden_ammo_log` / `[general].immune_fall_damage`。

1.2.2 的变化（用户 2026-11-03 拍板：「跟随模式连锁拾取，捡到连捡，空尝试后 8t 回 Brain，
捡的时候不跟随/传送」）：
  - 新增 `ai/PickupChainState`：每女仆的连锁状态（walkTarget / windowEnd / emptyArmed）；
  - 新增 `ai/MaidChainPickupTask`：CORE priority 1 的 **1-tick** 行为，窗口内每 tick 挑下一个
    可见目标（物品 / 箭 / 经验球 / 能量点），挑不到就记一次「空尝试」；
  - 新增 `ai/PickupChainBrain`：通过 `addExtraMaidBrain` 注册上面的行为；
  - `MaidPickupEntitiesTaskMixin` 增加 `start` TAIL：记录 TLM 任务正在走向的实体；
  - `PickupRules` 只在物品 / 箭**实际**成功分支开连锁（模拟不开）；
  - `EntityMaidXpPickupMixin` 回归：XP / 能量点吸收成功后开连锁；
  - `MaidFollowOwnerTaskMixin` 增加连锁分支：会话期间不跟随、不传送；
  - 新增 `[pickup]`：chain_enabled(true) / chain_window_ticks(8) / debug_log(false)。

1.2.1 的变化（用户 2026-11-03 拍板：「接触吸收不拦，只拦主动去捡；只拦跟随模式」）：
  - 新增 `mixin/MaidPickupEntitiesTaskMixin`：跟随模式（`!isHomeModeEnable()`）下战斗中
    不启动 `MaidPickupEntitiesTask`（主动走向物品），条件沿用 `shouldPrioritizeAttackOverFollow`；
  - 复用 `follow_gate = MIXIN` 开关，一个设置同时管「不跟随 + 不主动去捡」；
  - **接触吸收（`EntityMaid#pushEntities`）不拦**：路过物品仍会被吸进背包；
  - 1.0.1 的拾取只进背包 / 食物归还保留不动。

1.2.0 的变化（已实现，见上）：
  - 删除 1.1.0~1.1.2 的拾取 / 跟随仲裁：`NavigationPriority`（无状态让行）、
    `PickupChainState` / `PickupChainBrain`（捡起后 priority-1 窗口）、
    `MaidPickupEntitiesSensorMixin`（主人中心扫描）、`EntityMaidXpPickupMixin`（XP 开窗口）、
    `PickupDebug`（诊断日志）；`[pickup]` 三键删除。

1.0.1 的变化（保留）：
  - 拾取（物品 / 箭）只进背包，不再占主手 / 副手；
  - 工作餐 / 治疗餐的食物借出后归还，原手物品还原。

用法：python -X utf8 tools\\test_offline.py
前置：想校验 jar 就先构建（没有 jar 时该组自动跳过并记 PASS）。
退出码：0 全绿，1 有 FAIL。
"""
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "src" / "main" / "java" / "org" / "ibeet" / "tlmmaidbehavior"
RES = ROOT / "src" / "main" / "resources"

passed = 0
failed = 0


def check(name, ok, detail=""):
    global passed, failed
    if ok:
        passed += 1
    else:
        failed += 1
    print(f"[{'PASS' if ok else 'FAIL'}] {name}" + (f"  {detail}" if detail else ""))


def read(path):
    return Path(path).read_text(encoding="utf-8")


def main():
    props = {}
    for line in read(ROOT / "gradle.properties").splitlines():
        if "=" in line and not line.strip().startswith("#"):
            k, v = line.split("=", 1)
            props[k.strip()] = v.strip()

    # gradle.properties is read as ISO-8859-1, so the Chinese description is kept
    # as \uXXXX escapes in the property; decode it for the checks below.
    mod_desc = re.sub(
            r"\\u([0-9a-fA-F]{4})",
            lambda m: chr(int(m.group(1), 16)),
            props.get("mod_description", ""))

    toml = read(RES / "META-INF" / "neoforge.mods.toml")
    main_cls = read(SRC / "MaidBehaviorMod.java")
    ext = read(SRC / "MaidBehaviorExtension.java")
    events = read(SRC / "MaidBehaviorEvents.java")
    cfg = read(SRC / "config" / "MaidBehaviorConfig.java")
    lang_en = json.loads(read(RES / "assets" / "tlm_maid_behavior" / "lang" / "en_us.json"))
    lang_zh = json.loads(read(RES / "assets" / "tlm_maid_behavior" / "lang" / "zh_cn.json"))

    radius = read(SRC / "ai" / "CombatRadius.java")
    ammo_cache = read(SRC / "ai" / "AmmoCache.java")
    ammo = read(SRC / "ai" / "AutoAmmo.java")
    hidden_ammo = read(SRC / "inventory" / "HiddenAmmoHandler.java")
    hidden_mixin = read(SRC / "mixin" / "EntityMaidHiddenAmmoMixin.java")
    preference_mixin = read(SRC / "mixin" / "AmmoPreferenceMixin.java")
    bow_ammo_mixin = read(SRC / "mixin" / "TaskBowAttackAmmoMixin.java")
    auto_ammo_task_path = SRC / "task" / "IAutoAmmoTask.java"
    owner_tracker = read(SRC / "ai" / "OwnerAssistTracker.java")
    maid_tracker = read(SRC / "ai" / "MaidTargetTracker.java")
    smart = read(SRC / "task" / "TaskSmartCombat.java")
    general = read(SRC / "task" / "TaskGeneralCombat.java")
    combat_task = read(SRC / "task" / "ICombatTask.java")
    abstract_task = read(SRC / "task" / "AbstractCombatTask.java")
    smart_dispatch = read(SRC / "smart" / "SmartCombatDispatch.java")
    smart_registry = read(SRC / "smart" / "SmartCombatRegistry.java")
    general_registry = read(SRC / "general" / "GeneralCombatRegistry.java")
    combat_registry = read(SRC / "general" / "CombatDispatchRegistry.java")
    combat_support = read(SRC / "general" / "CombatDispatchSupport.java")
    abstract_dispatch = read(SRC / "general" / "AbstractCombatDispatch.java")
    abstract_target = read(SRC / "general" / "AbstractCombatTargetTask.java")
    smart_target = read(SRC / "smart" / "SmartCombatTargetTask.java")
    smart_targeting = read(SRC / "smart" / "SmartCombatTargeting.java")
    smart_planner = read(SRC / "smart" / "SmartWeaponPlanner.java")
    smart_swap = read(SRC / "smart" / "SmartWeaponSwap.java")
    candidates = read(SRC / "smart" / "SmartWeaponCandidates.java")
    backpack_weapons = read(SRC / "general" / "BackpackWeapons.java")
    general_targeting = read(SRC / "general" / "GeneralTargeting.java")
    position_task = read(SRC / "general" / "MaidModePositionTask.java")
    smart_modes = read(SRC / "smart" / "SmartWeaponModes.java")
    smart_trident = read(SRC / "smart" / "SmartTridentMode.java")
    water_trident = read(SRC / "smart" / "WaterGatedTridentTargetTask.java")
    weapon_swap = read(SRC / "general" / "WeaponSwap.java")
    target_giveup = read(SRC / "ai" / "TargetGiveUpMemory.java")
    ranged = read(SRC / "task" / "RangedDispatcher.java")
    mixin_src = read(SRC / "mixin" / "MaidFollowOwnerTaskMixin.java")
    ammo_mixin = read(SRC / "mixin" / "EntityMaidProjectileMixin.java")
    work_meal_mixin = read(SRC / "mixin" / "MaidWorkMealTaskMixin.java")
    heal_meal_mixin = read(SRC / "mixin" / "MaidHealSelfTaskMixin.java")
    arrow_invoker = read(SRC / "mixin" / "EntityMaidArrowInvoker.java")
    pickup_rules = read(SRC / "PickupRules.java")
    pickup_task_mixin = read(SRC / "mixin" / "MaidPickupEntitiesTaskMixin.java")
    chain_state = read(SRC / "ai" / "PickupChainState.java")
    chain_task = read(SRC / "ai" / "MaidChainPickupTask.java")
    chain_brain = read(SRC / "ai" / "PickupChainBrain.java")
    xp_mixin = read(SRC / "mixin" / "EntityMaidXpPickupMixin.java")
    removed_1_1x = [
        SRC / "ai" / "NavigationPriority.java",
        SRC / "ai" / "PickupDebug.java",
        SRC / "mixin" / "MaidPickupEntitiesSensorMixin.java",
    ]
    lease_path = SRC / "ai" / "MovementLease.java"
    meal_lock = read(SRC / "ai" / "MealLockState.java")
    borrow_state = read(SRC / "ai" / "BorrowReturnState.java")
    borrowed_stack = read(SRC / "ai" / "BorrowedStack.java")
    maid_food = read(SRC / "ai" / "MaidFood.java")
    meal_stop_mixin = read(SRC / "mixin" / "MealStopGuardMixin.java")
    meal_complete_mixin = read(SRC / "mixin" / "MealCompleteMixin.java")
    heal_state = read(SRC / "ai" / "HealMealState.java")
    extra_handler = read(SRC / "inventory" / "ExtraHandHandler.java")
    extra_holder = read(SRC / "inventory" / "ExtraHandHolder.java")
    extra_state = read(SRC / "ai" / "ExtraHandState.java")
    extra_meal = read(SRC / "ai" / "ExtraHandMeal.java")
    extra_mixin = read(SRC / "mixin" / "EntityMaidExtraHandMixin.java")
    extra_accessor = read(SRC / "mixin" / "LivingEntityAccessor.java")
    extra_use_mixin = read(SRC / "mixin" / "LivingEntityUpdatingUsingItemMixin.java")
    extra_render = read(SRC / "client" / "ExtraHandRender.java")
    gecko_held_mixin = read(SRC / "mixin" / "client" / "GeckoLayerMaidHeldMixin.java")
    bedrock_held_mixin = read(SRC / "mixin" / "client" / "LayerMaidHeldItemMixin.java")
    conditional_use_mixin = read(SRC / "mixin" / "client" / "ConditionalUseMixin.java")
    inner_classify_mixin = read(SRC / "mixin" / "client" / "InnerClassifyMixin.java")
    animation_manager_mixin = read(SRC / "mixin" / "client" / "AnimationManagerMixin.java")
    ysm_use_mixin = read(SRC / "mixin" / "client" / "YsmUseResolverMixin.java")
    conditional_swing_mixin = read(SRC / "mixin" / "client" / "ConditionalSwingMixin.java")
    maid_potion = read(SRC / "ai" / "MaidPotion.java")
    healing = read(SRC / "ai" / "HealingEffects.java")
    potion_use = read(SRC / "ai" / "PotionUse.java")
    potion_assist_state = read(SRC / "ai" / "PotionAssistState.java")
    potion_assist_brain = read(SRC / "ai" / "PotionAssistBrain.java")
    potion_assist_behavior = read(SRC / "general" / "PotionAssistBehavior.java")
    maid_friendly = read(SRC / "general" / "MaidFriendly.java")
    kite_state = read(SRC / "ai" / "HealMealKiteState.java")
    kite_behavior = read(SRC / "ai" / "HealMealKiteBehavior.java")
    kite_brain = read(SRC / "ai" / "HealMealBrain.java")
    fixed_speed = read(SRC / "general" / "FixedProjectileSpeed.java")
    danmaku_speed = read(SRC / "general" / "DanmakuSpeed.java")
    fixed_speed_mixin = read(SRC / "mixin" / "FixedProjectileSpeedMixin.java")
    danmaku_speed_mixin = read(SRC / "mixin" / "DanmakuSpeedMixin.java")
    projectile_speed_mixin = read(SRC / "mixin" / "ProjectileFixedSpeedMixin.java")
    trident_charge_mixin = read(SRC / "mixin" / "TridentChargeTimeMixin.java")
    teleport_mixin = read(SRC / "mixin" / "EntityMaidTeleportMixin.java")
    mixin_json = read(RES / "tlm_maid_behavior.mixins.json")

    dispatch = read(SRC / "general" / "GeneralCombatDispatch.java")
    retreat = read(SRC / "general" / "CombatRetreatBehavior.java")
    retreat_state = read(SRC / "general" / "CombatRetreatState.java")
    target = read(SRC / "general" / "MaidCombatTargetTask.java")
    targeting = read(SRC / "general" / "GeneralTargeting.java")
    auto = read(SRC / "general" / "GeneralAutoEquip.java")
    rank = read(SRC / "general" / "WeaponRank.java")
    modes = read(SRC / "general" / "WeaponModes.java")
    weapon = read(SRC / "general" / "WeaponMode.java")
    pos = read(SRC / "general" / "MaidModePositionTask.java")
    friendly = read(SRC / "general" / "MaidFriendlyFireTask.java")
    shield = read(SRC / "general" / "MaidGuardShieldTask.java")
    mode_src = {
        name: read(SRC / "general" / "mode" / f"{name}.java")
        for name in ("MeleeMode", "BowMode", "CrossbowMode", "TridentMode", "DanmakuMode")
    }
    shield_state = read(SRC / "general" / "ShieldState.java")
    trident_range = read(SRC / "general" / "TridentMeleeRange.java")
    shield_aware_shoot = read(SRC / "general" / "ShieldAwareShootTask.java")
    shield_aware_crossbow = read(SRC / "general" / "ShieldAwareCrossbowAttack.java")
    gated_trident_target = read(SRC / "general" / "GatedTridentTargetTask.java")
    gated_trident_melee = read(SRC / "general" / "GatedTridentMeleeTask.java")
    stale_general = read(SRC / "general" / "MaidGeneralClearStaleTarget.java")
    known_issues = read(ROOT / "docs" / "已知问题-记录.md")
    current_state = read(ROOT / "docs" / "当前状态.md")

    removed_tasks = [
        "AttackTaskPlus.java", "RangedAttackTaskPlus.java", "CrossbowAttackTaskPlus.java",
        "DanmakuAttackTaskPlus.java", "TridentAttackTaskPlus.java",
    ]
    removed_ai = [
        "CombatBrainLists.java", "TargetFinder.java", "MaidClearStaleTarget.java",
        "MaidKeepDistanceTask.java",
    ]
    removed_dead = [
        "SmartCombatDispatch.java", "DispatchRegistry.java", "AutoEquip.java",
    ]
    removed_util = ["WeaponChecks.java"]

    # 1-6 工程属性
    check("1  mod_id = tlm_maid_behavior", props.get("mod_id") == "tlm_maid_behavior", props.get("mod_id"))
    check("2  mod_version = 1.10.11", props.get("mod_version") == "1.10.11", props.get("mod_version"))
    check("3  mod_name = TLM Maid Behavior", props.get("mod_name") == "TLM Maid Behavior", props.get("mod_name"))
    check("4  group = org.ibeet.tlmmaidbehavior",
          props.get("mod_group_id") == "org.ibeet.tlmmaidbehavior", props.get("mod_group_id"))
    check("5  运行目标 neo_version = 21.1.244", props.get("neo_version") == "21.1.244", props.get("neo_version"))
    check("6  编译基线 neo_version_compile = 21.1.233",
          props.get("neo_version_compile") == "21.1.233", props.get("neo_version_compile"))

    # 7-12 mods.toml
    check("7  toml 声明 neoforge 依赖", 'modId="neoforge"' in toml)
    check("8  toml 声明 minecraft 依赖", 'modId="minecraft"' in toml)
    check("9  toml 声明 touhou_little_maid 依赖", 'modId="touhou_little_maid"' in toml)
    check("10 TLM 依赖为 required 且 >= 1.5.3",
          re.search(r'modId="touhou_little_maid"\s*\n\s*type="required"', toml) is not None
          and '"[1.5.3,)"' in toml)
    check("11 源码 toml 保留 ${mod_id} / ${mod_name} 占位符",
          "${mod_id}" in toml and "${mod_name}" in toml)
    check("12 toml 声明 mixins", "[[mixins]]" in toml and "tlm_maid_behavior.mixins.json" in toml)

    # 13-20 扩展入口与删除结果
    check("13 主类带 @Mod(MOD_ID)", "@Mod(MaidBehaviorMod.MOD_ID)" in main_cls)
    check("14 MOD_ID 常量 = tlm_maid_behavior", 'MOD_ID = "tlm_maid_behavior"' in main_cls)
    check("15 扩展只注册 2 个自有任务（智能 + 通用）",
          ext.count("manager.add(new ") == 2
          and "TaskSmartCombat" in ext and "TaskGeneralCombat" in ext)
    check("16 扩展不再引用 5 个覆盖任务",
          all(name.replace(".java", "") not in ext for name in removed_tasks))
    check("17 5 个覆盖任务源文件已删除",
          all(not (SRC / "task" / name).exists() for name in removed_tasks),
          ",".join(name for name in removed_tasks if (SRC / "task" / name).exists()))
    check("18 覆盖层专用行为类已删除",
          all(not (SRC / "ai" / name).exists() for name in removed_ai),
          ",".join(name for name in removed_ai if (SRC / "ai" / name).exists()))
    check("19 智能战斗旧 dispatch / AutoEquip 已删除",
          all(not (SRC / "ai" / name).exists() for name in removed_dead)
          and all(not (SRC / "util" / name).exists() for name in removed_util))
    check("20 旧覆盖层配置键已删除",
          all(f'"{k}"' not in cfg for k in (
              "enable_takeover", "owner_priority", "keep_current_target",
              "ranged_owner_priority", "bow_keep_distance"))
          and all(f" {f};" not in cfg for f in (
              "ENABLE_TAKEOVER", "OWNER_PRIORITY", "KEEP_CURRENT_TARGET",
              "RANGED_OWNER_PRIORITY", "BOW_KEEP_DISTANCE", "BOW_MIN_RANGE",
              "BOW_MAX_RANGE", "CROSSBOW_MAX_RANGE")))

    # 21-27 智能战斗：真任务
    check("21 智能战斗 uid = tlm_maid_behavior:smart_combat",
          'ResourceLocation.fromNamespaceAndPath(MaidBehaviorMod.MOD_ID, "smart_combat")' in smart)
    check("22 智能战斗不隐藏（GUI 可见）", "isHidden" not in smart)
    check("23 智能战斗实现 IRangedAttackTask / ICombatTask 并返回 dispatch",
          "extends AbstractCombatTask" in smart
          and "SmartCombatRegistry.getOrCreate(maid, ride)" in smart
          and "Pair.of(4, dispatch(maid, ride))" in abstract_task)
    check("24 智能战斗 brain：撤退 p0 + dispatch p4，骑乘也有",
          "Pair.of(0, new CombatRetreatBehavior())" in abstract_task
          and "createRideBrainTasks" in abstract_task
          and "!ride" in abstract_task)
    check("25 智能战斗可配置自动吃（默认开）",
          "SMART_ALLOW_EATING.get()" in smart
          and 'define("allow_eating", true)' in cfg)
    check("26 智能战斗可配置恐慌（默认关）",
          "SMART_ALLOW_PANIC.get()" in smart
          and 'define("allow_panic", false)' in cfg)
    check("27 智能战斗关闭随机走",
          "enableLookAndRandomWalk" in abstract_task and "return false;" in abstract_task)

    check("27a 智能 dispatch 生命周期 + 计划 / 换手",
          "this.resumes++" in abstract_dispatch
          and "sameTask" in abstract_dispatch and "isActive(work)" in abstract_dispatch
          and "this.mode = null" in abstract_dispatch
          and "stopAll(level, maid, gameTime)" in abstract_dispatch
          and "SmartWeaponPlanner.plan" in smart_dispatch
          and "SmartWeaponSwap.ensure" in smart_dispatch
          and "SmartWeaponModes.initial" in smart_dispatch
          and "extends AbstractCombatDispatch" in smart_dispatch)
    check("27b 智能目标六级顺序：自保/打主人/特殊/上次打/主人打/最近",
          all(k in smart_target for k in (
              "selfDefence", "ownerHurtBy", "nearestSpecial", "maidLastHurt",
              "ownerDealt", "nearest"))
          and smart_target.index("LivingEntity picked = selfDefence(maid)")
          < smart_target.index("picked = ownerHurtBy(maid, level, true)")
          < smart_target.index("picked = nearestSpecial(maid)")
          < smart_target.index("picked = maidLastHurt(maid, level, true)")
          < smart_target.index("picked = ownerDealt(maid, level, true)")
          < smart_target.index("return nearest(maid)"))
    check("27c 智能自保：Mob.getTarget == maid + 100 tick TTL；第 4 级跳过黑名单",
          "mob.getTarget() == maid" in smart_targeting
          and "SELF_DEFENCE_TTL = 100" in smart_targeting
          and "TargetGiveUpMemory" in smart_targeting
          and "isGivenUp" in abstract_target
          and "MaidTargetTracker.resolve" in abstract_target
          and "getLastHurtMob" in abstract_target)
    check("27d 智能武器计划：近战 4 / 远程 8 / 水中三叉戟 / 弓弩",
          "SMART_MELEE_SWITCH_RANGE" in smart_planner
          and "SMART_RANGED_SWITCH_RANGE" in smart_planner
          and "isInWaterOrBubble" in smart_planner
          and "TridentItem" in candidates
          and "BowItem" in smart_planner
          and "CrossbowItem" in smart_planner
          and "SMART_PREFER_CROSSBOW" in smart_planner
          and "distance > rangedAt" in smart_planner
          and "current == WeaponCategory.TRIDENT" in smart_planner
          and "return SmartWeaponPlan.NO_SIGHT" in smart_planner
          and "WeaponSwap.matchesMainHand" in smart_planner
          and 'defineInRange("melee_switch_range", 4.0' in cfg
          and 'defineInRange("ranged_switch_range", 8.0' in cfg)
    check("27e 智能换手闸门：使用中 / 举盾 / 已装填弩",
          "isUsingItem()" in smart_swap
          and "isBlocking()" in smart_swap
          and "CrossbowItem.isCharged" in smart_swap
          and "SMART_CHARGED_CROSSBOW_WAIT_TICKS" in smart_swap
          and "WeaponSwap.swapIntoMainHand" in smart_swap
          and "AmmoCache.invalidate" in smart_swap)
    check("27f 智能武器模式：五类 + 三叉戟水中闸门",
          all(k in smart_modes for k in ("MELEE", "RANGED", "TRIDENT", "DANMAKU", "NONE"))
          and "mode/smart_trident" in smart_trident
          and "public boolean melee" in smart_trident
          and "positionTask" in smart_trident
          and "WaterGatedTridentTargetTask" in smart_trident
          and "protected void start" in water_trident
          and "protected void tick" in water_trident
          and "maid.stopUsingItem()" in water_trident
          and "isInWaterOrBubble" in water_trident
          and "SMART_RANGED_SWITCH_RANGE" in water_trident)
    check("27f2 无视线：保持武器 + rangedNoSight 追近",
          "return SmartWeaponPlan.NO_SIGHT" in smart_planner
          and "NO_SIGHT" in read(SRC / "smart" / "SmartWeaponPlan.java")
          and "rangedNoSight" in position_task
          and "chaseWithoutSight" in position_task
          and "SmartPositionTasks.forMode" in smart_dispatch)
    check("27g 共享战斗任务标记：通用 / 智能 + 药水 / 撤退门控",
          "ICombatTask" in combat_task
          and "implements IRangedAttackTask, ICombatTask" in abstract_task
          and "extends AbstractCombatTask" in general
          and "instanceof ICombatTask" in read(SRC / "ai" / "PotionUse.java")
          and "instanceof ICombatTask" in read(SRC / "general" / "CombatRetreatState.java")
          and "instanceof ICombatTask" in read(SRC / "general" / "CombatRetreatBehavior.java"))
    check("27h 受击同时通知通用 / 智能注册表",
          "GeneralCombatRegistry.onMaidHurt(maid)" in events
          and "SmartCombatRegistry.onMaidHurt(maid)" in events)
    check("27i [smart_combat] 12 键齐全",
          all(k in cfg for k in (
              "SMART_TARGET_RECHECK_TICKS", "SMART_MELEE_SWITCH_RANGE", "SMART_RANGED_SWITCH_RANGE",
              "SMART_WEAPON_RECHECK_TICKS", "SMART_TRIDENT_WATER_ONLY", "SMART_PREFER_CROSSBOW",
              "SMART_CHARGED_CROSSBOW_WAIT_TICKS", "SMART_LOWER_SHIELD_FOR_RANGED",
              "SMART_CANCEL_RANGED_DRAW_RANGE",
              "SMART_ALLOW_EATING", "SMART_ALLOW_PANIC", "SMART_DEBUG_LOG"))
          and 'defineInRange("melee_switch_range", 4.0' in cfg
          and 'defineInRange("ranged_switch_range", 8.0' in cfg
          and 'defineInRange("cancel_ranged_draw_range", 2.0' in cfg
          and 'define("trident_water_only", true)' in cfg
          and 'define("prefer_crossbow", true)' in cfg
          and 'define("lower_shield_for_ranged", true)' in cfg
          and 'define("smart_combat", false)' in cfg)
    check("27j 智能语言描述不再写空任务",
          "空" not in lang_zh["task.tlm_maid_behavior.smart_combat.desc"]
          and "Empty" not in lang_en["task.tlm_maid_behavior.smart_combat.desc"])
    check("27k 不可达黑名单：cleaner 记录 + 记忆类",
          "TargetGiveUpMemory.giveUp" in read(SRC / "general" / "MaidGeneralClearStaleTarget.java")
          and "DEFAULT_TICKS = 200" in target_giveup
          and "isGivenUp" in target_giveup)
    check("27l WeaponSwap 抽取：GeneralAutoEquip 改调且不再有私有交换",
          "swapIntoMainHand" in weapon_swap
          and "matchesMainHand" in weapon_swap
          and "WeaponSwap.swapIntoMainHand" in read(SRC / "general" / "GeneralAutoEquip.java")
          and "private static void swapIntoMainHand" not in read(SRC / "general" / "GeneralAutoEquip.java"))
    check("27m 智能注册表 WeakReference 复用（1.10.1 抽到泛型 registry）",
          "WeakReference<T>" in combat_registry
          and "getOrCreate" in smart_registry
          and "onRangedAttack" in smart_registry
          and "onMaidHurt" in smart_registry)

    check("27n 1.9.3 目标 2 格内取消远程蓄力（只在已要近战且能换手时）",
          'defineInRange("cancel_ranged_draw_range", 2.0' in cfg
          and "SMART_CANCEL_RANGED_DRAW_RANGE" in smart_dispatch
          and "this.cancelDrawRange > 0.0" in smart_dispatch
          and "maid.distanceTo(target) <= this.cancelDrawRange" in smart_dispatch
          and "this.plan.category() == WeaponCategory.MELEE" in smart_dispatch
          and "maid.stopUsingItem()" in smart_dispatch
          and "maid.setSwingingArms(false)" in smart_dispatch
          and "public static boolean isRangedCharge(EntityMaid maid)" in
          read(SRC / "general" / "GeneralAutoEquip.java")
          and "GeneralAutoEquip.isRangedCharge(maid)" in shield)
    check("27o 1.9.3 多女仆性能：错峰 / 单遍候选 / 分类缓存 / 配置入字段 / 缓存表清理",
          "weaponPhase" in smart_dispatch
          and "Math.floorMod(maid.getId()" in smart_dispatch
          and "Math.floorMod(maid.getId()" in smart_target
          and "SHOOTING_BEHAVIOUR" in combat_support
          and "SmartWeaponCandidates.forMaid" in smart_planner
          and "for (int i = 0; i < inv.getSlots(); i++)" in backpack_weapons
          and "private void scan()" in candidates
          and "this.weaponRecheckTicks = Math.max(1" in smart_dispatch
          and "this.shieldReturnTicks = " in smart_dispatch
          and "AmmoCache.clear(maid)" in events
          and "public static void clear(EntityMaid maid)" in ammo_cache)
    check("27p 1.9.3 配置实体名单解析缓存（不再每 tick 解析字符串）",
          "private static final class Prepared" in general_targeting
          and "if (entries == this.raw && currentRevision == this.revision)" in general_targeting
          and "Set.copyOf(parsedIds)" in general_targeting
          and "matchesConfigured" not in general_targeting)

    # 28-40 通用战斗入口
    check("28 通用战斗 uid = tlm_maid_behavior:general_combat",
          'ResourceLocation.fromNamespaceAndPath(MaidBehaviorMod.MOD_ID, "general_combat")' in general)
    check("29 通用战斗不隐藏（GUI 可见）", "isHidden" not in general)
    check("30 通用战斗 dispatch 可复用 + enter/resume/suspend/exit",
          "GeneralCombatRegistry.getOrCreate(maid, ride)" in general
          and "boolean live" in abstract_dispatch
          and "this.resumes++" in abstract_dispatch
          and "sameTask" in abstract_dispatch and "isActive(work)" in abstract_dispatch
          and "extends AbstractCombatDispatch" in dispatch)
    check("31 通用战斗可配置自动吃（默认开）",
          "GENERAL_ALLOW_EATING.get()" in general
          and 'define("allow_eating", true)' in cfg)
    check("32 通用战斗可配置恐慌（默认关）",
          "GENERAL_ALLOW_PANIC.get()" in general
          and 'define("allow_panic", false)' in cfg)
    check("33 通用战斗关闭随机走",
          "enableLookAndRandomWalk" in abstract_task and "return false;" in abstract_task)
    check("34 通用战斗实现 IRangedAttackTask",
          "extends AbstractCombatTask" in general
          and "implements IRangedAttackTask" in abstract_task)
    check("35 1.3.0 删除 IAutoAmmoTask（不再按任务门控）",
          not auto_ammo_task_path.exists() and "IAutoAmmoTask" not in general)
    check("36 通用战斗远程派发仍走 RangedDispatcher",
          "RangedDispatcher.performRangedAttack" in general)
    check("37 WeaponMode 接口自包含（matches / position / attack）",
          all(k in weapon for k in ("boolean matches", "positionTask", "attackTasks")))
    check("38 WeaponModes 注册 5 个模式",
          all(k in modes for k in ("TridentMode", "CrossbowMode", "BowMode", "DanmakuMode", "MeleeMode")))
    check("39 5 个 mode 类都存在且各自 id",
          all("ResourceLocation.fromNamespaceAndPath" in s for s in mode_src.values()))
    check("40 目标管理器七级：自保/主人打/打主人/上次打/特殊/当前/最近",
          all(k in target for k in ("selfDefence", "ownerDealt", "ownerHurtBy", "maidLastHurt",
                                    "nearestSpecial", "isValidCurrent", "nearest")))

    # 41-50 通用战斗内部
    check("41 OwnerAssistTracker 按方向拆分",
          all(k in owner_tracker for k in ("recordDealt", "recordHurtBy", "resolveDealt",
                                           "resolveHurtBy")))
    check("42 目标管理器直接写 ATTACK_TARGET",
          "setMemory(MemoryModuleType.ATTACK_TARGET" in abstract_target)
    check("43 目标管理器不用 StartAttacking",
          "StartAttacking.create" not in target and "StartAttacking.create" not in dispatch)
    check("44 目标管理器按配置重算", "GENERAL_TARGET_RECHECK_TICKS.get()" in target)
    check("45 站位按真实近战距离 -0.2 停、带 cap / backoff / 路径节流",
          all(k in pos for k in ("stopCap", "stopDistance", "meleeAttackRange",
                                 "TridentMeleeRange.attackRange", "isWithinMeleeAttackRange",
                                 "backoffRange", "moveCooldown")))
    check("46 友军弹道行为会 stopUsingItem",
          "GENERAL_FRIENDLY_FIRE_CHECK" in friendly and "stopUsingItem" in friendly)
    check("47 盾行为：类别判定 + 2/8/5~8 + 武器窗口 + 1.3.8 强制窗口（远程且未锁定）",
          all(k in shield for k in ("isSpecialTarget", "isRangedTarget", "NORMAL_RANGE = 2.0",
                                    "SPECIAL_RANGE = 8.0", "RANGED_MIN = 5.0", "RANGED_MAX = 8.0",
                                    "windowOpen", "shouldYieldToWeapon", "canStillUse", "ShieldState",
                                    "shouldForceWeaponWindow", "isTargetingMaid", "setForcedWindow"))
          and "forcedWindow" in shield_state
          and "setForcedWindow" in shield_state)
    check("47b 1.3.9 跟随门控只看交战（女仆距离 / 刚交火 / 正在追）+ moveTo 失败写 CANT_REACH",
          "distanceTo(target) <= MaidBehaviorConfig.COMBAT_RADIUS" in radius
          and "getLastHurtMobTimestamp" in radius
          and "getLastHurtByMobTimestamp" in radius
          and "RECENT_COMBAT_TICKS = 100" in radius
          and "EntityTracker" in radius
          and "suppressionReason" in radius
          and "CANT_REACH_WALK_TARGET_SINCE" in pos
          and "moveToTarget(maid, target, gameTime)" in pos)
    check("47c 1.3.12 移除 1.3.11 诊断（FollowDiag / follow_diag_log）",
          not (SRC / "ai" / "FollowDiag.java").exists()
          and "FOLLOW_DIAG_LOG" not in cfg
          and "follow_diag_log" not in cfg
          and "FollowDiag" not in events)
    check("47d 1.3.12 L1：PickupRules 插入前查 canInsertItem",
          "EntityMaid.canInsertItem(stack)" in pickup_rules
          and "!EntityMaid.canInsertItem(stack)" in pickup_rules)
    check("47e 1.3.12 L2：成功寻路 / 切目标 / 撤退开始时擦 CANT_REACH",
          "eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE)" in pos
          and "eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE)" in abstract_target
          and "eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE)" in retreat)
    check("47f 1.3.13：撤退未进食压 follow/teleport；进食后 HEAD 放行、RETURN 只压 follow",
          "CombatRetreatState.isActive(maid)" in mixin_src
          and "isEatingMeal" not in mixin_src
          and mixin_src.find("HealMealState.isActive(maid)")
              < mixin_src.find("CombatRetreatState.isActive(maid)")
          and mixin_src.find("CombatRetreatState.isActive(maid)") < mixin_src.find("FOLLOW_GATE.get()")
          and "HealMealKiteState.isKiting(maid)" in mixin_src)
    check("47g 1.3.12 L4：AbandonRule 删除，门控不再用放弃规则",
          not (SRC / "ai" / "AbandonRule.java").exists()
          and "shouldAbandon" not in radius
          and "isInCombat" not in radius
          and "assistRadius" not in radius)
    check("48 补装只做 fill（isProperWeapon 直接 return）",
          "isProperWeapon(main)" in auto and "return;" in auto)
    check("49 补装没有距离换武器 / 升级 / 真武器比较",
          "switch_by_range" not in auto and "auto_upgrade" not in auto and "melee_switch_distance" not in auto)
    check("50 工具比较开关", "GENERAL_TOOL_COMPARE" in auto and "WeaponRank.isTool" in auto)

    # 51-60 盾 / 目标 / 配置
    check("51 比较键：伤害 -> 攻速 -> 类型",
          "attackDamage(candidate)" in auto and "attackSpeed(maid, candidate)" in auto
          and "WeaponRank.rank(candidate)" in auto)
    check("52 攻速按 ATTACK_SPEED + 三种 Operation 计算",
          "Attributes.ATTACK_SPEED" in auto and "ADD_VALUE" in auto
          and "ADD_MULTIPLIED_BASE" in auto and "ADD_MULTIPLIED_TOTAL" in auto)
    check("53 候选弓/弩自己查弹药（hasAmmo(maid, stack)，1.3.12 去掉恒 true 参数）",
          "hasAmmo(maid, stack)" in auto and "boolean allowNoAmmo" not in auto)
    check("54 类型 rank：剑 > 三叉戟 > 斧 > 其它 > 工具",
          "SWORD = 0" in rank and "TRIDENT = 1" in rank and "AXE = 2" in rank
          and "OTHER = 3" in rank and "TOOL = 4" in rank)
    check("55 剩余配置键齐全",
          all(f'"{k}"' in cfg for k in (
              "combat_radius", "stale_ticks", "rescan_ticks", "follow_gate", "target",
              "auto_equip_weapon", "auto_equip_shield", "owner_assist_radius", "last_attack_radius",
              "ammo_mode", "target_recheck_ticks", "special_targets", "ranged_targets",
              "friendly_fire_check", "melee_stop_cap", "melee_backoff_range",
              "ranged_min_range", "ranged_max_range",
              "tool_compare", "allow_eating",
              "allow_panic", "shield_weapon_wait_ticks", "shield_weapon_wait_per_hit",
              "shield_weapon_window_ticks", "shield_min_hold_ticks", "shield_target_return_ticks")))
    check("56 默认战斗半径 16 / 主人助战 64 / 上次打的 32（1.3.10）",
          'defineInRange("combat_radius", 16, 8, 48)' in cfg
          and 'defineInRange("owner_assist_radius", 64, 8, 96)' in cfg
          and 'defineInRange("last_attack_radius", 32, 8, 64)' in cfg
          and "MAID_LAST_ATTACK_RADIUS" in targeting
          and "COMBAT_RADIUS" not in targeting.split("isValidMaidLastHurt")[1].split("}")[0])
    check("57 目标重算 10 tick", 'defineInRange("target_recheck_ticks", 10, 2, 40)' in cfg)
    check("58 特殊/远程列表默认值 + ID/#tag 校验",
          all(k in cfg for k in ('"minecraft:creeper"', '"minecraft:ravager"',
                                 '"minecraft:skeleton"', '"minecraft:pillager"', "isEntityEntry")))
    check("59 近战 cap 8.0 / backoff 1.0（停距 = min(attackRange - 0.2, cap)）",
          'defineInRange("melee_stop_cap", 8.0, 2.0, 16.0)' in cfg
          and 'defineInRange("melee_backoff_range", 1.0, 0.5, 3.0)' in cfg)
    check("60 远程站位并成两键：ranged_min_range=8.0 / ranged_max_range=12.0",
          'defineInRange("ranged_min_range", 8.0, 2.0, 32.0)' in cfg
          and 'defineInRange("ranged_max_range", 12.0, 3.0, 32.0)' in cfg
          and "GENERAL_RANGED_MIN_RANGE" in cfg
          and "GENERAL_RANGED_MAX_RANGE" in cfg)

    # 61-70 mixin / 事件 / 弹药 / 全局
    check("61 follow-gate mixin 仍在", "@Mixin(MaidFollowOwnerTask.class)" in mixin_src)
    check("62 mixin HEAD + cancellable + require=0",
          "@At(\"HEAD\")" in mixin_src and "cancellable = true" in mixin_src and "require = 0" in mixin_src)
    check("63 弩 getProjectile mixin 全局化（不再 IAutoAmmoTask）",
          "getProjectile(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;" in ammo_mixin
          and "IAutoAmmoTask" not in ammo_mixin
          and "AMMO_MODE" in ammo_mixin
          and "AmmoMode.VANILLA" in ammo_mixin
          and "AutoAmmo.pickAmmo(maid)" in ammo_mixin
          and "hidden ammo used" in ammo_mixin)
    check("64 事件钩子保留装备/吃/容器/tick",
          all(k in events for k in ("MaidEquipEvent", "MaidAfterEatEvent",
                                    "PlayerContainerEvent.Open", "PlayerContainerEvent.Close",
                                    "MaidTickEvent"))
          and "DispatchRegistry" not in events)
    check("65 AutoAmmo 只选弹：普通箭/隐藏箭副本 + 特殊箭原栈 + 跳过背包普通箭",
          all(k in ammo for k in ("stack.copy()", "return stack;", "isHiddenArrow",
                                  "findPreferredSlot", "i >= handSlots && isPlainArrow"))
          and "new ItemStack(Items.ARROW)" not in ammo
          and "shootBow" not in ammo)
    check("66 RangedDispatcher 按弓/弩/三叉戟/弹幕分流（弓走 TLM TaskBowAttack）",
          all(k in ranged for k in ("BowItem", "CrossbowItem", "TridentItem", "DANMAKU",
                                    "BOW.performRangedAttack"))
          and "AutoAmmo" not in ranged)
    check("67 通用战斗旧版弹药逻辑已移除（AutoAmmo.shootBow / IAutoAmmoTask）",
          "AutoAmmo.shootBow" not in ranged and "IAutoAmmoTask" not in general
          and not auto_ammo_task_path.exists())
    check("68 AmmoCache 仍被通用模式使用",
          "AmmoCache" in read(SRC / "general" / "mode" / "BowMode.java")
          and "AmmoCache" in read(SRC / "general" / "mode" / "CrossbowMode.java"))
    check("69 全局追踪器仍在（主人两方向 + 女仆上次目标）",
          all(k in events for k in ("OwnerAssistTracker.recordDealt", "OwnerAssistTracker.recordHurtBy",
                                    "MaidTargetTracker.record")))
    check("70 受击事件仍接盾耐心",
          "LivingIncomingDamageEvent" in events and "GeneralCombatRegistry.onMaidHurt(maid)" in events)

    # 70a-70l 1.0.1 拾取 / 租约 / 食物
    check("70a 拾取只插背包（物品 + 箭）",
          "maid.getAvailableBackpackInv()" in pickup_rules
          and "insertBackpack" in pickup_rules
          and "EntityMaidArrowInvoker" in pickup_rules)
    check("70b 物品保留 TLM 部分堆叠 / 箭保留整组全有或全无",
          "int moved = stack.getCount() - remainder.getCount();" in pickup_rules
          and "if (moved <= 0)" in pickup_rules
          and "Preserve TLM's arrow rule" in pickup_rules
          and "if (!remainder.isEmpty())" in pickup_rules)
    check("70c 背包满时模拟返回 false，sensor 不寻路",
          "if (event.isSimulate())" in pickup_rules
          and "finish(event, true);" in pickup_rules
          and "finish(event, false);" in pickup_rules)
    check("70d 箭复用 TLM 的 getArrowFromEntity",
          '@Invoker(value = "getArrowFromEntity"' in arrow_invoker
          and "((EntityMaidArrowInvoker) maid).tlm$getArrowFromEntity(arrow)" in pickup_rules)
    check("70e 1.1.x 租约类已删（MovementLease / NavigationPriority 不在事件 / 拾取规则）",
          not lease_path.exists()
          and "MovementLease" not in events
          and "MovementLease" not in pickup_rules
          and "NavigationPriority" not in events
          and "NavigationPriority" not in pickup_rules)
    check("70f follow mixin 不含 1.1.x 让行 / 诊断（1.2.2 只加连锁压制）",
          "CombatRadius.shouldPrioritizeAttackOverFollow" in mixin_src
          and "PickupChainState.isActive" in mixin_src
          and "NavigationPriority.pickupOwnsNavigation" not in mixin_src
          and "PickupDebug." not in mixin_src
          and "pickup-debug " not in mixin_src
          and "MovementLease" not in mixin_src
          and "onFollowStarted" not in mixin_src)
    check("70g 1.1.0~1.1.2 让行 / 主人中心扫描 / 诊断类已删除（1.2.2 的连锁类是新的）",
          all(not p.exists() for p in removed_1_1x),
          ",".join(p.name for p in removed_1_1x if p.exists()))
    check("70h 工作餐 / 治疗餐都有 HEAD 快照 + RETURN 注入（1.3.3 修 TAIL 只命中最后 return）",
          "@Mixin(MaidWorkMealTask.class)" in work_meal_mixin
          and work_meal_mixin.count("@At(\"HEAD\")") >= 2
          and work_meal_mixin.count("@At(\"RETURN\")") == 1
          and "@At(\"TAIL\")" not in work_meal_mixin
          and "MaidHealSelfTask.class" in heal_meal_mixin
          and heal_meal_mixin.count("@At(\"HEAD\")") >= 2
          and heal_meal_mixin.count("@At(\"RETURN\")") == 1
          and "@At(\"TAIL\")" not in heal_meal_mixin)
    check("70i 1.4.2 食物归还：任意背包槽 + 原手 / hide 还原",
          "getAvailableBackpackInv()" in borrow_state
          and "restorePreviousHand" in borrow_state
          and "getHideInv().setStackInSlot(0, ItemStack.EMPTY)" in borrow_state
          and "insertOrDrop" in borrow_state)
    check("70j 1.4.2 吃完 / tick / 死亡都接统一借出状态",
          "BorrowReturnState.onConsumed" in events
          and "BorrowReturnState.tick(maid)" in events
          and 'BorrowReturnState.forceReturn(maid, "death")' in events
          and "MealBorrowState" not in events)
    check("70k 1.1.0 配置键：lease 键已删、meal 保留",
          "meal_return_enabled" in cfg
          and "movement_lease_ticks" not in cfg
          and "movement_lease_cooldown" not in cfg)
    check("70l mixins.json 含 21 个 mixin（1.4.0 额外手 + 1.3.14 三叉戟蓄力 + 1.3.13 弹速 + 1.3.2 吃饭 lock + 1.3.0 隐藏槽 / 选弹 / 弓弹药 + 1.10.11 传送）",
          all(k in mixin_json for k in (
              "MaidFollowOwnerTaskMixin", "MaidPickupEntitiesTaskMixin", "MaidWorkMealTaskMixin",
              "MaidHealSelfTaskMixin", "MealStopGuardMixin", "MealCompleteMixin",
              "EntityMaidArrowInvoker", "EntityMaidPickupMixin",
              "EntityMaidProjectileMixin", "EntityMaidHiddenAmmoMixin",
              "EntityMaidExtraHandMixin", "EntityMaidTeleportMixin", "LivingEntityAccessor",
              "LivingEntityUpdatingUsingItemMixin",
              "AmmoPreferenceMixin", "TaskBowAttackAmmoMixin", "EntityMaidXpPickupMixin",
              "FixedProjectileSpeedMixin", "ProjectileFixedSpeedMixin", "DanmakuSpeedMixin",
              "TridentChargeTimeMixin"))
          and "MaidPickupEntitiesSensorMixin" not in mixin_json)

    # 70m-70q 1.2.2 连锁拾取接线（1.2.0 的「回原版」已被本版取代）
    check("70m 扩展注册链式拾取 brain（priority 1）",
          "addExtraMaidBrain" in ext and "new PickupChainBrain()" in ext
          and "PRIORITY = 1" in chain_brain)
    item_call = pickup_rules.find("PickupChainState.onPickedUp(maid, item)")
    item_simulate = pickup_rules.find("if (event.isSimulate())")
    check("70n PickupRules 只在物品 / 箭的实际成功分支开连锁（模拟分支不开）",
          item_call >= 0 and item_simulate >= 0 and item_simulate < item_call
          and "PickupChainState.onPickedUp(maid, arrow)" in pickup_rules
          and "MaidPickupEvent.ItemResultPost" in pickup_rules)
    check("70o 事件维护 PickupChainState（每 tick 清理 + 死亡清除）",
          "PickupChainState.tick(maid)" in events
          and "PickupChainState.clear(maid)" in events)
    check("70p [pickup] 三键：chain_enabled / chain_window_ticks=8 / pickup=false；旧键已删",
          'define("chain_enabled", true)' in cfg
          and 'defineInRange("chain_window_ticks", 8, 0, 60)' in cfg
          and 'define("pickup", false)' in cfg
          and "PICKUP_CHAIN_ENABLED" in cfg
          and "PICKUP_CHAIN_WINDOW_TICKS" in cfg
          and "PICKUP_DEBUG_LOG" in cfg
          and 'define("owner_scan", true)' not in cfg
          and 'defineInRange("chain_ticks", 60, 0, 200)' not in cfg
          and "PICKUP_OWNER_SCAN" not in cfg)
    check("70q mod_description 使用 1.10.8 文案",
          "车万女仆：战斗狂潮" in mod_desc
          and "Maid Behavior Enhanced" in mod_desc)

    # 70r-70t 1.2.1 战斗拾取门控（只拦主动去捡、只拦跟随模式）
    check("70r 战斗拾取门控 mixin：只拦 MaidPickupEntitiesTask 启动",
          "@Mixin(MaidPickupEntitiesTask.class)" in pickup_task_mixin
          and "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;"
              "Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;)Z"
              in pickup_task_mixin
          and '@At("HEAD")' in pickup_task_mixin
          and "cancellable = true" in pickup_task_mixin
          and "require = 0" in pickup_task_mixin
          and "CombatRadius.shouldSuppressPickup" in pickup_task_mixin
          and "FOLLOW_GATE" in pickup_task_mixin)
    check("70s 条件：跟随模式（!isHomeModeEnable）+ 沿用战斗判定",
          "shouldSuppressPickup" in radius
          and "isHomeModeEnable()" in radius
          and "shouldPrioritizeAttackOverFollow(maid)" in radius)
    check("70t 接触吸收不拦（PickupRules 无 Experience/PowerPoint 监听、无 pushEntities 注入）",
          "ExperienceResult" not in pickup_rules
          and "PowerPointResult" not in pickup_rules
          and "pushEntities(" not in pickup_rules
          and all("pushEntities(" not in read(SRC / "mixin" / f"{name}.java")
                  for name in ("MaidPickupEntitiesTaskMixin", "EntityMaidPickupMixin")))

    # 70u-70za 1.2.2 跟随模式连锁拾取
    check("70u 连锁任务是 1-tick 行为（start 末尾自停，保证 T+1 重启）",
          "extends Behavior<EntityMaid>" in chain_task
          and "MemoryStatus.VALUE_ABSENT), 1)" in chain_task
          and "VISIBLE_PICKUP_ENTITIES.get(), MemoryStatus.VALUE_PRESENT" in chain_task
          and "this.doStop(level, maid, gameTime)" in chain_task)
    check("70v 连锁选物：存活 / 不在水里 / 限制区 / BFS 可达 + 0.6 速度",
          all(k in chain_task for k in ("isAlive()", "isInWater()", "isWithinRestriction",
                                        "canPathReach", "setWalkAndLookTargetMemories",
                                        "MaidPathFindingBFS", "SPEED = 0.6F")))
    check("70w 连锁条件：跟随模式 + 拾取开 + 窗口开 + 战斗中不连锁",
          all(k in chain_task for k in ("isWindowOpen", "shouldSuppressPickup",
                                        "!maid.isHomeModeEnable()", "maid.isPickup()")))
    check("70x 状态机：身份匹配 / 擦 WALK_TARGET / 空尝试只延一次 / 开关含 follow_gate",
          all(k in chain_state for k in ("sameEntity", "eraseStaleWalkTarget",
                                         "emptyArmed", "isWindowOpen", "isActive",
                                         "PICKUP_CHAIN_ENABLED", "FOLLOW_GATE")))
    check("70y follow mixin 增加连锁压制分支（不跟随 / 不传送）",
          "PickupChainState.isActive(maid)" in mixin_src
          and "markGateLogged" in mixin_src
          and "!maid.isHomeModeEnable() && PickupChainState.isEnabled()" in mixin_src)
    check("70z XP / 能量点钩子（TAIL + 已吸收判定 + 算连锁）",
          "pickupXPOrb(Lnet/minecraft/world/entity/ExperienceOrb;)V" in xp_mixin
          and "pickupPowerPoint(Lcom/github/tartaricacid/touhoulittlemaid/entity/item/EntityPowerPoint;)V"
              in xp_mixin
          and "!orb.isAlive()" in xp_mixin
          and "!powerPoint.isAlive()" in xp_mixin
          and xp_mixin.count("PickupChainState.onPickedUp") == 2)
    check("70za 诊断日志 4 类 + pickup 默认关",
          all(k in chain_state for k in ("pickup-walk", "chain-open", "chain-empty", "chain-end"))
          and "PICKUP_DEBUG_LOG" in chain_state
          and 'define("pickup", false)' in cfg)

    # 70zb-70zj 1.3.0 隐藏箭槽 / 选弹 / 日志 / 摔落
    check("70zb 隐藏槽 handler：不可堆叠 + NBT 标记 + 返回副本 + 拒绝插入/提取",
          "extends ItemStackHandler" in hidden_ammo
          and "NBT_KEY" in hidden_ammo
          and "DataComponents.MAX_STACK_SIZE" in hidden_ammo
          and "DataComponents.CUSTOM_DATA" in hidden_ammo
          and "super.setStackInSlot(0, createHiddenArrow())" in hidden_ammo
          and "return super.getStackInSlot(slot).copy();" in hidden_ammo
          and "return stack;" in hidden_ammo
          and "return ItemStack.EMPTY;" in hidden_ammo
          and "public void setStackInSlot" in hidden_ammo
          and "return 1;" in hidden_ammo
          and "return false;" in hidden_ammo)
    check("70zc 隐藏槽 mixin：getAvailableInv(true) 包装 + 死亡不暴露",
          "@Mixin(EntityMaid.class)" in hidden_mixin
          and "getAvailableInv(Z)Lnet/neoforged/neoforge/items/wrapper/CombinedInvWrapper;" in hidden_mixin
          and "handsFirst" in hidden_mixin
          and "hiddenAmmo()" in hidden_mixin
          and "isDeadOrDying" in hidden_mixin
          and "new MaidInvWrapper" in hidden_mixin
          and "hidden ammo created" in hidden_mixin
          and "HIDDEN_AMMO_LOG" in hidden_mixin)
    check("70zd 选弹 mixin：双目标 findArrow → findPreferredSlot",
          "@Mixin({TaskBowAttack.class, TaskCrossBowAttack.class})" in preference_mixin
          and "findArrow" in preference_mixin
          and "findPreferredSlot" in preference_mixin
          and "ProjectileWeaponItem" in preference_mixin
          and "getAllSupportedProjectiles" in preference_mixin
          and "hiddenAmmo()" in preference_mixin)
    check("70ze 弓 mixin：普通箭不扣 + 免费箭不可拾取 + 隐藏箭使用日志",
          "@Mixin(TaskBowAttack.class)" in bow_ammo_mixin
          and "getArrow" in bow_ammo_mixin
          and "ItemStack;shrink(I)V" in bow_ammo_mixin
          and "require = 0" in bow_ammo_mixin
          and "infiniteAmmo()" in bow_ammo_mixin
          and "Pickup.DISALLOWED" in bow_ammo_mixin
          and "hidden ammo used" in bow_ammo_mixin
          and "HIDDEN_AMMO_LOG" in bow_ammo_mixin)
    check("70zf 选弹顺序：TLM 原版顺序 + 跳过背包普通箭继续找特殊箭 + 隐藏槽兜底",
          "findPreferredSlot" in ammo
          and "ItemsUtil.findStackSlot" in ammo
          and "i >= handSlots && isPlainArrow" in ammo
          and "return hidden;" in ammo
          and "isHiddenArrow" in ammo
          and "findHiddenSlot" in ammo
          and "shootBow" not in ammo
          and "new ItemStack(Items.ARROW)" not in ammo)
    check("70zg 新配置：hidden_ammo=false / immune_fall_damage=false",
          'define("hidden_ammo", false)' in cfg
          and 'define("immune_fall_damage", false)' in cfg
          and "HIDDEN_AMMO_LOG" in cfg
          and "IMMUNE_FALL_DAMAGE" in cfg)
    check("70zh 摔落免疫：LivingFallEvent + EntityMaid + setCanceled",
          "LivingFallEvent" in events
          and "IMMUNE_FALL_DAMAGE" in events
          and "instanceof EntityMaid" in events
          and "setCanceled(true)" in events)
    check("70zi 日志不逐 tick：选弹 helper 不含 LOGGER，只在创建 / getArrow / getProjectile",
          "LOGGER" not in ammo
          and "LOGGER" not in preference_mixin
          and "LOGGER" in hidden_mixin
          and "LOGGER" in bow_ammo_mixin
          and "LOGGER" in ammo_mixin)
    check("70zj 通用战斗弓走 TLM TaskBowAttack（AutoAmmo.shootBow 已删）",
          "BOW.performRangedAttack" in ranged
          and "AutoAmmo" not in ranged
          and not auto_ammo_task_path.exists())

    # 70zk-70zq 1.3.1 战斗撤退
    check("70zk 撤退行为挂在通用 / 智能战斗（非骑乘，priority 0）",
          "new CombatRetreatBehavior()" in abstract_task
          and "!ride" in abstract_task
          and abstract_task.count("Pair.of(0, new CombatRetreatBehavior())") == 1
          and "Pair.of(4, dispatch(maid, ride))" in abstract_task
          and "extends AbstractCombatTask" in general
          and "extends AbstractCombatTask" in smart)
    check("70zl 触发：共享 ICombatTask + 非骑乘 + 半血 + 敌对生物目标为女仆",
          "instanceof ICombatTask" in retreat_state
          and "maid.isPassenger()" in retreat_state
          and "maid.getHealth() > max * MaidBehaviorConfig.COMBAT_RETREAT_HEALTH" in retreat_state
          and "mob.getTarget() == maid" in retreat_state
          and "mob.canAttack(maid)" in retreat_state
          and "THREAT_SCAN_INTERVAL = 5" in retreat_state)
    check("70zm 逃跑：固定远离向量 + 每 tick 重设 + 清 ATTACK/LOOK + 不切武器",
          "maid.position().subtract(threat.position())" in retreat
          and "LandRandomPos" not in retreat
          and "REPATH_INTERVAL" not in retreat
          and "setWalkAway(maid, threat);" in retreat
          and "COMBAT_RETREAT_SPEED" in retreat
          and "eraseMemory(MemoryModuleType.ATTACK_TARGET)" in retreat
          and "eraseMemory(MemoryModuleType.LOOK_TARGET)" in retreat
          and "maid.setTarget(null)" in retreat
          and "setItemInHand" not in retreat
          and "stopUsingItem" in retreat)
    check("70zn 结束：没有敌对目标为女仆 或 血量 >= 70%",
          "COMBAT_RETREAT_RESUME_HEALTH" in retreat
          and "maid.getHealth() >= maid.getMaxHealth() * resume" in retreat
          and "CombatRetreatState.hasThreat(maid)" in retreat
          and "COMBAT_RETREAT_COOLDOWN_TICKS" in retreat_state)
    check("70zo 吃：安全距离前压住治疗餐，之后移动吃 + 先停非食物使用",
          "COMBAT_RETREAT_SAFE_DISTANCE" in retreat_state
          and "maid.distanceToSqr(runtime.threat)" in retreat_state
          and "checkExtraStartConditions" in heal_meal_mixin
          and "CombatRetreatState.canEat(maid)" in heal_meal_mixin
          and "if (maid.isUsingItem())" in heal_meal_mixin
          and "maid.stopUsingItem()" in retreat
          and "MemoryModuleType.WALK_TARGET" in retreat)
    check("70zp 新配置默认：enabled=true / health=.50 / resume=.70 / safe=10 / speed=.7 / eat=true",
          'define("enabled", true)' in cfg
          and 'defineInRange("health", 0.50' in cfg
          and 'defineInRange("resume_health", 0.70' in cfg
          and 'defineInRange("safe_distance", 10.0' in cfg
          and 'defineInRange("speed", 0.7' in cfg
          and 'define("eat", true)' in cfg
          and 'defineInRange("cooldown_ticks", 40' in cfg
          and 'define("combat_retreat", false)' in cfg)
    check("70zq 撤退期间 dispatch / follow 都停",
          "CombatRetreatState.isActive(maid)" in abstract_dispatch
          and "CombatRetreatState.isActive(maid)" in mixin_src
          and "cir.setReturnValue(false)" in mixin_src)

    # 70zr-70zy 1.3.2 isFood / 吃饭不打断 / 手部兜底 / 撤退移动
    check("70zr 问题 7：统一 isFood helper（MaidFood），不再调用 EntityMaid#isFood",
          "public static boolean isFood(EntityMaid maid, ItemStack stack)" in maid_food
          and "getFoodProperties(maid)" in maid_food
          and ".isFood(" not in maid_food
          and "MaidFood.isFood" in meal_lock
          and "MaidFood.isFood" in heal_state
          and "MaidFood.isFood" in retreat)
    check("70zs MealLockState：begin / shouldBlockStop / markCompleting / end",
          "class MealLockState" in meal_lock
          and "MEAL_UNINTERRUPTIBLE" in meal_lock
          and "public static void begin" in meal_lock
          and "shouldBlockStop" in meal_lock
          and "markCompleting" in meal_lock
          and "public static void end" in meal_lock)
    check("70zt 不打断 mixin：LivingEntity#stopUsingItem guard + EntityMaid#completeUsingItem",
          "@Mixin(LivingEntity.class)" in meal_stop_mixin
          and "stopUsingItem" in meal_stop_mixin
          and "MealLockState.shouldBlockStop(maid)" in meal_stop_mixin
          and "@Mixin(EntityMaid.class)" in meal_complete_mixin
          and "completeUsingItem" in meal_complete_mixin
          and "markCompleting" in meal_complete_mixin
          and "MealLockState.end" in meal_complete_mixin)
    check("70zs2 1.3.4 日志补齐 + 1.3.5 只服务端生效",
          "logGateSuppressed" in meal_lock
          and "gateLogged" in meal_lock
          and "meal-complete: completeUsingItem" in meal_lock
          and "meal-lock released: reason=" in meal_lock
          and "release(maid, \"timeout\")" in meal_lock
          and "release(maid, \"hand-changed\")" in meal_lock
          and "release(maid, \"food-gone\")" in meal_lock
          and "release(maid, \"dead\")" in meal_lock
          and "isClientSide()" in meal_stop_mixin
          and meal_lock.count("isClientSide()") >= 5)
    check("70zu 工作餐 / 治疗餐启动：一次动画只吃一次 + 非食物 useItem 不启动 + begin lock",
          "MealLockState.logGateSuppressed(maid)" in work_meal_mixin
          and "MealLockState.logGateSuppressed(maid)" in heal_meal_mixin
          and "if (maid.isUsingItem())" in work_meal_mixin
          and "if (maid.isUsingItem())" in heal_meal_mixin
          and "MealLockState.begin(maid)" in work_meal_mixin
          and "MealLockState.begin(maid)" in heal_meal_mixin
          and "checkExtraStartConditions" in work_meal_mixin)
    check("70zv 1.4.2 借出检测：getUseItem + start 快照，不靠 findFoodHand / isFood",
          "detectHand" in borrow_state
          and "maid.getUseItem()" in borrow_state
          and "ItemStack.isSameItemSameComponents(current, use)" in borrow_state
          and "ItemStack.isSameItemSameComponents(current, before)" in borrow_state
          and "findFoodHand" not in borrow_state
          and "isFood" not in borrow_state)
    check("70zw [meal] 配置默认：uninterruptible=true / meal_lock=false",
          'define("uninterruptible", true)' in cfg
          and 'define("meal_lock", false)' in cfg
          and "MEAL_UNINTERRUPTIBLE" in cfg
          and "MEAL_LOCK_LOG" in cfg)
    check("70zx 吃饭期间通用战斗暂停 + 撤退 pickup gate",
          "MealLockState.isActive(maid)" in abstract_dispatch
          and "CombatRetreatState.isActive(maid)" in pickup_task_mixin
          and "maidBehavior$suppressPickup" in pickup_task_mixin)
    check("70zy 撤退固定远离向量（不再 LandRandomPos）",
          "LandRandomPos" not in retreat
          and "maid.position().subtract(threat.position())" in retreat
          and "setWalkAway(maid, threat);" in retreat)

    # 70zza-70zzj 1.3.13 治疗餐撤离 + 远程弹速
    check("70zza [general] 弹速配置：fixed_projectile_speed=3.5 / projectile_speed=false",
          'defineInRange("fixed_projectile_speed", 3.5, 0.0, 5.0)' in cfg
          and 'define("projectile_speed", false)' in cfg
          and "FIXED_PROJECTILE_SPEED" in cfg
          and "FIXED_SPEED_LOG" in cfg)
    check("70zzb 弓/三叉戟 mixin：两个任务、第一个 clamp、ordinal=0、require=0",
          "@Mixin({TaskBowAttack.class, TaskTridentAttack.class})" in fixed_speed_mixin
          and 'target = "Lnet/minecraft/util/Mth;clamp(FFF)F"' in fixed_speed_mixin
          and "ordinal = 0" in fixed_speed_mixin
          and "require = 0" in fixed_speed_mixin
          and "FixedProjectileSpeed.apply" in fixed_speed_mixin)
    check("70zzc 弩 mixin：Projectile#shoot RETURN + activeMaid / AbstractArrow 守卫",
          "@Mixin(Projectile.class)" in projectile_speed_mixin
          and 'method = "shoot(DDDFF)V"' in projectile_speed_mixin
          and '@At("RETURN")' in projectile_speed_mixin
          and "isCrossbowShot(self)" in projectile_speed_mixin
          and "projectile instanceof AbstractArrow" in fixed_speed
          and "projectile.getOwner() == activeCrossbowMaid" in fixed_speed)
    check("70zzd 通用战斗弩：crossbowAttack 包 activeMaid，不碰 TLM 原版任务",
          "public void crossbowAttack(EntityMaid maid, LivingEntity target)" in shield_aware_crossbow
          and "FixedProjectileSpeed.beginCrossbow(maid)" in shield_aware_crossbow
          and "FixedProjectileSpeed.endCrossbow()" in shield_aware_crossbow
          and "TaskCrossBowAttack" not in shield_aware_crossbow)
    check("70zze 治疗餐标记：MaidHealSelfTask start RETURN -> HealMealState.begin",
          "HealMealState.begin(maid)" in heal_meal_mixin
          and "MaidFood.isFood(maid, maid.getUseItem())" in heal_state
          and "HealMealKiteState.refreshNow(maid)" in heal_state)
    check("70zzf 撤离状态：ATTACK_TARGET + findThreat + 更近者 + isKiting 排除骑乘",
          "MemoryModuleType.ATTACK_TARGET" in kite_state
          and "CombatRetreatState.findThreat(maid)" in kite_state
          and "distanceToSqr(target) <= maid.distanceToSqr(attacker)" in kite_state
          and "maid.isPassenger()" in kite_state
          and "SCAN_INTERVAL = 5" in kite_state)
    check("70zzg CORE 注册：HealMealBrain priority 98 + extension addExtraMaidBrain",
          "PRIORITY = 98" in kite_brain
          and "getCoreBehaviors" in kite_brain
          and "MemoryModuleType.WALK_TARGET" in kite_behavior
          and "new WalkTarget(pos, speed, 0)" in kite_behavior
          and "manager.addExtraMaidBrain(new HealMealBrain())" in ext)
    check("70zzh follow 门控：治疗餐 HEAD 放行，RETURN 只在 isKiting 时压 follow",
          "HealMealState.isActive(maid)" in mixin_src
          and "HealMealKiteState.isKiting(maid)" in mixin_src
          and 'at = @At("RETURN")' in mixin_src
          and mixin_src.find("HealMealState.isActive(maid)")
              < mixin_src.find("CombatRetreatState.isActive(maid)"))
    check("70zzi 撤退吃阶段交给 CORE；事件 tick / 死亡清理治疗餐状态",
          "if (!HealMealState.isActive(maid))" in retreat
          and "setWalkAway(maid, threat);" in retreat
          and "HealMealState.tick(maid)" in events
          and "HealMealKiteState.tick(maid)" in events
          and "HealMealState.clear(maid)" in events
          and "HealMealKiteState.clear(maid)" in events)
    check("70zzj [meal] 撤离配置：kite_distance=10 / kite_speed=0.7 / meal_kite=false",
          'defineInRange("kite_distance", 10.0, 3.0, 32.0)' in cfg
          and 'defineInRange("kite_speed", 0.7, 0.3, 1.5)' in cfg
          and 'define("meal_kite", false)' in cfg
          and "MEAL_KITE_DISTANCE" in cfg
          and "MEAL_KITE_SPEED" in cfg
          and "MEAL_KITE_LOG" in cfg)
    check("70zzk [general] trident_charge_ticks=15 / 范围 1~60",
          'defineInRange("trident_charge_ticks", 15, 1, 60)' in cfg
          and "TRIDENT_CHARGE_TICKS" in cfg)
    check("70zzl 三叉戟蓄力 mixin：MaidTridentTargetTask lambda$tick$0 / 30 / require=0",
          "@Mixin(MaidTridentTargetTask.class)" in trident_charge_mixin
          and 'method = "lambda$tick$0"' in trident_charge_mixin
          and "@Constant(intValue = 30)" in trident_charge_mixin
          and "require = 0" in trident_charge_mixin
          and "TRIDENT_CHARGE_TICKS" in trident_charge_mixin)
    check("70zzm 三叉戟：移除 TLM 前后侧移任务，只留 melee + target",
          "new GatedAttackTridentTask" not in mode_src["TridentMode"]
          and "GatedAttackTridentTask" not in mode_src["TridentMode"]
          and "new GatedTridentTargetTask" in mode_src["TridentMode"]
          and "new GatedTridentMeleeTask" in mode_src["TridentMode"]
          and not (SRC / "general" / "GatedAttackTridentTask.java").exists())
    check("70zzn [general] trident=false（诊断开关）",
          'define("trident", false)' in cfg
          and "TRIDENT_DIAG_LOG" in cfg)
    check("70zzo 三叉戟近战诊断：gate / inner / nearest / cooldown + MaidHurtTarget Pre/Post",
          all(k in gated_trident_melee for k in (
              "TRIDENT_DIAG_LOG", "trident-melee", "gate=", "inner=", "nearest=",
              "cooldown=", "isWithinMeleeAttackRange"))
          and "MaidHurtTarget.Pre" in events
          and "MaidHurtTarget.Post" in events
          and "maid-hurt-pre" in events
          and "maid-hurt-post" in events)
    check("70zzp 三叉戟蓄力诊断：投掷前记录 ticksUsingItem",
          'method = "lambda$tick$0"' in trident_charge_mixin
          and "stopUsingItem()V" in trident_charge_mixin
          and "ordinal = 1" in trident_charge_mixin
          and "trident-charge ticks=" in trident_charge_mixin
          and "TRIDENT_DIAG_LOG" in trident_charge_mixin)
    check("70zzq 1.3.17 删除 trident_melee_fraction；TridentMeleeRange 固定 0.85",
          "GENERAL_TRIDENT_MELEE_FRACTION" not in cfg
          and "trident_melee_fraction" not in cfg
          and "FRACTION = 0.85" in trident_range
          and "getAttackDistancePlusByPoint" in trident_range
          and "attackRange(maid) * FRACTION" in trident_range)
    check("70zzr 1.3.18 弹幕速度：原版曲线 +0.6 / 不加固定配置",
          "SPEED_OFFSET = 0.6F" in danmaku_speed
          and "original + SPEED_OFFSET" in danmaku_speed
          and "FIXED_DANMAKU_SPEED" not in cfg)
    check("70zzs 1.3.17 弹幕 mixin：TaskDanmakuAttack lambda + 4 个 ordinal + require=0",
          "@Mixin(TaskDanmakuAttack.class)" in danmaku_speed_mixin
          and 'method = "lambda$performRangedAttack$3"' in danmaku_speed_mixin
          and all(f"ordinal = {i}" in danmaku_speed_mixin for i in range(4))
          and "setVelocity(F)" in danmaku_speed_mixin
          and "require = 0" in danmaku_speed_mixin
          and "DanmakuSpeed.apply" in danmaku_speed_mixin)
    check("70zzt 1.3.17 三叉戟 85% 内立即取消蓄力",
          "TridentMeleeRange.within" in gated_trident_target
          and "maid.stopUsingItem()" in gated_trident_target
          and "charging" in gated_trident_target
          and "GENERAL_TRIDENT_MELEE" in gated_trident_target)
    check("70zzu 1.3.17 三叉戟近战放行蓄力并停蓄力",
          "isTridentCharge" in gated_trident_melee
          and "TridentItem" in gated_trident_melee
          and "maid.stopUsingItem()" in gated_trident_melee
          and "wasCharging" in gated_trident_melee)

    # 1.4.0 额外手
    check("70zzv [meal] 额外手配置：extra_hand=true / [debug].extra_hand=false",
          'define("extra_hand", true)' in cfg
          and 'define("extra_hand", false)' in cfg
          and "MEAL_EXTRA_HAND" in cfg
          and "MEAL_EXTRA_HAND_LOG" in cfg)
    check("70zzw 额外手 handler：1 格 / 上限 1 / 只收治疗餐 / 取副本 / 无外部写入",
          "extends ItemStackHandler" in extra_handler
          and "super(1)" in extra_handler
          and "return 1;" in extra_handler
          and "getStackInSlot(int slot)" in extra_handler
          and ".copy()" in extra_handler
          and "setCount(1)" in extra_handler
          and "DefaultMaidHealSelfMeal.isHealMeal" in extra_handler
          and "MaidMealManager.getMaidMeals(MaidMealType.HEAL_MEAL)" in extra_handler
          and "canMaidEat(maid, stack, InteractionHand.OFF_HAND)" in extra_handler)
    check("70zzx 额外手优先级：主/副手治疗餐优先，双手都没有才取 1 个",
          "hasHealMealInHands(maid)" in extra_meal
          and "HandUtils.NATIVE_HANDS" in extra_meal
          and "MaidMealManager.getMaidMeals(MaidMealType.HEAL_MEAL)" in extra_meal
          and "meal.canMaidEat(maid, stack, hand)" in extra_meal
          and "extractItem(i, 1, false)" in extra_meal
          and "ExtraHandHandler.clearUsed(extracted)" in extra_meal
          and extra_meal.index("hasHealMealInHands") < extra_meal.index("takeOneFromBackpack(maid)"))
    check("70zzxA 1.6.3 真正取到新物品才删：主副手有饭 / 背包没吃的都不动垃圾",
          "takeOneFromBackpack(maid)" in extra_meal
          and 'settleSlot(maid, "stale")' in extra_meal
          and extra_meal.index("hasHealMealInHands(maid)")
          < extra_meal.index("takeOneFromBackpack(maid)")
          < extra_meal.index('settleSlot(maid, "stale")')
          < extra_meal.index("setStackInSlot(0, fill.stack())")
          and "if (fill != null)" in extra_meal
          and "else if" in extra_meal
          and 'log(maid, "empty")' in extra_meal)
    check("70zzy 额外手开始：饰品事件 + 治疗公式 + 粒子 + 接管清理",
          "fireMaidBaubleEat(maid, item)" in extra_meal
          and "bauble.onMaidEat(maid, baubleStack, food, MaidMealType.HEAL_MEAL)" in extra_meal
          and "maid.heal(heal)" in extra_meal
          and "SpawnParticlePackage.Type.HEAL" in extra_meal
          and "ExtraHandState.begin(maid, item, trash)" in extra_meal
          and "MealLockState.beginVirtual(maid)" in extra_meal
          and "HealMealState.begin(maid)" in extra_meal)
    check("70zzz 额外手虚拟 use：useItem / remaining / 双 flag / 碎片 / finish（consumed 打标记 / 回退才 extract）",
          "ACTIVE" in extra_state and "ITEM" in extra_state and "REMAINING" in extra_state
          and "setLivingEntityFlag(1, using)" in extra_state
          and "setLivingEntityFlag(2, using)" in extra_state
          and "tlmMaidBehavior$setUseItem" in extra_state
          and "tlmMaidBehavior$setUseItemRemaining" in extra_state
          and "tlmMaidBehavior$triggerItemUseEffects(stored, 5)" in extra_state
          and "finishUsingItem(maid.level(), maid)" in extra_state
          and "consumed" in extra_state
          and "ExtraHandHandler.markUsed(stored)" in extra_state
          and "extractItem(0, 1, false)" in extra_state
          and '"load"' in extra_state and '"death"' in extra_state and '"not-using"' in extra_state)
    check("70zzz1 1.6.1 额外手状态：settleSlot 带标记删 / 不带标记回包 + 读档规范化",
          "clientSync" in extra_state
          and "markNormalize" in extra_state
          and "PENDING_NORMALIZE" in extra_state
          and "clearAndSettle" in extra_state
          and "settleSlot" in extra_state
          and "ExtraHandHandler.isUsed(stack)" in extra_state
          and "BorrowReturnState.insertOrDrop(maid, stack)" in extra_state
          and "insertOrDrop" in borrow_state)
    check("70zzz2 MaidHealSelfTask 接管：priority 2000 + cancellable + ExtraHandMeal.tryStart",
          "@Mixin(value = MaidHealSelfTask.class, priority = 2000)" in heal_meal_mixin
          and "ExtraHandMeal.tryStart(level, maid)" in heal_meal_mixin
          and "cancellable = true" in heal_meal_mixin
          and "ci.cancel()" in heal_meal_mixin)
    check("70zzz3 额外手 mixin：NBT + 同步数据 + 客户端 tick；不进 available / 墓碑",
          "implements ExtraHandHolder" in extra_mixin
          and "defineSynchedData" in extra_mixin
          and "ExtraHandHandler.NBT_KEY" in extra_mixin
          and "addAdditionalSaveData" in extra_mixin
          and "readAdditionalSaveData" in extra_mixin
          and "clientSync(maid)" in extra_mixin
          and "onSyncedDataUpdated" in extra_mixin
          and "getAvailableInv" not in extra_mixin
          and "dropEquipment" not in extra_mixin)
    check("70zzz4 原版 use 更新跳过：LivingEntity#updatingUsingItem HEAD cancel",
          "@Mixin(LivingEntity.class)" in extra_use_mixin
          and 'method = "updatingUsingItem"' in extra_use_mixin
          and '@At("HEAD")' in extra_use_mixin
          and "cancellable = true" in extra_use_mixin
          and "ExtraHandState.isActive(maid)" in extra_use_mixin
          and "ci.cancel()" in extra_use_mixin)
    check("70zzz5 额外手 tick / 死亡接线",
          "ExtraHandState.tick(maid)" in events
          and 'ExtraHandState.clearAndSettle(maid, "death")' in events)
    check("70zzz6 额外手锁：MealLockState.beginVirtual + virtual 分支",
          "beginVirtual" in meal_lock
          and "lock.virtual" in meal_lock
          and "ExtraHandState.isActive(maid)" in meal_lock
          and "beginVirtual(maid)" in extra_meal)
    check("70zzz7 1.4.1 方案 B：客户端补 spawnItemParticles + vanilla 阈值/顺序",
          "clientTick" in extra_state
          and "spawnItemParticles" in extra_state
          and "UseAnim.EAT" in extra_state
          and "0.21875F" in extra_state
          and "shouldTriggerEffects" in extra_state
          and "tlmMaidBehavior$spawnItemParticles" in extra_accessor
          and "ExtraHandState.clientTick(maid)" in extra_use_mixin
          and extra_state.index("stored.getItem().onUseTick")
          < extra_state.index("tlmMaidBehavior$triggerItemUseEffects"))

    # 1.4.2 借出/归还收缩版
    check("70zzz8 1.6.1 借出/归还只服务真实手：BorrowReturnState + BorrowedStack",
          "class BorrowReturnState" in borrow_state
          and "class BorrowedStack" in borrowed_stack
          and "detectHand" in borrow_state
          and "beginExtra" not in borrow_state
          and "returnHand" in borrow_state
          and "returnExtra" not in borrow_state
          and "returnExtraItem" not in borrow_state
          and not (SRC / "ai" / "MealBorrowState.java").exists()
          and "MealBorrowState" not in events
          and "MealBorrowState" not in work_meal_mixin
          and "MealBorrowState" not in heal_meal_mixin)
    check("70zzz9 1.4.2 借入量固定 1：真实手归一 + useItem 同一对象",
          "current.getCount() > 1" in borrow_state
          and "current.setCount(1)" in borrow_state
          and "copyWithCount(current.getCount() - 1)" in borrow_state
          and "tlmMaidBehavior$setUseItem(current)" in borrow_state
          and "copyWithCount(1)" in borrowed_stack
          and "EXTRA_HAND" not in borrowed_stack)
    check("70zzzA 1.4.2 isFood 迁移 + 接线",
          "public static boolean isFood" in maid_food
          and "MaidFood.isFood" in meal_lock
          and "MaidFood.isFood" in heal_state
          and "MaidFood.isFood" in retreat
          and "BorrowReturnState.snapshot(maid)" in work_meal_mixin
          and "BorrowReturnState.detectHand(maid)" in work_meal_mixin
          and "BorrowReturnState.snapshot(maid)" in heal_meal_mixin
          and "BorrowReturnState.detectHand(maid)" in heal_meal_mixin
          and "BorrowReturnState.beginExtra(maid, item)" not in extra_meal
          and "BorrowReturnState.returnExtraItem(maid, reason)" not in extra_state)
    check("70zzzZ 1.6.1 用过标记：USED_KEY / isUsed / markUsed / clearUsed",
          "USED_KEY" in extra_handler
          and "tlm_maid_behavior:extra_hand_used" in extra_handler
          and "isUsed" in extra_handler
          and "markUsed" in extra_handler
          and "clearUsed" in extra_handler
          and "CUSTOM_DATA" in extra_handler
          and "clearUsed(extracted)" in extra_meal
          and "clearUsed(potion)" in potion_use
          and 'settleSlot(maid, "stale")' in extra_meal
          and 'settleSlot(maid, "stale")' in potion_use)
    potion_tick_body = potion_use[potion_use.index("public static void tick"):
                                 potion_use.index("public static void clear")]
    potion_use_body = potion_use[potion_use.index("private static boolean use("):
                                 potion_use.index("private static void throwPotion")]
    check("70zzzZ2 1.6.2 垃圾只在下次使用时删：settleSlot 不在 tick、在 use() 的 extract 之后",
          'settleSlot(maid, "stale")' not in potion_tick_body
          and 'settleSlot(maid, "stale")' in potion_use_body
          and potion_use_body.index("extract(maid, found)")
          < potion_use_body.index('settleSlot(maid, "stale")'))

    # 1.7.0 垃圾兜底（食物 / 可饮药水 / 可投掷药水；投掷留垃圾；手参与药水搜索）
    check("80a 1.7.0 配置 trash_fallback 默认 true + 注释写明三种形态 / 不消耗 / 不产容器",
          "MEAL_TRASH_FALLBACK" in cfg
          and '.define("trash_fallback", true)' in cfg
          and "produces no bowl / glass bottle" in cfg
          and "still applies its effects" in cfg)
    meal_fallback = extra_meal[extra_meal.index("Fill fill = takeOneFromBackpack(maid)"):
                              extra_meal.index('log(maid, "empty")')]
    check("80b 1.7.0 食物兜底：先取背包、取不到才看垃圾（settle 只在 fill 分支里）",
          "MEAL_TRASH_FALLBACK" in meal_fallback
          and "isUsableTrash" in meal_fallback
          and meal_fallback.index('settleSlot(maid, "stale")')
          < meal_fallback.index("MEAL_TRASH_FALLBACK"))
    check("80c 1.7.0 isUsableTrash：带标记 + 是治疗餐",
          "isUsableTrash(EntityMaid maid, ItemStack stack)" in extra_meal
          and "ExtraHandHandler.isUsed(stack)" in extra_meal
          and "ExtraHandHandler.isAllowed(maid, stack)" in extra_meal)
    finish_body = extra_state[extra_state.index("private static void finish("):
                              extra_state.index("private static void writeIdle(")]
    check("80d 1.7.0 finish 的 trash 分支：不 consumeDrink / 不产容器 / 不 extract，槽保持原样",
          "if (state.trash)" in finish_body
          and "} else {" in finish_body
          and finish_body.index("if (state.trash)") < finish_body.index("} else {")
          and "MaidPotion.consumeDrink" in finish_body
          and finish_body.index("} else {") < finish_body.index("MaidPotion.consumeDrink")
          and '" trash"' in finish_body)
    check("80e 1.7.0 begin 带 trash 标志 + 状态记住它",
          "public static void begin(EntityMaid maid, ItemStack item, boolean trash)" in extra_state
          and "new State(use, duration, trash)" in extra_state
          and "private final boolean trash;" in extra_state
          and "ExtraHandState.begin(maid, item, trash)" in extra_meal)
    check("80f 1.7.0 药水兜底：trashPotion + useTrash（喝走 begin(trash) / 扔走 copy）",
          "MEAL_TRASH_FALLBACK" in potion_use
          and "private static ItemStack trashPotion(EntityMaid maid)" in potion_use
          and "private static boolean useTrash(" in potion_use
          and "ExtraHandState.begin(maid, trash, true)" in potion_use
          and "throwPotion(maid, trash.copy(), target, true)" in potion_use)
    throw_body = potion_use[potion_use.index("private static void throwPotion("):
                            potion_use.index("private static ItemStack extract(")]
    check("80g 1.7.0 投掷留垃圾：真投（consume_throw）后 markUsed；垃圾投掷不消耗 / 不产新垃圾",
          "boolean trash" in throw_body
          and "if (trash)" in throw_body
          and "ExtraHandHandler.markUsed(potion.copy())" in throw_body
          and "extractItem" not in throw_body
          and "POTION_CONSUME_THROW" in throw_body)
    check("80h 1.7.0 手只当来源：Found 带 hand + 主手→副手→背包 + 从手取 1",
          "InteractionHand hand" in maid_potion
          and "NATIVE_HANDS" in maid_potion
          and "private static List<Source> sources(EntityMaid maid)" in maid_potion
          and "found.hand()" in potion_use
          and "copyWithCount(1)" in potion_use
          and "setItemInHand" in potion_use)
    check("80i 1.7.0 不做方案 B：药水路径不在真实手上 startUsingItem",
          "startUsingItem" not in potion_use
          and "getUsedItemHand" not in potion_use)

    # 1.7.1 容器归 TLM / 阻断垃圾容器 / empty 日志节流
    check("81a 1.7.1 真实吃的容器交给 TLM：finish 不再自己补 usingConvertsTo",
          "withoutContainer" in extra_state
          and "Optional.empty()" in extra_state
          and "result = food.usingConvertsTo()" not in extra_state)
    check("81b 1.7.1 垃圾吃用无容器副本（withoutContainer），营养 / 效果不变",
          "state.trash ? withoutContainer(state.item) : state.item.copy()" in extra_state
          and "new FoodProperties(" in extra_state)
    check("81c 1.7.1 empty 日志节流：一段只打首条，成功后带 (after N empty)",
          "EMPTY_STREAK" in extra_meal
          and "merge(maid.getUUID(), 1, Integer::sum) == 1" in extra_meal
          and "emptySuffix(maid)" in extra_meal
          and " (after " in extra_meal)
    check("81d 1.7.1 节流计数在死亡 / 读档清理",
          "clearLogState" in extra_meal
          and "ExtraHandMeal.clearLogState(maid)" in extra_state
          and "ExtraHandMeal.clearLogState(maid)" in events)

    # 1.4.3 额外手渲染 + 同步数据注册修复
    check("70zzzB 1.4.3 同步数据在 EntityMaid.<clinit> 注册（修存档女仆消失）",
          "static {" in extra_mixin
          and "SynchedEntityData.defineId(EntityMaid.class" in extra_mixin
          and "EntityDataSerializers.BOOLEAN" in extra_mixin
          and "EntityDataSerializers.ITEM_STACK" in extra_mixin
          and "EntityDataSerializers.INT" in extra_mixin
          and "SynchedEntityData.defineId" not in extra_state
          and "public static EntityDataAccessor<Boolean> ACTIVE;" in extra_state
          and "public static EntityDataAccessor<ItemStack> ITEM;" in extra_state
          and "public static EntityDataAccessor<Integer> REMAINING;" in extra_state)
    check("70zzzC 1.4.3 渲染 helper：只读同步 ACTIVE/ITEM + 先偏移后缩小",
          "class ExtraHandRender" in extra_render
          and "ExtraHandState.ACTIVE" in extra_render
          and "ExtraHandState.ITEM" in extra_render
          and "virtualUseStack" in extra_render
          and "MEAL_EXTRA_HAND_RENDER" in extra_render
          and "pose.translate" in extra_render
          and "pose.scale" in extra_render
          and extra_render.index("pose.translate") < extra_render.index("pose.scale")
          and "0.65F" in extra_render)
    check("70zzzD 1.4.3 gecko 额外 pass：TAIL + 同一手部 locator + 不复用 renderArmWithItem",
          "@Mixin(GeckoLayerMaidHeld.class)" in gecko_held_mixin
          and '@At("TAIL")' in gecko_held_mixin
          and "leftHandBones().isEmpty()" in gecko_held_mixin
          and "translateToHand(HumanoidArm.LEFT" in gecko_held_mixin
          and "getGeoEntity(maid).getGeoModel()" in gecko_held_mixin
          and "THIRD_PERSON_LEFT_HAND" in gecko_held_mixin
          and "ExtraHandRender.applyTransform" in gecko_held_mixin
          and "renderArmWithItem(" not in gecko_held_mixin
          and "extraLeftHandBones()" not in gecko_held_mixin)
    check("70zzzE 1.4.3 bedrock 额外 pass：TAIL + redirect 缩放",
          "@Mixin(LayerMaidHeldItem.class)" in bedrock_held_mixin
          and "renderArmWithItem" in bedrock_held_mixin
          and "@Redirect" in bedrock_held_mixin
          and "THIRD_PERSON_LEFT_HAND" in bedrock_held_mixin
          and "tlmMaidBehavior$extraHandPass" in bedrock_held_mixin)
    check("70zzzF 1.4.3 client 段 + [meal] extra_hand_render",
          '"client"' in mixin_json
          and "client.AnimationManagerMixin" in mixin_json
          and "client.ConditionalUseMixin" in mixin_json
          and "client.GeckoLayerMaidHeldMixin" in mixin_json
          and "client.InnerClassifyMixin" in mixin_json
          and "client.LayerMaidHeldItemMixin" in mixin_json
          and 'define("extra_hand_render", true)' in cfg
          and "MEAL_EXTRA_HAND_RENDER" in cfg)
    check("70zzzG 1.4.3 渲染只在客户端加载（通用 mixin 不引用 helper）",
          all("ExtraHandRender" not in read(p)
              for p in (SRC / "mixin").glob("*.java")))
    check("70zzzH 1.4.3 gecko 吃饭动画：ConditionalUse 看到虚拟副手物品",
          "@Mixin(ConditionalUse.class)" in conditional_use_mixin
          and "getItemInHand" in conditional_use_mixin
          and "InteractionHand.OFF_HAND" in conditional_use_mixin
          and "ExtraHandRender.virtualUseStack(maid)" in conditional_use_mixin
          and "doExtraTest" in conditional_use_mixin)
    check("70zzzI 1.4.4 InnerClassify 看到虚拟副手物品（盾不抢 eat）",
          "@Mixin(InnerClassify.class)" in inner_classify_mixin
          and "doClassifyTest" in inner_classify_mixin
          and "getItemInHand" in inner_classify_mixin
          and "InteractionHand.OFF_HAND" in inner_classify_mixin
          and "ExtraHandRender.virtualUseStack(maid)" in inner_classify_mixin)
    check("70zzzJ 1.4.4 主手 hold 让路 + virtualUseStack / stack 拆分",
          "@Mixin(AnimationManager.class)" in animation_manager_mixin
          and "predicateMainhandHold" in animation_manager_mixin
          and "PlayState.STOP" in animation_manager_mixin
          and "InteractionHand.OFF_HAND" in animation_manager_mixin
          and "ExtraHandState.isActive" in animation_manager_mixin
          and "virtualUseStack" in extra_render
          and "MEAL_EXTRA_HAND_RENDER.get()" in extra_render)
    check("70zzzK 1.4.5 额外手隐藏真实副手：两个 client mixin redirect getOffhandItem",
          "hideRealOffhand" in extra_render
          and "MEAL_EXTRA_HAND_HIDE_OFFHAND" in extra_render
          and "Lnet/minecraft/world/entity/Mob;getOffhandItem()" in gecko_held_mixin
          and "ExtraHandRender.hideRealOffhand(maid)" in gecko_held_mixin
          and "@Redirect" in gecko_held_mixin
          and "Lnet/minecraft/world/entity/Mob;getOffhandItem()" in bedrock_held_mixin
          and "ExtraHandRender.hideRealOffhand(maid)" in bedrock_held_mixin
          and 'define("extra_hand_hide_offhand", true)' in cfg)
    check("70zzzL 1.4.6 YSM 吃饭动画：解析器 HEAD 返回虚拟副手 use_offhand:eat",
          'targets = "com.elfmcys.yesstevemodel.OO0OOOooOOO0oO00o0O0O0oo"' in ysm_use_mixin
          and "oOo0OO0O0o000OO0O000oo0o(Lnet/minecraft/world/entity/LivingEntity;" in ysm_use_mixin
          and "ExtraHandRender.virtualUseStack(maid)" in ysm_use_mixin
          and '"use_offhand:"' in ysm_use_mixin
          and "InteractionHand.OFF_HAND" in ysm_use_mixin
          and "client.YsmUseResolverMixin" in mixin_json)
    check("70zzzM 1.5.0 药水配置齐全",
          'define("self_enabled", true)' in cfg
          and 'define("friendly_enabled", true)' in cfg
          and 'defineInRange("assist_search_range", 32.0' in cfg
          and 'defineInRange("assist_use_range", 4.0' in cfg
          and 'defineInRange("assist_speed", 0.7' in cfg
          and 'define("allow_lingering", true)' in cfg
          and 'define("consume_drink", true)' in cfg
          and 'define("consume_throw", true)' in cfg
          and 'define("potion", false)' in cfg)
    check("70zzzN 1.5.0 自救只在撤退 + 治疗餐优先",
          "CombatRetreatState.isActive" in potion_use
          and "CombatRetreatState.canEat" in potion_use
          and "hasUsableHealMeal" in potion_use
          and "MaidPotion.isDrinkingPotion(maid)" in retreat)
    check("70zzzO 1.5.0 友方求援 32 格搜索 / 4 格投掷 / CORE 2",
          "POTION_ASSIST_SEARCH_RANGE" in potion_use
          and "POTION_ASSIST_USE_RANGE" in potion_assist_behavior
          and "PRIORITY = 2" in potion_assist_brain
          and "PotionAssistState.isActive" in abstract_dispatch
          and "PotionAssistBrain" in ext
          and "new WalkTarget(target.position()" in potion_assist_behavior)
    check("70zzzP 1.6.0 药水消耗：喝走 TLM PotionItemUse，投掷即扣",
          "PotionItemUse.onMaidPotionItemUse" in maid_potion
          and "POTION_CONSUME_DRINK" in extra_state
          and "MaidPotion.consumeDrink" in extra_state
          and "POTION_CONSUME_THROW" in potion_use
          and "GLASS_BOTTLE" not in potion_use)
    check("70zzzQ 1.5.0 友方谓词抽取且 friendly-fire 复用",
          "MaidFriendly.isFriendly" in friendly
          and "isFriendly" in maid_friendly
          and "isFriendly" in maid_friendly)
    check("70zzzR 1.5.1 投掷：THROWING 同步 + 延迟 swing",
          "THROWING" in extra_state
          and "beginThrow" in extra_state
          and "swing(InteractionHand.OFF_HAND)" in extra_state)
    check("70zzzS 1.5.1 专用 swing_offhand:throwable_potion 客户端条件",
          "@Mixin(ConditionalSwing.class)" in conditional_swing_mixin
          and "swing_offhand:throwable_potion" in conditional_swing_mixin
          and "ExtraHandRender.throwStack" in conditional_swing_mixin
          and "client.ConditionalSwingMixin" in mixin_json)
    check("70zzzT 1.5.1 THROWING 同步数据注册",
          "ExtraHandState.THROWING" in extra_mixin
          and "builder.define(ExtraHandState.THROWING" in extra_mixin)
    check("70zzzU 1.5.3 投掷速度 1.0 / 散布 0 / 上抬 0.1",
          "shoot(dx, dy + horizontal * 0.1, dz, 1.0F, 0.0F)" in potion_use
          and "shoot(0.0, -1.0, 0.0, 1.0F, 0.0F)" in potion_use)
    check("70zzzV 1.5.5 瞄准点脚底（bbox minY）",
          "target.getBoundingBox().minY" in potion_use
          and "target.getBbHeight() * 0.25" not in potion_use
          and "target.getBbHeight() * 0.5" not in potion_use)

    # 1.8.0 药水效果配置（只做 healing_effects）
    check("82a 1.8.0 配置 healing_effects 默认两项 + id/#tag 校验",
          "POTION_HEALING_EFFECTS" in cfg
          and 'defineListAllowEmpty("healing_effects"' in cfg
          and '"minecraft:instant_health"' in cfg
          and '"minecraft:regeneration"' in cfg
          and "isEffectEntry" in cfg)
    check("82b HealingEffects：BuiltInRegistries + #tag + 未知 id 一次性 WARN",
          "BuiltInRegistries.MOB_EFFECT" in healing
          and "TagKey.create(Registries.MOB_EFFECT" in healing
          and "wrapAsHolder" in healing
          and "LOGGER.warn" in healing
          and "warnOnce" in healing)
    check("82c MaidPotion 改用 HealingEffects，不再写死 HEAL/REGENERATION",
          "HealingEffects.matches" in maid_potion
          and "MobEffects.HEAL" not in maid_potion
          and "MobEffects.REGENERATION" not in maid_potion)
    check("82d HARMFUL 否决保留 + 瞬发/持续分类",
          "MobEffectCategory.HARMFUL" in maid_potion
          and "isInstantenous" in maid_potion
          and "Kind.HEALING" in maid_potion
          and "Kind.REGENERATION" in maid_potion)
    check("82e 持续效果已有则跳过：Found.matched + hasAll + 目标 hasEffect",
          "List<Holder<MobEffect>> matched" in maid_potion
          and "hasAll(" in maid_potion
          and "target.hasEffect(effect)" in maid_potion)
    check("82f 药水日志打印命中效果：effectSummary 两处",
          "effectSummary" in maid_potion and "effectSummary" in potion_use)
    check("83a 1.8.1 垃圾兜底遵守已有再生：isRegenerationWasted + trash-skip-regen",
          "isRegenerationWasted" in maid_potion
          and "MaidPotion.isRegenerationWasted" in potion_use
          and "trash-skip-regen" in potion_use
          and "LAST_TRASH_SKIP" in potion_use)
    check("84a 1.8.2 友方求援承认垃圾：统一 throwPlan（真药 / 垃圾 / 亡灵 / 再生）",
          "private static ThrowPlan throwPlan(EntityMaid maid, LivingEntity target)" in potion_use
          and "throwPlan(maid, candidate) == null" in potion_use
          and "return new ThrowPlan(found, ItemStack.EMPTY)" in potion_use
          and "MaidPotion.isRegenerationWasted(target, trash)" in potion_use
          and "isHealingTrashHarmful(target, trash)" in potion_use)

    # 71-78 语言表 / jar / 文档
    check("71 语言表四个键齐全",
          all(k in lang_en for k in ("task.tlm_maid_behavior.smart_combat", "task.tlm_maid_behavior.smart_combat.desc",
                                     "task.tlm_maid_behavior.general_combat", "task.tlm_maid_behavior.general_combat.desc"))
          and all(k in lang_zh for k in ("task.tlm_maid_behavior.smart_combat", "task.tlm_maid_behavior.smart_combat.desc",
                                         "task.tlm_maid_behavior.general_combat", "task.tlm_maid_behavior.general_combat.desc")))
    # 71u-71x 1.10.1 冗余清理
    dead_sources = "\n".join((
        read(SRC / "ai" / "BorrowedStack.java"),
        read(SRC / "ai" / "BorrowReturnState.java"),
        read(SRC / "ai" / "HealMealKiteState.java"),
        read(SRC / "smart" / "SmartWeaponPlan.java"),
    ))
    check("71u 1.10.1 A 档：4 处死成员已删",
          all(m not in dead_sources for m in (
              "expectedAfterUse", "hasBorrow", "findEscapeTarget", "hasStack")))
    check("71v 1.10.2：两个 dispatch 都走 CombatDispatchSupport（经基类）",
          "CombatDispatchSupport.runSubBrain" in abstract_dispatch
          and "getSimpleName()" not in dispatch
          and "getSimpleName()" not in smart_dispatch
          and "SHOOTING_BEHAVIOUR" in combat_support
          and "extends AbstractCombatDispatch" in dispatch
          and "extends AbstractCombatDispatch" in smart_dispatch)
    check("71w 1.10.5：mod_description 保持简洁",
          len(mod_desc) < 1200)
    check("71x 1.10.1 B 档：AbstractCombatTask 存在且两个任务继承",
          "abstract class AbstractCombatTask" in abstract_task
          and "extends AbstractCombatTask" in general
          and "extends AbstractCombatTask" in smart)
    mod_items = read(SRC / "registry" / "ModItems.java")
    check("71y 1.10.1 C 档：两个图标物品 + getIcon 不再用盾 / 弩",
          "SMART_COMBAT_ICON" in mod_items
          and "GENERAL_COMBAT_ICON" in mod_items
          and "ModItems.SMART_COMBAT_ICON.get()" in smart
          and "ModItems.GENERAL_COMBAT_ICON.get()" in general
          and "Items.SHIELD" not in general
          and "Items.CROSSBOW" not in smart)
    check("71z 1.10.1 C 档：贴图 / 模型 / 语言齐全",
          all((ROOT / "src" / "main" / "resources" / "assets" / "tlm_maid_behavior" / p).exists()
              for p in ("textures/item/smart_combat_icon.png",
                        "textures/item/general_combat_icon.png",
                        "models/item/smart_combat_icon.json",
                        "models/item/general_combat_icon.json"))
          and "item.tlm_maid_behavior.smart_combat_icon" in lang_zh
          and "item.tlm_maid_behavior.general_combat_icon" in lang_en)
    check("71aa 1.10.1 C 档：源目录 材质/ 已删除", not (ROOT / "材质").exists())
    # 71ac-71ad 1.10.2 C1 弹药三态
    ammo_sources = "\n".join((
        cfg, ammo, hidden_mixin, preference_mixin, bow_ammo_mixin, ammo_mixin,
        read(SRC / "general" / "GeneralAutoEquip.java"),
        read(SRC / "general" / "mode" / "BowMode.java"),
        read(SRC / "general" / "mode" / "CrossbowMode.java"),
    ))
    check("71ac 1.10.2 C1：两个旧弹药键 / 常量已从源码消失",
          all(k not in ammo_sources for k in (
              "no_ammo_required", "infinite_ammo",
              "NO_AMMO_REQUIRED", "INFINITE_AMMO")))
    check("71ad 1.10.2 C1：ammo_mode 三态 + 两个派生助手被全部调用点使用",
          "enum AmmoMode" in cfg
          and "VANILLA" in cfg and "INFINITE" in cfg and "UNLIMITED" in cfg
          and 'defineEnum("ammo_mode", AmmoMode.UNLIMITED)' in cfg
          and "public static boolean hiddenAmmo()" in cfg
          and "public static boolean infiniteAmmo()" in cfg
          and all("hiddenAmmo()" in read(SRC.joinpath(*p)) for p in (
              ("ai", "AutoAmmo.java"), ("general", "GeneralAutoEquip.java"),
              ("general", "mode", "BowMode.java"), ("general", "mode", "CrossbowMode.java"),
              ("mixin", "AmmoPreferenceMixin.java"), ("mixin", "EntityMaidHiddenAmmoMixin.java")))
          and "infiniteAmmo()" in bow_ammo_mixin
          and "AmmoMode.VANILLA" in ammo_mixin)
    check("71ae 1.10.2 C2：两键被四种模式 + 智能站位全部使用",
          all("GENERAL_RANGED_MIN_RANGE" in read(SRC.joinpath(*p))
              and "GENERAL_RANGED_MAX_RANGE" in read(SRC.joinpath(*p))
              for p in (
                  ("general", "mode", "BowMode.java"),
                  ("general", "mode", "CrossbowMode.java"),
                  ("general", "mode", "DanmakuMode.java"),
                  ("general", "mode", "TridentMode.java"),
                  ("general", "MaidModePositionTask.java"),
                  ("smart", "SmartTridentMode.java"),
                  ("smart", "SmartPositionTasks.java"))))
    check("71ah 1.10.2 V3：BackpackWeapons 单遍 + 通用补装只扫一次",
          "getAvailableBackpackInv" in backpack_weapons
          and "getMainHandItem" not in backpack_weapons
          and "BackpackWeapons.forMaid" in read(SRC / "general" / "GeneralAutoEquip.java")
          and "BackpackWeapons.forMaid" in candidates
          and "private static ItemStack findRanged" not in
          read(SRC / "general" / "GeneralAutoEquip.java")
          and "bestMelee(EntityMaid maid)" not in
          read(SRC / "general" / "GeneralAutoEquip.java"))
    check("71af 1.10.2 R1：AbstractCombatDispatch 基类 + 两个 dispatch 只留决策",
          "abstract class AbstractCombatDispatch" in abstract_dispatch
          and "final void start(" in abstract_dispatch
          and "final void tick(" in abstract_dispatch
          and "final void stop(" in abstract_dispatch
          and "extends AbstractCombatDispatch" in dispatch
          and "extends AbstractCombatDispatch" in smart_dispatch
          and "protected void start(" not in dispatch
          and "protected void tick(" not in dispatch
          and "protected void start(" not in smart_dispatch
          and "protected void tick(" not in smart_dispatch
          and "WeaponModes.select" in dispatch
          and "SmartWeaponPlanner.plan" in smart_dispatch
          and len(dispatch.splitlines()) < 220
          and len(smart_dispatch.splitlines()) < 440)
    check("71ag 1.10.2 R4：AbstractCombatTargetTask 基类 + 两个 target task 只留顺序",
          "abstract class AbstractCombatTargetTask" in abstract_target
          and "final void tick(" in abstract_target
          and "extends AbstractCombatTargetTask" in target
          and "extends AbstractCombatTargetTask" in smart_target
          and "protected void tick(" not in target
          and "protected void tick(" not in smart_target
          and "GENERAL_TARGET_RECHECK_TICKS.get()" in target
          and "Math.floorMod(maid.getId()" in smart_target
          and "isValidCurrent(maid, current)" in target
          and "ownerDealt(maid, level, false)" in target
          and "ownerDealt(maid, level, true)" in smart_target)
    config_keys = sum(cfg.count(token) for token in (
        ".defineInRange(", ".define(", "defineEnum(", "defineListAllowEmpty("))
    check("71ai 1.10.2 配置总账：84 键（91 − 10 + 3）", config_keys == 84, str(config_keys))
    check("71ak 1.10.3：11 个日志键进 [debug]",
          'push("debug")' in cfg
          and all(f'define("{k}", false)' in cfg for k in (
              "target", "hidden_ammo", "projectile_speed", "trident", "pickup",
              "smart_combat", "combat_retreat", "meal_lock", "meal_kite",
              "extra_hand", "potion"))
          and all(f'define("{k}"' not in cfg for k in (
              "debug_target_log", "hidden_ammo_log", "fixed_speed_log",
              "trident_diag_log", "lock_log", "kite_log", "extra_hand_log")))
    check("71al 1.10.3：任务文案 + [额外条件] 翻译",
          lang_zh["task.tlm_maid_behavior.smart_combat.desc"] == "女仆会根据目标选择合适的武器战斗"
          and lang_zh["task.tlm_maid_behavior.general_combat.desc"] == "女仆会协助攻击敌对目标"
          and all(k in lang_zh and k in lang_en for k in (
              "task.tlm_maid_behavior.smart_combat.condition.assault_weapon",
              "task.tlm_maid_behavior.smart_combat.condition.extinguisher",
              "task.tlm_maid_behavior.general_combat.condition.assault_weapon",
              "task.tlm_maid_behavior.general_combat.condition.extinguisher")))
    client_screen = read(SRC / "client" / "MaidBehaviorClient.java")
    cloth_page = read(SRC / "client" / "ClothConfigPage.java")
    check("71am 1.10.4：自动页 + Cloth 可选",
          "IConfigScreenFactory" in client_screen
          and "ConfigurationScreen" in client_screen
          and 'getModFileById("cloth_config")' in client_screen
          and "ConfigBuilder" in cloth_page
          and "setSavingRunnable(MaidBehaviorConfig.SPEC::save)" in cloth_page
          and "MaidBehaviorClient.register" in main_cls
          and "FMLEnvironment.dist == Dist.CLIENT" in main_cls
          and "cloth_config" not in toml)
    check("71an 1.10.6：84 键 + 8 节 + 8 section tooltip，lang 各 191 条",
          cfg.count('.translation("config.tlm_maid_behavior.') == 92
          and sum(1 for k in lang_zh if k.startswith("config.tlm_maid_behavior")) == 191
          and sum(1 for k in lang_en if k.startswith("config.tlm_maid_behavior")) == 191)
    check("71ao 1.10.4：配置 revision + 缓存失效",
          "revision()" in cfg and "bumpRevision" in main_cls
          and "ModConfigEvent.Reloading" in main_cls
          and "MaidBehaviorConfig.revision()" in read(SRC / "ai" / "HealingEffects.java")
          and "revision" in read(SRC / "general" / "GeneralTargeting.java")
          and "onConfigReload" in abstract_dispatch)
    sections = ("general", "pickup", "general_combat", "smart_combat",
                "combat_retreat", "meal", "potion", "debug")
    check("71ap 1.10.5：模组介绍 + 8 section tooltip + 旧 section 注释已换",
          "车万女仆：战斗狂潮" in mod_desc
          and "Maid Behavior Enhanced" in mod_desc
          and all(f"config.tlm_maid_behavior.{s}.tooltip" in lang_zh
                  and f"config.tlm_maid_behavior.{s}.tooltip" in lang_en
                  for s in sections)
          and "Smart Combat (1.9.1)" not in cfg
          and "General Combat (0.8.0)" not in cfg
          and "Maid Behavior -- enhanced" not in cfg)
    enum_keys = (
        "config.tlm_maid_behavior.general.ammo_mode.vanilla",
        "config.tlm_maid_behavior.general.ammo_mode.infinite",
        "config.tlm_maid_behavior.general.ammo_mode.unlimited",
        "config.tlm_maid_behavior.general.follow_gate.off",
        "config.tlm_maid_behavior.general.follow_gate.mixin",
    )
    check("71aq 1.10.6：枚举值中英翻译 + TranslatableEnum + Cloth 名字 provider",
          "implements TranslatableEnum" in cfg
          and cfg.count("getTranslatedName()") >= 2
          and "TranslatableEnum" in cloth_page
          and "setEnumNameProvider" in cloth_page
          and all(k in lang_zh and k in lang_en for k in enum_keys)
          and lang_zh["config.tlm_maid_behavior.general.ammo_mode.unlimited"] == "无限 + 隐藏箭"
          and "原版 / 无限" in lang_zh["config.tlm_maid_behavior.general.ammo_mode.tooltip"]
          and "拦截跟随（Mixin）" in lang_zh["config.tlm_maid_behavior.general.follow_gate.tooltip"])
    check("71ar 1.10.6：自动页节标题 + Cloth 列表校验 + 章节说明",
          "tlm_maid_behavior.configuration.section.tlm.maid.behavior.common.toml.title" in lang_zh
          and "tlm_maid_behavior.configuration.section.tlm.maid.behavior.common.toml.title" in lang_en
          and "setCellErrorSupplier" in cloth_page
          and "ListValueSpec listSpec" in cloth_page
          and "listSpec.testElement" in cloth_page
          and "startTextDescription" in cloth_page
          and "config.tlm_maid_behavior.error.invalid_entry" in lang_zh
          and "config.tlm_maid_behavior.error.invalid_entry" in lang_en)

    def config_keys(text):
        section = None
        found = []
        for line in text.splitlines():
            pushed = re.search(r'\.push\("([^"]+)"\)', line)
            if pushed:
                section = pushed.group(1)
                continue
            if '.pop()' in line:
                section = None
                continue
            defined = re.search(r'^\s*\.define(?:InRange|ListAllowEmpty|List|Enum)?\("([^"]+)"', line)
            if defined and section:
                found.append((section, defined.group(1)))
        return found

    key_pairs = config_keys(cfg)
    key_missing = [f"{s}.{k}" for s, k in key_pairs
                   if f"config.tlm_maid_behavior.{s}.{k}" not in lang_zh
                   or f"config.tlm_maid_behavior.{s}.{k}.tooltip" not in lang_zh
                   or f"config.tlm_maid_behavior.{s}.{k}" not in lang_en
                   or f"config.tlm_maid_behavior.{s}.{k}.tooltip" not in lang_en]
    check("71as 1.10.6：84 键逐键 label + tooltip（中英）",
          len(key_pairs) == 84 and not key_missing,
          f"{len(key_pairs)} {','.join(key_missing[:4])}")

    def field_keys(text):
        section = None
        name = None
        found = {}
        for line in text.splitlines():
            pushed = re.search(r'\.push\("([^"]+)"\)', line)
            if pushed:
                section = pushed.group(1)
            if '.pop()' in line:
                section = None
            assigned = re.match(r"\s*([A-Z][A-Z0-9_]+)\s*=\s*builder", line)
            if assigned:
                name = assigned.group(1)
                continue
            defined = re.search(r'^\s*\.define(?:InRange|ListAllowEmpty|List|Enum)?\("([^"]+)"', line)
            if defined and name:
                found[name] = f"{section}.{defined.group(1)}"
                name = None
        return found

    fields = field_keys(cfg)
    cloth_fields = set(re.findall(r"MaidBehaviorConfig\.([A-Z][A-Z0-9_]+)", cloth_page))
    cloth_missing = sorted(set(fields) - cloth_fields)
    check("71at 1.10.6：Cloth 页覆盖全部 84 个配置字段",
          len(fields) == 84 and not cloth_missing,
          f"{len(fields)} {','.join(cloth_missing[:4])}")
    metadata_src = read(SRC / "MaidBehaviorMetadata.java")
    release_json = json.loads(read(ROOT / "release.json"))
    check("71au 1.10.6：版本常量 / release.json / gradle 三处一致",
          f'MOD_VERSION = "{props.get("mod_version")}"' in metadata_src
          and release_json.get("version") == props.get("mod_version")
          and release_json.get("jar") == f"build/libs/tlm_maid_behavior-{props.get('mod_version')}.jar")
    check("71av 1.10.9：撤退状态绑定实体 + 世界实例（WeakReference）",
          "WeakReference<EntityMaid> owner" in retreat_state
          and "WeakReference<Level> level" in retreat_state
          and "runtime.owner.get() != maid" in retreat_state
          and "runtime.level.get() != maid.level()" in retreat_state
          and "new Runtime(maid, threat)" in retreat_state
          and "maid.level().isClientSide()" in retreat_state)
    check("71aw 1.10.9：ServerStoppedEvent 统一清理 + 死亡清理撤退状态",
          "ServerStoppedEvent" in events
          and "onServerStopped" in events
          and "CombatRetreatState.clearAll()" in events
          and "CombatRetreatState.clear(maid)" in events
          and "GeneralCombatRegistry.clearAll()" in events
          and "SmartCombatRegistry.clearAll()" in events)
    check("71ax 1.10.9：同族静态状态都有 clearAll",
          all("clearAll()" in src for src in (
              retreat_state, potion_assist_state, meal_lock, heal_state,
              kite_state, chain_state))
          and "ACTIVE.clear()" in potion_assist_state
          and "STATES.clear()" in chain_state)
    check("71ay 1.10.9：dispatcher 缓存可清 + 旧目标恢复校验同世界",
          "public int clearAll()" in combat_registry
          and "this.dispatches.clear()" in combat_registry
          and "clearAll()" in general_registry
          and "clearAll()" in smart_registry
          and "lastTarget.level() != maid.level()" in combat_support)
    check("71az 1.10.11：版本三处一致",
          props.get("mod_version") == "1.10.11"
          and 'MOD_VERSION = "1.10.11"' in metadata_src
          and release_json.get("version") == "1.10.11")
    check("71ba 1.10.10：派发 hooks 在 paused 之前的 beforeTick",
          "protected boolean beforeTick(EntityMaid maid)" in abstract_dispatch
          and "if (!beforeTick(maid))" in abstract_dispatch
          and abstract_dispatch.find("if (!beforeTick(maid))")
              > abstract_dispatch.find("protected final void tick")
          and abstract_dispatch.find("if (paused(maid))", abstract_dispatch.find("protected final void tick"))
              > abstract_dispatch.find("if (!beforeTick(maid))"))
    check("71bb 1.10.10：智能战斗检测撤退结束并置一次重算",
          "private boolean retreatWasActive" in smart_dispatch
          and "private boolean postRetreatReplan" in smart_dispatch
          and "retreatWasActive && !retreating" in smart_dispatch
          and "CombatRetreatState.isActive(maid)" in smart_dispatch
          and "this.weaponDirty = true;" in smart_dispatch)
    check("71bc 1.10.10：等待吃饭 / 喝药 / 药水求援结束",
          "ExtraHandState.isActive(maid)" in smart_dispatch
          and "maid.isUsingItem() && MaidFood.isFood(maid, maid.getUseItem())" in smart_dispatch
          and "MealLockState.isActive(maid)" in smart_dispatch
          and "PotionAssistState.isActive(maid)" in smart_dispatch)
    check("71bd 1.10.10：enter / exit 重置撤退重算字段 + 两条诊断日志",
          smart_dispatch.count("this.postRetreatReplan = false;") >= 2
          and smart_dispatch.count("this.retreatWasActive = false;") >= 2
          and "smart post-retreat wait" in smart_dispatch
          and "smart post-retreat replan" in smart_dispatch)
    check("71be 1.10.10：不改既有阈值 / 配置键",
          'defineInRange("melee_switch_range", 4.0' in cfg
          and 'defineInRange("ranged_switch_range", 8.0' in cfg
          and 'defineInRange("weapon_recheck_ticks", 5' in cfg)
    check("71bf 1.10.11：目标为空不消费 pending + 200 tick 超时",
          "REPLAN_TARGET_WAIT_TICKS = 200" in smart_dispatch
          and "if (!this.postRetreatReplan && !this.postTeleportReplan)" in smart_dispatch
          and "if (target == null)" in smart_dispatch
          and "this.replanTargetSince = maid.tickCount;" in smart_dispatch
          and "maid.tickCount - this.replanTargetSince > REPLAN_TARGET_WAIT_TICKS" in smart_dispatch
          and "smart post-retreat wait-target" in smart_dispatch
          and "smart post-retreat replan expired" in smart_dispatch)
    check("71bg 1.10.11：传送 pending + 共用消费冻结",
          "private boolean postTeleportReplan" in smart_dispatch
          and "public void requestTeleportReplan()" in smart_dispatch
          and "isReplanConsuming(maid)" in smart_dispatch
          and "smart post-teleport wait item={}" in smart_dispatch
          and "smart post-teleport replan dist={}" in smart_dispatch)
    check("71bh 1.10.11：teleportToOwner mixin + Registry 只对智能战斗",
          "@Mixin(EntityMaid.class)" in teleport_mixin
          and "teleportToOwner(Lnet/minecraft/world/entity/LivingEntity;)Z" in teleport_mixin
          and "cir.getReturnValueZ()" in teleport_mixin
          and "SmartCombatRegistry.onMaidTeleport" in teleport_mixin
          and "public static void onMaidTeleport(EntityMaid maid)" in smart_registry
          and "instanceof TaskSmartCombat" in smart_registry
          and "REGISTRY.find(maid)" in smart_registry
          and "requestTeleportReplan()" in smart_registry
          and "EntityMaidTeleportMixin" in mixin_json)
    check("71bi 1.10.11：enter / exit 重置传送 pending，fields 不静态",
          smart_dispatch.count("this.postTeleportReplan = false;") >= 3
          and smart_dispatch.count("this.postTeleportWaitLogged = false;") >= 2
          and "private boolean postTeleportReplan;" in smart_dispatch
          and "static Map<" not in smart_dispatch)
    check("71bj 1.10.11：pending 只等目标，不空放 NONE",
          "if (target == null)" in smart_dispatch
          and "this.postRetreatReplan = false;" in smart_dispatch
          and "this.weaponDirty = true;" in smart_dispatch
          and "String dist = String.format" in smart_dispatch
          and "if (teleport)" in smart_dispatch)
    check("72 已知问题记录 1.0.1 食物归还",
          "问题 3" in known_issues and "1.0.1" in known_issues)
    check("73 状态页有 1.1.0 ~ 1.10.11 记录",
          "1.1.0" in current_state and "1.1.1" in current_state
          and "1.1.2" in current_state and "1.2.0" in current_state
          and "1.2.1" in current_state and "1.2.2" in current_state
          and "1.3.0" in current_state and "1.3.1" in current_state
          and "1.3.2" in current_state and "1.3.3" in current_state
          and "1.3.4" in current_state and "1.3.5" in current_state
          and "1.3.6" in current_state and "1.3.7" in current_state
          and "1.3.8" in current_state and "1.3.9" in current_state
          and "1.3.10" in current_state and "1.3.11" in current_state
          and "1.3.12" in current_state and "1.3.13" in current_state
          and "1.3.14" in current_state and "1.3.15" in current_state
          and "1.3.16" in current_state and "1.3.17" in current_state
          and "1.3.18" in current_state
          and "1.4.0" in current_state
          and "1.4.1" in current_state
          and "1.4.2" in current_state
          and "1.4.3" in current_state
          and "1.4.4" in current_state
          and "1.4.5" in current_state
          and "1.4.6" in current_state
          and "1.5.0" in current_state
          and "1.5.1" in current_state
          and "1.5.2" in current_state
          and "1.5.3" in current_state
          and "1.5.4" in current_state
          and "1.5.5" in current_state
          and "1.6.0" in current_state
          and "1.6.1" in current_state
          and "1.6.2" in current_state
          and "1.6.3" in current_state
          and "1.7.0" in current_state
          and "1.7.1" in current_state
          and "1.8.0" in current_state
          and "1.8.1" in current_state
          and "1.8.2" in current_state
          and "1.9.0" in current_state
          and "1.9.1" in current_state
          and "1.9.2" in current_state
          and "1.9.3" in current_state
          and "1.10.1" in current_state
          and "1.10.2" in current_state
          and "1.10.5" in current_state
          and "1.10.6" in current_state
          and "1.10.7" in current_state
          and "1.10.8" in current_state
          and "1.10.9" in current_state
          and "1.10.10" in current_state
          and "1.10.11" in current_state)
    check("74 需求文档已声明覆盖层删除", "覆盖层" in read(ROOT / "docs" / "需求文档.md"))

    jars = sorted((ROOT / "build" / "libs").glob("tlm_maid_behavior-*.jar"))
    if not jars:
        check("75 jar 已构建且含新类（未构建，跳过）", True, "skip")
        check("76 jar 不含已删除类（未构建，跳过）", True, "skip")
        check("77 jar 名为 tlm_maid_behavior-1.10.11（未构建，跳过）", True, "skip")
        check("78 jar 内 toml 已展开（未构建，跳过）", True, "skip")
    else:
        jar = jars[-1]
        zf = zipfile.ZipFile(jar)
        names = zf.namelist()
        want = [
            "META-INF/neoforge.mods.toml",
            "org/ibeet/tlmmaidbehavior/MaidBehaviorMod.class",
            "org/ibeet/tlmmaidbehavior/MaidBehaviorEvents.class",
            "org/ibeet/tlmmaidbehavior/MaidBehaviorExtension.class",
            "org/ibeet/tlmmaidbehavior/registry/ModItems.class",
            "org/ibeet/tlmmaidbehavior/PickupRules.class",
            "org/ibeet/tlmmaidbehavior/ai/AmmoCache.class",
            "org/ibeet/tlmmaidbehavior/ai/AutoAmmo.class",
            "org/ibeet/tlmmaidbehavior/ai/CombatRadius.class",
            "org/ibeet/tlmmaidbehavior/ai/BorrowReturnState.class",
            "org/ibeet/tlmmaidbehavior/ai/BorrowedStack.class",
            "org/ibeet/tlmmaidbehavior/ai/MaidFood.class",
            "org/ibeet/tlmmaidbehavior/ai/MealLockState.class",
            "org/ibeet/tlmmaidbehavior/ai/HealMealState.class",
            "org/ibeet/tlmmaidbehavior/ai/HealMealKiteState.class",
            "org/ibeet/tlmmaidbehavior/ai/HealMealKiteBehavior.class",
            "org/ibeet/tlmmaidbehavior/ai/HealMealBrain.class",
            "org/ibeet/tlmmaidbehavior/ai/MaidChainPickupTask.class",
            "org/ibeet/tlmmaidbehavior/ai/MaidTargetTracker.class",
            "org/ibeet/tlmmaidbehavior/ai/OwnerAssistTracker.class",
            "org/ibeet/tlmmaidbehavior/ai/PickupChainBrain.class",
            "org/ibeet/tlmmaidbehavior/ai/PickupChainState.class",
            "org/ibeet/tlmmaidbehavior/inventory/HiddenAmmoHandler.class",
            "org/ibeet/tlmmaidbehavior/inventory/ExtraHandHandler.class",
            "org/ibeet/tlmmaidbehavior/inventory/ExtraHandHolder.class",
            "org/ibeet/tlmmaidbehavior/ai/ExtraHandMeal.class",
            "org/ibeet/tlmmaidbehavior/ai/ExtraHandState.class",
            "org/ibeet/tlmmaidbehavior/ai/MaidPotion.class",
            "org/ibeet/tlmmaidbehavior/ai/HealingEffects.class",
            "org/ibeet/tlmmaidbehavior/ai/PotionUse.class",
            "org/ibeet/tlmmaidbehavior/ai/PotionAssistState.class",
            "org/ibeet/tlmmaidbehavior/ai/PotionAssistBrain.class",
            "org/ibeet/tlmmaidbehavior/client/ExtraHandRender.class",
            "org/ibeet/tlmmaidbehavior/mixin/client/AnimationManagerMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/client/ConditionalUseMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/client/InnerClassifyMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/client/GeckoLayerMaidHeldMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/client/LayerMaidHeldItemMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/client/YsmUseResolverMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/client/ConditionalSwingMixin.class",
            "org/ibeet/tlmmaidbehavior/general/CombatRetreatBehavior.class",
            "org/ibeet/tlmmaidbehavior/general/CombatRetreatState.class",
            "org/ibeet/tlmmaidbehavior/general/GeneralCombatDispatch.class",
            "org/ibeet/tlmmaidbehavior/general/GeneralCombatRegistry.class",
            "org/ibeet/tlmmaidbehavior/general/GeneralAutoEquip.class",
            "org/ibeet/tlmmaidbehavior/general/MaidCombatTargetTask.class",
            "org/ibeet/tlmmaidbehavior/general/MaidModePositionTask.class",
            "org/ibeet/tlmmaidbehavior/general/MaidFriendlyFireTask.class",
            "org/ibeet/tlmmaidbehavior/general/MaidFriendly.class",
            "org/ibeet/tlmmaidbehavior/general/PotionAssistBehavior.class",
            "org/ibeet/tlmmaidbehavior/general/MaidGuardShieldTask.class",
            "org/ibeet/tlmmaidbehavior/general/ShieldState.class",
            "org/ibeet/tlmmaidbehavior/general/TridentMeleeRange.class",
            "org/ibeet/tlmmaidbehavior/general/ShieldAwareShootTask.class",
            "org/ibeet/tlmmaidbehavior/general/ShieldAwareCrossbowAttack.class",
            "org/ibeet/tlmmaidbehavior/general/FixedProjectileSpeed.class",
            "org/ibeet/tlmmaidbehavior/general/DanmakuSpeed.class",
            "org/ibeet/tlmmaidbehavior/general/GatedTridentTargetTask.class",
            "org/ibeet/tlmmaidbehavior/general/GatedTridentMeleeTask.class",
            "org/ibeet/tlmmaidbehavior/general/MaidGeneralClearStaleTarget.class",
            "org/ibeet/tlmmaidbehavior/general/WeaponMode.class",
            "org/ibeet/tlmmaidbehavior/general/WeaponModes.class",
            "org/ibeet/tlmmaidbehavior/general/WeaponRank.class",
            "org/ibeet/tlmmaidbehavior/general/mode/MeleeMode.class",
            "org/ibeet/tlmmaidbehavior/general/mode/BowMode.class",
            "org/ibeet/tlmmaidbehavior/general/mode/CrossbowMode.class",
            "org/ibeet/tlmmaidbehavior/general/mode/TridentMode.class",
            "org/ibeet/tlmmaidbehavior/general/mode/DanmakuMode.class",
            "org/ibeet/tlmmaidbehavior/mixin/MaidFollowOwnerTaskMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/MaidPickupEntitiesTaskMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/MaidWorkMealTaskMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/MaidHealSelfTaskMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/MealStopGuardMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/MealCompleteMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/EntityMaidArrowInvoker.class",
            "org/ibeet/tlmmaidbehavior/mixin/EntityMaidProjectileMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/EntityMaidHiddenAmmoMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/EntityMaidExtraHandMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/EntityMaidTeleportMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/LivingEntityAccessor.class",
            "org/ibeet/tlmmaidbehavior/mixin/LivingEntityUpdatingUsingItemMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/AmmoPreferenceMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/TaskBowAttackAmmoMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/EntityMaidXpPickupMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/FixedProjectileSpeedMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/ProjectileFixedSpeedMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/DanmakuSpeedMixin.class",
            "org/ibeet/tlmmaidbehavior/mixin/TridentChargeTimeMixin.class",
            "tlm_maid_behavior.mixins.json",
            "org/ibeet/tlmmaidbehavior/general/CombatDispatch.class",
            "org/ibeet/tlmmaidbehavior/general/CombatDispatchRegistry.class",
            "org/ibeet/tlmmaidbehavior/general/CombatDispatchSupport.class",
            "org/ibeet/tlmmaidbehavior/general/AbstractCombatDispatch.class",
            "org/ibeet/tlmmaidbehavior/general/AbstractCombatTargetTask.class",
            "org/ibeet/tlmmaidbehavior/general/BackpackWeapons.class",
            "org/ibeet/tlmmaidbehavior/task/AbstractCombatTask.class",
            "org/ibeet/tlmmaidbehavior/task/TaskSmartCombat.class",
            "org/ibeet/tlmmaidbehavior/task/TaskGeneralCombat.class",
            "org/ibeet/tlmmaidbehavior/task/ICombatTask.class",
            "org/ibeet/tlmmaidbehavior/task/RangedDispatcher.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartCombatDispatch.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartCombatRegistry.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartCombatTargetTask.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartCombatTargeting.class",
            "org/ibeet/tlmmaidbehavior/smart/WeaponCategory.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartWeaponPlan.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartWeaponCandidates.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartWeaponPlanner.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartWeaponSwap.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartWeaponModes.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartPositionTasks.class",
            "org/ibeet/tlmmaidbehavior/smart/SmartTridentMode.class",
            "org/ibeet/tlmmaidbehavior/smart/WaterGatedTridentTargetTask.class",
            "org/ibeet/tlmmaidbehavior/general/WeaponSwap.class",
            "org/ibeet/tlmmaidbehavior/ai/TargetGiveUpMemory.class",
            "org/ibeet/tlmmaidbehavior/client/MaidBehaviorClient.class",
            "org/ibeet/tlmmaidbehavior/client/ClothConfigPage.class",
            "assets/tlm_maid_behavior/textures/item/smart_combat_icon.png",
            "assets/tlm_maid_behavior/textures/item/general_combat_icon.png",
            "assets/tlm_maid_behavior/models/item/smart_combat_icon.json",
            "assets/tlm_maid_behavior/models/item/general_combat_icon.json",
            "assets/tlm_maid_behavior/lang/zh_cn.json",
        ]
        miss = [w for w in want if w not in names]
        check("75 jar 已构建且含保留类", not miss, f"{jar.name} {','.join(miss)}")
        check("71ab 1.10.1 C 档：jar 内图标物品 + 贴图",
              "org/ibeet/tlmmaidbehavior/registry/ModItems.class" in names
              and all(n in names for n in (
                  "assets/tlm_maid_behavior/textures/item/smart_combat_icon.png",
                  "assets/tlm_maid_behavior/textures/item/general_combat_icon.png")))
        check("71aj 1.10.2：jar 含三个新类（基类 ×2 + 单遍扫描）",
              all(n in names for n in (
                  "org/ibeet/tlmmaidbehavior/general/AbstractCombatDispatch.class",
                  "org/ibeet/tlmmaidbehavior/general/AbstractCombatTargetTask.class",
                  "org/ibeet/tlmmaidbehavior/general/BackpackWeapons.class")))
        removed_classes = [
            "org/ibeet/tlmmaidbehavior/task/AttackTaskPlus.class",
            "org/ibeet/tlmmaidbehavior/task/RangedAttackTaskPlus.class",
            "org/ibeet/tlmmaidbehavior/task/CrossbowAttackTaskPlus.class",
            "org/ibeet/tlmmaidbehavior/task/DanmakuAttackTaskPlus.class",
            "org/ibeet/tlmmaidbehavior/task/TridentAttackTaskPlus.class",
            "org/ibeet/tlmmaidbehavior/ai/CombatBrainLists.class",
            "org/ibeet/tlmmaidbehavior/ai/TargetFinder.class",
            "org/ibeet/tlmmaidbehavior/ai/MaidClearStaleTarget.class",
            "org/ibeet/tlmmaidbehavior/ai/MaidKeepDistanceTask.class",
            "org/ibeet/tlmmaidbehavior/ai/SmartCombatDispatch.class",
            "org/ibeet/tlmmaidbehavior/ai/DispatchRegistry.class",
            "org/ibeet/tlmmaidbehavior/ai/AutoEquip.class",
            "org/ibeet/tlmmaidbehavior/util/WeaponChecks.class",
            "org/ibeet/tlmmaidbehavior/ai/MovementLease.class",
            "org/ibeet/tlmmaidbehavior/ai/NavigationPriority.class",
            "org/ibeet/tlmmaidbehavior/ai/PickupDebug.class",
            "org/ibeet/tlmmaidbehavior/mixin/MaidPickupEntitiesSensorMixin.class",
            "org/ibeet/tlmmaidbehavior/task/IAutoAmmoTask.class",
            "org/ibeet/tlmmaidbehavior/ai/AbandonRule.class",
            "org/ibeet/tlmmaidbehavior/ai/FollowDiag.class",
            "org/ibeet/tlmmaidbehavior/general/GatedAttackTridentTask.class",
        ]
        present = [w for w in removed_classes if w in names]
        check("76 jar 不含已删除类", not present, ",".join(present))
        check("76b jar 不含 Cloth 类（compileOnly）",
              not any(n.startswith("me/shedaniel/") for n in names))
        check("77 jar 名为 tlm_maid_behavior-1.10.11",
              jar.name == "tlm_maid_behavior-1.10.11.jar", jar.name)
        built_toml = zf.read("META-INF/neoforge.mods.toml").decode("utf-8")
        check("78 jar 内 toml 已展开且版本 1.10.11",
              "${" not in built_toml
              and 'modId="tlm_maid_behavior"' in built_toml
              and 'version="1.10.11"' in built_toml
              and "车万女仆：战斗狂潮" in built_toml
              and "Maid Behavior Enhanced" in built_toml)
        check("79 1.10.11：Mods 显示名称 = TLM Maid Behavior / 中文名 = 车万女仆：战斗狂潮",
              props.get("mod_name") == "TLM Maid Behavior"
              and 'displayName="TLM Maid Behavior"' in built_toml
              and lang_zh.get("config.tlm_maid_behavior.title") == "车万女仆：战斗狂潮")

    print()
    print(f"结果：{passed} PASS / {failed} FAIL（共 {passed + failed} 项）")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
