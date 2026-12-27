package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 프레이야 (L, 1.6.0): 20칸 안에서 다른 플레이어가 죽을 때마다 체력 6 회복 + 근접 피해 +0.5 (최대 +3) */
public class Freyja extends Ability {
    private final Map<UUID, Double> bonus = new HashMap<>();
    private static boolean listening;

    public Freyja() {
        super("freyja", "프레이야", Grade.L, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "20칸 안에서 다른 플레이어가 죽을 때마다 체력 6 회복\n- 내가 처치하지 않아도 됨\n- 그때마다 근접 피해 +0.5 (최대 +3)", SAME);
    }

    @Override
    public void onGain(Player p) { if (!listening) { listening = true; Bukkit.getPluginManager().registerEvents(new Valhalla(), plugin()); } }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { double b = bonus.getOrDefault(p.getUniqueId(), 0.0); if (b > 0) e.setDamage(e.getDamage() + b); }

    @Override
    public void reset(Player p) { bonus.remove(p.getUniqueId()); }

    final class Valhalla implements Listener {
        @EventHandler(priority = EventPriority.MONITOR)
        public void onDeath(PlayerDeathEvent e) { died(e.getEntity()); }
    }

    /** 1.6.9: 싸우다 나가 탈락한 것도 죽은 것으로 셈 */
    public void died(Player v) {
        {
            if (!plugin().game().running()) return;
            for (Player p : v.getWorld().getPlayers()) {
                if (p == v || p.isDead() || !plugin().abilities().has(p, Freyja.this) || !plugin().game().canUseAbility(p)) continue;
                if (p.getLocation().distanceSquared(v.getLocation()) > 400) continue;
                heal(p, 6);
                bonus.merge(p.getUniqueId(), 0.5, (a, b) -> Math.min(3, a + b));
                p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 4, 0.3, 0.2, 0.3, 0);
            }
        }
    }
}
