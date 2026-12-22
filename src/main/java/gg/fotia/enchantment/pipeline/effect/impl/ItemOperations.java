package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.compat.BukkitRegistryCompat;
import gg.fotia.enchantment.pipeline.MaterialFilter;
import gg.fotia.enchantment.pipeline.effect.DropActions;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import gg.fotia.enchantment.util.LegacyColorConverter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ItemOperations {
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private ItemOperations() {}

    static void execute(String scope, String operation, EffectContext context) {
        Player player = context.getTriggerContext().getPlayer();
        if ("AUTO_PICKUP".equals(operation) || "TELEKINESIS".equals(operation)) {
            // 只有真实掉落才可拾取，绝不能复制玩家已有的物品。
            DropActions.pickup(context);
            return;
        }
        if ("DROP".equals(scope)) {
            if ("DUPLICATE".equals(operation) || "TRANSFER_ENCHANT".equals(operation)) {
                DropActions.afterDrop(context, item -> modify(item, operation, context, player));
            } else {
                DropActions.modify(context, item -> modify(item, operation, context, player));
            }
            return;
        }
        PlayerInventory inventory = player.getInventory();
        if ("INVENTORY".equals(scope)) {
            if ("DUPLICATE".equals(operation)) {
                // 必须先复制整份快照，后续 addItem 可能合并到尚未访问的格子。
                List<ItemStack> copies = new ArrayList<>();
                for (ItemStack stack : inventory.getContents()) {
                    if (stack != null && !stack.isEmpty()) copies.add(stack.clone());
                }
                for (ItemStack copy : copies) {
                    inventory.addItem(copy).values().forEach(rest ->
                            player.getWorld().dropItemNaturally(player.getLocation(), rest));
                }
                if (copies.isEmpty()) context.skip();
                return;
            }
            int offHand = inventory.getSize() - 1;
            boolean applied = false;
            for (int i = 0; i < inventory.getSize(); i++) {
                if (i == offHand && "TRANSFER_ENCHANT".equals(operation)) continue;
                ItemStack item = inventory.getItem(i);
                if (item == null || item.isEmpty()) continue;
                applied |= modify(item, operation, context, player);
            }
            if (!applied) context.skip();
        } else {
            ItemStack item = inventory.getItemInMainHand();
            if (item.isEmpty() || !modify(item, operation, context, player)) context.skip();
        }
    }

    private static boolean modify(ItemStack item, String operation, EffectContext context, Player player) {
        switch (operation) {
            case "REPAIR" -> damageItem(item, -Math.max(0, (int) context.amount(1)));
            case "DAMAGE" -> damageItem(item, Math.max(0, (int) context.amount(1)));
            case "DUPLICATE" -> player.getInventory().addItem(item.clone()).values()
                    .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
            case "CONSUME" -> item.setAmount(Math.max(0, item.getAmount() - Math.max(0, context.getIntParam("amount", 1))));
            case "TRANSFORM" -> transform(item, context);
            case "ADD_LORE" -> addLore(item, context.getExtraParam("lore", context.getExtraParam("text", "")));
            case "SET_NAME" -> setName(item, context.getExtraParam("name", context.getExtraParam("text", "")));
            case "SET_MODEL" -> setModel(item, context.getIntParam("model", context.getIntParam("custom-model-data", 0)));
            case "ADD_ENCHANT" -> addEnchant(item, context);
            case "REMOVE_ENCHANT" -> removeEnchant(item, context);
            case "TRANSFER_ENCHANT" -> {
                return transferEnchant(player, item, context);
            }
            case "AUTO_SMELT" -> SmeltEffect.smelt(item, context);
            case "MULTIPLY_DROPS" -> {
                long factor = Math.max(1, context.getIntParam("multiplier", (int) context.amount(2)));
                item.setAmount((int) Math.min(item.getMaxStackSize(), item.getAmount() * factor));
            }
            case "FILTER_DROPS" -> {
                Material allowed = material(context, "material", "item", null);
                if (allowed != null && item.getType() != allowed) item.setAmount(0);
            }
            default -> { return false; }
        }
        return true;
    }

    private static void damageItem(ItemStack item, int delta) {
        if (!(item.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable damageable)) {
            return;
        }
        damageable.setDamage(Math.max(0, damageable.getDamage() + delta));
        item.setItemMeta(damageable);
    }

    private static void transform(ItemStack item, EffectContext context) {
        Material material = material(context, "material", "item", null);
        if (material != null && material.isItem() && !material.isAir() && item.getAmount() <= material.getMaxStackSize()) {
            item.setType(material);
        }
    }

    private static void addLore(ItemStack item, String loreLine) {
        if (loreLine == null || loreLine.isEmpty()) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(component(loreLine));
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    private static void setName(ItemStack item, String name) {
        if (name == null || name.isEmpty()) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        meta.displayName(component(name));
        item.setItemMeta(meta);
    }

    private static Component component(String text) {
        return MINI_MESSAGE.deserialize(LegacyColorConverter.convert("<!i>" + text));
    }

    private static void setModel(ItemStack item, int model) {
        ItemMeta meta = item.getItemMeta();
        meta.setCustomModelData(model);
        item.setItemMeta(meta);
    }

    private static void addEnchant(ItemStack item, EffectContext context) {
        Enchantment enchantment = enchantment(context);
        if (enchantment != null) {
            item.addUnsafeEnchantment(enchantment, Math.max(1, context.getIntParam("level", 1)));
        }
    }

    private static void removeEnchant(ItemStack item, EffectContext context) {
        Enchantment enchantment = enchantment(context);
        if (enchantment != null) {
            item.removeEnchantment(enchantment);
        }
    }

    private static Enchantment enchantment(EffectContext context) {
        String name = context.getExtraParam("enchant", context.getExtraParam("enchantment", ""));
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return key == null ? null : BukkitRegistryCompat.enchantment(key);
    }

    private static boolean transferEnchant(Player player, ItemStack source, EffectContext context) {
        Enchantment enchant = enchantment(context);
        PlayerInventory inventory = player.getInventory();
        ItemStack off = inventory.getItemInOffHand();
        if (enchant == null || !source.containsEnchantment(enchant) || off.isEmpty()
                || !enchant.canEnchantItem(off) || off.getAmount() != 1) return false;
        int level = context.getIntParam("level", source.getEnchantmentLevel(enchant));
        if (level <= 0 || level <= off.getEnchantmentLevel(enchant)) return false;
        for (Enchantment existing : off.getEnchantments().keySet()) {
            if (!existing.equals(enchant) && existing.conflictsWith(enchant)) return false;
        }
        ItemStack destination = off.clone();
        destination.addUnsafeEnchantment(enchant, level);
        if (destination.getEnchantmentLevel(enchant) != level) return false;
        inventory.setItemInOffHand(destination);
        boolean removed = false;
        try {
            if (inventory.getItemInOffHand().getEnchantmentLevel(enchant) != level) return false;
            removed = source.removeEnchantment(enchant) > 0;
            return removed;
        } finally {
            if (!removed) inventory.setItemInOffHand(off);
        }
    }

    private static Material material(EffectContext context, String primary, String secondary, Material fallback) {
        String raw = context.getExtraParam(primary, context.getExtraParam(secondary, ""));
        if (raw == null || raw.isEmpty()) {
            return fallback;
        }
        try {
            return Material.valueOf(MaterialFilter.normalize(raw));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

}
