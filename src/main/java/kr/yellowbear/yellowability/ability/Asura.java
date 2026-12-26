package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.concurrent.ThreadLocalRandom;

/** 아수라 (B, 1.6.0): 근접 타격 시 15% 확률로 1번 더 때림 (추가 타격은 피해의 50%) */
public class Asura extends Ability {
    public Asura() {
        super("asura", "아수라", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 타격 시 15% 확률로 1번 더 때림\n- 추가 타격은 준 피해의 50% (방어구에 한 번 더 줄어듦)", SAME);
    }

    @Override
    public void onDealt(Player p, LivingEntity t, double damage) {
        if (dealing() || ThreadLocalRandom.current().nextDouble() >= 0.15 || damage <= 0) return;
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            if (!t.isValid() || t.isDead() || !p.isOnline()) return;
            t.setNoDamageTicks(0);
            hurt(p, t, damage * 0.5);
            t.getWorld().spawnParticle(Particle.SWEEP_ATTACK, t.getLocation().add(0, 1, 0), 1);
        }, 3L);
    }
}
