package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 스파이 (S, 1.6.0): 적의 등 뒤에서 때리면 피해 +6 (같은 적에게는 5초에 1번) */
public class Spy extends Ability {
    private final Map<String, Long> last = new HashMap<>();

    public Spy() {
        super("spy", "스파이", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "적의 등 뒤에서 때리면 피해 +6\n- 같은 적에게는 5초에 1번", SAME);
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity t) || !behind(t, p.getLocation())) return;
        String k = p.getUniqueId() + ":" + t.getUniqueId();
        long now = System.currentTimeMillis();
        if (now - last.getOrDefault(k, 0L) < 5000) return;
        last.put(k, now);
        e.setDamage(e.getDamage() + 6);
        t.getWorld().spawnParticle(Particle.CRIT, t.getLocation().add(0, 1.2, 0), 12, 0.3, 0.3, 0.3, 0.1);
    }

    @Override
    public void reset(Player p) { last.keySet().removeIf(k -> k.startsWith(p.getUniqueId().toString())); }
}
