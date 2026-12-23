package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 흡혈 (S): 근접으로 준 피해만큼 일부 회복 */
public class Vampire extends Ability {
    public Vampire() {
        super("vampire", "흡혈", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0,
                "근접 공격으로 준 피해의 40%만큼 체력 회복",
                "위와 같음 (항상 적용)");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) { return false; }

    @Override
    public void onDealt(Player p, LivingEntity target, double damage) {
        if (p.isDead() || damage <= 0) return;
        double max = p.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
        p.setHealth(Math.min(max, p.getHealth() + damage * 0.4)); // 1.0.1: 20% → 40%
        p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, target.getLocation().add(0, 1, 0), 3, 0.2, 0.2, 0.2, 0);
    }
}
