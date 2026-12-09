# tlm_maid_behavior · 车万女仆：战斗狂潮

Touhou Little Maid（车万女仆）1.21.1 / NeoForge 的附属模组。发布名 **TLM Maid Behavior**，中文名 **车万女仆：战斗狂潮**。

**1.0.0 起不再覆盖 TLM 的 5 个战斗任务**：`attack` / `ranged_attack` / `crossbow_attack` /
`danmaku_attack` / `trident_attack` 全部回到 TLM 原版行为。本模组现在只提供：

- **「通用战斗」** `tlm_maid_behavior:general_combat`：七级索敌 / 可配置特殊·远程目标 /
  无冷却盾（2 / 8 / 5~8，最短 8t，32+16n 武器窗口，特殊目标 ≤2 强举）/ 弓 / 弩 / 三叉戟 /
  御币统一 8~12 站位（`ranged_min_range` / `ranged_max_range`）/ 三叉戟 85% 内近战（进入即取消蓄力）/ 友军弹道 / 只补不换的补装 /
  空箭袋虚拟箭 + 普通箭不消耗（`[general].ammo_mode` 三态：vanilla / infinite / unlimited，默认 unlimited）。
- **「智能战斗」** `tlm_maid_behavior:smart_combat`（**1.9.0 已实现；1.9.1 阈值 4 / 8；1.9.2 无视线不换武器；1.9.3 多女仆性能 + 2 格取消蓄力；1.10.1 冗余清理 + 任务图标；1.10.2 骨架收敛 + 配置合并**）：六级目标优先级
  （打女仆的 → 打主人的 → 特殊目标 → 上一个目标 → 主人攻击的 → 最近的怪物）；
  **≤4 格近战 / >8 格弓弩 / 4~8 格保持当前**；目标在水中且 8 格外用三叉戟；
  无视线不换主手、只走位追近；安全换手（使用中 / 已装填弩 / 举盾不换）；
  复用通用战斗的盾 / 撤退 / 药水 / 吃饭。
  **1.9.3（已实现、2026-11-11 验收通过）= 多女仆性能优化 + 目标 ≤2 格取消远程蓄力**（`cancel_ranged_draw_range = 2.0`，0 = 关）；
  同类型升级 / 附魔 / 耐久评分 / 类型顺序配置已移出 1.9.3、未排期。
  **1.10.1（2026-11-11，已验收）= 冗余清理 + 任务图标**：通用 / 智能共用 `CombatDispatchRegistry` /
  `CombatDispatchSupport` / `AbstractCombatTask`；两个任务改用自绘图标（原 `材质/` 两张 png 改名进
  `assets/.../textures/item/`，源目录已删除）。
  **1.10.2（2026-11-12，已验收）= 骨架收敛 + 配置合并**：两个 dispatch 共用 `AbstractCombatDispatch`
  （enter / resume / suspend / exit + 盾 + 子行为调度），两个 target task 共用 `AbstractCombatTargetTask`
  （写回 + owner / lastHurt / nearest helper）；通用补装改走 `BackpackWeapons` 单遍扫描；
  配置 **91 → 84 键**（`ammo_mode` 三态、远程站位两键），**旧配置值不迁移、回默认**。
