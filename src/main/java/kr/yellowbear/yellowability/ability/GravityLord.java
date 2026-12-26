package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * 중력 지배자 (GOD, 1.6.0): 철괴 우클릭 = 15칸 안의 모든 적을 15칸 위로 띄우고 2초 뒤 바닥으로 내리꽂음 (낙하 피해 + 땅에 닿을 때 추가 피해 6).
 * 패시브: 낙하 피해 없음
 */
public class GravityLord extends Ability {
    static final double R = 15, SLAM = 6;

    public GravityLord() {
        super("gravitylord", "중력 지배자", Grade.GOD, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 90, 0,
                "15칸 안의 모든 적을 하늘로 띄웠다가 내리꽂음\n- 15칸 위로 띄우고 2초 뒤 바닥으로 끌어내림\n- 떨어질 때 낙하 피해 + 추가 피해 6",
                "낙하 피해 없음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> ts = enemies(p, R);
        if (ts.isEmpty()) return fail(p, R + "칸 안에 적이 없어요");
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.5f, 0.5f);
        boolean[] down = new boolean[ts.size()], landed = new boolean[ts.size()];
        repeat(p, 1, 100, i -> {
            boolean any = false;
            for (int k = 0; k < ts.size(); k++) {
                LivingEntity t = ts.get(k);
                if (landed[k] || !t.isValid() || t.isDead()) continue;
                any = true;
                if (i < 20) { if (shove(p, t, new Vector(0, 0.75, 0))) t.setFallDistance(0); }
                else if (i < 40) { if (shove(p, t, new Vector(0, 0.02, 0))) t.setFallDistance(0); t.getWorld().spawnParticle(Particle.REVERSE_PORTAL, t.getLocation(), 4, 0.3, 0.3, 0.3, 0); }
                else if (!down[k]) { down[k] = true; if (shove(p, t, new Vector(0, -3, 0))) t.setFallDistance(0); }
                else if (t.isOnGround() || t.isInWater()) {
                    landed[k] = true;
                    t.getWorld().spawnParticle(Particle.EXPLOSION, t.getLocation(), 1);
                    t.getWorld().playSound(t.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 0.6f);
                    hurt(p, t, SLAM);
                }
            }
            return any;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true); }
}
