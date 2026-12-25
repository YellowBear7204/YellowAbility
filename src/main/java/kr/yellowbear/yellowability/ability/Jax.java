package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 잭스 (A, 1.3.0): 근접 타격 3번째마다 추가 피해 */
public class Jax extends Ability {
    static final int EVERY = 3;          // 몇 번째 타격마다
    static final double BONUS = 3; // 1.3.2: 4 → 3       // 추가 피해
    static final long RESET_MS = 3000;   // 이만큼 안 때리면 0부터 다시

    private final Map<UUID, Integer> count = new HashMap<>();
    private final Map<UUID, Long> last = new HashMap<>();

    public Jax() {
        super("jax", "잭스", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 타격 " + EVERY + "번째마다 추가 피해 " + (int) BONUS + "\n- " + RESET_MS / 1000 + "초 동안 안 때리면 처음부터 다시 셈", SAME);
    }

    @Override
    public String usage() { return "근접 타격 (자동)"; }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        UUID u = p.getUniqueId();
        long now = System.currentTimeMillis();
        int n = now - last.getOrDefault(u, 0L) > RESET_MS ? 1 : count.getOrDefault(u, 0) + 1;
        last.put(u, now);
        if (n >= EVERY) {
            count.put(u, 0);
            e.setDamage(e.getDamage() + BONUS);
            var at = e.getEntity().getLocation().add(0, 1, 0);
            at.getWorld().spawnParticle(Particle.CRIT, at, 15, 0.3, 0.4, 0.3, 0.2);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1f, 0.8f);
        } else count.put(u, n);
    }

    @Override
    public void reset(Player p) { count.remove(p.getUniqueId()); last.remove(p.getUniqueId()); }
}
