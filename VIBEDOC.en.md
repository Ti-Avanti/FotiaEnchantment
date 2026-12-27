# FotiaEnchantment · Enchantment configuration and AI authoring guide (v1.2.1)

Choose an event, check its targets, blocks and values, then use the action tables to set parameters. This guide covers 162 triggers, 156 conditions and 292 actions. If you are upgrading, install the v1.2.1 JAR before using the new parameters.

[3×3×3 mining](#mining) · [Schema](#schema) · [Cooldowns and formulas](#rules) · [162 triggers](#triggers) · [156 conditions](#conditions) · [22 direct actions](#direct) · [270 combined actions](#combined) · [Language and placeholders](#lore) · [Templates](#templates) · [Vanilla overrides](#vanilla) · [Troubleshooting](#checks)

**Output** Normally provide one enchantment file and two locale entries. Paths are relative to `plugins/FotiaEnchantment/` on the server or `src/main/resources/` in source. Label each YAML block with its path. Merge just the matching ID into existing locale files. Change other settings or code only on request.

<a id="mining"></a>
## Mine a 3×3×3 cube

Use `AREA_BREAK` with `radius: 1` on `MINE_BLOCK`. Vanilla handles the center. After a successful break the plugin starts on up to 26 neighbors the next tick. The cube extends one block along each axis. The layer facing you may already be air.

### Complete tool enchantment

The pickaxe below activates on stone, deepslate or ores. Each neighbor has to pass the action’s own filter as well. `anvil: true` enables anvil application. Save as `enchantments/tools/quarry_cube.yml`.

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

**Applying it to a pickaxe** Save the file and translations, run `/fe reload` and wait for success. A player with `fotia.enchantment.enchant` can hold an eligible pickaxe in the main hand and run `/fe enchant quarry_cube 1`. An administrator with `fotia.enchantment.give` can run `/fe give <player> quarry_cube 1` to enchant the online player's main-hand item. Both commands check item eligibility and enchantment limits.

### Shapes and limits

| Action | Selection at radius 1 | Omitted radius |
| --- | --- | --- |
| `BLOCK_BREAK` | Center only. Skipped when already broken | Center only |
| `AREA_BREAK` | `CUBE` covers 27 positions, `PLANE` covers 9, `TUNNEL` covers 9 per layer | Radius 2, default shape `CUBE` |
| `SPHERE_BREAK` | Center and six face neighbors, 7 positions | Radius 2, 33 positions |
| `LINE_BREAK` | Vertical line along world Y, 3 positions | Radius 2, 5 vertical positions |
| `VEIN_MINE` | Follows adjacent matching materials using `max-blocks` | Up to 16 additional breaks |

- Side length for `AREA_*` is `2 × radius + 1`. `PLANE` is perpendicular to the player’s facing. `TUNNEL` starts at that plane and extends forward for `depth` layers, defaulting to the side length. Pitch beyond 45° up or down selects the vertical axis. Otherwise the horizontal facing is used. Radius 1 and depth 4 cover up to 36 positions.
- `event_block_is.blocks` checks the event block. `standing_on_block` checks underfoot and `looking_at_block` checks the line of sight. Combine `allowed-blocks` and `allowed-block-groups` as a union. Omitting both allows everything. `excluded-blocks` and `excluded-block-groups` take precedence. Use exact names or one wildcard at either end, such as `"OAK_*"` or `"*_ORE"`. Groups include `ORES` (including ancient debris), `LOGS` (including wood, stems and hyphae), `CROPS`, `CONTAINERS` and `SHULKER_BOX` (all colors). Replacement, replanting and drop actions share these filters.
- `same-material` restricts neighbors to the center material. It defaults to true for veins and false elsewhere. `require-correct-tool` defaults to false. Enable it to check harvest tier when needed and require a speed advantage on hand-harvestable blocks. `durability-reserve` defaults to 0 and stops extra operations at the remaining durability threshold. Changing tools, slots or worlds, or reloading the plugin, stops the job.
- `max-blocks` counts successful operations per job. The original break does not use this allowance. Each position is checked for height, loaded chunk, region ownership, world border and any active WorldGuard protection. Breaks use the player’s normal drop and durability rules. Protected positions are skipped. Extra breaks cannot recursively expand the area, but their drops can still trigger actions.
- Limits live in `config.yml` under `mining.range`. Defaults are `max-radius: 8`, `max-depth: 32` and `max-blocks: 512`. Each job processes up to `blocks-per-tick: 32` successes and scans up to `checks-per-tick: 512` positions per tick, deferring the rest. Regular events scan both hands and armor. `mainhand_is` checks only the main-hand material.
- Mining and replanting reserve an estimated action budget before each batch. Jobs wait at most `max-wait-ticks: 20` consecutive ticks when the remaining budget is insufficient. Set 0 to stop immediately. Keep `performance.max-effects-per-tick` large enough to cover one block’s entire action chain, including drop and durability events.

**Sneak to mine a single block.** Keep the block condition above and append the following `none_of` entry. Sneaking disables only the extra action.

```yaml
conditions:
  - type: event_block_is
    blocks: [STONE, DEEPSLATE, "*_ORE"]
  - type: none_of
    conditions:
      - type: is_sneaking
```

**Veins and logs.** This `MINE_ORE` rule searches all 26 neighbors, including diagonals, expanding only from successful breaks. Use `MINE_BLOCK` with `allowed-block-groups: [LOGS]` to fell connected logs. Mixed veins require `same-material: false` and an explicit allowlist.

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

### Drops and collection

- `BLOCK_ITEM_DROP` supplies real item entities. Run `SMELT`, `BONUS_DROP` and `DROP_TELEKINESIS` in order so each step sees the previous result. `allowed-items` and `excluded-items` check the current stack. Block filters check the original block. Put either `DROP_AUTO_PICKUP` or `DROP_TELEKINESIS` last. `overflow: DROP` leaves excess at the drop location. `PLAYER` moves it to the player’s feet.
- Break triggers such as `MINE_BLOCK` queue operations until actual drops appear. Canceled breaks, disabled drops and empty results create no extra items. Avoid processing the same loot at both stages. `HARVEST` edits the right-click harvest list, for example sweet berries. Kill events can edit death drops except those of players.
- `BONUS_DROP` reads `multiplier` first. Without it the factor is `1 + max(0, value)`. `value: 1` doubles drops while `multiplier: 1` leaves them unchanged. A multiplier at or below 1 skips the action. Each stack rounds up and caps at its stack limit. Exclusions match the source material. `excluded-block-groups: [SHULKER_BOX]` covers all colors. Exclusions only block multiplication, leaving breaking and collection unaffected.
- `mining.natural-ore-protection.enabled` in `config.yml` defaults to true. Marked player-placed ores skip `MINE_ORE`, `BLOCK_ITEM_DROP` and `BONUS_DROP`. The default tracker covers `"*_ORE"` and `ANCIENT_DEBRIS`. Add `skip-player-placed: true` to an area action to skip marked positions. Untracked ordinary stone can still break.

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

The whole group shares a 15% chance. Move `conditions` inside `BONUS_DROP` to roll for the bonus alone and still run smelting and collection in order.

**Filter aliases.** `excluded-blocks` accepts `exclude-blocks`, `excluded-materials` and `exclude-materials`. `excluded-block-groups` accepts `exclude-block-groups`, `excluded-groups` and `exclude-groups`. `SHULKER` and `SHULKER_BOXES` are aliases for `SHULKER_BOX`.

**Smelting map.** `SMELT` and `*_AUTO_SMELT` share the table below. `recipes` adds or overrides individual input materials. Unmatched items stay unchanged. Conversion preserves count and skips stacks larger than the output stack limit.

| Dropped item | Result |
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
## One enchantment per file

Place files at `enchantments/<category>/<id>.yml`. The loader scans the root and its immediate subdirectories for `.yml` files. Deeper paths are skipped. Use `melee`, `ranged`, `armor`, `tools` or `universal`. Put `id` and other fields at the root. Only locale files wrap an entry in its enchantment ID.

| Field | Type, default and usage |
| --- | --- |
| `id` | Unique lowercase ID. Prefer letters, digits and underscores. Defaults to the filename stem and is lowercased. Check for collisions across folders. |
| `enabled` / `curse` | Booleans default to `true` / `false`. Marking a curse does not create a penalty action. |
| `max-level` | Integer, minimum and default 1. |
| `rarity` | Use a key in `rarity.yml`. Built-ins are `dustlight`, `moonlit`, `radiant`, `aureate`, `divine`. |
| `group` | Choose a `groups.yml` key. Built-ins are `fire`, `ice`, `lightning`, `defensive`, `offensive`, `utility`, `movement`, `mining`. Check `max-per-item` and `limits.yml` too. |
| `category` | Match the folder. If absent, the immediate subdirectory supplies it. |
| `applicable-items` | Required nonempty string list. Mix categories and exact Bukkit item names. Use `[ALL]` alone for unrestricted items. |
| `conflicts` | Defaults to `[]`. Supply existing or jointly defined custom IDs, or keys like `minecraft:silk_touch`. Unresolved references generate warnings. |
| `obtain` | Boolean switches `enchanting-table`, `anvil` and `villager-trade` each default to `true`. The loader ignores `loot-table` although 13 bundled files still contain it. |
| `enchanting-table-weight` | Nonnegative relative table weight, default 10. Use the switch to disable acquisition. |
| `villager-trade-price-range` | Optional, default `[10, 30]`. For enabled trading, use two integers with 0 ≤ minimum ≤ maximum. The loader also accepts `{min: 10, max: 30}`. Omit for disabled trading. |
| `codex-pools` | Optional map from codex pool rarity IDs to nonnegative integer weights. Only positive weights enter a pool. Omit the map or leave it empty to skip all pools. |
| `effects` | List of effect blocks. Supply at least one for gameplay. Each block requires a registered `trigger` and nonempty `actions`. |

Keep the table weight and price range at the root. Legacy `obtain.enchanting-table-weight` and `obtain.villager-trade-price-range` are fallbacks. Avoid obsolete `item-groups`, `materials`, `enchanting-table.weight`, `codex.enabled` and `codex.weight`.

### Applicable items

- `SWORD`, `AXE`, `PICKAXE`, `SHOVEL` and `HOE` each expand to wood, stone, iron, gold, diamond and netherite.
- `HELMET`, `CHESTPLATE`, `LEGGINGS` and `BOOTS` cover leather, chainmail, iron, gold, diamond and netherite. The helmet category includes the turtle helmet.
- `BOW`, `CROSSBOW`, `TRIDENT`, `FISHING_ROD`, `SHIELD` and `ELYTRA` match the corresponding items individually. For extra materials verify the target server's Bukkit names and list them explicitly, for example `[DIAMOND_PICKAXE, NETHERITE_PICKAXE]`.

### Merging enchanted books on an anvil

Anvils and the breakthrough stone menu share these rules. Upgrades add missing settings under the top-level `anvil` section in `config.yml`. The separate `obtain.anvil` switch still controls access to custom enchantments.

- `anvil.prevent-no-upgrade` defaults to `false`, matching vanilla Java behavior. A compatible book can be consumed even at the level cap or when the book has a lower level. Set it to `true` to keep items and XP when a merge would neither add an enchantment nor raise a level.
- `anvil.allow-partial-apply` defaults to `true`, matching vanilla behavior. Applying a Sharpness and Protection book to a sword transfers only Sharpness and consumes the whole book. With `false`, every entry must be compatible and, if no-upgrade protection is enabled, each must add or improve an enchantment.
- A book with no applicable enchantments is always rejected. Equal-level books combine up to `max-level`. For example, with a cap of X in `vanilla/sharpness.yml`, two Sharpness V books give Sharpness VI.

<a id="rules"></a>
## Effect blocks, cooldowns and formulas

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

1. Each effect block has one trigger. Its `conditions` run once and gate the entire group. An action’s own `conditions` gate only that action. Omit them or use `[]` for no restrictions. All entries in a list must pass. Use `type: chance` for a probability.
2. Action conditions are checked before executing eligible actions in list order. Put parameters alongside `type`. Use separate blocks for separate cooldowns. Gate an action by level with `expression_true`, for example `"{level} >= 2"`.
3. `cooldown` defaults to 0 per player, enchantment ID and block index. An exact `cooldown-levels` entry wins over `cooldown-formula` rounded to nonnegative ticks, followed by the fixed value. Levels 1–3 in the example give 100, 80 and 60 ticks. A `cooldown-group` shares one timer across blocks or enchantments on the same player. The first block to run sets the duration. No timer starts when every action fails its conditions or explicitly skips. Scheduled jobs count when accepted.
4. Regular events scan both hands and armor. `HOLD` checks the main hand and `WEAR` checks individual armor slots. `item_*` checks the event item, which can differ from the source of the enchantment. When WorldGuard is active the plugin checks `fotia-enchant-deny` at the player and checks individual positions for area operations.
5. `performance.max-effects-per-tick` in `config.yml` defaults to 50. Eligible actions reserve budget together. Insufficient budget skips the group. Area actions also follow `mining.range`. Normally 20 ticks equal one second and 2 health points equal one heart.

### Active skills, armor changes and bundled defaults

`INTERACT_BLOCK` defaults to `interaction: BLOCK`. `AIR` accepts a main-hand item used on air. `BOTH` accepts both interactions. `CHANGE_ARMOR` defaults to `armor-change: ANY` for the usual equipment scan. `EQUIP` checks only the incoming item and `UNEQUIP` only the outgoing one. A swap can match the old item and then the new one.

Right-clicking air grants a temporary shield in this example. Level two unlocks cleansing. The sneak speed boost shares a 100-tick cooldown with the shield.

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

Night Runner and Crop Blessing benefit from fixes to time checks and harvest handling without changing their YAML. For the other seven entries, the plugin loads the corrected `effects` in memory only if the entire list matches the previous default. It leaves files on disk unchanged. If validation flags a custom effect, use the table below to update it.

| File | Actual behavior and suggested usage |
| --- | --- |
| `armor/thorn_nova.yml` | `players_nearby` uses `min: 2` for at least two other players. `TRUE_DAMAGE` acts on the current living target. |
| `universal/night_runner.yml` | `time` accepts inclusive ranges, including `"23000-1000"` across midnight. |
| `ranged/frost_arrow.yml` and `ranged/piercing_gust.yml` | Apply bonus damage on the bow or crossbow damage event. Piercing Gust pushes away from the shooter. |
| `universal/xp_boost.yml` | `GAIN_XP` uses `XP_MULTIPLY` to add 25% per level. |
| `ranged/homing_arrow.yml` | Steers toward eligible targets ahead every tick from launch, using a turn rate of 0.68. |
| `tools/crop_blessing.yml` and `tools/gardener_grace.yml` | The first multiplies actual `HARVEST` items. The second adds growth stages during fertilization with `BLOCK_AGE_CROP`. |
| `tools/quarry_echo.yml` | `event_block_is` matches the block being mined. |

### Numbers and predicates

Numeric runtime expressions accept `{level}`, trigger `{value}` and `{alt_value}`, decimals, parentheses and `+ - * /`. Quote formulas such as `"{level} * 2 + 1"`. Functions like `floor()` and `min()` are unsupported. `expression_true` and `expression_false` also accept one top-level comparison using `>`, `>=`, `<`, `<=`, `==` or `!=`. With no comparison a positive result is true. Combine tests with nested conditions.

Use integer literals for fixed cooldowns, level maps, weights, prices and list counts. Many action numbers accept formulas. Keep material names, tags, booleans and radii on `near_block`, `near_entity_type` and `near_player_count` literal. Item descriptions render without an event. Prefer `{level}` for displayable scaling.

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
## Trigger reference

Use uppercase trigger and action IDs and lowercase condition IDs. Tables give the event source and both formula inputs. Here `{alt_value}` is block hardness, so the sound requires positive hardness.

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

- The target column means a living-entity reference can be supplied. It can be absent or already dead. For live targets choose an appropriate damage or attack event and check `target_exists` for presence. Kill victims are typically dead.
- `MELEE_ATTACK` and `TAKE_DAMAGE` run at `HIGHEST` priority. `TAKE_DAMAGE` has no attacker in its context. `THORNS` reads the damage source from the event.
- The `DODGE`, `BUY_ITEM` and `SELL_ITEM` triggers require explicit calls from other logic. Installing this plugin alone does not supply those dodge and shop events. The names `DODGE`, `HEAL` and `SMELT` have separate meanings under `actions`.
- The item column identifies the context item available to `item_*` conditions. An arrow indicates a fallback. Equipment scans are separate. Use the first column as the `trigger` field, adding a dash and a space for a new list entry.
- `BOW_ATTACK` and `CROSSBOW_ATTACK` modify damage at `HIGH` priority using the weapon recorded on the arrow. Switching items after shooting cannot apply the new weapon to an earlier arrow. `PROJECTILE_HIT_ENTITY` provides hit details. Modifying damage requires a damage event.

### Melee and ranged attacks

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: MELEE_ATTACK` | Normal melee hit on a living target | `EntityDamageByEntityEvent` | Possible | Main hand | Final damage / predicted HP, min 0 |
| `trigger: MELEE_ATTACK_CRITICAL` | Melee crit heuristic using support, descent and sprint state | `EntityDamageByEntityEvent` | Possible | Main hand | Final damage / 1.5 |
| `trigger: MELEE_ATTACK_BEHIND` | Melee from behind, dot product below -0.5 | `EntityDamageByEntityEvent` | Possible | Main hand | Final damage / 0 |
| `trigger: MELEE_ATTACK_WHILE_AIRBORNE` | Melee without support underfoot | `EntityDamageByEntityEvent` | Possible | Main hand | Final damage / fall distance |
| `trigger: MELEE_ATTACK_SWEEP` | Each sweep damage event | `EntityDamageByEntityEvent` | Possible | Main hand | Final damage / nearby living count |
| `trigger: MELEE_ATTACK_COMBO` | Repeated melee against one target. Resets to 1 after a gap over 3 s or a target change | `EntityDamageByEntityEvent` | Possible | Main hand | Final damage / hit count |
| `trigger: BOW_ATTACK` | Bow arrow deals damage | `EntityDamageByEntityEvent` | Yes | Firing bow | Final damage / shooter-to-arrow distance |
| `trigger: CROSSBOW_ATTACK` | Crossbow arrow deals damage | `EntityDamageByEntityEvent` | Yes | Firing crossbow | Final damage / shooter-to-arrow distance |
| `trigger: TRIDENT_ATTACK` | Thrown trident deals damage | `EntityDamageByEntityEvent` | Possible | Trident | Final damage / distance to trident |
| `trigger: BOW_SHOOT` | Fire a bow | `EntityShootBowEvent` | — | Firing weapon | Bow force / 0 |
| `trigger: CROSSBOW_SHOOT` | Fire a crossbow | `EntityShootBowEvent` | — | Firing weapon | 1 / 0 |
| `trigger: TRIDENT_THROW` | Throw a trident | `ProjectileLaunchEvent` | — | Trident | 1 / 0 |
| `trigger: PROJECTILE_HIT_ENTITY` | Projectile hits an entity. Only living hits supply a target | `ProjectileHitEvent` | Possible | Main hand | 0 / shooter-to-projectile distance |
| `trigger: PROJECTILE_HIT_BLOCK` | Projectile hits a block. Supplies the hit block | `ProjectileHitEvent` | — | Main hand | 1 / 0 |
| `trigger: HEADSHOT` | Projectile damage within 0.6 blocks of eye height | `EntityDamageByEntityEvent` | Possible | Main hand | Final damage / 0 |
| `trigger: ARROW_BOUNCE` | Arrow hits a block while still unembedded. Approximate bounce detection | `ProjectileHitEvent` | — | Main hand | 1 / 0 |

### Kills and assists

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: KILL` | Kill a living entity. Target is dead | `EntityDeathEvent` | Possible | Main hand | 1 / victim max HP |
| `trigger: KILL_PLAYER` | Kill a player | `PlayerDeathEvent` | Possible | Main hand | 1 / 0 |
| `trigger: KILL_BOSS` | Kill an ender dragon or wither | `EntityDeathEvent` | Possible | Main hand | 1 / 0 |
| `trigger: KILL_STREAK` | Count kills until death or logout | `EntityDeathEvent` | Possible | Main hand | Kills in streak / 0 |
| `trigger: ASSIST` | Contribute damage without the killing blow | `EntityDeathEvent` | Possible | Main hand | Accumulated damage / 0 |
| `trigger: FIRST_BLOOD` | First recorded player kill of another player for this loaded class | `PlayerDeathEvent` | Possible | Main hand | 1 / 0 |

### Damage and defense

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: TAKE_DAMAGE` | Any incoming damage. No attacker target | `EntityDamageEvent` | — | Chest → main hand | Final damage / predicted HP |
| `trigger: TAKE_ENTITY_DAMAGE` | Damage by an entity. Target only for a living direct damager | `EntityDamageByEntityEvent` | Possible | Chest → main hand | Final damage / 0 |
| `trigger: TAKE_PLAYER_DAMAGE` | Damage by a player or their projectile. Targets the attacker | `EntityDamageByEntityEvent` | Possible | Chest → main hand | Final damage / 0 |
| `trigger: TAKE_PROJECTILE_DAMAGE` | Projectile damage. Living shooter is the target when available | `EntityDamageByEntityEvent` | Possible | Chest → main hand | Final damage / 0 |
| `trigger: FALL_DAMAGE` | Fall damage | `EntityDamageEvent` | — | Chest → main hand | Final damage / fall distance |
| `trigger: FIRE_DAMAGE` | Fire contact or fire tick damage | `EntityDamageEvent` | — | Chest → main hand | Final damage / 0 |
| `trigger: EXPLOSION_DAMAGE` | Entity or block explosion damage | `EntityDamageEvent` | — | Chest → main hand | Final damage / 0 |
| `trigger: POISON_DAMAGE` | Poison damage | `EntityDamageEvent` | — | Chest → main hand | Final damage / 0 |
| `trigger: WITHER_DAMAGE` | Wither damage | `EntityDamageEvent` | — | Chest → main hand | Final damage / 0 |
| `trigger: DROWNING_DAMAGE` | Drowning damage | `EntityDamageEvent` | — | Chest → main hand | Final damage / 0 |
| `trigger: VOID_DAMAGE` | Void damage | `EntityDamageEvent` | — | Chest → main hand | Final damage / 0 |
| `trigger: MAGIC_DAMAGE` | Damage with cause MAGIC | `EntityDamageEvent` | — | Chest → main hand | Final damage / 0 |
| `trigger: SHIELD_BLOCK` | Damage by an entity while blocking. Difference includes other reductions | `EntityDamageByEntityEvent` | Possible | Off hand → main hand | Raw damage / raw minus final |
| `trigger: ARMOR_ABSORB` | Raw damage exceeds final damage from any mitigation | `EntityDamageEvent` | — | Chest → main hand | Mitigated / final damage |
| `trigger: DODGE` | Requires an external caller. The built-in action only cancels an event | External | Possible | Chest → main hand | Caller value / 0 |
| `trigger: RESURRECT` | Player resurrection event | `EntityResurrectEvent` | — | Main hand | 1 / 0 |
| `trigger: NEAR_DEATH` | Predicted HP above zero and at most 20% of max | `EntityDamageEvent` | — | Chest → main hand | Predicted HP / max HP |

### Death, respawn and recovery

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: DEATH` | Player dies | `PlayerDeathEvent` | — | Main hand | 1 / 0 |
| `trigger: RESPAWN` | Player respawns | `PlayerRespawnEvent` | — | Main hand | 1 / 0 |
| `trigger: HEAL` | Player health regain event | `EntityRegainHealthEvent` | — | Main hand | Regain amount / current HP |
| `trigger: NATURAL_REGEN` | Natural or satiated regeneration | `EntityRegainHealthEvent` | — | Main hand | Regain amount / current HP |
| `trigger: GAIN_ABSORPTION` | Absorption potion effect added | `EntityPotionEffectEvent` | — | Main hand | Displayed level / duration in ticks |

### Mining, placement and interaction

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: MINE_BLOCK` | Player breaks a block. Use this for area mining | `BlockBreakEvent` | — | Main hand | 1 / block hardness |
| `trigger: MINE_BLOCK_PROGRESS` | Block damage starts. No continuous progress value | `BlockDamageEvent` | — | Main hand | 1 / 0 |
| `trigger: MINE_ORE` | Break an _ORE material or ancient debris, subject to placed-ore protection | `BlockBreakEvent` | — | Main hand | 1 / 0 |
| `trigger: MINE_DEEPSLATE` | Break a material containing DEEPSLATE in its name | `BlockBreakEvent` | — | Main hand | 1 / 0 |
| `trigger: BLOCK_ITEM_DROP` | Block produces item entities, subject to placed-ore protection | `BlockDropItemEvent` | — | Main hand | Item entity count / 0 |
| `trigger: PLACE_BLOCK` | Place a block | `BlockPlaceEvent` | — | Event item | 1 / 0 |
| `trigger: BREAK_SPAWNER` | Break a spawner | `BlockBreakEvent` | — | Main hand | 1 / 0 |
| `trigger: INTERACT_BLOCK` | Right-click a block. Set `interaction` to BLOCK, AIR or BOTH | `PlayerInteractEvent` | — | Event item | 1 / 0 |

### Farming and animals

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: HARVEST` | Right-click harvest with the actual harvested stacks | `PlayerHarvestBlockEvent` | — | Main hand | 1 / 0 |
| `trigger: HARVEST_TREE` | Break a block whose name contains _LOG, _STEM, _WOOD or _HYPHAE | `BlockBreakEvent` | — | Main hand | 1 / 0 |
| `trigger: BONEMEAL_CROP` | Fertilize with bone meal when a player is known | `BlockFertilizeEvent` | — | Main hand | 1 / 0 |
| `trigger: PLANT_SEED` | Place a listed crop, stem, sapling or other supported plant | `BlockPlaceEvent` | — | Event item | 1 / 0 |
| `trigger: SHEAR_ENTITY` | Shear an entity | `PlayerShearEntityEvent` | Possible | Main hand | 1 / 1 |
| `trigger: SHEAR_BLOCK` | Right-click a block with shears, regardless of yield | `PlayerInteractEvent` | — | Event item | 1 / 0 |
| `trigger: BREED_ANIMAL` | Player breeds animals | `EntityBreedEvent` | — | Main hand | 1 / XP |
| `trigger: TAME_ANIMAL` | Tame an animal | `EntityTameEvent` | Possible | Main hand | 1 / 0 |
| `trigger: MILK_COW` | Right-click a cow with an empty bucket | `PlayerInteractEntityEvent` | Possible | Event item | 1 / 0 |
| `trigger: COMPOST_ITEM` | Right-click a composter even if its level stays the same | `PlayerInteractEvent` | — | Event item | 1 / 0 |

### Crafting, workstations and trade

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: CRAFT` | Craft an item | `CraftItemEvent` | — | Recipe result | Recipe result count / 0 |
| `trigger: SMELT` | Extract furnace output | `FurnaceExtractEvent` | — | Main hand | 1 / XP to drop |
| `trigger: BREW` | Brew completes with a player viewing the stand | `BrewEvent` | — | Main hand | 1 / 0 |
| `trigger: ENCHANT_ITEM` | Enchant at a table | `EnchantItemEvent` | — | Event item | Level cost / highest applied level |
| `trigger: SMITH_ITEM` | Smith an item | `SmithItemEvent` | — | Current slot | 1 / 0 |
| `trigger: GRIND_ITEM` | Click grindstone result slot 2 | `InventoryClickEvent` | — | Current slot | 1 / 0 |
| `trigger: ANVIL_USE` | Click anvil result slot 2 | `InventoryClickEvent` | — | Current slot | Repair cost / 0 |
| `trigger: LOOM_USE` | Click loom result slot 3 | `InventoryClickEvent` | — | Current slot | 1 / 0 |
| `trigger: CARTOGRAPHY_USE` | Click cartography result slot 2 | `InventoryClickEvent` | — | Current slot | 1 / 0 |
| `trigger: STONECUTTER_USE` | Click stonecutter result slot 1 | `InventoryClickEvent` | — | Current slot | 1 / 0 |
| `trigger: REPAIR_ITEM` | Item mending event | `PlayerItemMendEvent` | — | Event item | Repair amount / 0 |
| `trigger: VILLAGER_TRADE` | Select a merchant offer, possibly before completing a trade | `TradeSelectEvent` | — | Main hand | 1 / 0 |
| `trigger: SELL_ITEM` | External shop supplies a sale | External | — | Supplied item | Price / 0 |
| `trigger: BUY_ITEM` | External shop supplies a purchase | External | — | Supplied item | Price / 0 |

### Item and equipment events

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: CONSUME` | Consume an item | `PlayerItemConsumeEvent` | — | Event item | 1 / food nutrition if available, else 0 |
| `trigger: PICK_UP_ITEM` | Pick up an item | `EntityPickupItemEvent` | — | Picked-up stack | Stack size / 0 |
| `trigger: DROP_ITEM` | Player drops an item | `PlayerDropItemEvent` | — | Dropped stack | Stack size / 0 |
| `trigger: DAMAGE_ITEM` | Item takes durability damage | `PlayerItemDamageEvent` | — | Event item | Damage to item / predicted remaining durability |
| `trigger: ITEM_BREAK` | Item breaks | `PlayerItemBreakEvent` | — | Broken item | 1 / 0 |
| `trigger: HOLD_ITEM_CHANGE` | Switch hotbar slot. Uses the new slot item | `PlayerItemHeldEvent` | — | New hotbar slot | 1 / 0 |
| `trigger: CHANGE_ARMOR` | `armor-change` accepts ANY, EQUIP or UNEQUIP | `PlayerArmorChangeEvent` | — | Outgoing item on UNEQUIP, otherwise incoming | 1 / 0 |
| `trigger: THROW_EGG` | Throw an egg | `ProjectileLaunchEvent` | — | Main hand | 1 / 0 |
| `trigger: THROW_SNOWBALL` | Throw a snowball | `ProjectileLaunchEvent` | — | Main hand | 1 / 0 |
| `trigger: THROW_ENDER_PEARL` | Throw an ender pearl | `ProjectileLaunchEvent` | — | Main hand | 1 / 0 |
| `trigger: USE_FIREWORK` | Right-click a firework rocket with item use allowed | `PlayerInteractEvent` | — | Event item | 1 / 0 |
| `trigger: FILL_BUCKET` | Fill a bucket | `PlayerBucketFillEvent` | — | Main hand | 1 / 0 |
| `trigger: EMPTY_BUCKET` | Empty a bucket | `PlayerBucketEmptyEvent` | — | Main hand | 1 / 0 |

### Movement and vehicles

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: JUMP` | Player jumps | `PlayerJumpEvent` | — | Main hand | 1 / 0 |
| `trigger: DOUBLE_JUMP` | Start flying outside creative or spectator. Requires flight toggling to be available | `PlayerToggleFlightEvent` | — | Main hand | 1 / 0 |
| `trigger: SPRINT_START` | Start sprinting | `PlayerToggleSprintEvent` | — | Main hand | 1 / 0 |
| `trigger: SPRINT_STOP` | Stop sprinting | `PlayerToggleSprintEvent` | — | Main hand | 1 / 0 |
| `trigger: SNEAK_START` | Start sneaking | `PlayerToggleSneakEvent` | — | Main hand | 1 / 0 |
| `trigger: SNEAK_STOP` | Stop sneaking | `PlayerToggleSneakEvent` | — | Main hand | 1 / 0 |
| `trigger: DEPLOY_ELYTRA` | Start gliding | `EntityToggleGlideEvent` | — | Main hand | 1 / 0 |
| `trigger: ELYTRA_BOOST` | Right-click a firework rocket while gliding | `PlayerInteractEvent` | — | Main hand | 1 / 0 |
| `trigger: ELYTRA_GLIDE` | Periodic checks while gliding | Periodic | — | Main hand | Velocity magnitude / 0 |
| `trigger: RIPTIDE` | Activate Riptide | `PlayerRiptideEvent` | — | Event item | 1 / 0 |
| `trigger: ENTER_WATER` | Cross into liquid, including lava | `PlayerMoveEvent` | — | Main hand | 1 / 0 |
| `trigger: EXIT_WATER` | Cross out of liquid, including lava | `PlayerMoveEvent` | — | Main hand | 1 / 0 |
| `trigger: SWIM` | Move while swimming | `PlayerMoveEvent` | — | Main hand | Distance moved / 0 |
| `trigger: ENTER_LAVA` | Move into lava from a non-lava block | `PlayerMoveEvent` | — | Main hand | 1 / 0 |
| `trigger: TELEPORT` | Player teleports | `PlayerTeleportEvent` | — | Main hand | Distance in same world, else 0 / 0 |
| `trigger: ENTER_VEHICLE` | Enter a vehicle | `VehicleEnterEvent` | — | Main hand | 1 / 0 |
| `trigger: EXIT_VEHICLE` | Exit a vehicle | `VehicleExitEvent` | — | Main hand | 1 / 0 |
| `trigger: TOGGLE_FLIGHT` | Toggle flight | `PlayerToggleFlightEvent` | — | Main hand | 1 / 0 |
| `trigger: LAND` | Change block with support underfoot and fall distance over 0.5 | `PlayerMoveEvent` | — | Main hand | Fall distance / 0 |

### Status and experience

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: POTION_EFFECT` | Potion effect added, ADDED only | `EntityPotionEffectEvent` | — | Main hand | Displayed level / duration in ticks |
| `trigger: LOSE_POTION_EFFECT` | Potion effect removed or cleared | `EntityPotionEffectEvent` | — | Main hand | 1 / 0 |
| `trigger: GAIN_XP` | Positive experience gain. Supports XP_MULTIPLY | `PlayerExpChangeEvent` | — | Main hand | Experience points / 0 |
| `trigger: LEVEL_UP` | XP level increases | `PlayerLevelChangeEvent` | — | Main hand | New level / old level |
| `trigger: GAIN_HUNGER` | Food level increases | `FoodLevelChangeEvent` | — | Main hand | Increase / new food level |
| `trigger: LOSE_HUNGER` | Food level decreases | `FoodLevelChangeEvent` | — | Main hand | Decrease / new food level |
| `trigger: CATCH_FIRE` | Player catches fire | `EntityCombustEvent` | — | Main hand | 1 / event burn duration |
| `trigger: EXTINGUISH` | Check for the end of burning every 5 ticks | Periodic | — | Main hand | 1 / 0 |
| `trigger: FREEZE` | Player takes freeze damage | `EntityDamageEvent` | — | Main hand | 1 / final damage |

### Fishing

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: CAST_ROD` | Cast a fishing rod | `PlayerFishEvent` | — | Main hand | 1 / 0 |
| `trigger: BITE` | Fish bites | `PlayerFishEvent` | — | Main hand | 1 / 0 |
| `trigger: CATCH_FISH` | Catch an item. May also trigger treasure or junk | `PlayerFishEvent` | — | Main hand | 1 / 0 |
| `trigger: CATCH_TREASURE` | Fish up an enchanted book, bow, rod, name tag, nautilus shell or saddle | `PlayerFishEvent` | — | Main hand | 1 / 0 |
| `trigger: CATCH_JUNK` | Fish up a listed junk item such as a stick or bone | `PlayerFishEvent` | — | Main hand | 1 / 0 |
| `trigger: CATCH_ENTITY` | Hook an entity. Living catches supply a target | `PlayerFishEvent` | Possible | Main hand | 1 / 0 |
| `trigger: REEL_IN` | Reel in, REEL_IN state only | `PlayerFishEvent` | — | Main hand | 1 / 0 |
| `trigger: HOOK_IN_GROUND` | Hook in a block, IN_GROUND state only | `PlayerFishEvent` | — | Main hand | 1 / 0 |

### Entity interactions

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: ENTITY_TARGET_ME` | An entity targets the player. A living source becomes the target | `EntityTargetLivingEntityEvent` | Possible | Main hand | 1 / 0 |
| `trigger: ENTITY_SPAWN_NEAR` | Entity spawns within 16 blocks. Living spawns supply a target | `EntitySpawnEvent` | Possible | Main hand | 1 / 0 |
| `trigger: COLLIDE_WITH_ENTITY` | Approximate living contact within 1.5 blocks per axis, checked every 5 ticks with a 500 ms limit | Periodic | Possible | Main hand | 1 / 0 |
| `trigger: LEASH_ENTITY` | Leash an entity | `PlayerLeashEntityEvent` | Possible | Main hand | 1 / 0 |
| `trigger: UNLEASH_ENTITY` | Player unleash attributed to the first player within 6 blocks | `EntityUnleashEvent` | Possible | Main hand | 1 / 0 |
| `trigger: INTERACT_ENTITY` | Interact with an entity. A living entity supplies a target | `PlayerInteractEntityEvent` | Possible | Main hand | 1 / 0 |
| `trigger: MOUNT_ENTITY` | Mount an entity. Living mounts supply a target | `EntityMountEvent` | Possible | Main hand | 1 / 0 |
| `trigger: DISMOUNT_ENTITY` | Dismount. Living mounts supply a target | `EntityDismountEvent` | Possible | Main hand | 1 / 0 |

### Environment and server

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: CHANGE_BIOME` | Move to a block in another biome | `PlayerMoveEvent` | — | Main hand | 1 / 0 |
| `trigger: CHANGE_WORLD` | Change worlds | `PlayerChangedWorldEvent` | — | Main hand | 1 / 0 |
| `trigger: LIGHTNING_STRIKE_NEAR` | Lightning strikes within 64 blocks | `LightningStrikeEvent` | — | Main hand | Strike distance / 0 |
| `trigger: WIN_RAID` | Raid winners, falling back to players within 96 blocks if the list is empty | `RaidFinishEvent` | — | Main hand | 1 / 0 |
| `trigger: SEND_CHAT` | Player sends chat | `AsyncChatEvent` | — | Main hand | 1 / 0 |
| `trigger: RUN_COMMAND` | Player command preprocessing | `PlayerCommandPreprocessEvent` | — | Main hand | 1 / 0 |
| `trigger: JOIN_SERVER` | Player joins | `PlayerJoinEvent` | — | Main hand | 1 / 0 |
| `trigger: LEAVE_SERVER` | Player quits | `PlayerQuitEvent` | — | Main hand | 1 / 0 |
| `trigger: COMPLETE_ADVANCEMENT` | Complete an advancement | `PlayerAdvancementDoneEvent` | — | Main hand | 1 / 0 |
| `trigger: ENTER_BED` | Successfully enter a bed | `PlayerBedEnterEvent` | — | Main hand | 1 / 0 |
| `trigger: LEAVE_BED` | Leave a bed | `PlayerBedLeaveEvent` | — | Main hand | 1 / 0 |
| `trigger: WAKE_UP` | Also fires on bed exit. Avoid double rewards with LEAVE_BED | `PlayerBedLeaveEvent` | — | Main hand | 1 / 0 |

### Blocks and containers

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: BELL_RING` | Player rings a bell | `BellRingEvent` | — | Main hand | 1 / 0 |
| `trigger: NOTE_BLOCK_PLAY` | Note plays for the nearest player within 6 blocks | `NotePlayEvent` | — | Main hand | 1 / note ID |
| `trigger: CAULDRON_LEVEL_CHANGE` | Player changes a cauldron level | `CauldronLevelChangeEvent` | — | Main hand | New level / 0 |
| `trigger: PRESSURE_PLATE` | Step on a pressure plate | `PlayerInteractEvent` | — | Main hand | 1 / 0 |
| `trigger: TRIPWIRE` | Touch tripwire | `PlayerInteractEvent` | — | Main hand | 1 / 0 |
| `trigger: OPEN_CONTAINER` | Open a chest, barrel, shulker box, ender chest, hopper, dropper or dispenser | `InventoryOpenEvent` | — | Main hand | 1 / 0 |
| `trigger: CLOSE_CONTAINER` | Close one of the supported containers | `InventoryCloseEvent` | — | Main hand | 1 / 0 |

### Held items, worn items and timers

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: HOLD` | Check only the main hand every 20 ticks | Periodic | — | Main hand | 0 / 0 |
| `trigger: WEAR` | Check each of the four armor slots every 20 ticks | Periodic | — | Current armor slot | 0 / 0 |
| `trigger: TIMER_1S` | Check both hands and armor every 20 ticks | Periodic | — | Main hand | 0 / 0 |
| `trigger: TIMER_5S` | Check both hands and armor every 100 ticks | Periodic | — | Main hand | 0 / 0 |
| `trigger: TIMER_10S` | Check both hands and armor every 200 ticks | Periodic | — | Main hand | 0 / 0 |
| `trigger: TIMER_30S` | Check both hands and armor every 600 ticks | Periodic | — | Main hand | 0 / 0 |
| `trigger: TIMER_60S` | Check both hands and armor every 1200 ticks | Periodic | — | Main hand | 0 / 0 |
| `trigger: TIMER_CUSTOM` | Use triggers.timer-custom-interval in config.yml. Missing or nonpositive values use 200 ticks | Periodic | — | Main hand | 0 / 0 |

### WorldGuard regions

| Trigger YAML | When it fires | Source | Target | Item | `{value}` / `{alt_value}` |
| --- | --- | --- | --- | --- | --- |
| `trigger: ENTER_REGION` | Cross a block boundary into WorldGuard regions. Requires the hook | `PlayerMoveEvent` | — | Main hand | Entered / total at destination |
| `trigger: EXIT_REGION` | Cross a block boundary out of WorldGuard regions. Requires the hook | `PlayerMoveEvent` | — | Main hand | Exited / total at destination |

<a id="conditions"></a>
## Condition reference

The last column contains a YAML flow mapping for the `conditions` list. To use one as a list item, indent it and prefix it with a dash and a space. An entry with just `type` needs no other field. Wrap checks such as `is_sneaking` in `none_of` to negate them.

```yaml
conditions:
  - {type: chance, value: 20}
  - {type: none_of, conditions: [{type: is_sneaking}]}
```

- Use a scalar `value` for a world, biome, weather, target enchantment, armor prefix or potion. The loader may stringify a top-level list. Express alternatives as separate children of `any_of`. Supply a list at each nesting level, up to 16 nested levels.
- Item checks prefer the event item and fall back to the main hand. Hand and worn checks use `material` or `value` with exact item names. Block checks read `block`, `material`, then `value`. Region checks read `region` then `value`. Distances are in blocks. Nearby block and entity searches use axis-aligned ranges.
- Economy, skill, point and job level checks read the main scoreboard. `objective` takes precedence over `key` and defaults to the condition ID. Missing objectives or scores yield 0. Threshold `value` defaults to 0. Job, claim, quest and role tag checks read `tag` or `value`, usually defaulting to the condition ID. Arrange synchronization before using external data.
- `placeholder_*` reads score text when `objective` is set, otherwise literal `actual` text, default empty. A `placeholder` field alone does not evaluate PlaceholderAPI. `cooldown_ready` and `cooldown_active` inspect scoreboard tags. Use `cooldown` or `cooldown_check` for timed gating.

### Thresholds, chance and logic

| Condition | Rule | YAML example |
| --- | --- | --- |
| `chance` | Percent roll. Missing value passes | `{type: chance, value: 25}` |
| `random_weight_passed` | Percentage, default 50. Ignores weight and total | `{type: random_weight_passed, value: 25}` |
| `any_of` | At least one child passes | `{type: any_of, conditions: [{type: is_sneaking}, {type: is_sprinting}]}` |
| `all_of` | All children pass | `{type: all_of, conditions: [{type: is_on_ground}, {type: is_sneaking}]}` |
| `none_of` | No child passes. Useful for negation | `{type: none_of, conditions: [{type: is_sneaking}]}` |
| `at_least_of` | At least required children pass, default 1. Ignores amount | `{type: at_least_of, required: 2, conditions: [{type: in_water}, {type: is_sprinting}, {type: is_swimming}]}` |
| `expression_true` | Arithmetic or one comparison evaluates true. expression takes precedence over value | `{type: expression_true, expression: "{level} >= 2"}` |
| `expression_false` | Same predicate evaluated as false | `{type: expression_false, expression: "{level} == 1"}` |
| `cooldown_check` | Per-player cooldown scoped to this enchantment. Key defaults to default, value to 0 ticks. Committed after actions | `{type: cooldown_check, key: extra, value: 100}` |
| `cooldown_ready` | Player lacks the scoreboard tag. Reads tag or value, default cooldown_active | `{type: cooldown_ready, tag: special_cd}` |
| `cooldown_active` | Player has the scoreboard tag. Reads tag or value, default cooldown_active | `{type: cooldown_active, tag: special_cd}` |
| `trigger_value_above` | Trigger value above the threshold, default 0 | `{type: trigger_value_above, value: 2}` |
| `trigger_value_below` | Trigger value below the threshold, default 0 | `{type: trigger_value_below, value: 10}` |
| `alt_value_present` | Alternate value is nonzero. A meaningful zero still fails | `{type: alt_value_present}` |
| `context_has_block` | Event supplies a block. Use with at: BLOCK | `{type: context_has_block}` |
| `context_has_projectile` | Requires ProjectileHitEvent. Shooting and arrow damage events do not qualify | `{type: context_has_projectile}` |

### Combat history and health

| Condition | Rule | YAML example |
| --- | --- | --- |
| `health_below` | Player HP percentage below value. Supply a threshold | `{type: health_below, value: 30}` |
| `health_percent_above` | Player HP percentage above threshold, default 0 | `{type: health_percent_above, value: 75}` |
| `health_percent_below` | Player HP percentage below threshold, default 100 | `{type: health_percent_below, value: 30}` |
| `health_percent_between` | Inclusive player HP percentage, default 0 through 100 | `{type: health_percent_between, min: 20, max: 60}` |
| `in_combat` | Invulnerability ticks remain or damage taken in the last 5 s. Defaults to true | `{type: in_combat, value: true}` |
| `last_damage_interval` | At least this many ticks since last damage, default 0. Passes without a record | `{type: last_damage_interval, value: 100}` |
| `not_attacked_for` | Same damage history and minimum tick check, default 0 | `{type: not_attacked_for, value: 200}` |
| `kill_streak` | Kill count at least value, default 0. Resets on death or quit | `{type: kill_streak, value: 3}` |
| `consecutive_hits` | Recorded hits on the same target at least value, default 0. Switching target restarts the count | `{type: consecutive_hits, value: 3}` |
| `damage_above` | Event damage above threshold, default 0. Falls back to trigger value outside damage events | `{type: damage_above, value: 4}` |
| `damage_below` | Event damage below threshold, default 0. Same fallback | `{type: damage_below, value: 6}` |

### Player attributes

| Condition | Rule | YAML example |
| --- | --- | --- |
| `xp_level_at_least` | XP level at least value, default 0 | `{type: xp_level_at_least, value: 10}` |
| `xp_level_below` | XP level below value, default 0 | `{type: xp_level_below, value: 30}` |
| `food_level` | Food points below the supplied threshold on a 0–20 scale | `{type: food_level, value: 8}` |
| `food_percent_above` | Food percentage above threshold, default 0 | `{type: food_percent_above, value: 80}` |
| `food_percent_below` | Food percentage below threshold, default 100 | `{type: food_percent_below, value: 50}` |
| `saturation_above` | Saturation above threshold, default 0 | `{type: saturation_above, value: 4}` |
| `oxygen_above` | Remaining air ticks above threshold, default 0 | `{type: oxygen_above, value: 100}` |
| `oxygen_below` | Remaining air ticks below threshold, default maximum air | `{type: oxygen_below, value: 80}` |
| `absorption_above` | Absorption points above threshold, default 0 | `{type: absorption_above, value: 2}` |
| `armor_points_above` | Armor attribute above threshold, default 0 | `{type: armor_points_above, value: 10}` |
| `armor_toughness_above` | Armor toughness above threshold, default 0 | `{type: armor_toughness_above, value: 2}` |
| `luck_above` | Luck above threshold, default 0 | `{type: luck_above, value: 1}` |
| `stat_value_above` | Bukkit statistic requiring no type argument exceeds the threshold. Specify stat and value. Failed reads yield 0 | `{type: stat_value_above, stat: JUMP, value: 100}` |

### Posture and movement

| Condition | Rule | YAML example |
| --- | --- | --- |
| `is_on_ground` | Player is on the ground | `{type: is_on_ground}` |
| `is_in_air` | Player is off the ground | `{type: is_in_air}` |
| `is_falling` | Fall distance is positive or vertical velocity is below -0.08 | `{type: is_falling}` |
| `is_flying` | Flying | `{type: is_flying}` |
| `is_gliding` | Gliding | `{type: is_gliding}` |
| `is_swimming` | Swimming | `{type: is_swimming}` |
| `is_sneaking` | Sneaking | `{type: is_sneaking}` |
| `is_sprinting` | Sprinting | `{type: is_sprinting}` |
| `is_riding` | Inside a vehicle | `{type: is_riding}` |
| `is_climbing` | Current material name contains LADDER, VINE or SCAFFOLDING | `{type: is_climbing}` |
| `is_submerged` | Eye block contains liquid | `{type: is_submerged}` |
| `is_frozen` | Freeze ticks above zero | `{type: is_frozen}` |
| `in_water` | Player is in water, default true | `{type: in_water, value: true}` |
| `on_fire` | Burning, default true | `{type: on_fire, value: true}` |
| `velocity_above` | Velocity magnitude above threshold, default 0 | `{type: velocity_above, value: 0.4}` |
| `velocity_below` | Velocity magnitude below threshold, default 0 | `{type: velocity_below, value: 0.2}` |
| `fall_distance_above` | Fall distance above threshold, default 0 | `{type: fall_distance_above, value: 3}` |
| `movement_speed_above` | Movement speed attribute above threshold, default 0 | `{type: movement_speed_above, value: 0.1}` |

### Items and equipment

| Condition | Rule | YAML example |
| --- | --- | --- |
| `mainhand_is` | Nonempty main hand matching the material. Omit material to require any item | `{type: mainhand_is, material: DIAMOND_PICKAXE}` |
| `offhand_is` | Nonempty off hand, optional material | `{type: offhand_is, material: SHIELD}` |
| `wearing_helmet` | Helmet slot occupied, optional material | `{type: wearing_helmet, material: DIAMOND_HELMET}` |
| `wearing_chestplate` | Chest slot occupied, optional material | `{type: wearing_chestplate, material: IRON_CHESTPLATE}` |
| `wearing_leggings` | Leg slot occupied, optional material | `{type: wearing_leggings, material: DIAMOND_LEGGINGS}` |
| `wearing_boots` | Boot slot occupied, optional material | `{type: wearing_boots, material: LEATHER_BOOTS}` |
| `wearing_full_set` | All four armor slots occupied. Omit material because it would require the same exact material in all slots | `{type: wearing_full_set}` |
| `item_has_lore` | Event item has lore. No text match | `{type: item_has_lore}` |
| `item_has_name` | Event item has a display name | `{type: item_has_name}` |
| `item_has_model_data` | Event item has custom model data. No number comparison | `{type: item_has_model_data}` |
| `item_has_custom_data` | At least one key in the item persistent data container | `{type: item_has_custom_data}` |
| `item_durability_above` | Remaining durability percentage above threshold, default 0. Damageable items only | `{type: item_durability_above, value: 60}` |
| `item_durability_below` | Remaining durability percentage below threshold, default 100 | `{type: item_durability_below, value: 15}` |
| `item_has_vanilla_enchant` | Checks Bukkit enchantment keys, accepts short names. Omit to match any enchantment | `{type: item_has_vanilla_enchant, enchant: "minecraft:fortune"}` |
| `item_has_custom_enchant` | Matches the short name of a persistent data key, or any key if omitted. Does not search inside a serialized list of enchantments | `{type: item_has_custom_enchant, enchant: enchantments}` |
| `inventory_contains` | Sum matching inventory stacks, minimum amount defaults to 1. Omitting material counts all items | `{type: inventory_contains, material: IRON_INGOT, amount: 4}` |
| `inventory_has_space` | At least one empty slot. Partial stacks do not count as empty | `{type: inventory_has_space}` |
| `slot_empty` | Empty slot. Defaults to mainhand. Also accepts offhand, helmet, chestplate, leggings or boots | `{type: slot_empty, slot: offhand}` |

### Targets

| Condition | Rule | YAML example |
| --- | --- | --- |
| `target_exists` | Living target present | `{type: target_exists}` |
| `target_is_living` | Same as target_exists. Guards against falling back to the player | `{type: target_is_living}` |
| `target_is_player` | Player target, default true. Add target_exists when checking for a non-player | `{type: target_is_player, value: true}` |
| `target_is_monster` | Target is a Bukkit Monster | `{type: target_is_monster}` |
| `target_is_boss` | Target implements Bukkit Boss | `{type: target_is_boss}` |
| `target_is_tamed` | Tamed Tameable target | `{type: target_is_tamed}` |
| `target_is_named` | Target has a custom name | `{type: target_is_named}` |
| `target_is_blocking` | Target player blocking, default true | `{type: target_is_blocking, value: true}` |
| `target_is_sprinting` | Target player sprinting, default true | `{type: target_is_sprinting, value: true}` |
| `target_on_fire` | Target has positive fire ticks | `{type: target_on_fire}` |
| `target_in_water` | Target stands in liquid, including lava | `{type: target_in_water}` |
| `target_health` | Inclusive target HP percentage, default 0 through 100 | `{type: target_health, min: 0, max: 30}` |
| `target_health_percent_above` | Target HP percentage above threshold, default 0 | `{type: target_health_percent_above, value: 60}` |
| `target_health_percent_below` | Target HP percentage below threshold, default 100 | `{type: target_health_percent_below, value: 35}` |
| `target_armor_points` | Inclusive armor range, default 0 to max integer. Attribute for players, equipment estimate for other living targets | `{type: target_armor_points, min: 5, max: 20}` |
| `target_armor_type` | At least one armor material starts with the supplied prefix plus underscore | `{type: target_armor_type, value: DIAMOND}` |
| `target_has_enchant` | Target holds or wears the given Fotia enchantment | `{type: target_has_enchant, value: windwalker}` |
| `target_potion_effect` | Target has this effect. Supply the vanilla key without a namespace | `{type: target_potion_effect, value: speed}` |
| `target_has_permission` | Player target has permission. Accepts permission or value | `{type: target_has_permission, permission: example.marked}` |
| `target_in_region` | Target in this WorldGuard region, or any region if the ID is omitted | `{type: target_in_region, region: arena}` |
| `target_is_same_world` | Player and target share a world | `{type: target_is_same_world}` |
| `target_line_of_sight` | Player has line of sight to target | `{type: target_line_of_sight}` |
| `behind_target` | Player is behind the target, default true | `{type: behind_target, value: true}` |
| `distance_to_target` | Inclusive target distance, default 0 to max integer | `{type: distance_to_target, min: 2, max: 8}` |
| `target_distance_above` | Same world and distance above threshold, default 0 | `{type: target_distance_above, value: 4}` |
| `target_distance_below` | Same world and distance below threshold, default 0 | `{type: target_distance_below, value: 6}` |

### World, blocks and regions

| Condition | Rule | YAML example |
| --- | --- | --- |
| `in_world` | Current world name matches, case insensitive | `{type: in_world, value: world}` |
| `in_biome` | Current biome key or short name | `{type: in_biome, value: "minecraft:plains"}` |
| `time` | day covers 0–12299 and 23850–23999, night covers 12300–23849. Custom ranges within 0–23999 include both endpoints and may wrap | `{type: time, value: "23000-1000"}` |
| `weather` | Use CLEAR, RAIN or THUNDER. Thunder takes precedence | `{type: weather, value: RAIN}` |
| `altitude` | Inclusive player Y range, default full integer range | `{type: altitude, min: -60, max: 32}` |
| `exposure_to_sky` | Eye block Y at or above highest block in the column, default true | `{type: exposure_to_sky, value: true}` |
| `in_light_level_above` | Light level above threshold, default 0 | `{type: in_light_level_above, value: 10}` |
| `in_light_level_below` | Light level below threshold, default 15 | `{type: in_light_level_below, value: 7}` |
| `moon_phase` | Whole days of world time modulo 8, default 0 | `{type: moon_phase, value: 0}` |
| `season_is` | Checks for the scoreboard tag season:winter. Also accepts value | `{type: season_is, season: winter}` |
| `event_block_is` | Matches the event block for breaking, placing, actual drops, harvesting, fertilizing, interacting or projectile impact. False without a block. Supply at least one material in `blocks`. Wildcards are allowed | `{type: event_block_is, blocks: [STONE, DEEPSLATE, "*_ORE"]}` |
| `standing_on_block` | One block below the player, independent of the mined block | `{type: standing_on_block, block: STONE}` |
| `inside_block` | Block at the player's feet | `{type: inside_block, block: WATER}` |
| `looking_at_block` | Live ray trace for this material, default distance 5 | `{type: looking_at_block, block: STONE, distance: 5}` |
| `near_block` | Block in a cube around the player, default radius 5 | `{type: near_block, block: GOLD_ORE, radius: 2}` |
| `near_entity_type` | Nearby entity of this type, default radius 8. Also accepts value for type | `{type: near_entity_type, entity: ZOMBIE, radius: 6}` |
| `players_nearby` | Inclusive count of other players. Default radius 10, minimum 0, maximum integer limit | `{type: players_nearby, radius: 10, min: 1, max: 4}` |
| `near_player_count` | At least min other players. Default radius 8 and minimum 1. Accepts value for min | `{type: near_player_count, radius: 8, min: 2}` |
| `in_region` | Player in a WorldGuard region, any region if omitted. Fails without integration | `{type: in_region, region: mine}` |
| `not_in_region` | Inverse of in_region, including a pass when the hook is missing | `{type: not_in_region, region: spawn}` |
| `worldguard_flag_allowed` | Checks fotia-enchant-deny at the player. Allows when absent. No arbitrary flag parameter | `{type: worldguard_flag_allowed}` |
| `in_claim` | Player scoreboard tag, defaults to the ID | `{type: in_claim, tag: in_claim}` |
| `in_safe_zone` | Player scoreboard tag, defaults to the ID | `{type: in_safe_zone, tag: in_safe_zone}` |
| `in_pvp_zone` | Player scoreboard tag, defaults to the ID | `{type: in_pvp_zone, tag: in_pvp_zone}` |

### External data, quests and scores

| Condition | Rule | YAML example |
| --- | --- | --- |
| `balance_above` | Main scoreboard score above threshold | `{type: balance_above, objective: coins, value: 100}` |
| `balance_below` | Main scoreboard score below threshold | `{type: balance_below, objective: coins, value: 10}` |
| `points_above` | Score above threshold | `{type: points_above, objective: points, value: 10}` |
| `points_below` | Score below threshold | `{type: points_below, objective: points, value: 5}` |
| `job_level_above` | Job objective score above threshold | `{type: job_level_above, objective: miner, value: 5}` |
| `skill_level_above` | Skill objective score above threshold | `{type: skill_level_above, objective: mining, value: 5}` |
| `mcmmo_level_above` | Synced mcMMO score above threshold | `{type: mcmmo_level_above, objective: mc_mining, value: 10}` |
| `aura_skill_level_above` | Synced AuraSkills score above threshold | `{type: aura_skill_level_above, objective: aura_mining, value: 10}` |
| `has_job` | Player has the specified job tag | `{type: has_job, tag: "job:miner"}` |
| `quest_active` | Player has the active quest tag | `{type: quest_active, tag: "quest:active"}` |
| `quest_completed` | Player has the completed quest tag | `{type: quest_completed, tag: "quest:done"}` |
| `town_role_is` | Player has the specified town role tag | `{type: town_role_is, tag: "town:mayor"}` |
| `lands_role_is` | Player has the specified land role tag | `{type: lands_role_is, tag: "lands:owner"}` |
| `placeholder_equals` | Case-insensitive equality. expected or value, default empty string | `{type: placeholder_equals, objective: stage, expected: "2"}` |
| `placeholder_contains` | Case-sensitive substring. expected or value, default empty string | `{type: placeholder_contains, objective: stage, expected: "2"}` |
| `placeholder_greater_than` | Numeric greater-than. Failed conversion and missing threshold default to 0 | `{type: placeholder_greater_than, objective: stage, value: 2}` |

### Accounts, permissions and client

| Condition | Rule | YAML example |
| --- | --- | --- |
| `permission` | Player has this permission node | `{type: permission, value: example.mining}` |
| `is_op` | Player is an operator | `{type: is_op}` |
| `is_online_longer_than` | Total play time in seconds exceeds seconds or value, default 0. Includes earlier sessions | `{type: is_online_longer_than, seconds: 3600}` |
| `has_playtime_above` | Total play time in seconds above threshold, default 0 | `{type: has_playtime_above, value: 7200}` |
| `joined_before` | Checks hasPlayedBefore. No date argument | `{type: joined_before}` |
| `in_permission_group` | Checks the group.vip permission, accepts group or value | `{type: in_permission_group, group: vip}` |
| `has_scoreboard_tag` | Requires a scoreboard tag, also accepts value | `{type: has_scoreboard_tag, tag: miner}` |
| `has_advancement` | Advancement completed, also accepts value | `{type: has_advancement, advancement: "minecraft:story/mine_stone"}` |
| `has_recipe` | Recipe discovered, also accepts value | `{type: has_recipe, recipe: "minecraft:stone_pickaxe"}` |
| `language_is` | Player locale as a BCP 47 tag, case insensitive. Also accepts value | `{type: language_is, language: zh-CN}` |
| `client_brand_is` | Client brand matches, case insensitive. Also accepts value | `{type: client_brand_is, brand: vanilla}` |
| `ping_above` | Ping above threshold in milliseconds, default 0 | `{type: ping_above, value: 150}` |
| `ping_below` | Ping below threshold in milliseconds, default 0 | `{type: ping_below, value: 80}` |
| `blacklist_exempt` | Permission check. The example shows the default node. Also accepts value | `{type: blacklist_exempt, permission: fotia.enchantment.blacklist.exempt}` |

<a id="direct"></a>
## Direct actions

Each row gives a suitable trigger, defaults, runtime requirements and YAML for the `actions` list. `!` marks a field to supply explicitly. A dash means no extra fields. Put the full ID in `type`.

| ID | Trigger example | Behavior and limits | Parameters and defaults | Action YAML |
| --- | --- | --- | --- | --- |
| `XP_MULTIPLY` | `GAIN_XP` | Multiply the event’s experience points by a nonnegative factor, rounding to the nearest integer and capping at 2147483647. Level two grants 15 points for 10 | `value!` | `{type: XP_MULTIPLY, value: "1 + {level} * 0.25"}` |
| `DAMAGE_ADD` | `MELEE_ATTACK` | Add points to the current damage event. Negative values reduce damage | `value!` | `{type: DAMAGE_ADD, value: "{level} * 1.5"}` |
| `DAMAGE_MULTIPLY` | `MELEE_ATTACK` | Multiply current event damage by a positive factor. 1.2 adds 20% | `value!` | `{type: DAMAGE_MULTIPLY, value: 1.2}` |
| `DAMAGE_REDUCE` | `TAKE_DAMAGE` | Reduce current damage by a percentage. 25 removes 25%, capped at 100 | `value!` | `{type: DAMAGE_REDUCE, value: 25}` |
| `TRUE_DAMAGE` | `MELEE_ATTACK` | Subtract positive HP directly from a living target, bypassing normal armor calculations. Floors at zero | `value!` | `{type: TRUE_DAMAGE, value: 2}` |
| `DODGE` | `TAKE_DAMAGE` | Cancel the current cancellable event. Roll chance in conditions. Does not fire the trigger of the same name | — | `{type: DODGE}` |
| `THORNS` | `TAKE_ENTITY_DAMAGE` | Reflect this percentage of current damage to the direct living damager. Arrows do not qualify | `value!` | `{type: THORNS, value: 15}` |
| `ADD_POTION_SELF` | `KILL` | Apply a potion to the player. Use a vanilla name or registry key. Amplifier 0 displays as I | `potion!, duration=100, amplifier=0` | `{type: ADD_POTION_SELF, potion: SPEED, duration: 100, amplifier: 0}` |
| `ADD_POTION_TARGET` | `MELEE_ATTACK` | Apply a potion to the living target for at least one tick | `potion!, duration=100, amplifier=0` | `{type: ADD_POTION_TARGET, potion: SLOWNESS, duration: 40, amplifier: 0}` |
| `REMOVE_POTION` | `KILL` | Remove the listed effects from the player, keeping other effects | Specify `potion` or `potions` | `{type: REMOVE_POTION, potions: [POISON, SLOWNESS]}` |
| `HEAL` | `KILL` | Restore positive HP to the player, capped at max HP | `value!` | `{type: HEAL, value: 4}` |
| `LIFESTEAL` | `MELEE_ATTACK` | Heal the player for this percentage of the trigger value. Choose a trigger whose value is damage | `value!` | `{type: LIFESTEAL, value: 12}` |
| `SPEED_BOOST` | `WEAR` | Example applies a temporary movement percentage. Omitting mode uses value as a Speed potion amplifier, 0 for I | `value=0, duration=100` | `{type: SPEED_BOOST, mode: PERCENT, value: "{level} * 10", duration: 25}` |
| `LAUNCH` | `MELEE_ATTACK` | Set the living target's velocity. UP lifts, AWAY repels and TOWARD attracts | `value!, direction=UP` | `{type: LAUNCH, value: 0.6, direction: AWAY}` |
| `BONUS_DROP` | `HARVEST` | Multiply real harvested or dropped stacks. See mining for block and item filters | `multiplier` or `value` | `{type: BONUS_DROP, multiplier: 2, allowed-items: [SWEET_BERRIES]}` |
| `SMELT` | `BLOCK_ITEM_DROP` | Smelt by item material. Custom recipes take precedence | `recipes={}` | `{type: SMELT, recipes: {COBBLESTONE: SMOOTH_STONE}}` |
| `VEIN_MINE` | `MINE_ORE` | Expand through 26 neighbors, counting successful extra breaks. See mining for filters | `max-blocks=16, same-material=true` | `{type: VEIN_MINE, max-blocks: 12, allowed-block-groups: [ORES]}` |
| `PARTICLE` | `MINE_BLOCK` | Use data-free particles or block particles with an event block, count 1–256 | `particle=CRIT, count=10, offset=0.5, at=TARGET, shape=POINT, radius=2` | `{type: PARTICLE, particle: END_ROD, count: 16, shape: RING, radius: 1.5, at: BLOCK}` |
| `SOUND` | `MINE_BLOCK` | Use a registry key or enum name. Omit radius for vanilla propagation or select same-region listeners within up to 128 blocks | `sound!, volume=1, pitch=1, at=TARGET` | `{type: SOUND, sound: block.amethyst_block.chime, volume: 0.6, pitch: 1.1, at: BLOCK, radius: 12}` |
| `EXPLODE` | `MELEE_ATTACK` | Explode at the target or fall back to the player. Requires positive power | `power=2, fire=false, break-blocks=false` | `{type: EXPLODE, power: 1.2, fire: false, break-blocks: false}` |
| `LIGHTNING` | `MELEE_ATTACK` | Real lightning at each target. Chain falloff affects only extra direct health loss. See targeting | `damage=0, chain-targets=1` | `{type: LIGHTNING, damage: 2, chain-targets: 3, chain-radius: 4, chain-falloff: 0.6}` |
| `IGNITE_TARGET` | `MELEE_ATTACK` | Ignite a living target without shortening a longer burn | `duration=80` | `{type: IGNITE_TARGET, duration: 60}` |

### Positions, potions and movement speed

- `PARTICLE` and `SOUND` accept `at` values `SELF`, `TARGET`, `BLOCK` and `PROJECTILE`. The default `TARGET` falls back to the player. Entity particles render one block higher. `BLOCK` uses the event block center and `PROJECTILE` uses the projectile at launch or impact. Both skip if their object is missing.
- `POINT` uses `offset` along all three axes. `RING` draws a horizontal ring and `AREA` fills a horizontal disc with `radius` from 0 to 32. `LINE` connects the player’s eyes to the destination. Non-point effects require an endpoint within 128 blocks in the same world.
- Keep underscores in registry paths such as `block.powder_snow.place`. Legacy `entity.soul_escape` maps to `particle.soul_escape`. Choose potions, sounds, particles and materials available on the target server. Block particles take data from the event block. On older servers without `BLOCK_CRUMBLE` the plugin uses `BLOCK`. Other particles requiring extra data are skipped.
- `SPEED_BOOST` defaults to a Speed potion with a zero-based amplifier from `value`. Write `mode: PERCENT` explicitly for percentages. This example refreshes every 20 ticks for 25 ticks. The higher temporary percentage wins. After removal the old boost can persist briefly, then a remaining item can apply on a later check.
- Only an exact legacy `windwalker` effect list is upgraded in memory from `HOLD`. For custom gear, specify the wear logic explicitly.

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
## Combined actions

[Combat and health](#combat) · [Movement and control](#motion) · [Items and drops](#items) · [Blocks and areas](#blocks)

Use the complete `TARGET_OPERATION` ID listed below. No separate `target` key is needed. Each section explains shared selection rules, then lists operation parameters and suggested contexts. Each example is one mapping for the `actions` list.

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

### Shared rules for living targets

| Prefix | Selection |
| --- | --- |
| `SELF` | The player. Operations like REFLECT can still read the original event target. |
| `TARGET` | Current living target. With no filter and no target, legacy rules fall back to the player. Use `target_exists` for attacks. |
| `PROJECTILE` | Usually the current living target. `PROJECTILE_HOMING` can start steering on launch. |
| `NEARBY_ALLY` | Other nearby players by default, with `radius` 6 along each axis. |
| `NEARBY_ENEMY` | Nearby non-player living entities by default, including animals and villagers. Use `types: [MONSTER]` for monsters only. |

Living operations usually read `value`, then `amount`, defaulting to 1. Potion duration defaults to 100 ticks with a minimum of 1. The default `amplifier` is `max(0, int(value) - 1)`. `DAMAGE_MULTIPLY`, `DAMAGE_REDUCE` and `DAMAGE_CAP` each edit a damage event once, even with multiple targets.

**Target filters.** Set `target-filter` on combined living actions, `TRUE_DAMAGE`, `ADD_POTION_TARGET`, `LAUNCH`, `IGNITE_TARGET`, `LIGHTNING` or shockwaves. `types` replaces the default categories and can mix `PLAYER`, `MONSTER`, `ANIMAL`, `LIVING` and specific entity types such as `ZOMBIE`. Nearby selection excludes the caster by default. Other switches default to false. Teammates use the player’s scoreboard team. Tame filtering excludes all tamed animals. Visibility is checked from the caster. Radius is capped at 64. `sort` accepts `NEAREST`, `RANDOM` or `LOWEST_HEALTH`. Omit it for the original order. Candidates are filtered, sorted and then limited by `max-targets` (unlimited if omitted, 0–512 if specified).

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

**Chains.** `TARGET_DAMAGE_ADD` and `LIGHTNING` share `chain-targets` (including the first, default 1, cap 16), `chain-radius` (from the last target, default 4, cap 16) and `chain-falloff` (per-hop factor 0–1, default 1). The first target must pass the filter. Further hops choose the nearest unvisited target by default. Each can be hit once and `max-targets` also caps the total. Vanilla lightning damage remains unchanged.

Do not combine an entire table into a single enchantment. Review self-damage, effects on other players and teleport destinations. Limit targets, permissions and chance first. Unlisted combinations such as `NEARBY_ALLY_PUSH` are not registered.

Each mapping shows one action. Indent it under `actions` and prefix it with a dash and a space. `!` marks an explicit parameter and `←` indicates a fallback. Copy a full ID from the tables, including the listed prefix.

For 25% damage reduction use `value: 25` with direct `DAMAGE_REDUCE` or `value: 0.25` with `SELF_DAMAGE_REDUCE`. Direct `TRUE_DAMAGE` subtracts HP. `TARGET_TRUE_DAMAGE` goes through the normal damage process.

<a id="combat"></a>
### Combat and health (90 combinations)

| Operation | Behavior and limits | Parameters and defaults |
| --- | --- | --- |
| `DAMAGE_ADD` | Deal a separate normal hit to each selection. Use the direct action to modify the original event | `value=1` |
| `DAMAGE_MULTIPLY` | Multiply current damage once with a floor of 0 | `value=1` |
| `DAMAGE_REDUCE` | Reduce event damage once. Values from 0 to 1 are fractions, above 1 are flat points. Exactly 1 blocks all damage | `value=1` |
| `TRUE_DAMAGE` | Deal a separate hit subject to normal damage processing | `value=1` |
| `HEAL` | Add HP to each selection, clamped between zero and max HP | `value=1` |
| `LIFESTEAL` | Heal the player by a flat amount per selection. No HP is taken from the target | `value=1` |
| `ABSORB` | Raise absorption to at least the supplied HP | `value=1` |
| `BLEED` | Deal normal damage immediately, then every interval before duration expires. Minimum 1 per pulse, subject to armor and immunity frames. Duration and interval are capped at 1200 ticks | `value=1, duration=1, interval=20` |
| `POISON` | Apply Poison | `duration=100, amplifier←value` |
| `WITHER` | Apply Wither | `duration=100, amplifier←value` |
| `BURN` | Keep the longer of remaining and configured fire ticks | `duration=100` |
| `FREEZE` | Keep the longer of remaining and configured freeze ticks | `duration=100` |
| `EXECUTE` | At or below the threshold deal current HP plus 100 as normal damage. Minimum threshold 1 | `value=1` |
| `REFLECT` | Deal flat normal damage to the original living target. Repeats on that target for multiple selections | `value=1` |
| `SHIELD` | Raise absorption to the lower of value and cap, preserving stronger existing shields. A duration of 0 has no timer. Positive durations last up to 72000 ticks and reclaim only the unused temporary grant | `value=1, cap←value, duration=0` |
| `ARMOR_PIERCE` | One normal hit with no separate armor penetration calculation | `value=1` |
| `CRIT_BOOST` | One normal hit without checking for a crit. Gate with a critical trigger | `value=1` |
| `DAMAGE_CAP` | Cap current event damage at a nonnegative maximum | `value=1` |

#### `SELF` · Combat and health

| Full ID | Trigger example | Action YAML |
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

#### `TARGET` · Combat and health

| Full ID | Trigger example | Action YAML |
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

#### `NEARBY_ENEMY` · Combat and health

| Full ID | Trigger example | Action YAML |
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

#### `NEARBY_ALLY` · Combat and health

| Full ID | Trigger example | Action YAML |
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

#### `PROJECTILE` · Combat and health

| Full ID | Trigger example | Action YAML |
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
### Movement and control (72 combinations)

| Operation | Behavior and limits | Parameters and defaults |
| --- | --- | --- |
| `PUSH` | Push away from player, strength at least 0.1. Uses facing direction if positions coincide | `value=1` |
| `PULL` | Pull toward player, strength at least 0.1. No motion at identical positions | `value=1` |
| `KNOCKUP` | Set vertical velocity, minimum 0.5 | `value=1` |
| `TELEPORT` | Teleport to an offset along the player's view. No destination safety check | `distance=4` |
| `DASH` | Set velocity along the player's view, minimum 0.1 | `value=1` |
| `BLINK` | Same player-view offset as TELEPORT | `distance=4` |
| `HOMING` | A hit event steers once. Use PROJECTILE_HOMING on launch to steer once on the next tick or enable continuous tracking ahead. Stops at end of flight, shooter logout or reload. Defaults to current flight speed, optionally set value to 0.2–8 | `continuous=false, radius=12 (1–32), interval=2 (1–20), duration=40 (1–200), turn-rate=0.35 (0.01–1)` |
| `ROOT` | Apply Slowness with amplifier at least 4. Movement remains possible | `duration=100, amplifier←value` |
| `STUN` | Same Slowness effect as ROOT | `duration=100, amplifier←value` |
| `SILENCE` | Add the fotia:silenced tag. Enforcement and tag removal require separate logic | — |
| `SLOW` | Apply Slowness | `duration=100, amplifier←value` |
| `SPEED` | Apply a Speed potion. Use direct SPEED_BOOST for percentages | `duration=100, amplifier←value` |
| `GRAVITY` | Apply Levitation I | `duration=100` |
| `GLIDE_BOOST` | Set velocity along player view, minimum 0.1. Gate gliding separately | `value=1` |
| `SAFE_FALL` | Reset fall distance without cancelling an existing damage event | — |
| `SWAP_POSITION` | Swap positions with the selection. Self has no displacement | — |
| `ROTATE` | Add yaw in degrees | `value=1` |
| `VORTEX` | Query nearby entities once and pull them toward the player. Supports target-filter | `value=1, radius=6` |

#### `SELF` · Movement and control

| Full ID | Trigger example | Action YAML |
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

#### `TARGET` · Movement and control

| Full ID | Trigger example | Action YAML |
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

#### `PROJECTILE` · Movement and control

| Full ID | Trigger example | Action YAML |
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

#### `NEARBY_ENEMY` · Movement and control

| Full ID | Trigger example | Action YAML |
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
### Shared item selection rules

- Both `HELD_ITEM` and `TARGET_ITEM` select the triggering player's main hand in this version. `INVENTORY` walks nonempty stacks in the player inventory, potentially including equipment. `FILTER_DROPS`, `CONSUME` and `TRANSFORM` mutate selected items directly. Do not deploy bulk examples blindly.
- `DROP_*` edits real drops only. Use deferred break processing, block drops, right-click harvests, non-player death drops, or a drop or fishing event with an actual item. Missing loot skips the action. All `AUTO_PICKUP` and `TELEKINESIS` prefixes use the same collection path, leaving held, inventory and target items unreplicated.
- Inventory changes from `DROP_DUPLICATE`, `DROP_TRANSFER_ENCHANT` and pickup run on the next tick after cancellation checks. Put these actions after smelting or modifying the loot. Harvest and death lists hand each stack to the first such action. On events without a source block, a block whitelist prevents the action.
- Use `enchant` or `enchantment` with a registered key, default namespace `minecraft`. These operations leave the serialized Fotia enchantment list unchanged. Check both source and destination and try valuable items on a test server first.

### Items and drops (64 combinations)

| Operation | Behavior and limits | Parameters and defaults |
| --- | --- | --- |
| `REPAIR` | Reduce item damage to a minimum of zero. Also accepts value | `amount=1` |
| `DAMAGE` | Increase item damage directly. Also accepts value | `amount=1` |
| `DUPLICATE` | Copy each original stack once, dropping overflow at the player’s feet | — |
| `CONSUME` | Subtract this positive count from each stack, flooring at zero | `amount=1` |
| `TRANSFORM` | Change material. Also accepts item | `material!` |
| `ADD_LORE` | Append one line of lore, also accepts text. Legacy colors and MiniMessage supported | `lore!` |
| `SET_NAME` | Set display name. Also accepts text | `name!` |
| `SET_MODEL` | Set numeric model data. Also accepts custom-model-data | `model=0` |
| `ADD_ENCHANT` | Add a registry enchantment without compatibility checks, minimum level 1 | `enchant!, level=1` |
| `REMOVE_ENCHANT` | Remove the registry enchantment | `enchant!` |
| `TRANSFER_ENCHANT` | Requires one compatible offhand item, no conflicts and a higher incoming level. Remove the source enchantment only after a successful write | `enchant!, level←source level` |
| `AUTO_SMELT` | Shares built-in and custom mappings with SMELT | `recipes={}` |
| `AUTO_PICKUP` | Collect actual drops using optional allowed-items and excluded-items. Leave overflow in place or move it to the player | `overflow=DROP / PLAYER` |
| `MULTIPLY_DROPS` | Multiply selected stacks by an integer, minimum 1 and capped at stack limit. Accepts value or amount | `multiplier=2` |
| `FILTER_DROPS` | Zero nonmatching selected stacks. Also accepts item | `material!` |
| `TELEKINESIS` | Same as AUTO_PICKUP. Prefer DROP_TELEKINESIS | `overflow=DROP / PLAYER` |

#### `HELD_ITEM` combinations

| Full ID | Trigger example | Action YAML |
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

#### `TARGET_ITEM` combinations

| Full ID | Trigger example | Action YAML |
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

#### `DROP` combinations

| Full ID | Trigger example | Action YAML |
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

#### `INVENTORY` combinations

| Full ID | Trigger example | Action YAML |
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
### Shared block selection rules

- Use the event block first, otherwise ray-trace the player's view up to `distance`, default 6. Require `context_has_block` to restrict execution to event blocks. This fallback belongs to block combinations. Direct `at: BLOCK` sounds and particles have no ray fallback.
- `BLOCK` selects the center. `AREA` accepts `CUBE`, `PLANE` or `TUNNEL`. `LINE` is vertical and `SPHERE` uses 3D integer distance. The latter three default to `radius: 2`. All shapes use the [area filters and batch limits](#mining).
- `BREAK` uses the player’s break flow. Placement, replacement and replanting check protection, build and place events, restore canceled changes and skip existing block entities. After a break, replanting uses the original crop state only if the center remains empty. Area replanting starts with the broken center, then checks maturity, seeds and support before harvesting neighboring crops normally. A canceled planting refunds the spent seed.
- Supported crops are wheat, beetroots, carrots, potatoes, nether wart, cocoa, pumpkin stems, melon stems, sweet berry bushes and torchflower crops. With `consume-seed: true` non-creative players need the matching ordinary seeds or produce in inventory, one per planting.
- `AREA_EXPLOSION` creates one explosion at each position. Radius 3 means 343 calls. Use `BLOCK_EXPLOSION` for a single blast. `SHOCKWAVE` defaults to a push radius of 4 around each center. Explicit `radius` controls both shape selection and shockwave range. On `BLOCK_SHOCKWAVE` it only affects shockwave range.
- `AREA_MINE_RADIUS`, `BLOCK_PARTICLE_FIELD` and `AREA_SOUND_FIELD` are unregistered. Choose `AREA_BREAK` or direct `VEIN_MINE` for mining. Use `at: BLOCK` for particle and sound placement.

### Blocks and areas (44 combinations)

| Operation | Behavior and limits | Parameters and defaults |
| --- | --- | --- |
| `BREAK` | Attempt each break as the player. Block-break protection can cancel it | — |
| `PLACE` | Place material at matching positions. Alias block. Restrict allowed-blocks to air for empty spaces only | `material=STONE` |
| `REPLACE` | Replace the blocks that pass the material filters | `material=STONE` |
| `AGE_CROP` | Advance growth stages or mature fully if omitted. During fertilization, update the pending growth state | `stages←maximum age` |
| `REPLANT` | Replant the original crop at age zero by default. Select a compatible crop with material or its alias block | `require-mature=true, consume-seed=false` |
| `TILL` | Set matching positions to farmland. Limit allowed-blocks to dirt and grass blocks | — |
| `MELT` | Turn ice, packed ice or blue ice into water | — |
| `FREEZE_WATER` | Turn water into ice | — |
| `LIGHTNING` | Visual lightning per position. No damage parameter | — |
| `EXPLOSION` | One explosion per position without fire. Power falls back to value or amount | `power=2, break-blocks=false` |
| `SHOCKWAVE` | Each position pushes nearby living entities and deals at least 0.5 damage, excluding the player | `value=1, radius=4` |

#### `BLOCK` combinations

| Full ID | Trigger example | Action YAML |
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

#### `AREA` combinations

| Full ID | Trigger example | Action YAML |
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

#### `LINE` combinations

| Full ID | Trigger example | Action YAML |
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

#### `SPHERE` combinations

| Full ID | Trigger example | Action YAML |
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
## Language and dynamic descriptions

- Add the same enchantment `id` to `lang/zh_cn/enchantments.yml` and `lang/en_us/enchantments.yml`. Full localization also covers `zh_tw`, `ja_jp` and `ko_kr`. Use a display `name` and a string list for `description`. Describe the trigger, amounts, restrictions and cooldown in player-facing terms.
- A translation supplied by the language bridge takes precedence. Next come the local and bundled files for the current locale, then local and bundled files for the default locale. `default-language` in `config.yml` defaults to `zh_cn`. A missing name falls back to the ID. Items, enchanted books and the guide prefer configured nonblank descriptions, then try generated text.
- Prefer plain text or MiniMessage beginning with `<!i>`. Legacy codes such as `&`, `§` and `&#RRGGBB` are converted before parsing. Quote YAML text containing hashes, colons, placeholders or color tags. Save as UTF-8 without a BOM.

### Placeholder sources

| Placeholder | Source and limits |
| --- | --- |
| `{level}` | Current enchantment level. |
| `{cooldown}` / `{cooldown_ticks}` / `{cooldown-ticks}` | Positive resolved cooldown ticks at this level. Zero cooldowns contribute no entry. |
| `{cooldown_seconds}` / `{cooldown-seconds}` | Resolved positive cooldown divided by 20. |
| `{chance}` | The `value` of a top-level `chance` condition. Nested rolls are not collected. |
| `{value}` | Action `value` in descriptions. In runtime formulas this name refers to the trigger input. |
| `{duration}` / `{seconds}` | Explicit duration in ticks and seconds. Use `duration` for ignition. Runtime defaults may be missing in descriptions. |
| `{amount}` / `{damage}` | Both derive from direct damage `value`. Healing and main-hand repair can use `{amount}`. |
| `{percent}` | Direct reduction, lifesteal, thorns or percentage speed `value`. `HEAL` uses `value × 5`, assuming 20 max HP. |
| `{multiplier}` | The multiplier field or the `value` of `DAMAGE_MULTIPLY` or `XP_MULTIPLY`. Prefer explicit `multiplier` for `BONUS_DROP`. With only `value` the effective factor adds 1. |
| `{amplifier}` / `{potion}` | Both direct potion actions display explicit amplifier plus 1 and the configured potion. Potion speed displays `value + 1`. Use `{percent}` for percentage speed. |
| `{power}` | Configured `power` or the `value` of `LAUNCH`. |
| `{radius}` / `{range}` | Read same-named parameters. Area mining uses `radius`. It is not converted to width or volume. `range` is not a universal area parameter. |
| `{max-blocks}` / `{max_blocks}` / `{blocks}` | Vein limit. Also fills `{radius}` for legacy text. Prefer `{blocks}` for counts. |
| `{distance}`, `{material}` and others | Extra parameters from actions and top-level conditions use their own names. A visible placeholder does not prove an action consumes that field. |

Values of the same kind are numbered in applicable block order. `{chance}` and `{chance1}` mean the first roll, `{chance2}` the second. `{value2}`, `{amount2}`, `{seconds2}`, `{radius2}` and `{cooldown_seconds2}` count independently. Hyphenated and underscored names are interchangeable. Level predicates can skip blocks and shift numbers. Unknown placeholders remain visible. Static descriptions cannot predict live trigger `{value}` or `{alt_value}`.

### Numbering across blocks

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

At level 3 the first line gives 15%, 3 seconds and a 4-second cooldown. The second gives 15%, 5 seconds and a 6-second cooldown. Place the `effects` fragment in a complete enchantment file with `id: two_blessings`.

<a id="templates"></a>
## Complete enchantment templates

Each of the six templates works as a separate file. See [area mining](#mining) for a seventh example. Merge each pair of translations into the indicated locale files. Adjust the odds, weights, levels and acquisition rules to suit your server. Check for ID conflicts before adding files.

### Blade Fury · Melee damage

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

### Tempered Shell · Damage reduction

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

### Drop Surge · Bonus drops

`enchantments/tools/drop_surge.yml`

This template follows the bundled ore bonus exclusions. Remove any references to enchantments that your server no longer has from `conflicts`.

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

### Brittle Curse · Extra durability loss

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

### Steady Stride · Speed while worn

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

### Resilience · Healing and resistance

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
## Vanilla enchantment overrides

Vanilla overrides use the filename. Edit `vanilla/<vanilla_key>.yml` only for vanilla rules. This example illustrates `vanilla/sharpness.yml` fields. Merge with existing server-specific conflicts and item restrictions.

```yaml
disabled: false
max-level: 10
enchanting-table-max-level: 5
enchanting-table-weight: 15
conflicts: [smite, bane_of_arthropods]
applicable-items: [SWORD, AXE]
display-name: "Sharpness"
description:
  - "Increase melee damage."
```

- `disabled` defaults to false. `max-level` caps the enchantment globally. `enchanting-table-max-level` caps table rolls within that limit. The example allows level X overall and level V at a table. Both limits and vanilla `enchanting-table-weight` accept `-1` for the default rules.
- `conflicts` lists conflicts and `applicable-items` controls eligibility. Vanilla files may contain empty lists. Custom enchantments require a nonempty item list. `display-name` and `description` control vanilla text. Use locale entries for custom enchantments and keep vanilla-only fields such as `disabled` and `enchanting-table-max-level` out of them.

<a id="checks"></a>
## Reload, diagnostics and delivery checks

1. Check unique IDs and paths, server material support and exact locale keys. Confirm rarity, group, conflicts and acquisition switches. Merge edits into existing files.
2. Check every trigger, condition and action ID against the tables and confirm the event supplies the necessary data. Direct damage actions read `value`. Using only `amount`, `percent` or `multiplier` cannot replace `value` in direct `DAMAGE_ADD`, `DAMAGE_REDUCE` or `DAMAGE_MULTIPLY`.
3. After saving, run `/fe reload` and wait for the final response. Configuration preparation runs in the background. Reported load errors such as malformed YAML, duplicate IDs, invalid nesting or unknown triggers, conditions or actions reject this reload and keep the last loaded configuration. A first startup has no previous configuration. Keep backups.
4. Follow the reported file and path. `effects[0].actions[1].conditions[0]` points to the first condition on the second action in the first block. Reload validates action parameters, filters, expressions and event compatibility, for example rejecting `XP_MULTIPLY` on `MINE_BLOCK`. Unknown conflict references are warnings.
5. Use `/fe debug on [id]` to trace your failed conditions, remaining cooldown, protection, budget, skips and action results. Disable with `/fe debug off`. Permission `fotia.enchantment.debug` defaults to operators. Output is limited to eight lines per second and stops on logout. For silent events check trigger, equipment, applicability and ID.
6. `/fe gui [query]` searches IDs and localized names. In `gui/enchantment-guide.yml` the default search button is slot 46. Left-click to enter text in chat within 30 seconds, enter `cancel` to cancel or right-click to clear. Cycle rarities in either direction at slot 47 and toggle main-hand applicability at slot 51. An empty hand returns no matches in that mode. Filters combine.
7. Compare item and guide text at each level. New Paper registry IDs may require a full restart. Check the JAR, dependencies, duplicate copies and remap cache if needed.
8. The anvil breakthrough stone and its UI belong in `items/custom-items.yml` (`anvil-breakthrough-stone`) and `gui/anvil-breakthrough.yml`. Keep them outside enchantment files. Deliver the requested configuration and locale entries, identifying dependencies on integrations, tags or scores.