- **非工作 / 全局行为覆盖层**：
  - 跟随门控 mixin（战斗时不启动 follow、不传送）；
  - 1.2.1：跟随模式女仆战斗中**不主动去捡**（拦 `MaidPickupEntitiesTask`；接触吸收不拦）；
  - 1.0.1：拾取只进背包（物品 / 箭，不占主手 / 副手）；
  - 1.2.0：删除 1.1.0~1.1.2 的租约 / 链式拾取（让行、主人中心扫描、priority-1 窗口、
    诊断日志），**捡东西与跟随回到 TLM 原版**；协调问题留到和战斗一起设计；
  - 1.0.1：工作餐 / 治疗餐食物借出后归还（任意背包槽，满则掉脚边）；
  - 1.3.13：所有治疗餐边吃边远离（有危险不跟随、**传送所有治疗餐情况可用**）+
    弓 / 弩 / 三叉戟弹速固定 3.5（弩只通用战斗；烟花火箭不改）；
  - 1.3.14：通用战斗四种远程站位统一 8~12（实际 8~11）；三叉戟蓄力 30→15 tick（全局）；
  - 1.3.15：移除通用战斗三叉戟的 TLM 前后侧移任务，走位改由 `MaidModePositionTask` 统一（8~11 左右侧移）；
  - 1.3.16：三叉戟近战 / 蓄力诊断版（`trident_diag_log`；只加日志，不改行为）；
  - 1.3.17：弹幕**原版曲线整体 +1.0**（近距离 1.6，不是固定值）；三叉戟近战 85%
    （删除 `trident_melee_fraction` 旧配置），目标进入 85% 立即取消蓄力；
  - 1.3.18：御币弹幕改为**原版曲线 +0.6**（近距离 1.2，比 1.3.17 慢）；
  - 1.4.0：**额外手**（1 格隐藏槽，只用于治疗餐；**主/副手治疗餐优先，双手都没有才从背包取 1 个**；
    虚拟 offhand use：副手动画、物品 / 额外手不渲染、32t；药水后续扩展；不进拾取 / GUI）。
  - 1.4.1：额外手吃食物补**面包碎屑**（客户端 `spawnItemParticles`，服务端只播声音；触发条件对齐 vanilla）。
  - 1.4.2：**借出/归还收缩版**——真实手 / 额外手共用一个 `BorrowReturnState`；**借入数量固定 1**；
    家餐保持 TLM 原版；药水接入后再启用非食物检测。
  - 1.4.3：额外手物品在**使用期间**以**缩小 + 偏移**画在副手（不管副手有没有物品，
    `[meal] extra_hand_render`）；同时修「存档女仆读档后消失」（同步数据注册顺序）。
  - 1.4.4：geckolib 吃饭动画优先级——`InnerClassify` 也看到虚拟副手物品（盾不再抢 eat）；
    `virtualUseStack` / `stack` 拆分；主手 hold 在虚拟使用时让路。
  - 1.4.5：额外手使用期间**隐藏真实副手（盾 / 武器）**，只显示缩小的额外手物品
    （`[meal] extra_hand_hide_offhand`，默认开；纯视觉，副手 stack / GUI / 拾取不变）。
  - 1.4.6：**YSM 模型吃饭动画**——装 YSM 时 TLM 走 YSM 自己的动画系统，1.4.4 的 geckolib hook
    不生效；客户端 hook YSM 的 `use_<hand>:<anim>` 解析器，额外手使用期间返回 `use_offhand:eat`
    （`require = 0`；模型自带 `use_offhand:eat` 才有效）。
  - 1.5.0：**通用战斗药水**——自己只在战斗撤退的安全距离用药水（**治疗餐优先，没有治疗餐才用**；
    1.5.0 **不扣物品**）；友方半血时**跑近 4 格**投掷喷溅 / 滞留，**无视敌人（治疗优先）**。
  吃饭 / 喝药已接；讨要 / 偷吃等留给后续批次。
  - 1.5.1：**副手投掷动画**——投掷喷溅 / 滞留药水时播放模型自带的
    `swing_offhand:throwable_potion`（`THROWING` 同步窗口 + `maid.swing` + 客户端条件 hook）；
    TLM geckolib 模型走基础 `maid.animation.json` 兜底。
  - 1.5.2：**友方求援跑位优先级 3**——放到通用战斗总调度（4）前面；
    `GeneralCombatDispatch` 在求援激活时让位，避免 4 号 `navigation.moveTo` 覆盖。
  - 1.5.3：**投掷速度 1.0 / 散布 0**——友方投掷上抬从 0.2 降到 0.1 保持落点；
    求援优先级 **3 → 2**，进一步排到 TLM follow（3）前面。
  - 1.5.4：**友方投掷瞄点 身高/4**——从身体中心（`*0.5`）降到 `*0.25`。
  - 1.5.5：**友方投掷瞄点脚底**——改用 `getBoundingBox().minY`，保留 `+水平*0.1` 重力补偿。
  - 1.6.0：**药水消耗**——普通药水喝：复用 TLM `PotionItemUse`（**扣 1 + 空瓶**）；
    喷溅 / 滞留投出即扣 1、无瓶；`[potion].consume_drink` / `consume_throw` 默认 `true`。
  - 1.6.1：**额外手「用过标记」**（参考 TrashSlot 非即时删除）——用过的物品打 `CUSTOM_DATA`
    标记留在隐藏槽里当垃圾，只在**下一次填槽 / 死亡 / 退出存档**时删；没用过 / 没用完的照旧回背包；
    `ExtraHandState#settleSlot` 统一收口，`BorrowReturnState` 的额外手分支删除。

