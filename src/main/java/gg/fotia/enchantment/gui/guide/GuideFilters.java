package gg.fotia.enchantment.gui.guide;

import gg.fotia.enchantment.FotiaEnchantment;
import gg.fotia.enchantment.core.EnchantmentData;
import gg.fotia.enchantment.util.MiniMessageCache;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 筛选条件绑定到本次图鉴会话，切换分类和分页都保留。 */
final class GuideFilters {
    private String query = "";
    private String rarity;
    private boolean heldOnly;

    String query() {
        return query;
    }

    String rarity() {
        return rarity;
    }

    boolean heldOnly() {
        return heldOnly;
    }

    void search(String text) {
        String clean = text == null ? "" : text.strip().replaceAll("[<>§&{}\\p{Cntrl}]", "");
        query = clean.substring(0, clean.offsetByCodePoints(0, Math.min(clean.codePointCount(0, clean.length()), 64)));
    }

    void toggleHeld() {
        heldOnly = !heldOnly;
    }

    void cycle(List<EnchantmentData> all, boolean backwards) {
        List<String> rarities = new ArrayList<>();
        rarities.add(null);
        for (EnchantmentData data : all) {
            if (data.getRarity() != null && !rarities.contains(data.getRarity())) rarities.add(data.getRarity());
        }
        int index = Math.max(0, rarities.indexOf(rarity));
        rarity = rarities.get(Math.floorMod(index + (backwards ? -1 : 1), rarities.size()));
    }

    List<EnchantmentData> apply(FotiaEnchantment plugin, Player player, String category) {
        List<EnchantmentData> result = new ArrayList<>();
        String needle = query.toLowerCase(Locale.ROOT);
        ItemStack held = player.getInventory().getItemInMainHand();
        if (heldOnly && held.isEmpty()) return result;
        for (EnchantmentData data : plugin.getEnchantmentManager().getEnabled()) {
            if (!"all".equalsIgnoreCase(category) && !category.equalsIgnoreCase(data.getCategory())
                    && !category.equalsIgnoreCase(data.getGroup())) continue;
            if (rarity != null && !rarity.equalsIgnoreCase(data.getRarity())) continue;
            if (heldOnly && !plugin.getEnchantmentManager().getPdcManager().isApplicable(held, data)) continue;
            if (!needle.isEmpty() && !data.getId().toLowerCase(Locale.ROOT).contains(needle)) {
                String localized = plugin.getLanguageManager().getEnchantName(player, data.getId());
                String plain = PlainTextComponentSerializer.plainText().serialize(MiniMessageCache.deserializeLegacyAware(localized));
                if (!plain.toLowerCase(Locale.ROOT).contains(needle)) continue;
            }
            result.add(data);
        }
        return result;
    }
}
