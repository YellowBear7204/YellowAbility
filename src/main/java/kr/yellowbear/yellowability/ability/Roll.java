package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 구르기 (B, 1.6.0): 철괴 우클릭 = 움직이는 방향으로 3칸 구름, 구르는 0.4초 동안 어떤 피해도 받지 않음 */
public class Roll extends Ability {
    public Roll() {
        super("roll", "구르기", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 6, 0,
                "움직이는 방향으로 3칸 구름\n- 구르는 0.4초 동안 어떤 피해도 받지 않음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Vector d = p.getVelocity().setY(0);
        if (d.lengthSquared() < 0.003) d = p.getLocation().getDirection().setY(0);
        if (d.lengthSquared() < 0.01) d = new Vector(0, 0, 1);
        p.setVelocity(d.normalize().multiply(0.95).setY(0.12));
        Fx.safe(p, 0.4);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 8, 0.3, 0.1, 0.3, 0.02);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 1.6f);
        return true;
    }
}
