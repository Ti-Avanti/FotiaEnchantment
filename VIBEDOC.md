# FotiaEnchantment · 附魔配置与 AI 写作指南（v1.2.1）

先选事件，确认它提供的目标、方块和数值，再按动作表填写参数。本指南涵盖 162 个触发器、156 个条件和 292 个动作。从旧版升级时，请先安装 v1.2.1 的 JAR，再使用新参数。

[3×3×3 范围挖掘](#mining) · [配置字段](#schema) · [冷却与公式](#rules) · [触发器 162](#triggers) · [条件 156](#conditions) · [直接效果 22](#direct) · [组合效果 270](#combined) · [语言与占位符](#lore) · [完整模板](#templates) · [原版覆盖](#vanilla) · [排错与检查](#checks)

**生成结果** 每个新附魔默认交付一个独立附魔文件和两条语言配置。路径相对于 `plugins/FotiaEnchantment/`，在源码中对应 `src/main/resources/`。给出文件路径和可复制的 YAML。已有语言文件只合并对应 ID，保留其他条目。只在用户要求时改动其他配置或代码。

<a id="mining"></a>
## 一次挖掘 3×3×3

在 `MINE_BLOCK` 下使用 `AREA_BREAK` 和 `radius: 1`。原版负责中心方块，插件在破坏成功后从下一 tick 起处理周围最多 26 格。立方体沿 X、Y、Z 各扩一格，挖墙时靠玩家的一层可能已经是空气。

### 完整工具附魔

下面的镐只在挖石头、深板岩或矿石时发动。即使中心符合条件，周围每格也必须通过动作自己的过滤。`anvil: true` 允许用铁砧应用。文件为 `enchantments/tools/quarry_cube.yml`。

```yaml
id: quarry_cube
enabled: true
curse: false
max-level: 1
rarity: radiant
group: mining
category: tools
applicable-items: [PICKAXE]
conflicts: []
obtain:
  enchanting-table: false
  anvil: true
  villager-trade: false
enchanting-table-weight: 0
codex-pools: {}
effects:
  - trigger: MINE_BLOCK
    cooldown: 0
    conditions:
      - type: event_block_is
        blocks: [STONE, DEEPSLATE, "*_ORE"]
    actions:
      - type: AREA_BREAK
        shape: CUBE
        radius: 1
        allowed-blocks: [STONE, DEEPSLATE, "*_ORE"]
        excluded-blocks: [DEEPSLATE_DIAMOND_ORE]
        excluded-block-groups: [CONTAINERS, SHULKER_BOX]
        same-material: false
        require-correct-tool: true
        max-blocks: 26
```

`lang/zh_cn/enchantments.yml`

```yaml
quarry_cube:
  name: "方域采掘"
  description:
    - "挖掘石头、深板岩或矿石时，连带开采 3×3×3 内符合过滤条件的方块，跳过周围的深层钻石矿石。"
```

`lang/en_us/enchantments.yml`

```yaml
quarry_cube:
  name: "Quarry Cube"
  description:
    - "Mining stone, deepslate or ores also mines eligible blocks in a 3×3×3 cube, sparing nearby deepslate diamond ore."
```

**应用到镐子** 保存配置和语言条目，执行 `/fe reload` 并等待重载成功。拥有 `fotia.enchantment.enchant` 权限的玩家主手拿一把适用的镐，执行 `/fe enchant quarry_cube 1`。管理员也可以用 `/fe give <玩家名> quarry_cube 1` 给在线玩家的主手物品附魔，需要 `fotia.enchantment.give` 权限。两个命令都会检查物品和附魔限制。

### 形状与边界

| 动作 | 半径为 1 时的选择 | 省略半径时 |
| --- | --- | --- |
| `BLOCK_BREAK` | 仅中心，中心已破坏时跳过 | 只选中心 |
| `AREA_BREAK` | `CUBE` 立方体 27 格，`PLANE` 平面 9 格，`TUNNEL` 每层 9 格 | 半径 2，默认形状 `CUBE` |
| `SPHERE_BREAK` | 中心加六个正交邻格，共 7 个位置 | 半径 2，33 个位置 |
| `LINE_BREAK` | 沿世界 Y 轴上下各一格和中心，共 3 个位置 | 半径 2，竖直 5 格 |
| `VEIN_MINE` | 按同材质邻接关系继续搜索，使用 `max-blocks` | 最多额外破坏 16 格 |

- `AREA_*` 的边长为 `2 × radius + 1`。`PLANE` 垂直于玩家朝向，`TUNNEL` 从中心所在平面沿朝向延伸 `depth` 层，默认层数等于边长。俯仰角绝对值大于 45° 时沿竖直方向，否则取水平朝向。半径 1、深度 4 的隧道最多覆盖 36 格。
- `event_block_is.blocks` 只看此次事件的方块。`standing_on_block` 看脚下，`looking_at_block` 看视线。`allowed-blocks` 与 `allowed-block-groups` 取并集，均省略时不限。`excluded-blocks` 和 `excluded-block-groups` 优先。材质可写完整名、前缀 `"OAK_*"` 或后缀 `"*_ORE"`，通配符只能在一端。组名可用 `ORES`（含远古残骸）、`LOGS`（含木头、菌柄与菌核）、`CROPS`、`CONTAINERS`、`SHULKER_BOX`（所有颜色）。过滤同样适用于替换、补种和掉落动作。
- `same-material` 只选与中心同材质的方块，矿脉默认开启，其他动作默认关闭。`require-correct-tool` 默认关闭，开启后检查主手工具能否正确采集，需要时核对工具等级，徒手可采的方块要求工具能加速挖掘。`durability-reserve` 默认为 0，剩余耐久达到保留值时停止额外操作。换工具、切换槽位、跨世界或重载会中止任务。
- `max-blocks` 限制每次动作的成功数。破坏事件中的中心不计入额外破坏数。每格独立检查高度、已加载区块、当前区域、世界边界及已接入的 WorldGuard 保护。破坏走玩家流程，逐格计算掉落与耐久，受保护格会被跳过。额外破坏不会递归展开范围动作，掉落动作仍可响应。
- 全局上限在 `config.yml` 的 `mining.range`。默认 `max-radius: 8`、`max-depth: 32`、`max-blocks: 512`。每个任务每 tick 最多成功处理 `blocks-per-tick: 32` 格，扫描 `checks-per-tick: 512` 个位置，超出部分延后。常规事件检查双手与护甲，`mainhand_is` 只判断主手材质。
- 挖掘和补种会先为每批方块预留动作额度。剩余额度不足时最多连续等待 `max-wait-ticks: 20` 个 tick，设为 0 则立即停止。请确保 `performance.max-effects-per-tick` 足以执行一格方块的全部动作，包括掉落与耐久事件。

**潜行单挖** 保留上面的方块条件，追加以下 `none_of` 条件。潜行只会关闭额外动作。

```yaml
conditions:
  - type: event_block_is
    blocks: [STONE, DEEPSLATE, "*_ORE"]
  - type: none_of
    conditions:
      - type: is_sneaking
```

**矿脉与原木** 下面的 `MINE_ORE` 沿 26 邻域搜索，允许对角连接，仅沿成功破坏的位置扩展。改用 `MINE_BLOCK` 和 `allowed-block-groups: [LOGS]` 可连锁砍树。跨材质连锁必须设置 `same-material: false` 和明确的白名单。

```yaml
effects:
  - trigger: MINE_ORE
    cooldown: 20
    actions:
      - type: VEIN_MINE
        allowed-block-groups: [ORES]
        same-material: true
        skip-player-placed: true
        durability-reserve: 2
        max-blocks: "{level} * 4 + 2"
```

### 掉落与自动拾取

- `BLOCK_ITEM_DROP` 携带实际掉落实体。按顺序执行 `SMELT`、`BONUS_DROP`、`DROP_TELEKINESIS` 时，后一步看到前一步的结果。`allowed-items` 和 `excluded-items` 过滤当前物品，方块过滤看原方块。收集放最后，`DROP_AUTO_PICKUP` 与 `DROP_TELEKINESIS` 任选一个。`overflow: DROP` 将装不下的部分留在原处，`PLAYER` 移至玩家脚边。
- `MINE_BLOCK` 等破坏事件先登记操作，等真实掉落出现再执行。被取消、禁用掉落或没有产出的破坏不会生成额外物品。避免在破坏和掉落阶段重复配置。`HARVEST` 直接处理右键收获列表，例如甜浆果。常规击杀可处理死亡掉落，玩家死亡物品除外。
- `BONUS_DROP` 优先用 `multiplier`。省略时按 `1 + max(0, value)` 计算。`value: 1` 是双倍，`multiplier: 1` 保持原数。倍率不高于 1 时跳过该动作。结果向上取整，每堆不超过最大堆叠。排除项按原方块材质判断，`excluded-block-groups: [SHULKER_BOX]` 包含所有颜色。排除只阻止倍增，不阻止挖掘或后续收集。
- `config.yml` 的 `mining.natural-ore-protection.enabled` 默认开启。标记的玩家放置矿石会跳过 `MINE_ORE`、`BLOCK_ITEM_DROP` 和 `BONUS_DROP`。默认记录 `"*_ORE"` 和 `ANCIENT_DEBRIS`。给范围动作加 `skip-player-placed: true` 才会按此记录跳过已标记的位置，未记录的普通石头仍可被破坏。

```yaml
effects:
  - trigger: BLOCK_ITEM_DROP
    conditions:
      - type: chance
        value: 15
    actions:
      - type: SMELT
        recipes: {COBBLESTONE: SMOOTH_STONE}
      - type: BONUS_DROP
        multiplier: 2
        excluded-blocks: [ANCIENT_DEBRIS]
        excluded-block-groups: [SHULKER_BOX]
      - type: DROP_TELEKINESIS
        allowed-items: [SMOOTH_STONE, "*_INGOT"]
        overflow: DROP
```

本例整组共享 15% 概率。只想限制倍增时，把 `conditions` 移到 `BONUS_DROP` 动作内，熔炼和拾取仍按顺序执行。

**过滤别名** `excluded-blocks` 也接受 `exclude-blocks`、`excluded-materials`、`exclude-materials`。`excluded-block-groups` 也接受 `exclude-block-groups`、`excluded-groups`、`exclude-groups`。`SHULKER_BOX` 也可写作 `SHULKER` 或 `SHULKER_BOXES`。

**熔炼映射** `SMELT` 和 `*_AUTO_SMELT` 共用下表。`recipes` 按输入材质新增或覆盖单条映射，未匹配的物品保持原样。转换保留数量，若超出目标物品的单堆上限则跳过。

| 掉落物 | 结果 |
| --- | --- |
| `IRON_ORE`, `DEEPSLATE_IRON_ORE`, `RAW_IRON` | `IRON_INGOT` |
| `GOLD_ORE`, `DEEPSLATE_GOLD_ORE`, `NETHER_GOLD_ORE`, `RAW_GOLD` | `GOLD_INGOT` |
| `COPPER_ORE`, `DEEPSLATE_COPPER_ORE`, `RAW_COPPER` | `COPPER_INGOT` |
| `ANCIENT_DEBRIS` | `NETHERITE_SCRAP` |
| `COBBLESTONE` | `STONE` |
| `COBBLED_DEEPSLATE` | `DEEPSLATE` |
| `SAND`, `RED_SAND` | `GLASS` |
| `CLAY_BALL` | `BRICK` |
| `NETHERRACK` | `NETHER_BRICK` |
| `WET_SPONGE` | `SPONGE` |
| `SEA_PICKLE` | `LIME_DYE` |
| `KELP` | `DRIED_KELP` |
| `BASALT` | `SMOOTH_BASALT` |

<a id="schema"></a>
## 一份文件定义一个附魔

按 `enchantments/<分类>/<id>.yml` 放置文件。插件读取根目录和下一层目录中的 `.yml`。更深路径不参与这次扫描。常用分类为 `melee` 近战、`ranged` 远程、`armor` 护甲、`tools` 工具、`universal` 通用。文件根级直接写 `id` 和其他字段。语言文件才以附魔 ID 作外层键。

| 字段 | 类型、默认值与写法 |
| --- | --- |
| `id` | 唯一的小写标识，推荐小写英文、数字和下划线。缺省取文件名去扩展名，加载时转小写。同步检查其他分类是否重名。 |
| `enabled` / `curse` | 布尔值，默认分别为 `true` / `false`。诅咒标记不自动生成负面动作。 |
| `max-level` | 整数，默认 1，最小 1。 |
| `rarity` | 取 `rarity.yml` 的键。内置 `dustlight`, `moonlit`, `radiant`, `aureate`, `divine`。 |
| `group` | 取 `groups.yml` 的键。内置 `fire`, `ice`, `lightning`, `defensive`, `offensive`, `utility`, `movement`, `mining`。同时检查组内 `max-per-item` 与 `limits.yml`。 |
| `category` | 建议与目录一致。未写时可从一级子目录推断。 |
| `applicable-items` | 必填非空字符串列表。可混用类别和具体 Bukkit 物品名。全部物品只写 `[ALL]`，不可混写。 |
| `conflicts` | 默认 `[]`。仅写已存在或同批新增的自定义 ID，或原版键如 `minecraft:silk_touch`。未定义引用会报告警告。 |
| `obtain` | `enchanting-table`, `anvil`, `villager-trade` 三个布尔开关各默认 `true`。13 份内置配置中仍有 `loot-table`，加载器不读取该开关。 |
| `enchanting-table-weight` | 非负整数，默认 10，附魔台的相对权重。要关闭获取请用对应开关。 |
| `villager-trade-price-range` | 可省略，默认 `[10, 30]`。交易开启时如填写，使用两个整数，最低 ≥ 0 且不高于最高。也可读取 `{min: 10, max: 30}`。交易关闭时建议省略。 |
| `codex-pools` | 星芒魔典池品质 ID 到非负整数权重的映射。只有正权重参与抽取。省略或写成空映射均不进入魔典池。 |
| `effects` | 效果块列表。需要实际效果时至少写一块，每块必须有已注册的 `trigger` 和非空 `actions`。 |

附魔台权重和交易区间新配置请放在根级。兼容旧的 `obtain.enchanting-table-weight` 和 `obtain.villager-trade-price-range`，根级优先。避免旧字段 `item-groups`、`materials`、`enchanting-table.weight`、`codex.enabled`、`codex.weight`。

### 适用物品

- `SWORD`, `AXE`, `PICKAXE`, `SHOVEL`, `HOE` 各含木、石、铁、金、钻石、下界合金六种材质。
- `HELMET`, `CHESTPLATE`, `LEGGINGS`, `BOOTS` 含皮革、锁链、铁、金、钻石、下界合金。头盔还含海龟壳。
- `BOW`, `CROSSBOW`, `TRIDENT`, `FISHING_ROD`, `SHIELD`, `ELYTRA` 各代表同名物品。额外材质要核对目标服务器的 Bukkit 名称并显式列出，例如 `[DIAMOND_PICKAXE, NETHERITE_PICKAXE]`。

### 铁砧合并附魔书

普通铁砧和突破石界面共用以下规则。两个开关都在 `config.yml` 的顶层 `anvil` 下，升级时自动补齐。`obtain.anvil` 仍控制自定义附魔能否通过铁砧获得。

- `anvil.prevent-no-upgrade` 默认 `false`，沿用 Java 版原版机制。满级书或低等级书即使没有提升也可能被消耗。服主可设为 `true`，在没有新增附魔或提升等级时阻止合并，保留物品和经验。
- `anvil.allow-partial-apply` 默认 `true`，沿用原版的部分应用机制。例如给剑使用锋利和保护的混合书，只有锋利生效，整本书都会消耗。设为 `false` 时每条附魔都必须适用，开启无提升保护时每条还必须带来提升。
- 完全不适用的书始终无法合并。两本同级书按 `max-level` 升级。例如 `vanilla/sharpness.yml` 的上限为 X 时，锋利 V + V 得到 VI。

<a id="rules"></a>
## 效果块、冷却与公式

```yaml
effects:
  - trigger: MELEE_ATTACK
    cooldown: 60
    cooldown-levels:
      1: 100
      3: 60
    cooldown-formula: "100 - {level} * 10"
    conditions:
      - type: chance
        value: "{level} * 8"
      - type: target_is_living
    actions:
      - type: DAMAGE_ADD
        value: "{level} * 1.5"
      - type: PARTICLE
        particle: CRIT
        count: 8
        at: TARGET
```

1. 每个效果块一个触发器。块级 `conditions` 只判定一次，失败时跳过整组。动作内的 `conditions` 只限制这一项。省略或写 `[]` 表示不限，同一列表内的条件须全部满足。概率用 `type: chance`。
2. 所有动作条件先判定，再按列表顺序执行通过的动作。参数和 `type` 同级。需要不同冷却时拆分效果块，需要等级解锁时使用 `expression_true`，例如 `"{level} >= 2"`。
3. `cooldown` 默认 0，按玩家、附魔 ID 和效果块序号计时。优先取 `cooldown-levels` 精确值，再取 `cooldown-formula` 四舍五入的非负 tick，最后用固定值。示例中 1、2、3 级分别为 100、80、60 tick。`cooldown-group` 让同一玩家不同效果块或附魔共享冷却，由先执行的块设置时长。全部动作被条件拦截或主动跳过时不计冷却。已提交的分批任务按提交时计。
4. 常规事件扫描双手和护甲。`HOLD` 仅检查主手，`WEAR` 按护甲槽检查。`item_*` 判断事件物品，可能与附魔来源不同。已接入 WorldGuard 时会检查玩家所在位置的 `fotia-enchant-deny`，范围操作还会逐格检查。
5. `config.yml` 的 `performance.max-effects-per-tick` 默认 50，按通过条件的动作数预留。预算不足时跳过整组。范围动作另受 `mining.range` 限制。通常 20 tick 为 1 秒，2 生命点为 1 颗心。

### 主动技能、换装与内置配置

`INTERACT_BLOCK` 的 `interaction` 默认为 `BLOCK`。`AIR` 只接受主手持物右键空气，`BOTH` 同时接受两类交互。`CHANGE_ARMOR` 的 `armor-change` 默认为 `ANY`，沿用常规装备扫描。`EQUIP` 只检查穿上的物品，`UNEQUIP` 只检查脱下的物品。更换时可依次匹配旧装备与新装备。

示例中右键空气获得临时护盾，二级起额外净化。潜行释放的加速与护盾共用 100 tick 冷却。

```yaml
effects:
  - trigger: INTERACT_BLOCK
    interaction: AIR
    cooldown-group: ward
    cooldown: 100
    actions:
      - {type: SELF_SHIELD, value: "2 * {level}", cap: 8, duration: 60}
      - type: REMOVE_POTION
        potions: [POISON, SLOWNESS]
        conditions:
          - {type: expression_true, expression: "{level} >= 2"}
  - trigger: SNEAK_START
    cooldown-group: ward
    cooldown: 100
    actions:
      - {type: ADD_POTION_SELF, potion: SPEED, duration: 60, amplifier: 0}
```

夜行者和作物祝福直接受益于时间判断和收获逻辑的修复，无需修改 YAML。下表其余七个附魔仅在 `effects` 整个列表与旧版默认值完全匹配时，才在内存中加载修正后的效果。插件会保留磁盘上的原文件。若校验指出自定义写法不兼容，请按下表调整。

| 参考文件 | 实际行为与推荐写法 |
| --- | --- |
| `armor/thorn_nova.yml` | `players_nearby` 用 `min: 2` 要求至少两名其他玩家。`TRUE_DAMAGE` 作用于当前生物目标。 |
| `universal/night_runner.yml` | `time` 解析含首尾的时间段，包括跨午夜的 `"23000-1000"`。 |
| `ranged/frost_arrow.yml`、`ranged/piercing_gust.yml` | 按弓、弩实际伤害事件分别处理加伤。贯风按远离射手的方向击退。 |
| `universal/xp_boost.yml` | `GAIN_XP` 用 `XP_MULTIPLY`，每级增加 25%。 |
| `ranged/homing_arrow.yml` | 发射时开始持续追踪前方符合条件的目标，每 tick 修正一次方向，转向系数 0.68。 |
| `tools/crop_blessing.yml`、`tools/gardener_grace.yml` | 前者倍增 `HARVEST` 的真实收获，后者通过 `BLOCK_AGE_CROP` 增加施肥生长阶段。 |
| `tools/quarry_echo.yml` | `event_block_is` 匹配本次挖掘的方块。 |

### 数值和判断

运行时数值公式支持 `{level}`、触发器的 `{value}` 和 `{alt_value}`、小数、括号与 `+ - * /`。公式用引号包裹。可用 `"{level} * 2 + 1"`，不要调用 `floor()`、`min()` 等函数。`expression_true` 与 `expression_false` 还支持一次顶层比较 `>`、`>=`、`<`、`<=`、`==`、`!=`。无比较时大于 0 为真。多个比较用嵌套条件组合。

固定冷却、等级表、权重、价格和列表数量请使用整数。实际效果的数值参数多支持公式，物品名、标签、布尔值以及 `near_block`、`near_entity_type`、`near_player_count` 的半径等应使用字面量。成品说明在没有事件时渲染，缩放公式优先使用 `{level}`。

```yaml
conditions:
  - type: expression_true
    expression: "{level} >= 2"
  - type: at_least_of
    required: 2
    conditions:
      - type: is_on_ground
      - type: none_of
        conditions:
          - type: is_sneaking
      - type: any_of
        conditions:
          - type: weather
            value: RAIN
          - type: weather
            value: THUNDER
```

<a id="triggers"></a>
## 触发器索引

触发器与动作 ID 沿用大写，条件 ID 沿用小写。表格给出触发时机、底层事件及可用于公式的两个值。示例中 `{alt_value}` 指本次挖掘的方块硬度，只有正硬度时才播放声音。

```yaml
effects:
  - trigger: MINE_BLOCK
    conditions:
      - type: expression_true
        expression: "{alt_value} > 0"
    actions:
      - type: SOUND
        sound: block.stone.break
        at: BLOCK
```

- “目标”指触发器能否提供生物目标。标为“可有”时仍需考虑非生物或已死亡的目标。需要活体时优先选合适的受击或攻击事件，再加 `target_exists` 检查是否有目标。击杀目标往往已经死亡。
- `MELEE_ATTACK` 与 `TAKE_DAMAGE` 的优先级为 `HIGHEST`。`TAKE_DAMAGE` 不提供攻击者，`THORNS` 直接读取事件伤害来源。
- `DODGE`、`BUY_ITEM` 和 `SELL_ITEM` 作为触发器需要主动调用。安装本插件本身不会自动为它们提供闪避、商店买卖事件。同名的 `DODGE`、`HEAL` 和 `SMELT` 在 `actions` 中有独立含义。
- “物品”是 `item_*` 条件可读的上下文物品。箭头表示前者缺失时取后者。它和扫描附魔的装备槽分开处理。首列可直接作为效果块的 `trigger` 字段，创建列表时在前面加短横线和空格。
- `BOW_ATTACK` 与 `CROSSBOW_ATTACK` 在 `HIGH` 阶段修改伤害，使用箭记录的发射武器。玩家射出后切换物品不会把新武器的附魔加到旧箭上。`PROJECTILE_HIT_ENTITY` 提供命中信息，只有伤害事件能修改本次伤害。

### 近战与远程

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: MELEE_ATTACK` | 普通近战命中生物 | `EntityDamageByEntityEvent` | 可有 | 主手 | 最终伤害 / 预计剩余生命，最低 0 |
| `trigger: MELEE_ATTACK_CRITICAL` | 近战下落暴击判定，插件检查脚下支撑、下落、疾跑等状态 | `EntityDamageByEntityEvent` | 可有 | 主手 | 最终伤害 / 1.5 |
| `trigger: MELEE_ATTACK_BEHIND` | 从目标背后近战，方向向量点积小于 -0.5 | `EntityDamageByEntityEvent` | 可有 | 主手 | 最终伤害 / 0 |
| `trigger: MELEE_ATTACK_WHILE_AIRBORNE` | 脚下没有支撑时近战 | `EntityDamageByEntityEvent` | 可有 | 主手 | 最终伤害 / 下落距离 |
| `trigger: MELEE_ATTACK_SWEEP` | 每次横扫伤害 | `EntityDamageByEntityEvent` | 可有 | 主手 | 最终伤害 / 附近生物数 |
| `trigger: MELEE_ATTACK_COMBO` | 连续近战同一目标，超过 3 秒或换目标从 1 重计 | `EntityDamageByEntityEvent` | 可有 | 主手 | 最终伤害 / 连击数 |
| `trigger: BOW_ATTACK` | 弓箭造成伤害 | `EntityDamageByEntityEvent` | 有 | 发射弓 | 最终伤害 / 射手与箭的距离 |
| `trigger: CROSSBOW_ATTACK` | 弩箭造成伤害 | `EntityDamageByEntityEvent` | 有 | 发射弩 | 最终伤害 / 射手与箭的距离 |
| `trigger: TRIDENT_ATTACK` | 投掷的三叉戟造成伤害 | `EntityDamageByEntityEvent` | 可有 | 三叉戟 | 最终伤害 / 与三叉戟的距离 |
| `trigger: BOW_SHOOT` | 射出弓箭 | `EntityShootBowEvent` | — | 发射武器 | 拉弓力度 / 0 |
| `trigger: CROSSBOW_SHOOT` | 发射弩箭 | `EntityShootBowEvent` | — | 发射武器 | 1 / 0 |
| `trigger: TRIDENT_THROW` | 投出三叉戟 | `ProjectileLaunchEvent` | — | 三叉戟 | 1 / 0 |
| `trigger: PROJECTILE_HIT_ENTITY` | 弹射物击中实体，只有生物可作目标 | `ProjectileHitEvent` | 可有 | 主手 | 0 / 射手与弹射物的距离 |
| `trigger: PROJECTILE_HIT_BLOCK` | 弹射物击中方块，可配合方块定位 | `ProjectileHitEvent` | — | 主手 | 1 / 0 |
| `trigger: HEADSHOT` | 弹射物致伤时与目标眼部高度差不超过 0.6 格 | `EntityDamageByEntityEvent` | 可有 | 主手 | 最终伤害 / 0 |
| `trigger: ARROW_BOUNCE` | 箭命中方块且未嵌入，近似反弹判定 | `ProjectileHitEvent` | — | 主手 | 1 / 0 |

### 击杀与助攻

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: KILL` | 击杀生物，目标已死亡 | `EntityDeathEvent` | 可有 | 主手 | 1 / 死者最大生命 |
| `trigger: KILL_PLAYER` | 击杀玩家 | `PlayerDeathEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: KILL_BOSS` | 击杀末影龙或凋灵 | `EntityDeathEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: KILL_STREAK` | 每次击杀统计连杀，死亡或退出时清零 | `EntityDeathEvent` | 可有 | 主手 | 连杀数 / 0 |
| `trigger: ASSIST` | 参与伤害但未取得最后击杀 | `EntityDeathEvent` | 可有 | 主手 | 累计贡献伤害 / 0 |
| `trigger: FIRST_BLOOD` | 插件本次加载后首次记录的玩家击杀玩家 | `PlayerDeathEvent` | 可有 | 主手 | 1 / 0 |

### 受伤与抵挡

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: TAKE_DAMAGE` | 玩家受到任意伤害。没有攻击者目标 | `EntityDamageEvent` | — | 胸甲 → 主手 | 最终伤害 / 预计剩余生命 |
| `trigger: TAKE_ENTITY_DAMAGE` | 实体致伤，直接伤害来源是生物时可取目标 | `EntityDamageByEntityEvent` | 可有 | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: TAKE_PLAYER_DAMAGE` | 玩家或其弹射物致伤，目标为攻击玩家 | `EntityDamageByEntityEvent` | 可有 | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: TAKE_PROJECTILE_DAMAGE` | 弹射物致伤，射手为生物时作为目标 | `EntityDamageByEntityEvent` | 可有 | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: FALL_DAMAGE` | 摔落伤害 | `EntityDamageEvent` | — | 胸甲 → 主手 | 最终伤害 / 下落距离 |
| `trigger: FIRE_DAMAGE` | 火焰接触或燃烧伤害 | `EntityDamageEvent` | — | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: EXPLOSION_DAMAGE` | 实体或方块爆炸伤害 | `EntityDamageEvent` | — | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: POISON_DAMAGE` | 中毒伤害 | `EntityDamageEvent` | — | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: WITHER_DAMAGE` | 凋零伤害 | `EntityDamageEvent` | — | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: DROWNING_DAMAGE` | 溺水伤害 | `EntityDamageEvent` | — | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: VOID_DAMAGE` | 虚空伤害 | `EntityDamageEvent` | — | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: MAGIC_DAMAGE` | MAGIC 类型伤害 | `EntityDamageEvent` | — | 胸甲 → 主手 | 最终伤害 / 0 |
| `trigger: SHIELD_BLOCK` | 格挡时受实体伤害，减免量包含其他减伤 | `EntityDamageByEntityEvent` | 可有 | 副手 → 主手 | 原始伤害 / 原始减最终 |
| `trigger: ARMOR_ABSORB` | 原始伤害大于最终伤害，包含多种减伤来源 | `EntityDamageEvent` | — | 胸甲 → 主手 | 减免量 / 最终伤害 |
| `trigger: DODGE` | 需外部主动调用。内置同名动作只取消事件 | 外部调用 | 可有 | 胸甲 → 主手 | 调用方数值 / 0 |
| `trigger: RESURRECT` | 玩家触发复活事件 | `EntityResurrectEvent` | — | 主手 | 1 / 0 |
| `trigger: NEAR_DEATH` | 预计受伤后生命大于 0 且不超过上限 20% | `EntityDamageEvent` | — | 胸甲 → 主手 | 预计剩余生命 / 最大生命 |

### 死亡、重生与恢复

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: DEATH` | 玩家死亡 | `PlayerDeathEvent` | — | 主手 | 1 / 0 |
| `trigger: RESPAWN` | 玩家重生 | `PlayerRespawnEvent` | — | 主手 | 1 / 0 |
| `trigger: HEAL` | 玩家回复生命事件 | `EntityRegainHealthEvent` | — | 主手 | 回复量 / 当前生命 |
| `trigger: NATURAL_REGEN` | 自然恢复或饱食恢复 | `EntityRegainHealthEvent` | — | 主手 | 回复量 / 当前生命 |
| `trigger: GAIN_ABSORPTION` | 新增伤害吸收药水效果 | `EntityPotionEffectEvent` | — | 主手 | 显示等级 / 持续 tick |

### 挖掘、放置与交互

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: MINE_BLOCK` | 玩家破坏方块，范围挖掘从这里触发 | `BlockBreakEvent` | — | 主手 | 1 / 方块硬度 |
| `trigger: MINE_BLOCK_PROGRESS` | 玩家开始损伤方块，不提供连续进度值 | `BlockDamageEvent` | — | 主手 | 1 / 0 |
| `trigger: MINE_ORE` | 破坏名称以 _ORE 结尾的方块或远古残骸，受自然矿保护限制 | `BlockBreakEvent` | — | 主手 | 1 / 0 |
| `trigger: MINE_DEEPSLATE` | 破坏材料名包含 DEEPSLATE 的方块 | `BlockBreakEvent` | — | 主手 | 1 / 0 |
| `trigger: BLOCK_ITEM_DROP` | 方块生成掉落实体，受自然矿保护限制 | `BlockDropItemEvent` | — | 主手 | 掉落实体数 / 0 |
| `trigger: PLACE_BLOCK` | 放置方块 | `BlockPlaceEvent` | — | 事件物品 | 1 / 0 |
| `trigger: BREAK_SPAWNER` | 破坏刷怪笼 | `BlockBreakEvent` | — | 主手 | 1 / 0 |
| `trigger: INTERACT_BLOCK` | 右键方块，`interaction` 可选 BLOCK、AIR 或 BOTH | `PlayerInteractEvent` | — | 事件物品 | 1 / 0 |

### 种植与养殖

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: HARVEST` | 右键收获，提供实际收获物列表 | `PlayerHarvestBlockEvent` | — | 主手 | 1 / 0 |
| `trigger: HARVEST_TREE` | 破坏名称含 _LOG、_STEM、_WOOD 或 _HYPHAE 的方块 | `BlockBreakEvent` | — | 主手 | 1 / 0 |
| `trigger: BONEMEAL_CROP` | 骨粉施肥，可归属玩家时触发 | `BlockFertilizeEvent` | — | 主手 | 1 / 0 |
| `trigger: PLANT_SEED` | 放置内置列表中的作物、茎或树苗等 | `BlockPlaceEvent` | — | 事件物品 | 1 / 0 |
| `trigger: SHEAR_ENTITY` | 用剪刀剪实体 | `PlayerShearEntityEvent` | 可有 | 主手 | 1 / 1 |
| `trigger: SHEAR_BLOCK` | 手持剪刀右键方块，无需实际产出 | `PlayerInteractEvent` | — | 事件物品 | 1 / 0 |
| `trigger: BREED_ANIMAL` | 玩家繁殖动物 | `EntityBreedEvent` | — | 主手 | 1 / 经验 |
| `trigger: TAME_ANIMAL` | 驯服动物 | `EntityTameEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: MILK_COW` | 拿空桶右键牛 | `PlayerInteractEntityEvent` | 可有 | 事件物品 | 1 / 0 |
| `trigger: COMPOST_ITEM` | 右键堆肥桶，无需等级变化 | `PlayerInteractEvent` | — | 事件物品 | 1 / 0 |

### 合成、工作站与交易

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: CRAFT` | 制作物品 | `CraftItemEvent` | — | 配方产物 | 单份结果数量 / 0 |
| `trigger: SMELT` | 从熔炉提取成品 | `FurnaceExtractEvent` | — | 主手 | 1 / 掉落经验 |
| `trigger: BREW` | 酿造完成时关联窗口中可用的玩家 | `BrewEvent` | — | 主手 | 1 / 0 |
| `trigger: ENCHANT_ITEM` | 附魔台完成附魔 | `EnchantItemEvent` | — | 事件物品 | 所需等级 / 所加附魔最高等级 |
| `trigger: SMITH_ITEM` | 锻造台处理物品 | `SmithItemEvent` | — | 当前槽物品 | 1 / 0 |
| `trigger: GRIND_ITEM` | 点击砂轮输出槽 2 | `InventoryClickEvent` | — | 当前槽物品 | 1 / 0 |
| `trigger: ANVIL_USE` | 点击铁砧输出槽 2 | `InventoryClickEvent` | — | 当前槽物品 | 修复费用 / 0 |
| `trigger: LOOM_USE` | 点击织布机输出槽 3 | `InventoryClickEvent` | — | 当前槽物品 | 1 / 0 |
| `trigger: CARTOGRAPHY_USE` | 点击制图台输出槽 2 | `InventoryClickEvent` | — | 当前槽物品 | 1 / 0 |
| `trigger: STONECUTTER_USE` | 点击切石机输出槽 1 | `InventoryClickEvent` | — | 当前槽物品 | 1 / 0 |
| `trigger: REPAIR_ITEM` | 经验修补事件 | `PlayerItemMendEvent` | — | 事件物品 | 修复量 / 0 |
| `trigger: VILLAGER_TRADE` | 选择交易配方时触发，成交前就可能执行 | `TradeSelectEvent` | — | 主手 | 1 / 0 |
| `trigger: SELL_ITEM` | 外部商店主动传入售卖信息 | 外部调用 | — | 传入物品 | 价格 / 0 |
| `trigger: BUY_ITEM` | 外部商店主动传入购买信息 | 外部调用 | — | 传入物品 | 价格 / 0 |

### 物品与装备事件

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: CONSUME` | 消耗物品 | `PlayerItemConsumeEvent` | — | 事件物品 | 1 / 食物营养值，取不到为 0 |
| `trigger: PICK_UP_ITEM` | 拾取物品 | `EntityPickupItemEvent` | — | 拾取物 | 物品数量 / 0 |
| `trigger: DROP_ITEM` | 玩家丢出物品 | `PlayerDropItemEvent` | — | 丢弃物 | 物品数量 / 0 |
| `trigger: DAMAGE_ITEM` | 物品损耗耐久 | `PlayerItemDamageEvent` | — | 事件物品 | 本次损耗 / 预计剩余耐久 |
| `trigger: ITEM_BREAK` | 物品损坏 | `PlayerItemBreakEvent` | — | 损坏物品 | 1 / 0 |
| `trigger: HOLD_ITEM_CHANGE` | 切换快捷栏槽，物品取新槽 | `PlayerItemHeldEvent` | — | 新快捷槽 | 1 / 0 |
| `trigger: CHANGE_ARMOR` | `armor-change` 可选 ANY、EQUIP、UNEQUIP | `PlayerArmorChangeEvent` | — | 脱下时取旧装备，其他取新装备 | 1 / 0 |
| `trigger: THROW_EGG` | 投鸡蛋 | `ProjectileLaunchEvent` | — | 主手 | 1 / 0 |
| `trigger: THROW_SNOWBALL` | 投雪球 | `ProjectileLaunchEvent` | — | 主手 | 1 / 0 |
| `trigger: THROW_ENDER_PEARL` | 投末影珍珠 | `ProjectileLaunchEvent` | — | 主手 | 1 / 0 |
| `trigger: USE_FIREWORK` | 右键使用烟花火箭，手中物品使用未被拒绝 | `PlayerInteractEvent` | — | 事件物品 | 1 / 0 |
| `trigger: FILL_BUCKET` | 用桶装取 | `PlayerBucketFillEvent` | — | 主手 | 1 / 0 |
| `trigger: EMPTY_BUCKET` | 倒空桶 | `PlayerBucketEmptyEvent` | — | 主手 | 1 / 0 |

### 移动与载具

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: JUMP` | 玩家跳跃 | `PlayerJumpEvent` | — | 主手 | 1 / 0 |
| `trigger: DOUBLE_JUMP` | 非创造、非旁观玩家尝试开启飞行。需具备飞行切换能力 | `PlayerToggleFlightEvent` | — | 主手 | 1 / 0 |
| `trigger: SPRINT_START` | 开始疾跑 | `PlayerToggleSprintEvent` | — | 主手 | 1 / 0 |
| `trigger: SPRINT_STOP` | 结束疾跑 | `PlayerToggleSprintEvent` | — | 主手 | 1 / 0 |
| `trigger: SNEAK_START` | 开始潜行 | `PlayerToggleSneakEvent` | — | 主手 | 1 / 0 |
| `trigger: SNEAK_STOP` | 结束潜行 | `PlayerToggleSneakEvent` | — | 主手 | 1 / 0 |
| `trigger: DEPLOY_ELYTRA` | 开始鞘翅滑翔 | `EntityToggleGlideEvent` | — | 主手 | 1 / 0 |
| `trigger: ELYTRA_BOOST` | 滑翔中右键使用烟花火箭 | `PlayerInteractEvent` | — | 主手 | 1 / 0 |
| `trigger: ELYTRA_GLIDE` | 滑翔中按检查间隔周期触发 | 定时检查 | — | 主手 | 速度向量长度 / 0 |
| `trigger: RIPTIDE` | 发动激流 | `PlayerRiptideEvent` | — | 事件物品 | 1 / 0 |
| `trigger: ENTER_WATER` | 跨格进入液体，判定也包括岩浆 | `PlayerMoveEvent` | — | 主手 | 1 / 0 |
| `trigger: EXIT_WATER` | 跨格离开液体，判定也包括岩浆 | `PlayerMoveEvent` | — | 主手 | 1 / 0 |
| `trigger: SWIM` | 游泳状态下发生位移 | `PlayerMoveEvent` | — | 主手 | 本次移动距离 / 0 |
| `trigger: ENTER_LAVA` | 从非岩浆方块进入岩浆 | `PlayerMoveEvent` | — | 主手 | 1 / 0 |
| `trigger: TELEPORT` | 玩家传送 | `PlayerTeleportEvent` | — | 主手 | 同世界距离，跨世界为 0 / 0 |
| `trigger: ENTER_VEHICLE` | 进入载具 | `VehicleEnterEvent` | — | 主手 | 1 / 0 |
| `trigger: EXIT_VEHICLE` | 离开载具 | `VehicleExitEvent` | — | 主手 | 1 / 0 |
| `trigger: TOGGLE_FLIGHT` | 切换飞行状态 | `PlayerToggleFlightEvent` | — | 主手 | 1 / 0 |
| `trigger: LAND` | 跨格后脚下有支撑且下落距离超过 0.5 | `PlayerMoveEvent` | — | 主手 | 下落距离 / 0 |

### 状态与经验

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: POTION_EFFECT` | 新增药水效果，限 ADDED | `EntityPotionEffectEvent` | — | 主手 | 显示等级 / 持续 tick |
| `trigger: LOSE_POTION_EFFECT` | 移除或清空药水效果 | `EntityPotionEffectEvent` | — | 主手 | 1 / 0 |
| `trigger: GAIN_XP` | 获得正数经验，可用 XP_MULTIPLY | `PlayerExpChangeEvent` | — | 主手 | 经验点数 / 0 |
| `trigger: LEVEL_UP` | 经验等级上升 | `PlayerLevelChangeEvent` | — | 主手 | 新等级 / 旧等级 |
| `trigger: GAIN_HUNGER` | 饥饿值上升 | `FoodLevelChangeEvent` | — | 主手 | 增加量 / 新饥饿值 |
| `trigger: LOSE_HUNGER` | 饥饿值下降 | `FoodLevelChangeEvent` | — | 主手 | 减少量 / 新饥饿值 |
| `trigger: CATCH_FIRE` | 玩家着火 | `EntityCombustEvent` | — | 主手 | 1 / 事件燃烧时长 |
| `trigger: EXTINGUISH` | 每 5 tick 检测燃烧状态结束 | 定时检查 | — | 主手 | 1 / 0 |
| `trigger: FREEZE` | 玩家受到冰冻伤害 | `EntityDamageEvent` | — | 主手 | 1 / 最终伤害 |

### 钓鱼

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: CAST_ROD` | 抛竿 | `PlayerFishEvent` | — | 主手 | 1 / 0 |
| `trigger: BITE` | 鱼咬钩 | `PlayerFishEvent` | — | 主手 | 1 / 0 |
| `trigger: CATCH_FISH` | 钓获物品，可能同时触发宝藏或垃圾分类 | `PlayerFishEvent` | — | 主手 | 1 / 0 |
| `trigger: CATCH_TREASURE` | 钓到附魔书、弓、钓竿、命名牌、鹦鹉螺壳或鞍 | `PlayerFishEvent` | — | 主手 | 1 / 0 |
| `trigger: CATCH_JUNK` | 钓到内置杂物列表中的物品，如木棍或骨头 | `PlayerFishEvent` | — | 主手 | 1 / 0 |
| `trigger: CATCH_ENTITY` | 钓住实体，若为生物可作目标 | `PlayerFishEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: REEL_IN` | 收竿，限 REEL_IN 状态 | `PlayerFishEvent` | — | 主手 | 1 / 0 |
| `trigger: HOOK_IN_GROUND` | 鱼钩落入方块，限 IN_GROUND 状态 | `PlayerFishEvent` | — | 主手 | 1 / 0 |

### 实体交互

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: ENTITY_TARGET_ME` | 实体将玩家设为目标，来源生物可作目标 | `EntityTargetLivingEntityEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: ENTITY_SPAWN_NEAR` | 16 格内生成实体，生成的生物可作目标 | `EntitySpawnEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: COLLIDE_WITH_ENTITY` | 每 5 tick 在各轴 1.5 格内近似检测生物接触，带 500 毫秒限制 | 定时检查 | 可有 | 主手 | 1 / 0 |
| `trigger: LEASH_ENTITY` | 给实体拴绳 | `PlayerLeashEntityEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: UNLEASH_ENTITY` | 玩家解开拴绳，取 6 格内首个玩家 | `EntityUnleashEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: INTERACT_ENTITY` | 右键实体，若为生物可作目标 | `PlayerInteractEntityEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: MOUNT_ENTITY` | 骑上实体，生物坐骑可作目标 | `EntityMountEvent` | 可有 | 主手 | 1 / 0 |
| `trigger: DISMOUNT_ENTITY` | 离开坐骑，生物坐骑可作目标 | `EntityDismountEvent` | 可有 | 主手 | 1 / 0 |

### 环境与服务器

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: CHANGE_BIOME` | 跨格进入不同群系 | `PlayerMoveEvent` | — | 主手 | 1 / 0 |
| `trigger: CHANGE_WORLD` | 切换世界 | `PlayerChangedWorldEvent` | — | 主手 | 1 / 0 |
| `trigger: LIGHTNING_STRIKE_NEAR` | 64 格内出现雷击 | `LightningStrikeEvent` | — | 主手 | 雷击距离 / 0 |
| `trigger: WIN_RAID` | 袭击获胜者。获胜名单为空时取中心 96 格内玩家 | `RaidFinishEvent` | — | 主手 | 1 / 0 |
| `trigger: SEND_CHAT` | 玩家发送聊天消息 | `AsyncChatEvent` | — | 主手 | 1 / 0 |
| `trigger: RUN_COMMAND` | 玩家命令预处理阶段 | `PlayerCommandPreprocessEvent` | — | 主手 | 1 / 0 |
| `trigger: JOIN_SERVER` | 玩家加入服务器 | `PlayerJoinEvent` | — | 主手 | 1 / 0 |
| `trigger: LEAVE_SERVER` | 玩家退出服务器 | `PlayerQuitEvent` | — | 主手 | 1 / 0 |
| `trigger: COMPLETE_ADVANCEMENT` | 完成进度 | `PlayerAdvancementDoneEvent` | — | 主手 | 1 / 0 |
| `trigger: ENTER_BED` | 成功上床 | `PlayerBedEnterEvent` | — | 主手 | 1 / 0 |
| `trigger: LEAVE_BED` | 离开床 | `PlayerBedLeaveEvent` | — | 主手 | 1 / 0 |
| `trigger: WAKE_UP` | 同样监听离床，避免与 LEAVE_BED 重复奖励 | `PlayerBedLeaveEvent` | — | 主手 | 1 / 0 |

### 方块与容器

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: BELL_RING` | 玩家敲钟 | `BellRingEvent` | — | 主手 | 1 / 0 |
| `trigger: NOTE_BLOCK_PLAY` | 音符盒播放时取 6 格内最近玩家 | `NotePlayEvent` | — | 主手 | 1 / 音符编号 |
| `trigger: CAULDRON_LEVEL_CHANGE` | 玩家引发炼药锅液面变化 | `CauldronLevelChangeEvent` | — | 主手 | 新液面等级 / 0 |
| `trigger: PRESSURE_PLATE` | 踩压力板 | `PlayerInteractEvent` | — | 主手 | 1 / 0 |
| `trigger: TRIPWIRE` | 触碰绊线 | `PlayerInteractEvent` | — | 主手 | 1 / 0 |
| `trigger: OPEN_CONTAINER` | 打开箱子、木桶、潜影盒、末影箱、漏斗、投掷器或发射器 | `InventoryOpenEvent` | — | 主手 | 1 / 0 |
| `trigger: CLOSE_CONTAINER` | 关闭上述支持的容器 | `InventoryCloseEvent` | — | 主手 | 1 / 0 |

### 持有、穿戴与定时

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: HOLD` | 每 20 tick 仅检查主手 | 定时检查 | — | 主手 | 0 / 0 |
| `trigger: WEAR` | 每 20 tick 分别检查四个护甲槽 | 定时检查 | — | 当前护甲槽 | 0 / 0 |
| `trigger: TIMER_1S` | 每 20 tick 检查双手与护甲 | 定时检查 | — | 主手 | 0 / 0 |
| `trigger: TIMER_5S` | 每 100 tick 检查双手与护甲 | 定时检查 | — | 主手 | 0 / 0 |
| `trigger: TIMER_10S` | 每 200 tick 检查双手与护甲 | 定时检查 | — | 主手 | 0 / 0 |
| `trigger: TIMER_30S` | 每 600 tick 检查双手与护甲 | 定时检查 | — | 主手 | 0 / 0 |
| `trigger: TIMER_60S` | 每 1200 tick 检查双手与护甲 | 定时检查 | — | 主手 | 0 / 0 |
| `trigger: TIMER_CUSTOM` | 读取 config.yml 中的 triggers.timer-custom-interval，未设或非正数时为 200 tick | 定时检查 | — | 主手 | 0 / 0 |

### WorldGuard 区域

| 触发器 YAML | 触发场景 | 事件来源 | 目标 | 物品 | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: ENTER_REGION` | 跨格进入 WorldGuard 区域，需启用集成 | `PlayerMoveEvent` | — | 主手 | 新进入数 / 目的地区域数 |
| `trigger: EXIT_REGION` | 跨格离开 WorldGuard 区域，需启用集成 | `PlayerMoveEvent` | — | 主手 | 离开数 / 目的地区域数 |

<a id="conditions"></a>
## 条件索引

以下各表的最后一列是可复制到 `conditions` 列表的 YAML 流式映射。作为一行列表项时，按层级缩进并加上短横线和空格。无参数表示无需额外字段。给 `is_sneaking` 这类无参数判断取反，用 `none_of` 包裹。

```yaml
conditions:
  - {type: chance, value: 20}
  - {type: none_of, conditions: [{type: is_sneaking}]}
```

- 使用 `value` 表示单个世界、群系、天气、目标附魔、护甲前缀或药水名称。加载器可能把顶层列表转成单段文字，多个候选用 `any_of` 分开写。`conditions` 组合最多嵌套 16 层，每层都要提供列表。
- 物品条件优先检查事件物品，缺失时取主手。手持与穿戴检测可用 `material` 或 `value`，填具体物品名。方块检测依次读 `block`、`material`、`value`。区域检测依次读 `region`、`value`。距离单位为格，附近方块和附近实体查询按轴向范围执行。
- 经济、技能、积分和职业等级条件读取主记分板。`objective` 优先于 `key`，默认项目名同条件 ID。空分数和未创建项目按 0 计，阈值 `value` 默认 0。职业、领地、任务和身份标签判断读取 `tag` 或 `value`，未指定时通常用条件 ID。接入外部系统前先确认数据同步到这些位置。
- `placeholder_*` 有 `objective` 时读取对应分数转成的字符串，否则读取固定文本 `actual`，缺省为空。仅填 `placeholder` 不会自动调用 PlaceholderAPI。`cooldown_ready` 和 `cooldown_active` 检查记分板标签。真正的效果块冷却用 `cooldown` 或 `cooldown_check`。

### 门槛、概率与组合

| 条件 | 判断规则 | YAML 示例 |
| --- | --- | --- |
| `chance` | 按百分比抽取，省略值时通过 | `{type: chance, value: 25}` |
| `random_weight_passed` | 百分比，默认 50。忽略 weight、total | `{type: random_weight_passed, value: 25}` |
| `any_of` | 任一子条件成立 | `{type: any_of, conditions: [{type: is_sneaking}, {type: is_sprinting}]}` |
| `all_of` | 所有子条件成立 | `{type: all_of, conditions: [{type: is_on_ground}, {type: is_sneaking}]}` |
| `none_of` | 无子条件成立，可用作取反 | `{type: none_of, conditions: [{type: is_sneaking}]}` |
| `at_least_of` | 至少通过 required 项，默认 1。amount 无效 | `{type: at_least_of, required: 2, conditions: [{type: in_water}, {type: is_sprinting}, {type: is_swimming}]}` |
| `expression_true` | 数值表达式或一次比较为真，expression 优先于 value | `{type: expression_true, expression: "{level} >= 2"}` |
| `expression_false` | 上述表达式为假 | `{type: expression_false, expression: "{level} == 1"}` |
| `cooldown_check` | 玩家在此附魔内的独立冷却，key 默认 default，value 默认 0 tick。动作执行后记时 | `{type: cooldown_check, key: extra, value: 100}` |
| `cooldown_ready` | 玩家没有该记分板标签。读 tag 或 value，默认 cooldown_active | `{type: cooldown_ready, tag: special_cd}` |
| `cooldown_active` | 玩家有该记分板标签。读 tag 或 value，默认 cooldown_active | `{type: cooldown_active, tag: special_cd}` |
| `trigger_value_above` | 触发器主数值大于阈值，默认 0 | `{type: trigger_value_above, value: 2}` |
| `trigger_value_below` | 触发器主数值小于阈值，默认 0 | `{type: trigger_value_below, value: 10}` |
| `alt_value_present` | 备用数值不为 0。有效的 0 也不通过 | `{type: alt_value_present}` |
| `context_has_block` | 事件提供方块，适合配合 at: BLOCK | `{type: context_has_block}` |
| `context_has_projectile` | 仅检查 ProjectileHitEvent，不含射击或箭伤事件 | `{type: context_has_projectile}` |

### 战斗记录与生命

| 条件 | 判断规则 | YAML 示例 |
| --- | --- | --- |
| `health_below` | 玩家生命百分比低于阈值，须填 value | `{type: health_below, value: 30}` |
| `health_percent_above` | 玩家生命百分比大于阈值，默认 0 | `{type: health_percent_above, value: 75}` |
| `health_percent_below` | 玩家生命百分比小于阈值，默认 100 | `{type: health_percent_below, value: 30}` |
| `health_percent_between` | 玩家生命百分比闭区间，默认 0 到 100 | `{type: health_percent_between, min: 20, max: 60}` |
| `in_combat` | 有伤害无敌帧或最近 5 秒内受过伤，默认 true | `{type: in_combat, value: true}` |
| `last_damage_interval` | 距离上次受伤至少指定 tick，默认 0。无记录时通过 | `{type: last_damage_interval, value: 100}` |
| `not_attacked_for` | 与 last_damage_interval 共用受伤记录，默认 0 tick | `{type: not_attacked_for, value: 200}` |
| `kill_streak` | 连杀数至少达到阈值，默认 0。死亡或退出重置 | `{type: kill_streak, value: 3}` |
| `consecutive_hits` | 对同一目标的记录命中数至少达到阈值，默认 0。换目标重计 | `{type: consecutive_hits, value: 3}` |
| `damage_above` | 当前事件原始伤害大于阈值，默认 0。非伤害事件取触发器主数值 | `{type: damage_above, value: 4}` |
| `damage_below` | 当前事件原始伤害小于阈值，默认 0。非伤害事件同样回退 | `{type: damage_below, value: 6}` |

### 玩家属性

| 条件 | 判断规则 | YAML 示例 |
| --- | --- | --- |
| `xp_level_at_least` | 经验等级至少达到阈值，默认 0 | `{type: xp_level_at_least, value: 10}` |
| `xp_level_below` | 经验等级小于阈值，默认 0 | `{type: xp_level_below, value: 30}` |
| `food_level` | 饥饿值低于指定点数，用 0 到 20 的刻度 | `{type: food_level, value: 8}` |
| `food_percent_above` | 饥饿百分比大于阈值，默认 0 | `{type: food_percent_above, value: 80}` |
| `food_percent_below` | 饥饿百分比小于阈值，默认 100 | `{type: food_percent_below, value: 50}` |
| `saturation_above` | 饱和度大于阈值，默认 0 | `{type: saturation_above, value: 4}` |
| `oxygen_above` | 剩余空气 tick 大于阈值，默认 0 | `{type: oxygen_above, value: 100}` |
| `oxygen_below` | 剩余空气 tick 小于阈值，默认最大空气量 | `{type: oxygen_below, value: 80}` |
| `absorption_above` | 吸收生命点大于阈值，默认 0 | `{type: absorption_above, value: 2}` |
| `armor_points_above` | 护甲值大于阈值，默认 0 | `{type: armor_points_above, value: 10}` |
| `armor_toughness_above` | 护甲韧性大于阈值，默认 0 | `{type: armor_toughness_above, value: 2}` |
| `luck_above` | 幸运值大于阈值，默认 0 | `{type: luck_above, value: 1}` |
| `stat_value_above` | 无需额外参数的 Bukkit 统计值大于阈值。显式填 stat 和 value，读取失败取 0 | `{type: stat_value_above, stat: JUMP, value: 100}` |

### 姿态与移动

| 条件 | 判断规则 | YAML 示例 |
| --- | --- | --- |
| `is_on_ground` | 玩家站在地面 | `{type: is_on_ground}` |
| `is_in_air` | 玩家未着地 | `{type: is_in_air}` |
| `is_falling` | 下落距离为正或 Y 速度小于 -0.08 | `{type: is_falling}` |
| `is_flying` | 正在飞行 | `{type: is_flying}` |
| `is_gliding` | 正在滑翔 | `{type: is_gliding}` |
| `is_swimming` | 正在游泳 | `{type: is_swimming}` |
| `is_sneaking` | 正在潜行 | `{type: is_sneaking}` |
| `is_sprinting` | 正在疾跑 | `{type: is_sprinting}` |
| `is_riding` | 处于载具内 | `{type: is_riding}` |
| `is_climbing` | 所在方块材质名含 LADDER、VINE 或 SCAFFOLDING | `{type: is_climbing}` |
| `is_submerged` | 眼部方块是液体 | `{type: is_submerged}` |
| `is_frozen` | 冰冻 tick 大于 0 | `{type: is_frozen}` |
| `in_water` | 玩家处于水中，默认 true | `{type: in_water, value: true}` |
| `on_fire` | 正在燃烧，默认 true | `{type: on_fire, value: true}` |
| `velocity_above` | 速度向量长度大于阈值，默认 0 | `{type: velocity_above, value: 0.4}` |
| `velocity_below` | 速度向量长度小于阈值，默认 0 | `{type: velocity_below, value: 0.2}` |
| `fall_distance_above` | 下落距离大于阈值，默认 0 | `{type: fall_distance_above, value: 3}` |
| `movement_speed_above` | 移动速度属性大于阈值，默认 0 | `{type: movement_speed_above, value: 0.1}` |

### 物品与装备

| 条件 | 判断规则 | YAML 示例 |
| --- | --- | --- |
| `mainhand_is` | 主手非空且匹配指定材质。省略材质时只查非空 | `{type: mainhand_is, material: DIAMOND_PICKAXE}` |
| `offhand_is` | 副手非空，材质可选 | `{type: offhand_is, material: SHIELD}` |
| `wearing_helmet` | 头部非空，材质可选 | `{type: wearing_helmet, material: DIAMOND_HELMET}` |
| `wearing_chestplate` | 胸部非空，材质可选 | `{type: wearing_chestplate, material: IRON_CHESTPLATE}` |
| `wearing_leggings` | 腿部非空，材质可选 | `{type: wearing_leggings, material: DIAMOND_LEGGINGS}` |
| `wearing_boots` | 脚部非空，材质可选 | `{type: wearing_boots, material: LEATHER_BOOTS}` |
| `wearing_full_set` | 四件护甲都有物品。若填 material 会对每一槽要求相同材质名，建议省略 | `{type: wearing_full_set}` |
| `item_has_lore` | 事件物品具有说明文字，不匹配具体文本 | `{type: item_has_lore}` |
| `item_has_name` | 事件物品有自定义显示名 | `{type: item_has_name}` |
| `item_has_model_data` | 事件物品有自定义模型数据，不比较编号 | `{type: item_has_model_data}` |
| `item_has_custom_data` | 物品的持久数据容器中至少有一个键 | `{type: item_has_custom_data}` |
| `item_durability_above` | 剩余耐久百分比大于阈值，默认 0，仅可损耗物品 | `{type: item_durability_above, value: 60}` |
| `item_durability_below` | 剩余耐久百分比小于阈值，默认 100 | `{type: item_durability_below, value: 15}` |
| `item_has_vanilla_enchant` | 检查物品的 Bukkit 附魔键，可写短名。留空匹配任意附魔 | `{type: item_has_vanilla_enchant, enchant: "minecraft:fortune"}` |
| `item_has_custom_enchant` | 按持久数据键的短名匹配，省略时查任意键。不能用它查序列化数据里的单个附魔 ID | `{type: item_has_custom_enchant, enchant: enchantments}` |
| `inventory_contains` | 背包中该材料总数至少为 amount，默认 1。省略材料时累加全部物品 | `{type: inventory_contains, material: IRON_INGOT, amount: 4}` |
| `inventory_has_space` | 至少一个空槽，不计算可合并的部分堆叠 | `{type: inventory_has_space}` |
| `slot_empty` | 指定槽为空。默认 mainhand，可用 offhand、helmet、chestplate、leggings、boots | `{type: slot_empty, slot: offhand}` |

### 目标

| 条件 | 判断规则 | YAML 示例 |
| --- | --- | --- |
| `target_exists` | 有生物目标 | `{type: target_exists}` |
| `target_is_living` | 与 target_exists 一致，适合防止无目标时回退到玩家 | `{type: target_is_living}` |
| `target_is_player` | 目标为玩家，默认 true。判断非玩家时另加 target_exists | `{type: target_is_player, value: true}` |
| `target_is_monster` | 目标属于 Bukkit Monster | `{type: target_is_monster}` |
| `target_is_boss` | 目标实现 Bukkit Boss | `{type: target_is_boss}` |
| `target_is_tamed` | 目标是已驯服的可驯服生物 | `{type: target_is_tamed}` |
| `target_is_named` | 目标有自定义名称 | `{type: target_is_named}` |
| `target_is_blocking` | 目标玩家正在格挡，默认 true | `{type: target_is_blocking, value: true}` |
| `target_is_sprinting` | 目标玩家正在疾跑，默认 true | `{type: target_is_sprinting, value: true}` |
| `target_on_fire` | 目标正在燃烧 | `{type: target_on_fire}` |
| `target_in_water` | 目标脚部方块是液体，含岩浆 | `{type: target_in_water}` |
| `target_health` | 目标生命百分比闭区间，默认 0 到 100 | `{type: target_health, min: 0, max: 30}` |
| `target_health_percent_above` | 目标生命百分比大于阈值，默认 0 | `{type: target_health_percent_above, value: 60}` |
| `target_health_percent_below` | 目标生命百分比小于阈值，默认 100 | `{type: target_health_percent_below, value: 35}` |
| `target_armor_points` | 护甲值闭区间，默认 0 到整数上限。玩家读取属性，其他生物按装备估算 | `{type: target_armor_points, min: 5, max: 20}` |
| `target_armor_type` | 任意一件护甲材质名以指定前缀和下划线开头 | `{type: target_armor_type, value: DIAMOND}` |
| `target_has_enchant` | 目标双手或护甲携带指定的 Fotia 自定义附魔 | `{type: target_has_enchant, value: windwalker}` |
| `target_potion_effect` | 目标有指定药水效果，填原版短键 | `{type: target_potion_effect, value: speed}` |
| `target_has_permission` | 目标玩家有权限，permission 或 value | `{type: target_has_permission, permission: example.marked}` |
| `target_in_region` | 目标在指定 WorldGuard 区域，省略 ID 时匹配任意区域 | `{type: target_in_region, region: arena}` |
| `target_is_same_world` | 目标与玩家在同一世界 | `{type: target_is_same_world}` |
| `target_line_of_sight` | 玩家能直视目标 | `{type: target_line_of_sight}` |
| `behind_target` | 玩家在目标后半面，默认 true | `{type: behind_target, value: true}` |
| `distance_to_target` | 至目标距离闭区间，默认 0 到整数上限 | `{type: distance_to_target, min: 2, max: 8}` |
| `target_distance_above` | 同世界，距离大于阈值，默认 0 | `{type: target_distance_above, value: 4}` |
| `target_distance_below` | 同世界，距离小于阈值，默认 0 | `{type: target_distance_below, value: 6}` |

### 世界、方块和区域

| 条件 | 判断规则 | YAML 示例 |
| --- | --- | --- |
| `in_world` | 当前世界名匹配，忽略大小写 | `{type: in_world, value: world}` |
| `in_biome` | 当前群系完整键或短名 | `{type: in_biome, value: "minecraft:plains"}` |
| `time` | day 为 0–12299 和 23850–23999，night 为 12300–23849。自定义 0–23999 时间段包含两端，可跨午夜 | `{type: time, value: "23000-1000"}` |
| `weather` | 仅用 CLEAR、RAIN、THUNDER。雷雨优先匹配 THUNDER | `{type: weather, value: RAIN}` |
| `altitude` | 玩家 Y 坐标闭区间，默认整数下限至上限 | `{type: altitude, min: -60, max: 32}` |
| `exposure_to_sky` | 眼部方块 Y 不低于该列最高方块，默认 true | `{type: exposure_to_sky, value: true}` |
| `in_light_level_above` | 玩家所在方块光照大于阈值，默认 0 | `{type: in_light_level_above, value: 10}` |
| `in_light_level_below` | 玩家所在方块光照小于阈值，默认 15 | `{type: in_light_level_below, value: 7}` |
| `moon_phase` | 世界总 tick 除以 24000 的整日数对 8 取余，默认 0 | `{type: moon_phase, value: 0}` |
| `season_is` | 记分板标签 season:winter。也可用 value 指定季节 | `{type: season_is, season: winter}` |
| `event_block_is` | 判断破坏、放置、实际掉落、收获、施肥、交互或弹射物命中的事件方块。无方块时为假。`blocks` 至少填一种材质，支持通配符 | `{type: event_block_is, blocks: [STONE, DEEPSLATE, "*_ORE"]}` |
| `standing_on_block` | 玩家脚下正下方一格，和所挖方块分别判定 | `{type: standing_on_block, block: STONE}` |
| `inside_block` | 玩家脚部所在方块 | `{type: inside_block, block: WATER}` |
| `looking_at_block` | 实时射线命中材质，默认距离 5 | `{type: looking_at_block, block: STONE, distance: 5}` |
| `near_block` | 玩家为中心的立方体内存在指定方块，默认半径 5 | `{type: near_block, block: GOLD_ORE, radius: 2}` |
| `near_entity_type` | 附近有匹配类型的实体，默认半径 8，类型也可写 value | `{type: near_entity_type, entity: ZOMBIE, radius: 6}` |
| `players_nearby` | 附近其他玩家数闭区间，默认半径 10、最少 0、最多整数上限 | `{type: players_nearby, radius: 10, min: 1, max: 4}` |
| `near_player_count` | 附近其他玩家至少 min 人，默认半径 8、最少 1。min 可用 value | `{type: near_player_count, radius: 8, min: 2}` |
| `in_region` | 玩家所在 WorldGuard 区域，省略 ID 时匹配任意区域，未接入时失败 | `{type: in_region, region: mine}` |
| `not_in_region` | 对 in_region 取反，未接入时也会通过 | `{type: not_in_region, region: spawn}` |
| `worldguard_flag_allowed` | 按玩家位置查询 fotia-enchant-deny，未接入时允许。不能任意指定旗标 | `{type: worldguard_flag_allowed}` |
| `in_claim` | 检查玩家记分板标签，默认同 ID | `{type: in_claim, tag: in_claim}` |
| `in_safe_zone` | 检查玩家记分板标签，默认同 ID | `{type: in_safe_zone, tag: in_safe_zone}` |
| `in_pvp_zone` | 检查玩家记分板标签，默认同 ID | `{type: in_pvp_zone, tag: in_pvp_zone}` |

### 外部数据、任务和计分板

| 条件 | 判断规则 | YAML 示例 |
| --- | --- | --- |
| `balance_above` | 主计分板分数大于阈值 | `{type: balance_above, objective: coins, value: 100}` |
| `balance_below` | 主计分板分数小于阈值 | `{type: balance_below, objective: coins, value: 10}` |
| `points_above` | 分数大于阈值 | `{type: points_above, objective: points, value: 10}` |
| `points_below` | 分数小于阈值 | `{type: points_below, objective: points, value: 5}` |
| `job_level_above` | 职业计分项目的分数大于阈值 | `{type: job_level_above, objective: miner, value: 5}` |
| `skill_level_above` | 技能计分项目的分数大于阈值 | `{type: skill_level_above, objective: mining, value: 5}` |
| `mcmmo_level_above` | 读取已同步的计分项目 | `{type: mcmmo_level_above, objective: mc_mining, value: 10}` |
| `aura_skill_level_above` | 读取已同步的计分项目 | `{type: aura_skill_level_above, objective: aura_mining, value: 10}` |
| `has_job` | 玩家具有对应职业标签 | `{type: has_job, tag: "job:miner"}` |
| `quest_active` | 玩家具有任务进行中标签 | `{type: quest_active, tag: "quest:active"}` |
| `quest_completed` | 玩家具有任务完成标签 | `{type: quest_completed, tag: "quest:done"}` |
| `town_role_is` | 玩家具有指定城镇身份标签 | `{type: town_role_is, tag: "town:mayor"}` |
| `lands_role_is` | 玩家具有指定领地身份标签 | `{type: lands_role_is, tag: "lands:owner"}` |
| `placeholder_equals` | 忽略大小写比较文本，expected 也可写 value，默认空串 | `{type: placeholder_equals, objective: stage, expected: "2"}` |
| `placeholder_contains` | 文本包含指定值，区分大小写。expected 或 value 默认空串 | `{type: placeholder_contains, objective: stage, expected: "2"}` |
| `placeholder_greater_than` | 按数值大于比较，转换失败取 0，默认阈值 0 | `{type: placeholder_greater_than, objective: stage, value: 2}` |

### 账号、权限与客户端

| 条件 | 判断规则 | YAML 示例 |
| --- | --- | --- |
| `permission` | 玩家有指定权限节点 | `{type: permission, value: example.mining}` |
| `is_op` | 玩家是管理员 | `{type: is_op}` |
| `is_online_longer_than` | 累计游玩秒数大于阈值，seconds 或 value 默认 0，跨会话累计 | `{type: is_online_longer_than, seconds: 3600}` |
| `has_playtime_above` | 累计游玩秒数大于阈值，默认 0 | `{type: has_playtime_above, value: 7200}` |
| `joined_before` | 检查 hasPlayedBefore，无日期参数 | `{type: joined_before}` |
| `in_permission_group` | 检查 group.vip 权限，group 或 value | `{type: in_permission_group, group: vip}` |
| `has_scoreboard_tag` | 检查记分板标签，可用 value | `{type: has_scoreboard_tag, tag: miner}` |
| `has_advancement` | 已完成指定进度，可用 value | `{type: has_advancement, advancement: "minecraft:story/mine_stone"}` |
| `has_recipe` | 已解锁指定配方，可用 value | `{type: has_recipe, recipe: "minecraft:stone_pickaxe"}` |
| `language_is` | 玩家 locale 的 BCP 47 标签，忽略大小写。可用 value | `{type: language_is, language: zh-CN}` |
| `client_brand_is` | 客户端品牌匹配，忽略大小写。可用 value | `{type: client_brand_is, brand: vanilla}` |
| `ping_above` | 延迟大于阈值，单位毫秒，默认 0 | `{type: ping_above, value: 150}` |
| `ping_below` | 延迟小于阈值，单位毫秒，默认 0 | `{type: ping_below, value: 80}` |
| `blacklist_exempt` | 权限检查，示例为默认节点，可用 value | `{type: blacklist_exempt, permission: fotia.enchantment.blacklist.exempt}` |

<a id="direct"></a>
## 直接效果

每行给出一个合适的触发器、参数默认值、运行要求及可复制到 `actions` 列表的 YAML。`!` 表示应显式填写，`—` 表示不需额外参数。列表中的 `type` 填完整 ID。

| ID | 触发器示例 | 作用与限制 | 参数及默认值 | 动作 YAML |
| --- | --- | --- | --- | --- |
| `XP_MULTIPLY` | `GAIN_XP` | 本次经验点数乘非负倍率，四舍五入，上限 2147483647。10 点经验在二级变 15 点 | `value!` | `{type: XP_MULTIPLY, value: "1 + {level} * 0.25"}` |
| `DAMAGE_ADD` | `MELEE_ATTACK` | 当前伤害事件加上指定点数。负值会降低伤害 | `value!` | `{type: DAMAGE_ADD, value: "{level} * 1.5"}` |
| `DAMAGE_MULTIPLY` | `MELEE_ATTACK` | 当前伤害乘以正倍率，1.2 表示增加 20% | `value!` | `{type: DAMAGE_MULTIPLY, value: 1.2}` |
| `DAMAGE_REDUCE` | `TAKE_DAMAGE` | 按百分比降低本次伤害，25 减少 25%，上限 100 | `value!` | `{type: DAMAGE_REDUCE, value: 25}` |
| `TRUE_DAMAGE` | `MELEE_ATTACK` | 对存活目标直接扣除生命，绕过常规护甲计算，最低 0 | `value!` | `{type: TRUE_DAMAGE, value: 2}` |
| `DODGE` | `TAKE_DAMAGE` | 取消当前可取消事件。概率放在条件里，不会自行发出同名触发器 | — | `{type: DODGE}` |
| `THORNS` | `TAKE_ENTITY_DAMAGE` | 直接伤害来源须为生物，向其反弹当前伤害的指定百分比。箭本身不符合 | `value!` | `{type: THORNS, value: 15}` |
| `ADD_POTION_SELF` | `KILL` | 给玩家药水效果。原版短名或注册键，0 显示为 I | `potion!, duration=100, amplifier=0` | `{type: ADD_POTION_SELF, potion: SPEED, duration: 100, amplifier: 0}` |
| `ADD_POTION_TARGET` | `MELEE_ATTACK` | 对存活目标给药水效果，持续时间至少 1 tick | `potion!, duration=100, amplifier=0` | `{type: ADD_POTION_TARGET, potion: SLOWNESS, duration: 40, amplifier: 0}` |
| `REMOVE_POTION` | `KILL` | 从玩家身上移除指定效果，其余保留 | `potion` 或 `potions` 至少一项 | `{type: REMOVE_POTION, potions: [POISON, SLOWNESS]}` |
| `HEAL` | `KILL` | 恢复玩家正数生命点，上限为最大生命 | `value!` | `{type: HEAL, value: 4}` |
| `LIFESTEAL` | `MELEE_ATTACK` | 恢复触发器主数值的指定百分比。选主数值为伤害的事件 | `value!` | `{type: LIFESTEAL, value: 12}` |
| `SPEED_BOOST` | `WEAR` | 示例使用临时移速百分比。省略 mode 时 value 是速度药水增幅，0 为 I | `value=0, duration=100` | `{type: SPEED_BOOST, mode: PERCENT, value: "{level} * 10", duration: 25}` |
| `LAUNCH` | `MELEE_ATTACK` | 设置存活目标速度。UP 向上，AWAY 远离玩家，TOWARD 朝向玩家 | `value!, direction=UP` | `{type: LAUNCH, value: 0.6, direction: AWAY}` |
| `BONUS_DROP` | `HARVEST` | 按实际收获或掉落堆叠倍增，支持方块和物品筛选，见挖掘章节 | `multiplier` 或 `value` | `{type: BONUS_DROP, multiplier: 2, allowed-items: [SWEET_BERRIES]}` |
| `SMELT` | `BLOCK_ITEM_DROP` | 按物品材质熔炼，优先使用自定义映射 | `recipes={}` | `{type: SMELT, recipes: {COBBLESTONE: SMOOTH_STONE}}` |
| `VEIN_MINE` | `MINE_ORE` | 按 26 邻域连锁，限制成功破坏数。过滤见挖掘章节 | `max-blocks=16, same-material=true` | `{type: VEIN_MINE, max-blocks: 12, allowed-block-groups: [ORES]}` |
| `PARTICLE` | `MINE_BLOCK` | 可用普通粒子或带事件方块数据的方块粒子，数量 1–256 | `particle=CRIT, count=10, offset=0.5, at=TARGET, shape=POINT, radius=2` | `{type: PARTICLE, particle: END_ROD, count: 16, shape: RING, radius: 1.5, at: BLOCK}` |
| `SOUND` | `MINE_BLOCK` | 注册键或枚举名。省略 radius 使用原版传播，指定时限同区域内半径不超过 128 格的听众 | `sound!, volume=1, pitch=1, at=TARGET` | `{type: SOUND, sound: block.amethyst_block.chime, volume: 0.6, pitch: 1.1, at: BLOCK, radius: 12}` |
| `EXPLODE` | `MELEE_ATTACK` | 在目标位置爆炸，无目标时在玩家处。power 必须大于 0 | `power=2, fire=false, break-blocks=false` | `{type: EXPLODE, power: 1.2, fire: false, break-blocks: false}` |
| `LIGHTNING` | `MELEE_ATTACK` | 在目标处真实雷击。连锁衰减只影响额外扣血，详见目标选择 | `damage=0, chain-targets=1` | `{type: LIGHTNING, damage: 2, chain-targets: 3, chain-radius: 4, chain-falloff: 0.6}` |
| `IGNITE_TARGET` | `MELEE_ATTACK` | 点燃存活目标。若已燃烧更久则保留原时长 | `duration=80` | `{type: IGNITE_TARGET, duration: 60}` |

### 位置、药水和百分比移速

- `PARTICLE` 和 `SOUND` 的 `at` 可填 `SELF`、`TARGET`、`BLOCK`、`PROJECTILE`。默认 `TARGET`，缺少生物时回退玩家。实体粒子上移 1 格。`BLOCK` 取事件方块中心，`PROJECTILE` 取发射或命中事件中的弹射物，两者缺少对应对象时跳过。
- 粒子 `POINT` 对三个轴使用 `offset`。`RING` 画水平圆环，`AREA` 铺满水平圆盘，半径 `radius` 为 0–32。`LINE` 从玩家眼睛连到目标。非点状粒子的终点须在同一世界的 128 格内。
- 例如 `block.powder_snow.place` 的下划线属于键名，需保留。旧音效键 `entity.soul_escape` 兼容映射到 `particle.soul_escape`。药水、音效、粒子和物品名应按目标服务器版本确认，方块粒子取事件方块数据。旧版本缺少 `BLOCK_CRUMBLE` 时使用 `BLOCK`，其他需要额外数据的粒子将跳过。
- `SPEED_BOOST` 默认按速度药水处理，读取 `value` 作为从 0 开始的增幅。百分比必须显式写 `mode: PERCENT`。示例每 20 tick 刷新，持续 25 tick，同类临时加成保留较高值。卸下后旧加成会短暂保留，过期后剩余装备可在下一次检查重新生效。
- 仅当 `windwalker` 的整个效果块与旧版内置配置完全一致，插件才在内存中兼容旧的 `HOLD` 规则。自定义配置请明确写出下面的穿戴逻辑。

```yaml
effects:
  - trigger: WEAR
    actions:
      - type: SPEED_BOOST
        mode: PERCENT
        value: "{level} * 10"
        duration: 25
```

<a id="combined"></a>
## 组合效果

[战斗与生命](#combat) · [移动与控制](#motion) · [物品与掉落](#items) · [方块与范围](#blocks)

完整 ID 为 `目标_操作`。只选下表列出的完整组合。示例的 `type` 不需要另配 `target`。每张表先说明共用的选择规则，再逐行列出操作参数和建议触发场景。示例展示单个动作，需放入效果块的 `actions` 列表。

```yaml
effects:
  - trigger: MELEE_ATTACK
    cooldown: 40
    conditions:
      - type: target_exists
    actions:
      - {type: TARGET_SLOW, duration: 40, amplifier: 0}
      - {type: SELF_HEAL, value: 1}
```

### 生物目标的共同规则

| 前缀 | 选择方式 |
| --- | --- |
| `SELF` | 玩家本人。需要独立事件对象的操作如 REFLECT 仍会读取原始目标。 |
| `TARGET` | 当前生物目标。旧配置无筛选且缺少目标时回退玩家，攻击推荐加 `target_exists`。 |
| `PROJECTILE` | 通常取当前生物，`PROJECTILE_HOMING` 可从发射时开始追踪。 |
| `NEARBY_ALLY` | 默认取周围其他玩家，每轴 `radius` 默认 6。 |
| `NEARBY_ENEMY` | 默认取周围非玩家生物，含动物与村民。只选怪物请显式填写 `types: [MONSTER]`。 |

生物操作通常优先读 `value`，再读 `amount`，默认 1。药水时长默认 100 tick，最低 1，未填 `amplifier` 时取 `max(0, int(value) - 1)`。`DAMAGE_MULTIPLY`、`DAMAGE_REDUCE`、`DAMAGE_CAP` 每个动作只改一次当前伤害事件，多目标不会重复叠乘。

**目标过滤** 可给生物组合动作、`TRUE_DAMAGE`、`ADD_POTION_TARGET`、`LAUNCH`、`IGNITE_TARGET`、`LIGHTNING` 和冲击波设置 `target-filter`。`types` 覆盖默认类别，可以混用 `PLAYER`、`MONSTER`、`ANIMAL`、`LIVING`、`ZOMBIE` 等具体类型。附近目标默认排除自身。其余开关默认关闭。队友取玩家记分板队伍，驯服过滤排除所有已驯服生物，视线从施放玩家判定。范围半径上限 64。`sort` 支持 `NEAREST`、`RANDOM`、`LOWEST_HEALTH`，省略则保持原顺序。先筛选、排序，再截取 `max-targets`（省略不限，显式 0–512）。

```yaml
actions:
  - type: NEARBY_ENEMY_SLOW
    radius: 5
    duration: 60
    amplifier: 1
    target-filter:
      types: [MONSTER]
      exclude-self: true
      exclude-tamed: true
      exclude-teammates: true
      require-line-of-sight: true
      sort: NEAREST
      max-targets: 5
```

**连锁** `TARGET_DAMAGE_ADD` 与 `LIGHTNING` 共用 `chain-targets`（含首目标，默认 1，上限 16）、`chain-radius`（从上一目标起算，默认 4，上限 16）和 `chain-falloff`（每跳倍率 0–1，默认 1）。首目标必须通过筛选。后续默认选择最近的未命中目标，最多命中一次，`max-targets` 也会限制总数。雷击本身的原版伤害保持不变。

不要把表中位置或多目标例子整组复制到一个附魔。特别注意对自己造成伤害、对其他玩家施加效果以及传送落点。先限制目标、权限和触发概率。`NEARBY_ALLY_PUSH` 等未列出的拼接形式不在注册表内。

示例只展示一个动作的映射。把它作为列表项时，在 `actions` 下缩进并加上短横线和空格。`!` 表示应显式填写，`←` 表示省略时取该值。各表的操作名需要配合已列出的前缀，复制时使用完整 ID。

例如减伤 25%，直接效果用 `DAMAGE_REDUCE` 和 `value: 25`，组合效果用 `SELF_DAMAGE_REDUCE` 和 `value: 0.25`。直接效果 `TRUE_DAMAGE` 扣生命，组合效果 `TARGET_TRUE_DAMAGE` 走普通伤害流程。

<a id="combat"></a>
### 战斗与生命（90 个组合）

| 操作 | 作用与限制 | 参数及默认值 |
| --- | --- | --- |
| `DAMAGE_ADD` | 对每个选中生物另发一次普通伤害。增加原事件伤害用直接动作 | `value=1` |
| `DAMAGE_MULTIPLY` | 当前伤害乘一次倍率，最低 0 | `value=1` |
| `DAMAGE_REDUCE` | 当前伤害减免一次。0 到 1 按比例，超过 1 按固定点数，1 完全抵消 | `value=1` |
| `TRUE_DAMAGE` | 对选中生物另发普通伤害，受正常伤害流程影响 | `value=1` |
| `HEAL` | 为选中生物恢复生命点，限制在 0 和最大生命之间 | `value=1` |
| `LIFESTEAL` | 每选中一个对象给玩家恢复固定点数，目标不失血 | `value=1` |
| `ABSORB` | 把选中生物的吸收生命提高到至少指定点数 | `value=1` |
| `BLEED` | 立即造成一次普通伤害，之后每隔 interval tick 在 duration 结束前重复。单次至少 1 点，受护甲和无敌帧影响，持续及间隔上限 1200 tick | `value=1, duration=1, interval=20` |
| `POISON` | 施加中毒 | `duration=100, amplifier←value` |
| `WITHER` | 施加凋零 | `duration=100, amplifier←value` |
| `BURN` | 火焰 tick 取原值与配置时长中较大者 | `duration=100` |
| `FREEZE` | 冻结 tick 取原值与配置时长中较大者 | `duration=100` |
| `EXECUTE` | 当前生命不高于阈值时造成生命值加 100 点普通伤害，阈值最小 1 | `value=1` |
| `REFLECT` | 向原事件目标造成固定普通伤害，须有目标。多选会重复命中该目标 | `value=1` |
| `SHIELD` | 将吸收生命提升至 value 与 cap 中较小值，不削减已有更高护盾。duration 为 0 时不计时，正数最长 72000 tick，到期只收回剩余临时部分 | `value=1, cap←value, duration=0` |
| `ARMOR_PIERCE` | 一次普通伤害，无额外穿甲计算 | `value=1` |
| `CRIT_BOOST` | 一次普通伤害，不检测暴击。可用暴击触发器限制 | `value=1` |
| `DAMAGE_CAP` | 把当前伤害事件限制在非负上限内 | `value=1` |

#### `SELF` · 战斗与生命

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `SELF_DAMAGE_ADD` | `MELEE_ATTACK` | `{type: SELF_DAMAGE_ADD, value: 2}` |
| `SELF_DAMAGE_MULTIPLY` | `TAKE_DAMAGE` | `{type: SELF_DAMAGE_MULTIPLY, value: 1.2}` |
| `SELF_DAMAGE_REDUCE` | `TAKE_DAMAGE` | `{type: SELF_DAMAGE_REDUCE, value: 0.25}` |
| `SELF_TRUE_DAMAGE` | `MELEE_ATTACK` | `{type: SELF_TRUE_DAMAGE, value: 2}` |
| `SELF_HEAL` | `KILL` | `{type: SELF_HEAL, value: 2}` |
| `SELF_LIFESTEAL` | `MELEE_ATTACK` | `{type: SELF_LIFESTEAL, value: 2}` |
| `SELF_ABSORB` | `TAKE_DAMAGE` | `{type: SELF_ABSORB, value: 4}` |
| `SELF_BLEED` | `MELEE_ATTACK` | `{type: SELF_BLEED, value: 1}` |
| `SELF_POISON` | `MELEE_ATTACK` | `{type: SELF_POISON, duration: 60, amplifier: 0}` |
| `SELF_WITHER` | `MELEE_ATTACK` | `{type: SELF_WITHER, duration: 40, amplifier: 0}` |
| `SELF_BURN` | `MELEE_ATTACK` | `{type: SELF_BURN, duration: 60}` |
| `SELF_FREEZE` | `MELEE_ATTACK` | `{type: SELF_FREEZE, duration: 100}` |
| `SELF_EXECUTE` | `MELEE_ATTACK` | `{type: SELF_EXECUTE, value: 4}` |
| `SELF_REFLECT` | `TAKE_ENTITY_DAMAGE` | `{type: SELF_REFLECT, value: 2}` |
| `SELF_SHIELD` | `TAKE_DAMAGE` | `{type: SELF_SHIELD, value: 4, cap: 6, duration: 80}` |
| `SELF_ARMOR_PIERCE` | `MELEE_ATTACK` | `{type: SELF_ARMOR_PIERCE, value: 2}` |
| `SELF_CRIT_BOOST` | `MELEE_ATTACK_CRITICAL` | `{type: SELF_CRIT_BOOST, value: 2}` |
| `SELF_DAMAGE_CAP` | `TAKE_DAMAGE` | `{type: SELF_DAMAGE_CAP, value: 6}` |

#### `TARGET` · 战斗与生命

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `TARGET_DAMAGE_ADD` | `MELEE_ATTACK` | `{type: TARGET_DAMAGE_ADD, value: 3, chain-targets: 3, chain-radius: 5, chain-falloff: 0.75}` |
| `TARGET_DAMAGE_MULTIPLY` | `MELEE_ATTACK` | `{type: TARGET_DAMAGE_MULTIPLY, value: 1.2}` |
| `TARGET_DAMAGE_REDUCE` | `MELEE_ATTACK` | `{type: TARGET_DAMAGE_REDUCE, value: 0.25}` |
| `TARGET_TRUE_DAMAGE` | `MELEE_ATTACK` | `{type: TARGET_TRUE_DAMAGE, value: 2}` |
| `TARGET_HEAL` | `MELEE_ATTACK` | `{type: TARGET_HEAL, value: 2}` |
| `TARGET_LIFESTEAL` | `MELEE_ATTACK` | `{type: TARGET_LIFESTEAL, value: 2}` |
| `TARGET_ABSORB` | `MELEE_ATTACK` | `{type: TARGET_ABSORB, value: 4}` |
| `TARGET_BLEED` | `MELEE_ATTACK` | `{type: TARGET_BLEED, value: 2, duration: 60, interval: 20}` |
| `TARGET_POISON` | `MELEE_ATTACK` | `{type: TARGET_POISON, duration: 60, amplifier: 0}` |
| `TARGET_WITHER` | `MELEE_ATTACK` | `{type: TARGET_WITHER, duration: 40, amplifier: 0}` |
| `TARGET_BURN` | `MELEE_ATTACK` | `{type: TARGET_BURN, duration: 60}` |
| `TARGET_FREEZE` | `MELEE_ATTACK` | `{type: TARGET_FREEZE, duration: 100}` |
| `TARGET_EXECUTE` | `MELEE_ATTACK` | `{type: TARGET_EXECUTE, value: 4}` |
| `TARGET_REFLECT` | `MELEE_ATTACK` | `{type: TARGET_REFLECT, value: 2}` |
| `TARGET_SHIELD` | `MELEE_ATTACK` | `{type: TARGET_SHIELD, value: 4}` |
| `TARGET_ARMOR_PIERCE` | `MELEE_ATTACK` | `{type: TARGET_ARMOR_PIERCE, value: 2}` |
| `TARGET_CRIT_BOOST` | `MELEE_ATTACK_CRITICAL` | `{type: TARGET_CRIT_BOOST, value: 2}` |
| `TARGET_DAMAGE_CAP` | `MELEE_ATTACK` | `{type: TARGET_DAMAGE_CAP, value: 6}` |

#### `NEARBY_ENEMY` · 战斗与生命

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `NEARBY_ENEMY_DAMAGE_ADD` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_DAMAGE_ADD, radius: 3, value: 2}` |
| `NEARBY_ENEMY_DAMAGE_MULTIPLY` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_DAMAGE_MULTIPLY, radius: 3, value: 1.2}` |
| `NEARBY_ENEMY_DAMAGE_REDUCE` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_DAMAGE_REDUCE, radius: 3, value: 0.25}` |
| `NEARBY_ENEMY_TRUE_DAMAGE` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_TRUE_DAMAGE, radius: 3, value: 2}` |
| `NEARBY_ENEMY_HEAL` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_HEAL, radius: 3, value: 2}` |
| `NEARBY_ENEMY_LIFESTEAL` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_LIFESTEAL, radius: 3, value: 2}` |
| `NEARBY_ENEMY_ABSORB` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_ABSORB, radius: 3, value: 4}` |
| `NEARBY_ENEMY_BLEED` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_BLEED, radius: 3, value: 1}` |
| `NEARBY_ENEMY_POISON` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_POISON, radius: 3, duration: 60, amplifier: 0}` |
| `NEARBY_ENEMY_WITHER` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_WITHER, radius: 3, duration: 40, amplifier: 0}` |
| `NEARBY_ENEMY_BURN` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_BURN, radius: 3, duration: 60}` |
| `NEARBY_ENEMY_FREEZE` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_FREEZE, radius: 3, duration: 100}` |
| `NEARBY_ENEMY_EXECUTE` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_EXECUTE, radius: 3, value: 4}` |
| `NEARBY_ENEMY_REFLECT` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_REFLECT, radius: 3, value: 2}` |
| `NEARBY_ENEMY_SHIELD` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_SHIELD, radius: 3, value: 4}` |
| `NEARBY_ENEMY_ARMOR_PIERCE` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_ARMOR_PIERCE, radius: 3, value: 2}` |
| `NEARBY_ENEMY_CRIT_BOOST` | `MELEE_ATTACK_CRITICAL` | `{type: NEARBY_ENEMY_CRIT_BOOST, radius: 3, value: 2}` |
| `NEARBY_ENEMY_DAMAGE_CAP` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_DAMAGE_CAP, radius: 3, value: 6}` |