0.9.0 起 `mod_id`、Java 包（`org.ibeet.tlmmaidbehavior`）、资源命名空间和任务 UID 全部是
`tlm_maid_behavior`。本工程是 2026-11-02 从 `maid_behavior` 0.9.0 克隆改名的独立模组，旧工程已废弃并移入
`废弃项目/`；迁移细节见 [docs/克隆说明.md](docs/克隆说明.md)。

- 计划正本：[docs/新模组-女仆行为增强-计划.md](docs/新模组-女仆行为增强-计划.md)
- 需求：[docs/需求文档.md](docs/需求文档.md)　状态：[docs/当前状态.md](docs/当前状态.md)
- 工作统计（立项到完成）：[docs/工作统计-立项到完成.md](docs/工作统计-立项到完成.md)
- 1.0.0~1.5.5 状态：[docs/当前状态.md](docs/当前状态.md)

## 当前进度

| 里程碑 | 状态 |
|---|---|
| M0 骨架 0.1.0 | ✅ 完成（jar 10,375 B、离线 24/24） |
| M1 索敌覆盖 0.2.0 | ✅ 完成（并入 0.3.0） |
| M2 智能战斗 0.3.0 | ✅ 完成（jar 31,281 B、离线 54/54） |
| M3 跟随门控 mixin 0.4.0 | ✅ 完成（jar 33,874 B、离线 61/61） |
| 0.5.0 通用战斗 + 自动配装 | ✅ 完成（jar 39,572 B、离线 70/70） |
| 0.6.0 弓弩无限弹药 + 远程派发修复 | ✅ 完成（jar 45,661 B、离线 78/78） |
| 0.6.1 ~ 0.7.3 覆盖层迭代 | ✅ 完成（历史，覆盖层已于 1.0.0 删除） |
| **0.8.0 `tlm_` 名称 + 智能战斗置空 + 通用战斗警卫式重做** | ✅ 完成（jar 99,981 B、离线 77/77） |
| **0.9.0 克隆改名 + 幂等 lifecycle + 盾全模式 + 三叉戟近战 + 吃饭** | ✅ 完成（jar 111,671 B、离线 92/92） |
| **0.9.1 目标优先级 + 特殊/远程目标 + 盾重做** | ✅ 完成（jar 118,639 B、离线 101/101，验收通过） |
| **0.9.2 通用战斗远程走位 + 盾参数** | ✅ 完成（jar 118,997 B、离线 102/102，验收通过） |
| **0.9.3 特殊目标近身强制举盾** | ✅ 完成（jar 119,422 B、离线 103/103，验收通过） |
| **1.0.0 删除 5 个任务覆盖 + 死代码清理** | ✅ 完成（jar `tlm_maid_behavior-1.0.0.jar` 87,812 B、离线 78/78；未实机） |
| **1.0.1 拾取只进背包 + 共享移动租约 + 食物归还** | ✅ 完成（jar `tlm_maid_behavior-1.0.1.jar` 104,976 B、离线 90/90；已装团队实例；用户确认空背包进背包、满背包不捡、不再进手；治疗餐正常） |
| **1.1.0 租约重设计（无状态现场判定）** | ✅ 离线完成（jar `tlm_maid_behavior-1.1.0.jar` 100,645 B、离线 90/90；**实机一轮正常进出（`1.1.0-团队实机1`）**，观感待确认） |
| **1.1.1 跟随模式主人中心拾取 + 捡起后 priority 1** | 🧪 M1~M3 完成（jar `tlm_maid_behavior-1.1.1.jar` 106,580 B、离线 95/95）；已装团队实例并跑一轮（`1.1.1-团队实机1`，正常进出），**“捡东西 / 跑向主人来回跑”仍在，待行为打点定位** |
| **1.1.2 诊断版：箭 / XP 开窗口 + `debug_log`** | 🧪 已被 1.2.0 撤销（历史） |
| **1.2.0 删除租约 / 捡东西与跟随恢复 TLM 原版** | 🧪 已构建（jar `tlm_maid_behavior-1.2.0.jar` 98,874 B、离线 95/95）；未装机 |
| **1.2.1 跟随模式战斗中不主动拾取** | ✅ 已验收（jar `tlm_maid_behavior-1.2.1.jar` 100,512 B、离线 98/98；实机一轮 `1.2.1-团队实机1`，用户确认战斗中不走向掉落物、清怪后立即恢复） |
| **1.3.0 ~ 1.3.11 隐藏箭 / 撤退 / meal 锁 / 盾与门控迭代** | ✅ 已完成（各版状态详见状态页；1.3.0 / 1.3.1 / 1.3.5 已实机验收） |
| **1.3.12 去冗余 + L1/L2/L3/L4** | 🧪 已实现（jar `tlm_maid_behavior-1.3.12.jar` 135,500 B、离线 136/136）；实机1：L1/L2/L4 通过，L3「吃治疗餐时传送」已收紧为整段撤退都拦，待复测 |
| **1.3.13 治疗餐边吃边撤离 + 远程弹速 3.5** | ✅ 已实现（jar `tlm_maid_behavior-1.3.13.jar` 147,917 B、离线 146/146）；已装团队实例 + 实机1/2（A 生效；弩 / 弓 / 三叉戟 3.5 已验证；传送已确认正常） |
| **1.3.14 四种远程站位统一 8~12 + 三叉戟蓄力 15t** | ✅ 已实现（jar `tlm_maid_behavior-1.3.14.jar` 149,035 B、离线 148/148）；已装团队实例 + 实机1（启动 / 进世界；站位 / 蓄力待观感） |
| **1.3.15 三叉戟走位统一（移除 TLM 前后侧移）** | ✅ 已实现（jar `tlm_maid_behavior-1.3.15.jar` 147,789 B、离线 149/149）；已装团队实例 + 实机1（`GatedAttackTridentTask` 0 次；站位 / 近战 / 15t 待观感） |
| **1.3.16 三叉戟近战 / 蓄力诊断版** | ✅ 已实现（jar `tlm_maid_behavior-1.3.16.jar` 150,618 B、离线 152/152）；已装团队实例 + 实机1（charge 12/12 = 15t；melee 15/15 命中、无取消） |
| **1.3.17 弹幕原版曲线 +1.0 + 三叉戟 85% + 近战打断蓄力** | ✅ 已实现 + 实机验收通过（jar `tlm_maid_behavior-1.3.17.jar` 152,407 B、离线 157/157；三叉戟取消/近战/未投出） |
| **1.3.18 御币弹幕原版曲线 +0.6** | ✅ 已实现（jar `tlm_maid_behavior-1.3.18.jar` 152,407 B、离线 157/157）；已装团队实例 + 实机1 验收通过（`1.3.18-团队实机1`；+0.6 生效） |
| **1.4.0 额外手（治疗餐专用）** | ✅ 已实现（jar `tlm_maid_behavior-1.4.0.jar` 168,346 B、离线 168/168）；已装团队实例 + 实机1（14 轮 / 0 Mixin failed / 0 ERROR；主逻辑正常，**面包碎屑缺失**）；见 [1.4.0-额外手-计划](docs/1.4.0-额外手-计划.md) |
| **1.4.1 额外手面包碎屑（方案 B）** | ✅ 已实现（jar `tlm_maid_behavior-1.4.1.jar` 168,724 B、离线 169/169）；已装团队实例 + 实机1（7 轮 / `skip-hands` 1 / 0 Mixin failed / 0 ERROR；碎屑观感待确认）；见 [1.4.0-面包碎屑缺失-分析](docs/1.4.0-面包碎屑缺失-分析.md) |
| **1.4.2 借出/归还“收缩版”** | ✅ 已实现 + 实机验收通过（jar `tlm_maid_behavior-1.4.2.jar` 170,593 B、离线 172/172；实机2：真实手 `cooked_meef` `skip-hands` 1、额外手 4 轮、0 ERROR）；`BorrowReturnState` **一个状态机**统一工作餐 / 治疗餐 / 额外手归还；**借入数量固定 1**；家餐不接；药水接入后再启用非食物检测；见 [1.4.2-借出归还收缩-设计](docs/1.4.2-借出归还收缩-设计.md) |
| **1.4.3 额外手渲染 + 存档女仆消失修复** | ✅ 已实现（jar `tlm_maid_behavior-1.4.3.jar` 177,614 B、离线 179/179）；实机1/2 已跑（21 + 22 轮额外手 / 0 Mixin failed / 0 本模组 ERROR / 0 读档异常；**原存档女仆还在、旧版模型正常**；geckolib 吃饭动画已补，观感待确认）；`defineId` 移进 `EntityMaid.<clinit>`；渲染为纯客户端（缩小 + 偏移，开关 `[meal] extra_hand_render`）；见 [1.4.3-额外手渲染-计划](docs/1.4.3-额外手渲染-计划.md) |
| **1.4.4 geckolib 动画优先级** | ✅ 已实现（jar `tlm_maid_behavior-1.4.4.jar` 180,285 B、离线 181/181）；实机1 已跑（11 轮 / 0 Mixin failed / 0 本模组 ERROR / 0 读档异常；**用户确认副手盾 + 主手剑播 eat、空副手 eat、停止后正常站姿**；旧版 bedrock 待确认，代码路径未变）；`InnerClassify` 看虚拟副手物品（盾不再抢 `use_offhand:eat`）、`virtualUseStack`/`stack` 拆分、主手 hold 让路；见 [1.4.3-geckolib吃饭动画-分析](docs/1.4.3-geckolib吃饭动画-分析.md) |
| **1.4.5 额外手隐藏真实副手** | ✅ 已实现（jar `tlm_maid_behavior-1.4.5.jar` 180,971 B、离线 182/182）；已装团队实例 + 实机1（4 轮额外手 / 2 `skip-hands` / 0 Mixin failed / 0 本模组 ERROR / 0 读档异常；隐藏观感待确认）；两个 client mixin `@Redirect` `Mob#getOffhandItem`，额外手物品正在画时隐藏真实副手（盾 / 武器）；`[meal] extra_hand_hide_offhand` 默认开；见 [1.4.5-额外手隐藏副手-计划](docs/1.4.5-额外手隐藏副手-计划.md) |
| **1.4.6 YSM 模型吃饭动画** | ✅ 已实现（jar `tlm_maid_behavior-1.4.6.jar` 183,148 B、离线 183/183）；已装团队实例 + 实机1（13 轮额外手 / `ysm-use-name offhand=use_offhand:eat` 2 条 / 0 Mixin failed / 0 本模组 ERROR / 0 读档异常；**用户确认 YSM 抬手 / 进食动画正常**）；`client/YsmUseResolverMixin` 在 YSM 解析器 HEAD 返回 `use_offhand:eat`（`require = 0`，纯客户端）；见 [1.4.6-YSM吃饭动画-计划](docs/1.4.6-YSM吃饭动画-计划.md) |
| **1.5.0 通用战斗药水** | 🧪 已实现（jar `tlm_maid_behavior-1.5.0.jar` 202,979 B、离线 188/188）；**已装团队实例；实机1：自救无反应、友方会跑过去扔但无投掷动作、落点有偏差**（日志当时未开；分析见 [1.5.0-实机1-反馈分析](docs/1.5.0-实机1-反馈分析.md)）；自救只在战斗撤退安全距离（治疗餐优先、无餐才药水、1.5.0 不扣物品）；友方求援 32 格搜索、跑近 4 格投掷、无视敌人 |
| **1.5.1 副手投掷动画** | ✅ 实机1 验收通过（用户确认动画正常；jar `tlm_maid_behavior-1.5.1.jar` 204,903 B、离线 191/191）；投掷喷溅 / 滞留时播放 `swing_offhand:throwable_potion`（`THROWING` 同步窗口 + `maid.swing` + `ConditionalSwingMixin`）；**仅 GeckoLib 模型，旧版 Bedrock / legacy、YSM 不覆盖**；见 [1.5.1-投掷动画-检查](docs/1.5.1-投掷动画-检查.md) |
| **1.5.2 求援优先级 3** | ✅ 实机1 验收通过（用户确认 1~3 正常；jar `tlm_maid_behavior-1.5.2.jar` 204,926 B、离线 191/191）；`PotionAssistBrain` 97 → **3**，`GeneralCombatDispatch` 求援激活时让位，避免 4 号走位覆盖 |
| **1.5.3 投掷速度 / 散布 / 优先级 2** | 🧪 已实现（jar `tlm_maid_behavior-1.5.3.jar` 204,908 B、离线 192/192）；**已装团队实例；实机1 已跑（assist-throw 2 / timeout 0；速度 / 落点 / 优先级待确认）**；友方投掷 `1.0F / 0.0F`、上抬 `0.1`；求援优先级 **3 → 2** |
| **1.5.4 友方投掷瞄点 身高/4** | 🧪 实机1 已跑（assist-throw 7 / timeout 0）；**用户反馈仍偏高 → 1.5.5**；jar `tlm_maid_behavior-1.5.4.jar` 204,911 B；`dy` 从 `*0.5` 改 `*0.25` |
| **1.5.5 友方投掷瞄点脚底** | ✅ 实机1 验收通过（用户确认按现状；jar `tlm_maid_behavior-1.5.5.jar` 204,897 B、离线 193/193）；`dy` 用 `getBoundingBox().minY`；保留 `+水平*0.1` |
| **1.6.0 药水消耗** | ✅ 实机1 验收通过（用户确认 1~3 正常；jar `tlm_maid_behavior-1.6.0.jar` 205,531 B、离线 193/193）；喝药复用 TLM `PotionItemUse`（扣 1 + 空瓶），投掷即扣无瓶 |
| **1.6.1 额外手「用过标记」** | 🧪 已实现（jar `tlm_maid_behavior-1.6.1.jar` 206,280 B、离线 194/194）；**已装团队实例、未实机**；用过的物品打 `CUSTOM_DATA` 标记留槽当垃圾，下一次填槽 / 死亡 / 退出存档时删；没用过 / 没用完的照旧回背包；见 [1.6.1-额外手垃圾槽-设计](docs/1.6.1-额外手垃圾槽-设计.md) |
| **1.6.2 额外手垃圾槽修正** | 🧪 已实现（jar `tlm_maid_behavior-1.6.2.jar` 206,270 B、离线 195/195）；**已装团队实例；实机1 已跑、观察符合预期**（通用战斗下 finish→discard Δ=84/118/755/215 tick，`discard` 与下次 `fill` 同 tick，`load` / `death` 各实测；0 Mixin failed / 0 ERROR）；1.6.1 的垃圾被 `PotionUse.tick` 每 tick 抢先删（`finish` 后下一 tick），改为只在 `use()` 填槽前 settle（排在背包 `extract()` 之后），垃圾真正留到下一次使用 / 死亡 / 读档；语义不变；见 [1.6.2-额外手垃圾槽-修正-设计](docs/1.6.2-额外手垃圾槽-修正-设计.md) |
| **1.6.3 额外手垃圾槽「取到才删」** | ✅ **验收通过（用户 2026-11-06）**；实机1/2 通过（jar `tlm_maid_behavior-1.6.3.jar` 207,319 B、离线 196/196）；实机1：11 次 `discard` 全部与新的 `fill` 同 tick + 1 次 `death`；**实机2 专项：1 次 `skip-hands` + 9 次 `empty`，`discard` = 0（垃圾留了约 810 tick）**；0 Mixin failed / 0 ERROR；`tryStart` 改为「先从背包取到 1 个 → 才 settle 旧垃圾 → 填槽」；见 [1.6.3-额外手垃圾槽-取到才删](docs/1.6.3-额外手垃圾槽-取到才删.md) |
| **1.7.1 垃圾兜底的容器 / 日志修正** | ✅ **验收通过（用户 2026-11-06：2 个碗 + 1 个瓶）**；实机1（jar `tlm_maid_behavior-1.7.1.jar` 211,190 B、离线 209/209）：2 次真实蘑菇煲 + 3 次垃圾吃、药水 1 喝 / 1 投 / 2 垃圾喝 / 1 垃圾投；`empty` 67 → **2** 条并带 `(after 2 empty)`；**碗 / 玻璃瓶只由 TLM 给**、垃圾用 `withoutContainer` 阻断；**补测**：关闭兜底（实机4）垃圾在槽 + `empty` → `trash-use` 0（实证）、真实吃 2 次 + 药水 1 喝 1 投；手来源（实机2，用户确认「只把药水放在她手、背包没药」）2 次 `self-drink` → **手来源实证通过**；见 [当前状态 v1.7.1](docs/当前状态.md) |
| **1.7.0 额外手「垃圾兜底」** | 🧪 已实现（jar `tlm_maid_behavior-1.7.0.jar` 210,332 B、离线 205/205）；**实机1 已跑**（三种形态全部实测：食物 / 喝药 / 投掷垃圾反复可用；真实使用仍消耗；`discard` 5 次全是 load / stale，无一由垃圾使用引起；0 Mixin failed / 0 ERROR；**手来源 / 关闭路径未覆盖**）；没得用时吃 / 喝 / 扔带标记垃圾：**不消耗、不产碗瓶、效果照常**；**投掷也留垃圾**；药水搜索加**手来源**（主手 → 副手 → 背包）；`[meal] trash_fallback` 默认开；见 [1.7.0-垃圾兜底-计划](docs/1.7.0-垃圾兜底-计划.md) |
| **1.9.0 智能战斗核心** | 🧪 已实现（jar `tlm_maid_behavior-1.9.0.jar` 252,867 B、离线 230/230）；**已装团队实例；实机1 已跑（正常退出 / 0 本模组 ERROR；`debug_log=false` 未覆盖智能日志，未验收）**；`smart_combat` 从空壳变真任务：六级目标（打女仆的 → 打主人的 → 特殊目标 → 上一个目标 → 主人攻击的 → 最近的怪物；上一个目标与通用战斗相同）+ 8 格内近战 / 8 格外弓弩 / 目标在水中且 8 格外用三叉戟 + 安全换手；复用盾 / 撤退 / 药水 / 吃饭；见 [1.9.x-智能战斗-计划](docs/1.9.x-智能战斗-计划.md) |
| **1.9.1 智能战斗阈值 4 / 8** | 🧪 已实现（jar `tlm_maid_behavior-1.9.1.jar` 252,950 B、离线 230/230）；**已装团队实例；实机1 已跑（正常退出 / 0 本模组 ERROR；4 / 8 行为生效，未验收）**；`≤4` 格切近战、`>8` 格切弓弩、`4~8` 保持当前类别；三叉戟仍只在 8 格外水中投；删除旧 `melee_range` / `switch_hysteresis`；见 [当前状态 v1.9.1](docs/当前状态.md) |
| **1.9.2 无视线不换武器** | 🧪 已实现（jar `tlm_maid_behavior-1.9.2.jar` 254,397 B、离线 231/231）；**已装团队实例；实机1 已跑（正常退出 / 0 本模组 ERROR；62 条 no-sight 0 换手，AoA 弓实际切换生效；未验收）**；无视线返回 `NO_SIGHT`，不换主手；远程用 `rangedNoSight` 走位追近，重新可见再射；修 1.9.1 的 `11.79 crossbow -> sword -> crossbow` 闪换；见 [当前状态 v1.9.2](docs/当前状态.md) |

