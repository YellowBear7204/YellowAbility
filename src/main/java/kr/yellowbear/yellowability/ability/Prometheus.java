package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

/** 프로메테우스 (S, 1.6.0): 45초마다 잃은 체력의 3분의 1을 회복 (다시 자라는 간), 화염 피해 50% 감소 */
public class Prometheus extends Ability {
    public Prometheus() {
        super("prometheus", "프로메테우스", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "45초마다 잃은 체력의 3분의 1을 회복함 (다시 자라는 간)\n- 화염 피해 50% 감소", SAME);
    }

    @Override
    public void onGain(Player p) {
        tick(900, q -> {
            if (!plugin().game().canUseAbility(q)) return;
            double lost = maxHealth(q) - q.getHealth();
            if (lost <= 0) return;
            heal(q, lost / 3);
            q.getWorld().spawnParticle(Particle.HEART, q.getLocation().add(0, 2, 0), 3, 0.3, 0.2, 0.3, 0);
        });
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        switch (e.getCause()) { case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> e.setDamage(e.getDamage() * 0.5); default -> { } }
    }
}