#### `NEARBY_ALLY` · 战斗与生命

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `NEARBY_ALLY_DAMAGE_ADD` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_DAMAGE_ADD, radius: 3, value: 2}` |
| `NEARBY_ALLY_DAMAGE_MULTIPLY` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_DAMAGE_MULTIPLY, radius: 3, value: 1.2}` |
| `NEARBY_ALLY_DAMAGE_REDUCE` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_DAMAGE_REDUCE, radius: 3, value: 0.25}` |
| `NEARBY_ALLY_TRUE_DAMAGE` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_TRUE_DAMAGE, radius: 3, value: 2}` |
| `NEARBY_ALLY_HEAL` | `KILL` | `{type: NEARBY_ALLY_HEAL, radius: 3, value: 2}` |
| `NEARBY_ALLY_LIFESTEAL` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_LIFESTEAL, radius: 3, value: 2}` |
| `NEARBY_ALLY_ABSORB` | `KILL` | `{type: NEARBY_ALLY_ABSORB, radius: 3, value: 4}` |
| `NEARBY_ALLY_BLEED` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_BLEED, radius: 3, value: 1}` |
| `NEARBY_ALLY_POISON` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_POISON, radius: 3, duration: 60, amplifier: 0}` |
| `NEARBY_ALLY_WITHER` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_WITHER, radius: 3, duration: 40, amplifier: 0}` |
| `NEARBY_ALLY_BURN` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_BURN, radius: 3, duration: 60}` |
| `NEARBY_ALLY_FREEZE` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_FREEZE, radius: 3, duration: 100}` |
| `NEARBY_ALLY_EXECUTE` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_EXECUTE, radius: 3, value: 4}` |
| `NEARBY_ALLY_REFLECT` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_REFLECT, radius: 3, value: 2}` |
| `NEARBY_ALLY_SHIELD` | `KILL` | `{type: NEARBY_ALLY_SHIELD, radius: 3, value: 4}` |
| `NEARBY_ALLY_ARMOR_PIERCE` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_ARMOR_PIERCE, radius: 3, value: 2}` |
| `NEARBY_ALLY_CRIT_BOOST` | `MELEE_ATTACK_CRITICAL` | `{type: NEARBY_ALLY_CRIT_BOOST, radius: 3, value: 2}` |
| `NEARBY_ALLY_DAMAGE_CAP` | `MELEE_ATTACK` | `{type: NEARBY_ALLY_DAMAGE_CAP, radius: 3, value: 6}` |

#### `PROJECTILE` · 战斗与生命

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `PROJECTILE_DAMAGE_ADD` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_DAMAGE_ADD, value: 2}` |
| `PROJECTILE_DAMAGE_MULTIPLY` | `BOW_ATTACK` | `{type: PROJECTILE_DAMAGE_MULTIPLY, value: 1.2}` |
| `PROJECTILE_DAMAGE_REDUCE` | `BOW_ATTACK` | `{type: PROJECTILE_DAMAGE_REDUCE, value: 0.25}` |
| `PROJECTILE_TRUE_DAMAGE` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_TRUE_DAMAGE, value: 2}` |
| `PROJECTILE_HEAL` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_HEAL, value: 2}` |
| `PROJECTILE_LIFESTEAL` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_LIFESTEAL, value: 2}` |
| `PROJECTILE_ABSORB` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_ABSORB, value: 4}` |
| `PROJECTILE_BLEED` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_BLEED, value: 1}` |
| `PROJECTILE_POISON` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_POISON, duration: 60, amplifier: 0}` |
| `PROJECTILE_WITHER` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_WITHER, duration: 40, amplifier: 0}` |
| `PROJECTILE_BURN` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_BURN, duration: 60}` |
| `PROJECTILE_FREEZE` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_FREEZE, duration: 100}` |
| `PROJECTILE_EXECUTE` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_EXECUTE, value: 4}` |
| `PROJECTILE_REFLECT` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_REFLECT, value: 2}` |
| `PROJECTILE_SHIELD` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_SHIELD, value: 4}` |
| `PROJECTILE_ARMOR_PIERCE` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_ARMOR_PIERCE, value: 2}` |
| `PROJECTILE_CRIT_BOOST` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_CRIT_BOOST, value: 2}` |
| `PROJECTILE_DAMAGE_CAP` | `BOW_ATTACK` | `{type: PROJECTILE_DAMAGE_CAP, value: 6}` |