## 构建

```powershell
# 人用（优先 JAVA_HOME，回退 %USERPROFILE%\.jdks\temurin-21）
.\build.cmd build --offline

# 在 DSH 沙箱里（不写 %USERPROFILE%\.gradle，改用工程内 .gradle-home）
.\tools\build-offline.cmd clean build
```

产物：`build/libs/tlm_maid_behavior-<版本>.jar`。

## 离线自检

```powershell
python -X utf8 tools\test_offline.py
```

## 依赖

`libs/`（不入库，编译用）：

| 文件 | 来源 |
|---|---|
| `neoforge-21.1.233-joined.jar` | NeoForge 21.1.233 joined 产物（编译基线，见工作区 AGENTS §3.2） |
| `touhoulittlemaid-1.5.3-neoforge+mc1.21.1.jar` | TLM 官方 jar（运行时由实例提供） |
| `mixin-0.8.5.jar` | Mixin（跟随门控 / 弩装填用） |
| `cloth-config-15.0.140-neoforge.jar` | Cloth Config API 15.0.140（1.10.4 可选配置页，compileOnly；原件在 `参考模组/`） |
| `mc/*.jar` | FML bus/loader、Brigadier、DFU、Gson、SLF4J、annotations、dist marker、joml（1.4.3 客户端渲染 mixin 编译用） |

刷新方式：从 `projects/aoa_weapon_compat/libs/` 复制同名文件即可；`cloth-config-15.0.140-neoforge.jar`
从 `参考模组/` 复制；`mc/joml-1.10.5.jar` 从 Gradle 缓存 `org.joml/joml/1.10.5` 复制（本机路径
`%USERPROFILE%\.gradle\caches\modules-2\files-2.1\org.joml\joml\1.10.5\...\joml-1.10.5.jar`）。
