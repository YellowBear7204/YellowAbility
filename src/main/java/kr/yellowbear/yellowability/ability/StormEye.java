package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.util.Vector;

/** 폭풍의 눈 (SS): 주변을 밀어내는 폭풍 */
public class StormEye extends Ability {
    public StormEye() {
        super("stormeye", "폭풍의 눈", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 50, 6,
                "주변에 밀어내는 폭풍을 일으킴 (6초 동안)\n- 1초마다 6칸 안의 적: 피해 3 + 밀려남\n- 나: 투사체 피해를 받지 않음\n- 막은 투사체는 사라짐", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, duration());
        repeat(p, 20, duration(), i -> {
            p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 60, 3, 0.8, 3, 0.1);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1f, 0.8f);
            for (LivingEntity t : enemies(p, 6)) {
                if (!hurt(p, t, 3)) continue;
                Vector d = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                if (d.lengthSquared() < 0.01) d = p.getLocation().getDirection().setY(0);
                shove(p, t, d.normalize().multiply(1.3).setY(0.35)); // 1.3.6: 수평 1.0 → 1.3 (조금 더 멀리)
            }
            return true;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (active(p) && e.getCause() == EntityDamageEvent.DamageCause.PROJECTILE) { e.setCancelled(true); vanish(e); }
    }
}