<a id="motion"></a>
### 移动与控制（72 个组合）

| 操作 | 作用与限制 | 参数及默认值 |
| --- | --- | --- |
| `PUSH` | 从玩家向外推，最小力度 0.1。同位置时使用玩家视线方向 | `value=1` |
| `PULL` | 朝玩家拉，最小力度 0.1。与玩家重合时无位移 | `value=1` |
| `KNOCKUP` | 把 Y 轴速度设为指定值，最低 0.5 | `value=1` |
| `TELEPORT` | 把选中对象传送到玩家沿视线偏移的位置，未检查落点 | `distance=4` |
| `DASH` | 按玩家视线方向设置速度，最小 0.1 | `value=1` |
| `BLINK` | 与 TELEPORT 相同，沿玩家视线偏移 | `distance=4` |
| `HOMING` | 命中事件只转向一次。发射时用 PROJECTILE_HOMING，默认下一 tick 转向一次。continuous 开启后跟踪前方目标，飞行结束、射手离线或重载时终止。速度默认沿用当前值，可用 value 指定 0.2–8 | `continuous=false, radius=12 (1–32), interval=2 (1–20), duration=40 (1–200), turn-rate=0.35 (0.01–1)` |
| `ROOT` | 施加缓慢，增幅最低 4，目标仍可能移动 | `duration=100, amplifier←value` |
| `STUN` | 与 ROOT 相同，只施加缓慢 | `duration=100, amplifier←value` |
| `SILENCE` | 添加 fotia:silenced 记分板标签，需另行处理限制与移除 | — |
| `SLOW` | 施加缓慢 | `duration=100, amplifier←value` |
| `SPEED` | 施加速度药水，百分比加速请用直接动作 SPEED_BOOST | `duration=100, amplifier←value` |
| `GRAVITY` | 施加飘浮 I | `duration=100` |
| `GLIDE_BOOST` | 沿玩家视线设置速度，最低 0.1。需自行限制滑翔状态 | `value=1` |
| `SAFE_FALL` | 把已累计下落距离清零，不取消已经产生的伤害事件 | — |
| `SWAP_POSITION` | 交换玩家和所选对象位置，选中自己时无位移 | — |
| `ROTATE` | 增加偏航角，单位度 | `value=1` |
| `VORTEX` | 一次查询范围内的生物并拉向玩家，可用 target-filter 筛选 | `value=1, radius=6` |

