package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.compat.BukkitRegistryCompat;
import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 音效效果 - 在目标或玩家位置播放音效
 *
 * <p>参数：
 * <ul>
 *     <li>sound - 音效名称（如 ENTITY_BLAZE_SHOOT 或 entity.blaze.shoot）</li>
 *     <li>volume - 音量，默认 1.0</li>
 *     <li>pitch - 音高，默认 1.0</li>
 *     <li>at - 播放位置：SELF / TARGET / BLOCK，默认 TARGET</li>
 * </ul>
 */
public class SoundEffect implements Effect {

    @Override
    public String getId() {
        return "SOUND";
    }

    @Override
    public void execute(EffectContext context) {
        String soundName = context.getExtraParam("sound");
        if (soundName == null || soundName.isEmpty()) {
            context.skip();
            return;
        }

        Sound sound = resolveSound(soundName);
        if (sound == null) {
            context.skip();
            return;
        }

        float volume = (float) context.getDoubleParam("volume", 1.0);
        float pitch = (float) context.getDoubleParam("pitch", 1.0);

        Location location = EffectLocation.resolve(context, 0.0);
        if (location == null) {
            context.skip();
            return;
        }

        World world = location.getWorld();
        if (world == null) return;

        if (!context.parameters().containsKey("radius")) {
            world.playSound(location, sound, SoundCategory.PLAYERS, volume, pitch);
            return;
        }
        double radius = Math.clamp(context.getDoubleParam("radius", 16), 0, 128);
        for (var listener : world.getNearbyPlayers(location, radius)) {
            if (org.bukkit.Bukkit.isOwnedByCurrentRegion(listener)
                    && listener.getLocation().distanceSquared(location) <= radius * radius) {
                listener.playSound(location, sound, SoundCategory.PLAYERS, volume, pitch);
            }
        }
    }

    private Sound resolveSound(String name) {
        String id = normalizeSoundId(name);
        NamespacedKey key = NamespacedKey.fromString(id);
        Sound direct = key == null ? null : Registry.SOUNDS.get(key);
        if (direct != null || id.contains(".") || id.contains(":")) {
            return direct;
        }
        return LegacySounds.BY_NAME.get(id);
    }

    static String normalizeSoundId(String name) {
        String id = name.trim().toLowerCase(Locale.ROOT);
        return "entity.soul_escape".equals(id) ? "particle.soul_escape" : id;
    }

    // 旧式大写枚举名的下划线可能属于原始键名，反向索引避免猜测分隔符。
    private static final class LegacySounds {
        private static final Map<String, Sound> BY_NAME = build();

        private static Map<String, Sound> build() {
            Map<String, Sound> sounds = new HashMap<>();
            for (Sound sound : Registry.SOUNDS) {
                NamespacedKey key = BukkitRegistryCompat.keyOf(sound);
                if (NamespacedKey.MINECRAFT.equals(key.getNamespace())) {
                    sounds.putIfAbsent(key.getKey().replace('.', '_'), sound);
                }
            }
            return Map.copyOf(sounds);
        }
    }
}
