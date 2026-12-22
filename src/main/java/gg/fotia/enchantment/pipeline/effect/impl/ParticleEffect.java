package gg.fotia.enchantment.pipeline.effect.impl;

import gg.fotia.enchantment.pipeline.effect.Effect;
import gg.fotia.enchantment.pipeline.effect.EffectContext;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.block.BlockDropItemEvent;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 粒子效果 - 在目标或玩家位置播放粒子
 *
 * <p>参数：
 * <ul>
 *     <li>particle - 粒子类型名称（如 FLAME, CLOUD），默认 CRIT</li>
 *     <li>count - 数量，默认 10</li>
 *     <li>offset - 各轴向偏移半径，默认 0.5</li>
 *     <li>at - 播放位置：SELF / TARGET / BLOCK / PROJECTILE，默认 TARGET</li>
 * </ul>
 */
public class ParticleEffect implements Effect {

    /** 粒子名 → 解析结果缓存 (含无效名), 避免每次执行走 valueOf 异常控制流 */
    private static final Map<String, Optional<Particle>> PARTICLE_CACHE = new ConcurrentHashMap<>();

    @Override
    public String getId() {
        return "PARTICLE";
    }

    @Override
    public void execute(EffectContext context) {
        String particleName = context.getExtraParam("particle", "CRIT").toUpperCase(Locale.ROOT);
        Particle particle = PARTICLE_CACHE.computeIfAbsent(particleName, name -> {
            try {
                return Optional.of(Particle.valueOf(name));
            } catch (IllegalArgumentException ex) {
                return "BLOCK_CRUMBLE".equals(name) ? Optional.of(Particle.BLOCK) : Optional.empty();
            }
        }).orElse(null);
        if (particle == null) {
            context.skip();
            return;
        }
        BlockData data = null;
        if (particle.getDataType() == BlockData.class) {
            var trigger = context.getTriggerContext();
            if (trigger.getEvent() instanceof BlockDropItemEvent event) data = event.getBlockState().getBlockData();
            else if (trigger.getEventBlock() != null) data = trigger.getEventBlock().getBlockData();
        }
        if (particle.getDataType() != Void.class && data == null) {
            context.skip();
            return;
        }

        int count = Math.clamp(context.getIntParam("count", 10), 1, 256);
        double offset = Math.clamp(context.getDoubleParam("offset", 0.5), 0, 32);
        Location location = EffectLocation.resolve(context, 1.0);
        if (location == null || location.getWorld() == null) {
            context.skip();
            return;
        }
        World world = location.getWorld();
        String shape = context.getExtraParam("shape", "POINT").toUpperCase(Locale.ROOT);
        if ("POINT".equals(shape)) {
            world.spawnParticle(particle, location, count, offset, offset, offset, 0, data);
            return;
        }
        double radius = Math.clamp(context.getDoubleParam("radius", 2), 0, 32);
        var source = context.getTriggerContext().getPlayer().getEyeLocation();
        var direction = location.toVector().subtract(source.toVector());
        if (location.getWorld() != source.getWorld() || direction.lengthSquared() > 128 * 128) {
            context.skip();
            return;
        }
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            Location point = switch (shape) {
                case "RING" -> location.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
                case "LINE" -> source.clone().add(direction.clone().multiply((i + 1.0) / count));
                case "AREA" -> {
                    double r = radius * Math.sqrt((i + 0.5) / count);
                    double theta = i * Math.PI * (3 - Math.sqrt(5));
                    yield location.clone().add(Math.cos(theta) * r, 0, Math.sin(theta) * r);
                }
                default -> null;
            };
            if (point != null && org.bukkit.Bukkit.isOwnedByCurrentRegion(point)) {
                world.spawnParticle(particle, point, 1, 0, 0, 0, 0, data);
            }
        }
    }
}