#### `SELF` · 移动与控制

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `SELF_PUSH` | `MELEE_ATTACK` | `{type: SELF_PUSH, value: 0.5}` |
| `SELF_PULL` | `MELEE_ATTACK` | `{type: SELF_PULL, value: 0.5}` |
| `SELF_KNOCKUP` | `JUMP` | `{type: SELF_KNOCKUP, value: 0.7}` |
| `SELF_TELEPORT` | `SNEAK_START` | `{type: SELF_TELEPORT, distance: 3}` |
| `SELF_DASH` | `SPRINT_START` | `{type: SELF_DASH, value: 0.7}` |
| `SELF_BLINK` | `SNEAK_START` | `{type: SELF_BLINK, distance: 2}` |
| `SELF_HOMING` | `PROJECTILE_HIT_ENTITY` | `{type: SELF_HOMING, value: 1.5}` |
| `SELF_ROOT` | `MELEE_ATTACK` | `{type: SELF_ROOT, duration: 40, amplifier: 4}` |
| `SELF_STUN` | `MELEE_ATTACK` | `{type: SELF_STUN, duration: 30, amplifier: 4}` |
| `SELF_SILENCE` | `MELEE_ATTACK` | `{type: SELF_SILENCE}` |
| `SELF_SLOW` | `MELEE_ATTACK` | `{type: SELF_SLOW, duration: 40, amplifier: 0}` |
| `SELF_SPEED` | `SPRINT_START` | `{type: SELF_SPEED, duration: 60, amplifier: 0}` |
| `SELF_GRAVITY` | `MELEE_ATTACK` | `{type: SELF_GRAVITY, duration: 30}` |
| `SELF_GLIDE_BOOST` | `ELYTRA_BOOST` | `{type: SELF_GLIDE_BOOST, value: 0.9}` |
| `SELF_SAFE_FALL` | `TIMER_1S` | `{type: SELF_SAFE_FALL}` |
| `SELF_SWAP_POSITION` | `MELEE_ATTACK` | `{type: SELF_SWAP_POSITION}` |
| `SELF_ROTATE` | `MELEE_ATTACK` | `{type: SELF_ROTATE, value: 90}` |
| `SELF_VORTEX` | `MELEE_ATTACK` | `{type: SELF_VORTEX, value: 0.4, radius: 3}` |

