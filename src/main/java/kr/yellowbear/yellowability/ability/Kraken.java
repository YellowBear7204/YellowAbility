package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 크라켄 (A, 1.6.0): 철괴 우클릭 = 5초 동안 10칸 안 모든 적의 발밑에서 촉수, 2.5초마다 붙잡힘 (0.5초 이동 불가 + 피해 2). 패시브: 물속에서 숨 쉴 수 있음 */
public class Kraken extends Ability {
    static final int SEC = 5;

    public Kraken() {
        super("kraken", "크라켄", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "5초 동안 10칸 안 모든 적의 발밑에서 촉수가 솟음\n- 2.5초마다 붙잡힘: 0.5초 이동 불가 + 피해 2",
                "물속에서 숨 쉴 수 있음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_AMBIENT, 1.5f, 0.6f);
        repeat(p, 5, SEC * 4 + 1, i -> {
            for (LivingEntity t : enemies(p, 10)) {
                t.getWorld().spawnParticle(Particle.SQUID_INK, t.getLocation(), 3, 0.3, 0.1, 0.3, 0);
                if (i % 10 == 0 && i > 0) { t.setNoDamageTicks(0); if (hurt(p, t, 2)) Fx.root(t, 0.5); t.getWorld().playSound(t.getLocation(), Sound.ENTITY_SQUID_SQUIRT, 1f, 0.6f); }
            }
            return i < SEC * 4;
        });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.DROWNING) { e.setCancelled(true); p.setRemainingAir(p.getMaximumAir()); } }
}
