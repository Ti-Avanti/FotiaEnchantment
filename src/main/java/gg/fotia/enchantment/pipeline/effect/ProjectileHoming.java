package gg.fotia.enchantment.pipeline.effect;

import gg.fotia.enchantment.util.SchedulerUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.util.Vector;

import java.util.Comparator;

/** 发射后追踪仅在弹射物所属区域内进行，命中事件保留原有单次转向。 */
public final class ProjectileHoming {
    private ProjectileHoming() {}

    public static Projectile projectile(Event event) {
        if (event instanceof EntityShootBowEvent shoot && shoot.getProjectile() instanceof Projectile shot) return shot;
        if (event instanceof ProjectileLaunchEvent launched) return launched.getEntity();
        if (event instanceof ProjectileHitEvent hit) return hit.getEntity();
        return null;
    }

    public static void apply(EffectContext context, LivingEntity preferred) {
        Projectile shot = projectile(context.getTriggerContext().getEvent());
        if (shot == null) {
            context.skip();
            return;
        }
        if (context.getTriggerContext().getEvent() instanceof ProjectileHitEvent) {
            if (preferred == null || !new TargetSelector(context, false).accepts(preferred, "TARGET")) {
                context.skip();
                return;
            }
            steer(shot, preferred, context.amount(1.5), 1);
            return;
        }
        new Flight(context, shot).schedule(1);
    }

    private static void steer(Projectile shot, LivingEntity target, double speed, double turn) {
        Vector velocity = shot.getVelocity();
        Vector toward = target.getLocation().add(0, target.getHeight() * 0.55, 0).toVector()
                .subtract(shot.getLocation().toVector());
        if (toward.lengthSquared() < 1.0E-6 || velocity.lengthSquared() < 1.0E-6) return;
        Vector next = velocity.normalize().multiply(1 - turn).add(toward.normalize().multiply(turn));
        if (next.lengthSquared() > 1.0E-6) shot.setVelocity(next.normalize().multiply(Math.clamp(speed, 0.2, 8.0)));
    }

    private static final class Flight {
        private final EffectContext context;
        private final Projectile shot;
        private final Player shooter;
        private final TargetSelector selector;
        private final long generation;
        private final int interval;
        private final int duration;
        private final double radius;
        private final double turn;
        private LivingEntity target;
        private int elapsed;

        private Flight(EffectContext context, Projectile shot) {
            this.context = context;
            this.shot = shot;
            shooter = context.getTriggerContext().getPlayer();
            selector = new TargetSelector(context, true);
            generation = context.getPlugin().getEffectPipeline().generation();
            interval = Math.clamp(context.getIntParam("interval", 2), 1, 20);
            duration = context.getBooleanParam("continuous", false)
                    ? Math.clamp(context.getIntParam("duration", 40), 1, 200) : 1;
            radius = Math.clamp(context.getDoubleParam("radius", 12), 1, 32);
            turn = Math.clamp(context.getDoubleParam("turn-rate", 0.35), 0.01, 1);
        }

        private void schedule(int delay) {
            elapsed += delay;
            if (elapsed <= duration) SchedulerUtils.runEntityTaskLater(context.getPlugin(), shot, this::tick, delay);
        }

        private void tick() {
            if (!context.getPlugin().getEffectPipeline().isActive(generation)
                    || !shot.isValid() || shot.isDead() || shot.isOnGround()
                    || shot instanceof AbstractArrow arrow && arrow.isInBlock()
                    || !Bukkit.isOwnedByCurrentRegion(shooter) || !shooter.isOnline() || shooter.isDead()
                    || !shot.getWorld().equals(shooter.getWorld()) || !shooter.equals(shot.getShooter())) return;
            Location center = shot.getLocation();
            Vector velocity = shot.getVelocity();
            if (velocity.lengthSquared() < 1.0E-6) return;
            if (target == null || !selector.accepts(target, "NEARBY_ENEMY")
                    || !inFront(target, center, velocity)) {
                var candidates = selector.select(center, "NEARBY_ENEMY", radius,
                        candidate -> inFront(candidate, center, velocity)).stream();
                if (context.parameters().get("target-filter") instanceof java.util.Map<?, ?> filter && filter.containsKey("sort")) {
                    target = candidates.findFirst().orElse(null);
                } else {
                    target = candidates.min(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(center))).orElse(null);
                }
            }
            if (target != null) steer(shot, target, context.amount(velocity.length()), turn);
            schedule(interval);
        }

        private boolean inFront(LivingEntity candidate, Location center, Vector velocity) {
            Vector delta = candidate.getEyeLocation().toVector().subtract(center.toVector());
            return !candidate.equals(shooter) && delta.lengthSquared() <= radius * radius && delta.dot(velocity) > 0;
        }
    }
}