#### `TARGET` · 移动与控制

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `TARGET_PUSH` | `MELEE_ATTACK` | `{type: TARGET_PUSH, value: 0.5}` |
| `TARGET_PULL` | `MELEE_ATTACK` | `{type: TARGET_PULL, value: 0.5}` |
| `TARGET_KNOCKUP` | `MELEE_ATTACK` | `{type: TARGET_KNOCKUP, value: 0.7}` |
| `TARGET_TELEPORT` | `MELEE_ATTACK` | `{type: TARGET_TELEPORT, distance: 3}` |
| `TARGET_DASH` | `MELEE_ATTACK` | `{type: TARGET_DASH, value: 0.7}` |
| `TARGET_BLINK` | `MELEE_ATTACK` | `{type: TARGET_BLINK, distance: 2}` |
| `TARGET_HOMING` | `PROJECTILE_HIT_ENTITY` | `{type: TARGET_HOMING, value: 1.5}` |
| `TARGET_ROOT` | `MELEE_ATTACK` | `{type: TARGET_ROOT, duration: 40, amplifier: 4}` |
| `TARGET_STUN` | `MELEE_ATTACK` | `{type: TARGET_STUN, duration: 30, amplifier: 4}` |
| `TARGET_SILENCE` | `MELEE_ATTACK` | `{type: TARGET_SILENCE}` |
| `TARGET_SLOW` | `MELEE_ATTACK` | `{type: TARGET_SLOW, duration: 40, amplifier: 0}` |
| `TARGET_SPEED` | `MELEE_ATTACK` | `{type: TARGET_SPEED, duration: 60, amplifier: 0}` |
| `TARGET_GRAVITY` | `MELEE_ATTACK` | `{type: TARGET_GRAVITY, duration: 30}` |
| `TARGET_GLIDE_BOOST` | `MELEE_ATTACK` | `{type: TARGET_GLIDE_BOOST, value: 0.9}` |
| `TARGET_SAFE_FALL` | `MELEE_ATTACK` | `{type: TARGET_SAFE_FALL}` |
| `TARGET_SWAP_POSITION` | `MELEE_ATTACK` | `{type: TARGET_SWAP_POSITION}` |
| `TARGET_ROTATE` | `MELEE_ATTACK` | `{type: TARGET_ROTATE, value: 90}` |
| `TARGET_VORTEX` | `MELEE_ATTACK` | `{type: TARGET_VORTEX, value: 0.4, radius: 3}` |

