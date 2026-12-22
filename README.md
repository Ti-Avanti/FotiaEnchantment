![FotiaEnchantment banner](assets/fotia-enchantment-banner.png)

# FotiaEnchantment

FotiaEnchantment 是一个面向 Paper、Leaf 和 Folia 服务器的配置驱动附魔插件。它把附魔触发器、条件、效果、GUI、语言文本和物品展示拆成可配置资源，让服主可以在不改 Java 代码的情况下扩展大量玩法。

[![Java 21 / 25](https://img.shields.io/badge/Java-21%20%2F%2025-f89820?style=for-the-badge)](https://adoptium.net/)
[![Minecraft 1.21.x / 26.x](https://img.shields.io/badge/Minecraft-1.21.x%20%2F%2026.x-62b47a?style=for-the-badge)](https://papermc.io/)
[![Release](https://img.shields.io/github/v/release/Ti-Avanti/FotiaEnchantment?style=for-the-badge&color=ff8c42)](https://github.com/Ti-Avanti/FotiaEnchantment/releases/latest)
[![License MIT](https://img.shields.io/badge/License-MIT-54a7ff?style=for-the-badge)](LICENSE)

## 视觉预览

![Pipeline](assets/readme-architecture.png)

![Dynamic lore](assets/readme-lore.png)

![Release updater](assets/readme-release.png)

## 核心特性

- **配置驱动附魔**：内置 113 个附魔配置，支持近战、远程、护甲、工具、通用等不同玩法方向。
- **触发器 / 条件 / 效果管线**：附魔可以按攻击、受伤、移动、挖掘、回血、交互等事件触发，并组合条件与效果。
- **完整 GUI 系统**：附魔图鉴、管理 GUI、碎片合成、魔典开启、祛魔界面均使用 `gui/*.yml` 字符布局配置。
- **客户端 Lore 重写**：通过 PacketEvents 重写物品展示，支持稀有度颜色、诅咒红色、动态等级描述与原版附魔行隐藏。
- **多语言资源**：内置 `zh_cn`、`zh_tw`、`en_us`、`ja_jp`、`ko_kr` 语言目录；缺失客户端语言时回退到默认语言。
- **GitHub Release 更新检测**：启动时异步检查 GitHub 最新 Release，不阻塞服务器主线程。

## 运行环境

- Paper 1.21.x 使用 Java 21。Leaf 和 Folia 已验证 1.21.11。
- Paper 26.1.2、26.2、26.3 使用 Java 25。
- 必须安装与服务端版本匹配的 PacketEvents，推荐 2.14.0 或更新版本。
- 可选集成包括 FotiaTranslator、PlaceholderAPI、WorldGuard、AuraSkills、mcMMO、MythicMobs 和 CraftEngine。

## 安装

1. 从 [Releases](https://github.com/Ti-Avanti/FotiaEnchantment/releases/latest) 下载最新 `FotiaEnchantment-*.jar`。
2. 放入服务器 `plugins/` 目录。
3. 启动服务器，插件会自动生成配置文件。
4. 修改配置后执行 `/fe reload`。

## 常用命令

| 命令 | 权限 | 说明 |
| --- | --- | --- |
| `/fe gui [关键词]` | `fotia.enchantment.use` | 搜索附魔名称或 ID，在图鉴中按品质和主手适用性筛选 |
| `/fe debug on [附魔ID]`、`/fe debug off` | `fotia.enchantment.debug` | 开启或关闭自己的附魔触发跟踪 |
| `/fe gui admin` | `fotia.enchantment.gui` | 打开管理员附魔管理界面 |
| `/fe list [category] [page]` | `fotia.enchantment.list` | 查看附魔列表 |
| `/fe info <enchant_id>` | `fotia.enchantment.info` | 查看附魔详情 |
| `/fe enchant <enchant_id> <level>` | `fotia.enchantment.enchant` | 给手持物品附魔 |
| `/fe give <player> <enchant_id> <level>` | `fotia.enchantment.give` | 给玩家手持物品附魔 |
| `/fe giveitem <player> <item_type> [amount] [rarity]` | `fotia.enchantment.giveitem` | 发放插件自定义道具 |
| `/fe reload` | `fotia.enchantment.reload` | 重载配置 |

## 配置结构

[中文配置指南](VIBEDOC.md) 和 [English guide](VIBEDOC.en.md) 收录了 162 个触发器、156 个条件和 292 个动作，并提供 [3×3×3 挖掘示例](VIBEDOC.md#mining)。

```text
plugins/FotiaEnchantment/
├─ config.yml
├─ rarity.yml
├─ groups.yml
├─ limits.yml
├─ enchantments/
├─ gui/
├─ items/
├─ lang/
└─ vanilla/
```

### GUI 布局

每个 GUI 都有独立文件，例如：

```yaml
size: 54
title: "<!i><dark_gray>附魔图鉴"
layout:
  - "#########"
  - "#AAAAAAA#"
  - "#AAAAAAA#"
  - "#AAAAAAA#"
  - "#P##I##N#"
  - "#########"
roles:
  enchantment: A
  previous-page: P
  info: I
  next-page: N
```

`layout` 中每个字符对应一个槽位，`roles` 把字符绑定到功能位，`items` 控制材质、名称、Lore、模型数据和 tooltip 样式。

### 更新检测

`config.yml` 中的 `update-checker` 会检查 GitHub 最新 Release：

```yaml
update-checker:
  enabled: true
  owner: Ti-Avanti
  repository: FotiaEnchantment
  api-url: "https://api.github.com/repos/{owner}/{repository}/releases/latest"
  download-url: "https://github.com/{owner}/{repository}/releases/latest"
  check-on-startup: true
  check-delay-seconds: 5
  notify:
    console: true
    ops: true
```

Release 标签建议使用 `v1.0.5`、`v1.1.0` 这类语义化版本。插件会把 `1.0.5-SNAPSHOT` 视为低于正式版 `1.0.5`。

## 从源码构建

```bash
mvn clean package
```

构建完成后使用：

```text
target/FotiaEnchantment-1.2.0.jar
```

## 开源协议

本项目使用 [MIT License](LICENSE) 开源。
