package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 어둑시니 (A, 1.6.0): 15칸 안의 적이 나를 보고 있으면 1초마다 근접 피해 +1 (최대 +4), 아무도 안 보면 3초 뒤 처음으로 */
public class Eodeuksini extends Ability {
    private final Map<UUID, Integer> stack = new HashMap<>();
    private final Map<UUID, Long> seen = new HashMap<>();

    public Eodeuksini() {
        super("eodeuksini", "어둑시니", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "적이 나를 쳐다볼수록 강해짐\n- 15칸 안의 적이 나를 보고 있으면 1초마다 근접 피해 +1 (최대 +4)\n- 아무도 안 보면 3초 뒤 처음으로", SAME);
    }

    @Override
    public void onGain(Player p) {
        tick(20, q -> {
            boolean watched = false;
            for (Player e : enemyPlayers(q))
                if (e.getLocation().distanceSquared(q.getLocation()) <= 225 && looksAt(e, q.getEyeLocation().subtract(0, 0.4, 0), 25) && e.hasLineOfSight(q)) { watched = true; break; }
            long now = System.currentTimeMillis();
            if (watched) {
                seen.put(q.getUniqueId(), now);
                int n = stack.merge(q.getUniqueId(), 1, (a, b) -> Math.min(4, a + b));
                q.getWorld().spawnParticle(Particle.SQUID_INK, q.getLocation().add(0, 1, 0), n * 2, 0.3, 0.5, 0.3, 0);
            } else if (now - seen.getOrDefault(q.getUniqueId(), 0L) >= 3000) stack.remove(q.getUniqueId());
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + stack.getOrDefault(p.getUniqueId(), 0)); }

    @Override
    public void reset(Player p) { stack.remove(p.getUniqueId()); seen.remove(p.getUniqueId()); }
}