#### `PROJECTILE` · 移动与控制

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `PROJECTILE_PUSH` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_PUSH, value: 0.5}` |
| `PROJECTILE_PULL` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_PULL, value: 0.5}` |
| `PROJECTILE_KNOCKUP` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_KNOCKUP, value: 0.7}` |
| `PROJECTILE_TELEPORT` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_TELEPORT, distance: 3}` |
| `PROJECTILE_DASH` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_DASH, value: 0.7}` |
| `PROJECTILE_BLINK` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_BLINK, distance: 2}` |
| `PROJECTILE_HOMING` | `BOW_SHOOT` | `{type: PROJECTILE_HOMING, continuous: true, duration: 40, interval: 1, turn-rate: 0.68, radius: 16, target-filter: {types: [MONSTER], sort: NEAREST}}` |
| `PROJECTILE_ROOT` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_ROOT, duration: 40, amplifier: 4}` |
| `PROJECTILE_STUN` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_STUN, duration: 30, amplifier: 4}` |
| `PROJECTILE_SILENCE` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_SILENCE}` |
| `PROJECTILE_SLOW` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_SLOW, duration: 40, amplifier: 0}` |
| `PROJECTILE_SPEED` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_SPEED, duration: 60, amplifier: 0}` |
| `PROJECTILE_GRAVITY` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_GRAVITY, duration: 30}` |
| `PROJECTILE_GLIDE_BOOST` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_GLIDE_BOOST, value: 0.9}` |
| `PROJECTILE_SAFE_FALL` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_SAFE_FALL}` |
| `PROJECTILE_SWAP_POSITION` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_SWAP_POSITION}` |
| `PROJECTILE_ROTATE` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_ROTATE, value: 90}` |
| `PROJECTILE_VORTEX` | `PROJECTILE_HIT_ENTITY` | `{type: PROJECTILE_VORTEX, value: 0.4, radius: 3}` |

#### `NEARBY_ENEMY` · 移动与控制

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `NEARBY_ENEMY_PUSH` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_PUSH, radius: 3, value: 0.5}` |
| `NEARBY_ENEMY_PULL` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_PULL, radius: 3, value: 0.5}` |
| `NEARBY_ENEMY_KNOCKUP` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_KNOCKUP, radius: 3, value: 0.7}` |
| `NEARBY_ENEMY_TELEPORT` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_TELEPORT, radius: 3, distance: 3}` |
| `NEARBY_ENEMY_DASH` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_DASH, radius: 3, value: 0.7}` |
| `NEARBY_ENEMY_BLINK` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_BLINK, radius: 3, distance: 2}` |
| `NEARBY_ENEMY_HOMING` | `PROJECTILE_HIT_ENTITY` | `{type: NEARBY_ENEMY_HOMING, radius: 3, value: 1.5}` |
| `NEARBY_ENEMY_ROOT` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_ROOT, radius: 3, duration: 40, amplifier: 4}` |
| `NEARBY_ENEMY_STUN` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_STUN, radius: 3, duration: 30, amplifier: 4}` |
| `NEARBY_ENEMY_SILENCE` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_SILENCE, radius: 3}` |
| `NEARBY_ENEMY_SLOW` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_SLOW, radius: 3, duration: 40, amplifier: 0}` |
| `NEARBY_ENEMY_SPEED` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_SPEED, radius: 3, duration: 60, amplifier: 0}` |
| `NEARBY_ENEMY_GRAVITY` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_GRAVITY, radius: 3, duration: 30}` |
| `NEARBY_ENEMY_GLIDE_BOOST` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_GLIDE_BOOST, radius: 3, value: 0.9}` |
| `NEARBY_ENEMY_SAFE_FALL` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_SAFE_FALL, radius: 3}` |
| `NEARBY_ENEMY_SWAP_POSITION` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_SWAP_POSITION, radius: 3}` |
| `NEARBY_ENEMY_ROTATE` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_ROTATE, radius: 3, value: 90}` |
| `NEARBY_ENEMY_VORTEX` | `MELEE_ATTACK` | `{type: NEARBY_ENEMY_VORTEX, value: 0.4, radius: 3}` |

<a id="items"></a>
### 物品选择的共同规则

- `HELD_ITEM` 与 `TARGET_ITEM` 在此版本都取触发玩家的主手物品。`INVENTORY` 遍历整份玩家物品栏中的非空堆，可能涉及装备。`FILTER_DROPS`、`CONSUME`、`TRANSFORM` 等会直接改动选中物品。请勿将批量修改示例直接用于正式服。
- `DROP_*` 只操作真实掉落。支持注册破坏后处理、方块掉落、右键收获、非玩家死亡掉落及提供实际掉落物的丢弃或钓鱼事件。没有合适的掉落时跳过。所有前缀的 `AUTO_PICKUP` 和 `TELEKINESIS` 都使用相同的真实收集逻辑，主手、背包和目标物品不会因此产生副本。
- `DROP_DUPLICATE`、`DROP_TRANSFER_ENCHANT` 和自动拾取在下一刻确认事件未取消后才改动玩家背包。请先完成熔炼、增产等掉落处理。对右键收获和死亡掉落列表，每堆只交给首个匹配的此类动作。事件缺少来源方块时，配置了方块白名单的动作会跳过。
- 附魔键用 `enchant` 或 `enchantment`，无命名空间时用 `minecraft`。它们操作服务器注册附魔，不同步修改 Fotia 序列化附魔。转移前请确认来源和目标均适用，重要物品先在测试服检查。

### 物品与掉落（64 个组合）

| 操作 | 作用与限制 | 参数及默认值 |
| --- | --- | --- |
| `REPAIR` | 减少物品已有损伤，最低 0。可用 value | `amount=1` |
| `DAMAGE` | 直接增加物品损伤。可用 value | `amount=1` |
| `DUPLICATE` | 每个原始堆只复制一次，背包装不下的部分落在玩家脚边 | — |
| `CONSUME` | 扣除每堆指定数量，最低 0，使用正整数 | `amount=1` |
| `TRANSFORM` | 更换材质，也可用 item | `material!` |
| `ADD_LORE` | 追加一行说明，也可用 text，支持旧色码和 MiniMessage | `lore!` |
| `SET_NAME` | 修改显示名，也可用 text | `name!` |
| `SET_MODEL` | 设置模型编号，也可用 custom-model-data | `model=0` |
| `ADD_ENCHANT` | 按注册键强制添加附魔，等级最低 1 | `enchant!, level=1` |
| `REMOVE_ENCHANT` | 移除指定注册键的附魔 | `enchant!` |
| `TRANSFER_ENCHANT` | 副手须为单件适用物品，禁止冲突或覆盖更高及同等级。目标成功写入后才移除来源附魔 | `enchant!, level←来源等级` |
| `AUTO_SMELT` | 与 SMELT 共用内置及自定义映射 | `recipes={}` |
| `AUTO_PICKUP` | 收集真实掉落。可用 allowed-items 和 excluded-items。溢出留在原处或移至玩家脚边 | `overflow=DROP / PLAYER` |
| `MULTIPLY_DROPS` | 整数倍增选中堆，至少 1 倍，上限为单堆容量，可用 value 或 amount | `multiplier=2` |
| `FILTER_DROPS` | 不匹配指定材质的选中堆数量清零，别名 item | `material!` |
| `TELEKINESIS` | 与 AUTO_PICKUP 相同，推荐 DROP_TELEKINESIS | `overflow=DROP / PLAYER` |

