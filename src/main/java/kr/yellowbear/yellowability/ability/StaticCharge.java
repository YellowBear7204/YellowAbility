package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.Msg;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 정전기 (B, 1.6.0): 20칸을 걸을 때마다 전기 1칸 (최대 3칸). 전기가 있으면 근접 타격에 1칸을 써서 피해 +2 + 0.5초 이동 불가 */
public class StaticCharge extends Ability {
    private final Map<UUID, Double> walked = new HashMap<>();
    private final Map<UUID, Integer> charge = new HashMap<>();
    private final Map<UUID, Location> last = new HashMap<>();

    public StaticCharge() {
        super("static", "정전기", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "20칸을 걸을 때마다 전기 1칸이 모임 (최대 3칸)\n- 전기가 있으면 근접 타격에 1칸을 써서 피해 +2 + 0.5초 이동 불가", SAME);
    }

    @Override
    public void onGain(Player p) {
        tick(5, q -> {
            Location now = q.getLocation(), was = last.put(q.getUniqueId(), now.clone());
            if (was == null || was.getWorld() != now.getWorld()) return;
            double d = Math.hypot(now.getX() - was.getX(), now.getZ() - was.getZ());
            if (d > 6) return; // 순간이동은 빼고
            int c = charge.getOrDefault(q.getUniqueId(), 0);
            if (c >= 3) return;
            double w = walked.getOrDefault(q.getUniqueId(), 0.0) + d;
            if (w >= 20) { w -= 20; charge.put(q.getUniqueId(), c + 1); Msg.bar(q, "§e전기 " + (c + 1) + "/3"); q.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, q.getLocation().add(0, 1, 0), 10, 0.3, 0.5, 0.3, 0.05); }
            walked.put(q.getUniqueId(), w);
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        int c = charge.getOrDefault(p.getUniqueId(), 0);
        if (c <= 0 || !(e.getEntity() instanceof LivingEntity t)) return;
        charge.put(p.getUniqueId(), c - 1);
        e.setDamage(e.getDamage() + 2);
        Fx.root(t, 0.5);
        t.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, t.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.1);
    }

    @Override
    public void reset(Player p) { walked.remove(p.getUniqueId()); charge.remove(p.getUniqueId()); last.remove(p.getUniqueId()); }
}
