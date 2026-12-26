package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 헬리오스 (SS, 1.6.0): 철괴 우클릭 = 5초 동안 불타는 전차로 바라보는 방향으로 빠르게 달림. 부딪힌 적 피해 6 + 불 + 밀려남.
 * 지나간 자리에 3초 동안 불길 (블록을 태우지 않게 진짜 불 대신 불꽃 지대: 닿은 적에 불). 패시브: 화염 피해 없음
 */
public class Helios extends Ability {
    static final int SEC = 5;
    record Flame(Location at, long until) {}

    public Helios() {
        super("helios", "헬리오스", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, SEC,
                "5초 동안 불타는 전차를 타고 달림\n- 바라보는 방향으로 빠르게 달림 (방향은 바꿀 수 있음)\n- 부딪힌 적: 피해 6 + 불붙음 + 밀려남\n- 지나간 자리에 불이 남음 (3초)",
                "화염 피해 없음 (용암 피해는 받음)");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Set<LivingEntity> hitOnce = new HashSet<>();
        List<Flame> trail = new ArrayList<>();
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.5f, 0.6f);
        repeat(p, 1, SEC * 20 + 60, i -> {
            long now = System.currentTimeMillis();
            if (i < SEC * 20) {
                Vector d = p.getEyeLocation().getDirection().setY(0);
                if (d.lengthSquared() > 0.01) p.setVelocity(d.normalize().multiply(0.75).setY(p.isOnGround() ? 0 : p.getVelocity().getY()));
                p.setFallDistance(0);
                if (i % 3 == 0) trail.add(new Flame(p.getLocation().clone(), now + 3000));
                p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 0.5, 0), 6, 0.4, 0.3, 0.4, 0.02);
                for (LivingEntity t : enemies(p, 1.8)) {
                    if (!hitOnce.add(t) || !hurt(p, t, 6)) continue;
                    t.setFireTicks(Math.max(t.getFireTicks(), 80));
                    Vector push = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                    shove(p, t, (push.lengthSquared() < 0.01 ? d : push).normalize().multiply(1.2).setY(0.4));
                }
            }
            trail.removeIf(f -> f.until() < now);
            if (i % 5 == 0) for (Flame f : trail) {
                f.at().getWorld().spawnParticle(Particle.FLAME, f.at().clone().add(0, 0.2, 0), 3, 0.3, 0.1, 0.3, 0.01);
                for (LivingEntity t : enemies(p, f.at(), 1.0)) t.setFireTicks(Math.max(t.getFireTicks(), 40));
            }
            return i < SEC * 20 || !trail.isEmpty();
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, HOT_FLOOR, CAMPFIRE -> { e.setCancelled(true); p.setFireTicks(0); } default -> { } }
    }
}
