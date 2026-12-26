package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 백호 (L, 1.6.0): 철괴 우클릭 = 포효, 10칸 안 적이 3초 동안 나에게서 달아나고 공격 불가. 패시브: 달리는 중 첫 근접 타격 피해 +3 (5초마다 1번) */
public class Baekho extends Ability {
    static final int SEC = 3;
    static final double R = 10;
    private final Map<UUID, Long> pounce = new HashMap<>();

    public Baekho() {
        super("baekho", "백호", Grade.L, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 55, SEC,
                "포효해 10칸 안의 적을 겁에 질리게 함 (3초 동안)\n- 적: 나에게서 멀어지는 쪽으로 저절로 달아남 + 공격 불가",
                "달리는 중 첫 근접 타격 피해 +3 (5초마다 1번)");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> ts = enemies(p, R);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 2f, 0.8f);
        p.getWorld().spawnParticle(Particle.SONIC_BOOM, p.getLocation().add(0, 1, 0), 1);
        for (LivingEntity t : ts) Fx.disarm(t, SEC * Fx.factor(t, "fear"));
        repeat(p, 4, SEC * 5, i -> {
            for (LivingEntity t : ts) {
                if (!t.isValid() || t.isDead() || !Fx.disarmed(t)) continue;
                Vector away = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                if (away.lengthSquared() < 0.01) away = new Vector(1, 0, 0);
                shove(p, t, away.normalize().multiply(0.45).setY(t.isOnGround() ? 0.1 : t.getVelocity().getY()));
            }
            return true;
        });
        return true;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!p.isSprinting()) return;
        long now = System.currentTimeMillis();
        if (pounce.getOrDefault(p.getUniqueId(), 0L) > now) return;
        pounce.put(p.getUniqueId(), now + 5000);
        e.setDamage(e.getDamage() + 3);
    }

    @Override
    public void reset(Player p) { pounce.remove(p.getUniqueId()); }
}
