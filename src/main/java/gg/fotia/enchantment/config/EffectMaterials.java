package gg.fotia.enchantment.config;

import gg.fotia.enchantment.pipeline.MaterialFilter;
import org.bukkit.Material;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 在加载时区分可放置的方块和可持有的物品，避免在异步重载中访问 Bukkit 注册表。 */
final class EffectMaterials {
    private static volatile Index index;

    private EffectMaterials() {}

    static void initialize() {
        Set<String> blocks = new HashSet<>();
        Set<String> items = new HashSet<>();
        for (Material material : Material.values()) {
            String name = material.name();
            if (name.startsWith("LEGACY_")) continue;
            if (material.isBlock()) blocks.add(name);
            if (material.isItem() && !material.isAir()) items.add(name);
        }
        index = new Index(Set.copyOf(blocks), Set.copyOf(items));
    }

    static boolean matches(String value, boolean item, boolean wildcard) {
        String name = MaterialFilter.normalize(value);
        if (name.isBlank() || name.startsWith("LEGACY_")) return false;
        boolean glob = name.contains("*");
        if (glob && (!wildcard || name.indexOf('*') != name.lastIndexOf('*')
                || !(name.startsWith("*") || name.endsWith("*")))) return false;
        Index current = index;
        if (current == null) {
            // 独立解析器与离线校验没有服务端注册表，仍核对当前 API 声明的材质 ID。
            for (Material material : Material.values()) {
                if (!material.name().startsWith("LEGACY_")
                        && MaterialFilter.matches(material.name(), List.of(name))) return true;
            }
            return false;
        }
        Set<String> candidates = item ? current.items() : current.blocks();
        if (!glob) return candidates.contains(name);
        var pattern = List.of(name);
        return candidates.stream().anyMatch(candidate -> MaterialFilter.matches(candidate, pattern));
    }

    private record Index(Set<String> blocks, Set<String> items) {}
}