#### `HELD_ITEM` 组合

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `HELD_ITEM_REPAIR` | `KILL` | `{type: HELD_ITEM_REPAIR, amount: 2}` |
| `HELD_ITEM_DAMAGE` | `SNEAK_START` | `{type: HELD_ITEM_DAMAGE, amount: 1}` |
| `HELD_ITEM_DUPLICATE` | `SNEAK_START` | `{type: HELD_ITEM_DUPLICATE}` |
| `HELD_ITEM_CONSUME` | `SNEAK_START` | `{type: HELD_ITEM_CONSUME, amount: 1}` |
| `HELD_ITEM_TRANSFORM` | `SNEAK_START` | `{type: HELD_ITEM_TRANSFORM, material: STONE}` |
| `HELD_ITEM_ADD_LORE` | `SNEAK_START` | `{type: HELD_ITEM_ADD_LORE, lore: "<!i><gray>Echo"}` |
| `HELD_ITEM_SET_NAME` | `SNEAK_START` | `{type: HELD_ITEM_SET_NAME, name: "<!i><gold>Echo"}` |
| `HELD_ITEM_SET_MODEL` | `SNEAK_START` | `{type: HELD_ITEM_SET_MODEL, model: 101}` |
| `HELD_ITEM_ADD_ENCHANT` | `SNEAK_START` | `{type: HELD_ITEM_ADD_ENCHANT, enchant: "minecraft:unbreaking", level: 1}` |
| `HELD_ITEM_REMOVE_ENCHANT` | `SNEAK_START` | `{type: HELD_ITEM_REMOVE_ENCHANT, enchant: "minecraft:unbreaking"}` |
| `HELD_ITEM_TRANSFER_ENCHANT` | `SNEAK_START` | `{type: HELD_ITEM_TRANSFER_ENCHANT, enchant: "minecraft:unbreaking", level: 1}` |
| `HELD_ITEM_AUTO_SMELT` | `SNEAK_START` | `{type: HELD_ITEM_AUTO_SMELT}` |
| `HELD_ITEM_AUTO_PICKUP` | `BLOCK_ITEM_DROP` | `{type: HELD_ITEM_AUTO_PICKUP}` |
| `HELD_ITEM_MULTIPLY_DROPS` | `SNEAK_START` | `{type: HELD_ITEM_MULTIPLY_DROPS, multiplier: 2}` |
| `HELD_ITEM_FILTER_DROPS` | `SNEAK_START` | `{type: HELD_ITEM_FILTER_DROPS, material: STONE}` |
| `HELD_ITEM_TELEKINESIS` | `BLOCK_ITEM_DROP` | `{type: HELD_ITEM_TELEKINESIS}` |

#### `TARGET_ITEM` 组合

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `TARGET_ITEM_REPAIR` | `KILL` | `{type: TARGET_ITEM_REPAIR, amount: 2}` |
| `TARGET_ITEM_DAMAGE` | `SNEAK_START` | `{type: TARGET_ITEM_DAMAGE, amount: 1}` |
| `TARGET_ITEM_DUPLICATE` | `SNEAK_START` | `{type: TARGET_ITEM_DUPLICATE}` |
| `TARGET_ITEM_CONSUME` | `SNEAK_START` | `{type: TARGET_ITEM_CONSUME, amount: 1}` |
| `TARGET_ITEM_TRANSFORM` | `SNEAK_START` | `{type: TARGET_ITEM_TRANSFORM, material: STONE}` |
| `TARGET_ITEM_ADD_LORE` | `SNEAK_START` | `{type: TARGET_ITEM_ADD_LORE, lore: "<!i><gray>Echo"}` |
| `TARGET_ITEM_SET_NAME` | `SNEAK_START` | `{type: TARGET_ITEM_SET_NAME, name: "<!i><gold>Echo"}` |
| `TARGET_ITEM_SET_MODEL` | `SNEAK_START` | `{type: TARGET_ITEM_SET_MODEL, model: 101}` |
| `TARGET_ITEM_ADD_ENCHANT` | `SNEAK_START` | `{type: TARGET_ITEM_ADD_ENCHANT, enchant: "minecraft:unbreaking", level: 1}` |
| `TARGET_ITEM_REMOVE_ENCHANT` | `SNEAK_START` | `{type: TARGET_ITEM_REMOVE_ENCHANT, enchant: "minecraft:unbreaking"}` |
| `TARGET_ITEM_TRANSFER_ENCHANT` | `SNEAK_START` | `{type: TARGET_ITEM_TRANSFER_ENCHANT, enchant: "minecraft:unbreaking", level: 1}` |
| `TARGET_ITEM_AUTO_SMELT` | `SNEAK_START` | `{type: TARGET_ITEM_AUTO_SMELT}` |
| `TARGET_ITEM_AUTO_PICKUP` | `BLOCK_ITEM_DROP` | `{type: TARGET_ITEM_AUTO_PICKUP}` |
| `TARGET_ITEM_MULTIPLY_DROPS` | `SNEAK_START` | `{type: TARGET_ITEM_MULTIPLY_DROPS, multiplier: 2}` |
| `TARGET_ITEM_FILTER_DROPS` | `SNEAK_START` | `{type: TARGET_ITEM_FILTER_DROPS, material: STONE}` |
| `TARGET_ITEM_TELEKINESIS` | `BLOCK_ITEM_DROP` | `{type: TARGET_ITEM_TELEKINESIS}` |

#### `DROP` 组合

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `DROP_REPAIR` | `MINE_BLOCK` | `{type: DROP_REPAIR, amount: 2}` |
| `DROP_DAMAGE` | `MINE_BLOCK` | `{type: DROP_DAMAGE, amount: 1}` |
| `DROP_DUPLICATE` | `MINE_BLOCK` | `{type: DROP_DUPLICATE}` |
| `DROP_CONSUME` | `MINE_BLOCK` | `{type: DROP_CONSUME, amount: 1}` |
| `DROP_TRANSFORM` | `MINE_BLOCK` | `{type: DROP_TRANSFORM, material: STONE}` |
| `DROP_ADD_LORE` | `MINE_BLOCK` | `{type: DROP_ADD_LORE, lore: "<!i><gray>Echo"}` |
| `DROP_SET_NAME` | `MINE_BLOCK` | `{type: DROP_SET_NAME, name: "<!i><gold>Echo"}` |
| `DROP_SET_MODEL` | `MINE_BLOCK` | `{type: DROP_SET_MODEL, model: 101}` |
| `DROP_ADD_ENCHANT` | `MINE_BLOCK` | `{type: DROP_ADD_ENCHANT, enchant: "minecraft:unbreaking", level: 1}` |
| `DROP_REMOVE_ENCHANT` | `MINE_BLOCK` | `{type: DROP_REMOVE_ENCHANT, enchant: "minecraft:unbreaking"}` |
| `DROP_TRANSFER_ENCHANT` | `MINE_BLOCK` | `{type: DROP_TRANSFER_ENCHANT, enchant: "minecraft:unbreaking", level: 1}` |
| `DROP_AUTO_SMELT` | `MINE_BLOCK` | `{type: DROP_AUTO_SMELT}` |
| `DROP_AUTO_PICKUP` | `BLOCK_ITEM_DROP` | `{type: DROP_AUTO_PICKUP}` |
| `DROP_MULTIPLY_DROPS` | `MINE_BLOCK` | `{type: DROP_MULTIPLY_DROPS, multiplier: 2}` |
| `DROP_FILTER_DROPS` | `MINE_BLOCK` | `{type: DROP_FILTER_DROPS, material: STONE}` |
| `DROP_TELEKINESIS` | `BLOCK_ITEM_DROP` | `{type: DROP_TELEKINESIS}` |

#### `INVENTORY` 组合

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `INVENTORY_REPAIR` | `KILL` | `{type: INVENTORY_REPAIR, amount: 2}` |
| `INVENTORY_DAMAGE` | `SNEAK_START` | `{type: INVENTORY_DAMAGE, amount: 1}` |
| `INVENTORY_DUPLICATE` | `SNEAK_START` | `{type: INVENTORY_DUPLICATE}` |
| `INVENTORY_CONSUME` | `SNEAK_START` | `{type: INVENTORY_CONSUME, amount: 1}` |
| `INVENTORY_TRANSFORM` | `SNEAK_START` | `{type: INVENTORY_TRANSFORM, material: STONE}` |
| `INVENTORY_ADD_LORE` | `SNEAK_START` | `{type: INVENTORY_ADD_LORE, lore: "<!i><gray>Echo"}` |
| `INVENTORY_SET_NAME` | `SNEAK_START` | `{type: INVENTORY_SET_NAME, name: "<!i><gold>Echo"}` |
| `INVENTORY_SET_MODEL` | `SNEAK_START` | `{type: INVENTORY_SET_MODEL, model: 101}` |
| `INVENTORY_ADD_ENCHANT` | `SNEAK_START` | `{type: INVENTORY_ADD_ENCHANT, enchant: "minecraft:unbreaking", level: 1}` |
| `INVENTORY_REMOVE_ENCHANT` | `SNEAK_START` | `{type: INVENTORY_REMOVE_ENCHANT, enchant: "minecraft:unbreaking"}` |
| `INVENTORY_TRANSFER_ENCHANT` | `SNEAK_START` | `{type: INVENTORY_TRANSFER_ENCHANT, enchant: "minecraft:unbreaking", level: 1}` |
| `INVENTORY_AUTO_SMELT` | `SNEAK_START` | `{type: INVENTORY_AUTO_SMELT}` |
| `INVENTORY_AUTO_PICKUP` | `BLOCK_ITEM_DROP` | `{type: INVENTORY_AUTO_PICKUP}` |
| `INVENTORY_MULTIPLY_DROPS` | `SNEAK_START` | `{type: INVENTORY_MULTIPLY_DROPS, multiplier: 2}` |
| `INVENTORY_FILTER_DROPS` | `SNEAK_START` | `{type: INVENTORY_FILTER_DROPS, material: STONE}` |
| `INVENTORY_TELEKINESIS` | `BLOCK_ITEM_DROP` | `{type: INVENTORY_TELEKINESIS}` |

<a id="blocks"></a>
### 方块选择的共同规则

