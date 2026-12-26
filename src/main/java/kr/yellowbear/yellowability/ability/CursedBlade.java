package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 저주받은 검 (SS, 1.6.0): 근접 피해 +5. 대신 10초 동안 아무도 못 때리면 피해 2 (체력 1 아래로는 안 내려감) */
public class CursedBlade extends Ability {
    private final Map<UUID, Long> lastHit = new HashMap<>();

    public CursedBlade() {
        super("cursedblade", "저주받은 검", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 피해 +5\n- 대신 10초 동안 아무도 못 때리면 피해 2를 받음 (검이 피를 원함)\n- 이 피해로는 체력 1 아래로 내려가지 않음", SAME);
    }

    @Override
    public void onGain(Player p) {
        lastHit.put(p.getUniqueId(), System.currentTimeMillis());
        tick(20, q -> {
            if (!plugin().game().running() || !plugin().game().canUseAbility(q)) { lastHit.put(q.getUniqueId(), System.currentTimeMillis()); return; }
            long now = System.currentTimeMillis();
            if (now - lastHit.getOrDefault(q.getUniqueId(), now) < 10_000) return;
            lastHit.put(q.getUniqueId(), now);
            double d = Math.min(2, q.getHealth() - 1);
            if (d <= 0) return;
            q.setNoDamageTicks(0);
            q.damage(d);
            q.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, q.getLocation().add(0, 1, 0), 4, 0.2, 0.3, 0.2, 0);
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + 5); }

    @Override
    public void onDealt(Player p, LivingEntity target, double damage) { lastHit.put(p.getUniqueId(), System.currentTimeMillis()); }

    @Override
    public void reset(Player p) { lastHit.remove(p.getUniqueId()); }
}
