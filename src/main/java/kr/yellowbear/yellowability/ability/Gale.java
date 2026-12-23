package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 질풍 (F): 철괴 우클릭으로 돌진 */
public class Gale extends Ability {
    public Gale() {
        super("gale", "질풍", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 50,
                "바라보는 방향으로 빠르게 돌진", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Vector v = p.getLocation().getDirection().normalize().multiply(1.6);
        v.setY(Math.max(v.getY(), 0) + 0.3);
        p.setVelocity(v);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 15, 0.3, 0.1, 0.3, 0.02);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 1f); // 돌풍구 터지는 소리
        return true;
    }
}