- 优先取事件方块，缺失时尝试沿玩家视线查找，`distance` 默认 6。仅希望操作事件方块时加 `context_has_block`。这项视线回退只用于方块组合效果。直接音效和粒子的 `at: BLOCK` 没有视线回退。
- `BLOCK` 只取中心。`AREA` 可选 `CUBE`、`PLANE`、`TUNNEL`。`LINE` 为竖直列，`SPHERE` 按整数坐标的三维距离筛选球体。后三者默认 `radius: 2`。所有形状共用[范围过滤和分批限制](#mining)。
- `BREAK` 逐格使用玩家破坏流程。放置、替换和补种检查保护、可建造事件及放置事件，取消时恢复，跳过已有方块实体。事件中心被破坏后，补种使用原作物状态，并要求位置仍为空。范围补种优先补上挖开的中心格，再检查周边作物的成熟度、种子和种植条件，正常采收后补种。取消放置会退回已扣除的种子。
- 支持小麦、甜菜根、胡萝卜、马铃薯、下界疣、可可、南瓜茎、西瓜茎、甜浆果丛和火把花作物。`consume-seed: true` 时非创造玩家须在背包里已有对应普通种子或作物，每格消耗一份。
- `AREA_EXPLOSION` 等会在每个位置各创建一次爆炸。半径 3 对应 343 次调用。只要一个爆点就用 `BLOCK_EXPLOSION`。`SHOCKWAVE` 每个中心的击退范围默认 4，范围形状显式填写的 `radius` 同时控制选区与每次冲击范围。`BLOCK_SHOCKWAVE` 的 `radius` 只影响冲击范围。
- `AREA_MINE_RADIUS`、`BLOCK_PARTICLE_FIELD`、`AREA_SOUND_FIELD` 等未注册。挖掘选 `AREA_BREAK` 或直接效果 `VEIN_MINE`。在方块中心播放粒子和音效用 `at: BLOCK`。

### 方块与范围（44 个组合）

| 操作 | 作用与限制 | 参数及默认值 |
| --- | --- | --- |
| `BREAK` | 以玩家身份逐格尝试破坏，可被方块破坏保护取消 | — |
| `PLACE` | 在通过筛选的位置放置材质，可用 block。只填空位时用 allowed-blocks 限定空气 | `material=STONE` |
| `REPLACE` | 将符合过滤规则的方块换为目标材质 | `material=STONE` |
| `AGE_CROP` | 推进生长阶段，省略时催熟。施肥事件修改即将提交的生长状态 | `stages←最大年龄` |
| `REPLANT` | 默认按原作物补种为初始阶段。material 可指定兼容作物，别名 block | `require-mature=true, consume-seed=false` |
| `TILL` | 把符合过滤规则的位置换为耕地，建议限定 allowed-blocks 为泥土和草方块 | — |
| `MELT` | 冰、浮冰或蓝冰变水 | — |
| `FREEZE_WATER` | 水变冰 | — |
| `LIGHTNING` | 每格产生闪电视觉效果，无直接伤害参数 | — |
| `EXPLOSION` | 每格产生一次爆炸，无火，power 可回退到 value 或 amount | `power=2, break-blocks=false` |
| `SHOCKWAVE` | 每格向周围生物施加击退和至少 0.5 点伤害，排除玩家本人 | `value=1, radius=4` |

#### `BLOCK` 组合

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `BLOCK_BREAK` | `INTERACT_BLOCK` | `{type: BLOCK_BREAK}` |
| `BLOCK_PLACE` | `INTERACT_BLOCK` | `{type: BLOCK_PLACE, material: STONE}` |
| `BLOCK_REPLACE` | `INTERACT_BLOCK` | `{type: BLOCK_REPLACE, material: COBBLESTONE}` |
| `BLOCK_AGE_CROP` | `BONEMEAL_CROP` | `{type: BLOCK_AGE_CROP, stages: 2}` |
| `BLOCK_REPLANT` | `MINE_BLOCK` | `{type: BLOCK_REPLANT, require-mature: true, consume-seed: true}` |
| `BLOCK_TILL` | `INTERACT_BLOCK` | `{type: BLOCK_TILL}` |
| `BLOCK_MELT` | `INTERACT_BLOCK` | `{type: BLOCK_MELT}` |
| `BLOCK_FREEZE_WATER` | `PROJECTILE_HIT_BLOCK` | `{type: BLOCK_FREEZE_WATER}` |
| `BLOCK_LIGHTNING` | `PROJECTILE_HIT_BLOCK` | `{type: BLOCK_LIGHTNING}` |
| `BLOCK_EXPLOSION` | `PROJECTILE_HIT_BLOCK` | `{type: BLOCK_EXPLOSION, power: 1, break-blocks: false}` |
| `BLOCK_SHOCKWAVE` | `PROJECTILE_HIT_BLOCK` | `{type: BLOCK_SHOCKWAVE, radius: 3, value: 1}` |

#### `AREA` 组合

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `AREA_BREAK` | `MINE_BLOCK` | `{type: AREA_BREAK, shape: TUNNEL, radius: 1, depth: 4, max-blocks: 35, allowed-blocks: [STONE, DEEPSLATE]}` |
| `AREA_PLACE` | `INTERACT_BLOCK` | `{type: AREA_PLACE, radius: 1, material: STONE}` |
| `AREA_REPLACE` | `INTERACT_BLOCK` | `{type: AREA_REPLACE, radius: 1, material: COBBLESTONE}` |
| `AREA_AGE_CROP` | `INTERACT_BLOCK` | `{type: AREA_AGE_CROP, radius: 1}` |
| `AREA_REPLANT` | `MINE_BLOCK` | `{type: AREA_REPLANT, radius: 1, allowed-blocks: [WHEAT], consume-seed: true}` |
| `AREA_TILL` | `INTERACT_BLOCK` | `{type: AREA_TILL, radius: 1}` |
| `AREA_MELT` | `INTERACT_BLOCK` | `{type: AREA_MELT, radius: 1}` |
| `AREA_FREEZE_WATER` | `PROJECTILE_HIT_BLOCK` | `{type: AREA_FREEZE_WATER, radius: 1}` |
| `AREA_LIGHTNING` | `PROJECTILE_HIT_BLOCK` | `{type: AREA_LIGHTNING, radius: 0}` |
| `AREA_EXPLOSION` | `PROJECTILE_HIT_BLOCK` | `{type: AREA_EXPLOSION, radius: 0, power: 1, break-blocks: false}` |
| `AREA_SHOCKWAVE` | `PROJECTILE_HIT_BLOCK` | `{type: AREA_SHOCKWAVE, radius: 1, value: 1}` |

#### `LINE` 组合

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `LINE_BREAK` | `MINE_BLOCK` | `{type: LINE_BREAK, radius: 1}` |
| `LINE_PLACE` | `INTERACT_BLOCK` | `{type: LINE_PLACE, radius: 1, material: STONE}` |
| `LINE_REPLACE` | `INTERACT_BLOCK` | `{type: LINE_REPLACE, radius: 1, material: COBBLESTONE}` |
| `LINE_AGE_CROP` | `INTERACT_BLOCK` | `{type: LINE_AGE_CROP, radius: 1}` |
| `LINE_REPLANT` | `INTERACT_BLOCK` | `{type: LINE_REPLANT, radius: 1, material: WHEAT}` |
| `LINE_TILL` | `INTERACT_BLOCK` | `{type: LINE_TILL, radius: 1}` |
| `LINE_MELT` | `INTERACT_BLOCK` | `{type: LINE_MELT, radius: 1}` |
| `LINE_FREEZE_WATER` | `PROJECTILE_HIT_BLOCK` | `{type: LINE_FREEZE_WATER, radius: 1}` |
| `LINE_LIGHTNING` | `PROJECTILE_HIT_BLOCK` | `{type: LINE_LIGHTNING, radius: 0}` |
| `LINE_EXPLOSION` | `PROJECTILE_HIT_BLOCK` | `{type: LINE_EXPLOSION, radius: 0, power: 1, break-blocks: false}` |
| `LINE_SHOCKWAVE` | `PROJECTILE_HIT_BLOCK` | `{type: LINE_SHOCKWAVE, radius: 1, value: 1}` |

#### `SPHERE` 组合

| 完整 ID | 触发器示例 | 动作 YAML |
| --- | --- | --- |
| `SPHERE_BREAK` | `MINE_BLOCK` | `{type: SPHERE_BREAK, radius: 1}` |
| `SPHERE_PLACE` | `INTERACT_BLOCK` | `{type: SPHERE_PLACE, radius: 1, material: STONE}` |
| `SPHERE_REPLACE` | `INTERACT_BLOCK` | `{type: SPHERE_REPLACE, radius: 1, material: COBBLESTONE}` |
| `SPHERE_AGE_CROP` | `INTERACT_BLOCK` | `{type: SPHERE_AGE_CROP, radius: 1}` |
| `SPHERE_REPLANT` | `INTERACT_BLOCK` | `{type: SPHERE_REPLANT, radius: 1, material: WHEAT}` |
| `SPHERE_TILL` | `INTERACT_BLOCK` | `{type: SPHERE_TILL, radius: 1}` |
| `SPHERE_MELT` | `INTERACT_BLOCK` | `{type: SPHERE_MELT, radius: 1}` |
| `SPHERE_FREEZE_WATER` | `PROJECTILE_HIT_BLOCK` | `{type: SPHERE_FREEZE_WATER, radius: 1}` |
| `SPHERE_LIGHTNING` | `PROJECTILE_HIT_BLOCK` | `{type: SPHERE_LIGHTNING, radius: 0}` |
| `SPHERE_EXPLOSION` | `PROJECTILE_HIT_BLOCK` | `{type: SPHERE_EXPLOSION, radius: 0, power: 1, break-blocks: false}` |
| `SPHERE_SHOCKWAVE` | `PROJECTILE_HIT_BLOCK` | `{type: SPHERE_SHOCKWAVE, radius: 1, value: 1}` |

<a id="lore"></a>
## 语言与动态说明

- 在 `lang/zh_cn/enchantments.yml` 和 `lang/en_us/enchantments.yml` 分别添加与配置 `id` 同名的条目。完整本地化还包括 `zh_tw`、`ja_jp` 和 `ko_kr`。`name` 是显示名，`description` 是字符串列表。用玩家读得懂的语言交代触发时机、数值、限制和冷却。
- 语言桥提供翻译时优先使用，其后依次查当前语言的本地文件、内置文件、默认语言的本地和内置文件。`config.yml` 中 `default-language` 默认 `zh_cn`。找不到名称时返回 ID。物品、附魔书和图鉴优先显示非空配置描述，缺失时尝试自动生成。
- 推荐纯文本或 `<!i>` 开头的 MiniMessage。旧色码 `&`、`§`，以及 `&#RRGGBB` 等按旧色码转换后解析。YAML 中带 `#`、冒号、占位符或颜色标签的文本建议加双引号。文件保存为 UTF-8 无 BOM。

### 占位符来源

| 占位符 | 取值与使用限制 |
| --- | --- |
| `{level}` | 当前附魔等级。 |
| `{cooldown}` / `{cooldown_ticks}` / `{cooldown-ticks}` | 当前等级解析出的正冷却 tick。零冷却不生成该占位符。 |
| `{cooldown_seconds}` / `{cooldown-seconds}` | 上述冷却除以 20。 |
| `{chance}` | 顶层 `chance` 条件中的 `value`。不递归提取组合条件中的概率。 |
| `{value}` | 此处是动作 `value`，区别于运行时公式中的触发器主数值。 |
| `{duration}` / `{seconds}` | 显式时长 tick 和秒。点燃动作使用 `duration`。未写出的运行默认值不保证出现在说明中。 |
| `{amount}` / `{damage}` | 直接伤害的 `value` 提供两者。治疗、主手修复可用 `{amount}`。 |
| `{percent}` | 直接减伤、吸血、反伤或百分比加速的 `value`。`HEAL` 按 `value × 5` 换算，假设生命上限 20。 |
| `{multiplier}` | 倍率字段、`DAMAGE_MULTIPLY` 或 `XP_MULTIPLY` 的 `value`。`BONUS_DROP` 推荐显式 `multiplier`。只填 `value` 时，实际倍数还要加 1。 |
| `{amplifier}` / `{potion}` | 两个直接加药水动作把显式增幅加 1 显示，药水名取 `potion`。药水式加速显示 `value + 1`。百分比加速改用 `{percent}`。 |
| `{power}` | `power` 参数或 `LAUNCH` 动作的 `value`。 |
| `{radius}` / `{range}` | 读取同名参数。范围挖掘填 `radius`，不会自动转换为边长或体积。`range` 并非通用范围参数。 |
| `{max-blocks}` / `{max_blocks}` / `{blocks}` | 连锁上限。为兼容旧文案也会填充 `{radius}`，显示数量请优先用 `{blocks}`。 |
| `{distance}`、`{material}` 等 | 可读取当前动作或顶层条件的同名额外参数。能显示一个参数不表示执行器会使用它。 |

同类值根据生效块顺序编号。`{chance}` 与 `{chance1}` 指首个概率，`{chance2}` 是第二个。`{value2}`、`{amount2}`、`{seconds2}`、`{radius2}`、`{cooldown_seconds2}` 同理，各自独立计数。连字符和下划线拼法可互换。渲染时会用当前等级检查顶层 `expression_true` 和 `expression_false`，跳过的效果块可能改变编号，未知占位符会保留原样。说明无法预测实时事件数值，展示时避免依赖触发器的 `{value}`、`{alt_value}`。

### 多个效果块的编号示例

```yaml
effects:
  - trigger: JUMP
    cooldown: 80
    conditions: [{type: chance, value: 15}]
    actions:
      - {type: ADD_POTION_SELF, potion: SPEED, amplifier: 0, duration: 60}
  - trigger: KILL
    cooldown: 120
    conditions: [{type: chance, value: "{level} * 5"}]
    actions:
      - {type: ADD_POTION_SELF, potion: REGENERATION, amplifier: 0, duration: 100}
```

`lang/zh_cn/enchantments.yml`

```yaml
two_blessings:
  name: "双重祝福"
  description:
    - "跳跃有 {chance}% 概率获得速度 I，持续 {seconds} 秒，冷却 {cooldown_seconds} 秒。"
    - "击杀有 {chance2}% 概率获得生命恢复 I，持续 {seconds2} 秒，冷却 {cooldown_seconds2} 秒。"
```

`lang/en_us/enchantments.yml`

```yaml
two_blessings:
  name: "Twin Blessings"
  description:
    - "Jumping has a {chance}% chance to grant Speed I for {seconds}s. Cooldown {cooldown_seconds}s."
    - "Kills have a {chance2}% chance to grant Regeneration I for {seconds2}s. Cooldown {cooldown_seconds2}s."
```

等级 3 时，第一行是 15%、3 秒、冷却 4 秒，第二行是 15%、5 秒、冷却 6 秒。以上 `effects` 片段须放入 `id: two_blessings` 的完整附魔文件。

<a id="templates"></a>
## 完整附魔模板

下面六份文件可独立选用。文首另有[范围挖掘](#mining)的完整配置。每份模板都附带两种语言条目，合并到对应语言文件。示例中的概率、权重、等级和获取开关可按服务器需求调整。添加前检查服内是否已使用相同 ID。

### 刃怒 · 近战增伤

`enchantments/melee/blade_fury.yml`

```yaml
id: blade_fury
enabled: true
curse: false
max-level: 5
rarity: radiant
group: offensive
category: melee
applicable-items: [SWORD, AXE]
conflicts: []
obtain:
  enchanting-table: true
  anvil: true
  villager-trade: true
enchanting-table-weight: 10
villager-trade-price-range: [16, 40]
codex-pools:
  radiant: 10
effects:
  - trigger: MELEE_ATTACK
    cooldown: 50
    conditions:
      - type: chance
        value: "{level} * 8"
    actions:
      - type: DAMAGE_ADD
        value: "{level} * 1.4"
      - type: PARTICLE
        particle: CRIT
        count: 16
        offset: 0.25
        at: TARGET
```

`lang/zh_cn/enchantments.yml`

```yaml
blade_fury:
  name: "刃怒"
  description:
    - "近战攻击有 {chance}% 概率追加 {damage} 点伤害。冷却 {cooldown_seconds} 秒。"
```

`lang/en_us/enchantments.yml`

```yaml
blade_fury:
  name: "Blade Fury"
  description:
    - "Melee hits have a {chance}% chance to add {damage} damage. Cooldown {cooldown_seconds}s."
```

### 淬炼护甲 · 受击减伤

`enchantments/armor/tempered_shell.yml`

```yaml
id: tempered_shell
enabled: true
curse: false
max-level: 4
rarity: moonlit
group: defensive
category: armor
applicable-items: [CHESTPLATE, LEGGINGS]
conflicts: []
obtain:
  enchanting-table: true
  anvil: true
  villager-trade: true
enchanting-table-weight: 10
villager-trade-price-range: [16, 40]
codex-pools:
  moonlit: 10
effects:
  - trigger: TAKE_DAMAGE
    cooldown: 100
    conditions:
      - type: chance
        value: "{level} * 7"
    actions:
      - type: DAMAGE_REDUCE
        value: "{level} * 5"
      - type: SOUND
        sound: item.shield.block
        volume: 0.7
        pitch: 1.1
        at: SELF
```

`lang/zh_cn/enchantments.yml`

```yaml
tempered_shell:
  name: "淬炼护甲"
  description:
    - "受伤时有 {chance}% 概率减免本次伤害的 {percent}%。冷却 {cooldown_seconds} 秒。"
```

`lang/en_us/enchantments.yml`

```yaml
tempered_shell:
  name: "Tempered Shell"
  description:
    - "Taking damage has a {chance}% chance to reduce that hit by {percent}%. Cooldown {cooldown_seconds}s."
```

### 采掘惊喜 · 掉落倍增

`enchantments/tools/drop_surge.yml`

此模板沿用内置配置的矿物掉落互斥思路。如果服务器已删除部分内置附魔，请从 `conflicts` 中移除对应引用。

```yaml
id: drop_surge
enabled: true
curse: false
max-level: 3
rarity: radiant
group: mining
category: tools
applicable-items: [PICKAXE]
conflicts: [ore_harvest, gem_sense, deep_prospector, stone_eater, quarry_echo, bountiful, fortune_pulse, minecraft:silk_touch]
obtain:
  enchanting-table: true
  anvil: true
  villager-trade: true
enchanting-table-weight: 10
villager-trade-price-range: [16, 40]
codex-pools:
  radiant: 10
effects:
  - trigger: BLOCK_ITEM_DROP
    cooldown: 40
    conditions:
      - type: chance
        value: "{level} * 9"
    actions:
      - type: BONUS_DROP
        multiplier: "1 + {level} * 0.5"
        excluded-blocks: [ANCIENT_DEBRIS]
        excluded-block-groups: [SHULKER_BOX]
```

`lang/zh_cn/enchantments.yml`

```yaml
drop_surge:
  name: "采掘惊喜"
  description:
    - "方块掉落有 {chance}% 概率提高至 {multiplier} 倍，最多一满堆。排除远古残骸和潜影盒。冷却 {cooldown_seconds} 秒。"
```

`lang/en_us/enchantments.yml`

```yaml
drop_surge:
  name: "Drop Surge"
  description:
    - "Block drops have a {chance}% chance to reach {multiplier}×, capped per stack. Excludes ancient debris and shulker boxes. Cooldown {cooldown_seconds}s."
```

### 脆裂诅咒 · 额外耐久损耗

`enchantments/tools/brittle_curse.yml`

```yaml
id: brittle_curse
enabled: true
curse: true
max-level: 3
rarity: moonlit
group: utility
category: tools
applicable-items: [PICKAXE]
conflicts: []
obtain:
  enchanting-table: true
  anvil: true
  villager-trade: false
enchanting-table-weight: 10
codex-pools:
  moonlit: 10
effects:
  - trigger: MINE_BLOCK
    cooldown: 20
    conditions:
      - type: chance
        value: "{level} * 10"
      - type: item_durability_above
        value: 10
    actions:
      - type: HELD_ITEM_DAMAGE
        amount: "{level}"
```

`lang/zh_cn/enchantments.yml`

```yaml
brittle_curse:
  name: "脆裂诅咒"
  description:
    - "物品剩余耐久高于 10% 时，挖掘有 {chance}% 概率额外消耗主手物品 {amount} 点耐久。冷却 {cooldown_seconds} 秒。"
```

`lang/en_us/enchantments.yml`

```yaml
brittle_curse:
  name: "Brittle Curse"
  description:
    - "Above 10% remaining durability, mining has a {chance}% chance to cost the main-hand item {amount} extra durability. Cooldown {cooldown_seconds}s."
```

### 轻捷步伐 · 穿戴加速

`enchantments/armor/steady_stride.yml`

```yaml
id: steady_stride
enabled: true
curse: false
max-level: 3
rarity: moonlit
group: movement
category: armor
applicable-items: [BOOTS, LEGGINGS]
conflicts: []
obtain:
  enchanting-table: true
  anvil: true
  villager-trade: true
enchanting-table-weight: 10
villager-trade-price-range: [16, 40]
codex-pools:
  moonlit: 10
effects:
  - trigger: WEAR
    actions:
      - type: SPEED_BOOST
        mode: PERCENT
        value: "{level} * 10"
        duration: 25
```

`lang/zh_cn/enchantments.yml`

```yaml
steady_stride:
  name: "轻捷步伐"
  description:
    - "穿戴时移速提高 {percent}%，同类加成取较高值。"
```

`lang/en_us/enchantments.yml`

```yaml
steady_stride:
  name: "Steady Stride"
  description:
    - "Gain {percent}% movement speed while worn. Only the higher percentage applies."
```

### 韧性 · 治疗与抗性

`enchantments/armor/resilience.yml`

```yaml
id: resilience
enabled: true
curse: false
max-level: 5
rarity: moonlit
group: defensive
category: armor
applicable-items: [CHESTPLATE]
conflicts: []
obtain:
  enchanting-table: true
  anvil: true
  villager-trade: true
enchanting-table-weight: 10
villager-trade-price-range: [16, 40]
codex-pools:
  moonlit: 10
effects:
  - trigger: TAKE_DAMAGE
    cooldown: 160
    conditions:
      - type: chance
        value: "{level} * 2 + 8"
    actions:
      - type: HEAL
        value: "{level} * 0.5"
      - type: ADD_POTION_SELF
        potion: RESISTANCE
        duration: "{level} * 30 + 10"
        amplifier: 0
```

`lang/zh_cn/enchantments.yml`

```yaml
resilience:
  name: "韧性"
  description:
    - "受伤时有 {chance}% 概率恢复 {amount} 点生命，并获得 {seconds} 秒的抗性提升 I。冷却 {cooldown_seconds} 秒。"
```

`lang/en_us/enchantments.yml`

```yaml
resilience:
  name: "Resilience"
  description:
    - "Taking damage has a {chance}% chance to restore {amount} HP and grant Resistance I for {seconds}s. Cooldown {cooldown_seconds}s."
```

<a id="vanilla"></a>
## 原版附魔覆盖

原版附魔按文件名识别。只有需要改原版规则时才调整 `vanilla/<原版短名>.yml`。以下仅示范 `vanilla/sharpness.yml` 的字段，请与已有文件合并并保留服内原有冲突项和物品限制。

```yaml
disabled: false
max-level: 10
enchanting-table-max-level: 5
enchanting-table-weight: 15
conflicts: [smite, bane_of_arthropods]
applicable-items: [SWORD, AXE]
display-name: "锋利"
description:
  - "提高近战攻击造成的伤害。"
```

- `disabled` 默认 false。`max-level` 设总体上限，`enchanting-table-max-level` 只控制附魔台且不能突破总体上限。示例中总体上限为 X，附魔台为 V。两个上限和原版 `enchanting-table-weight` 均可填 `-1` 使用默认规则。
- `conflicts` 是冲突列表，`applicable-items` 是适用范围，原版文件中可见空列表。自定义附魔仍要求非空列表。`display-name` 和 `description` 控制原版显示。自定义附魔的名称与说明放在语言文件里，不能把原版的 `disabled`、`enchanting-table-max-level` 等照搬过去。

<a id="checks"></a>
## 重载、排错和交付检查

1. 检查 ID 和路径是否唯一，物品名与目标服务器版本是否匹配，语言条目是否与 ID 完全相同。确认品质、附魔组、冲突列表和获取方式。已有文件只合并变动部分。
2. 对照索引逐字核对 `trigger`、条件和动作 ID，确认当前事件提供所需数据。直接伤害动作读取 `value`。单独写 `amount`、`percent` 或 `multiplier` 无法替代直接的 `DAMAGE_ADD`、`DAMAGE_REDUCE` 或 `DAMAGE_MULTIPLY` 所需的 `value`。
3. 保存后用 `/fe reload`，等待最终结果。插件会在后台准备配置。检测到 YAML 损坏、重复 ID、错误的条件嵌套、未知触发器、条件或动作等加载错误时，本次重载会被拒绝，继续使用上次成功加载的配置。首次启动没有上次可用配置，不能用重载保护代替备份。
4. 按文件和路径修正配置。`effects[0].actions[1].conditions[0]` 指第一个效果块、第二个动作的首个条件。重载会检查动作参数、过滤列表、公式和部分事件搭配，例如把 `XP_MULTIPLY` 用在 `MINE_BLOCK` 会失败。未知冲突引用按警告处理。
5. 用 `/fe debug on [附魔ID]` 跟踪自己的条件失败、冷却剩余、区域保护、预算、跳过与执行结果，`/fe debug off` 关闭。权限为 `fotia.enchantment.debug`，默认管理员，每秒最多 8 条，退出自动关闭。没有输出时先核对触发事件、装备、适用物品与调试 ID。
6. `/fe gui [关键词]` 按 ID 或本地化名称搜索。默认在 `gui/enchantment-guide.yml` 的 46 号位左键输入关键词，30 秒内在聊天输入，`cancel` 取消，右键清空。47 号位左右键切换品质，51 号位切换仅显示主手适用项。空手开启时结果为空。三个筛选可叠加。
7. 逐级核对物品和图鉴描述。新增 Paper 注册 ID 若重载后仍不可用，请完整重启并核查 JAR、依赖、旧副本和重映射缓存。
8. 铁砧突破石和突破界面分别配置在 `items/custom-items.yml` 的 `anvil-breakthrough-stone` 和 `gui/anvil-breakthrough.yml`。它们不属于附魔文件。交付时只输出用户需要的配置与语言条目，并注明依赖外部插件、标签或记分板的地方。
