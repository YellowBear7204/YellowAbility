package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 예열 (B, 1.6.0): 같은 적을 이어서 때릴수록 피해 +0.75씩 (최대 +3), 3초 동안 안 때리거나 다른 적을 때리면 처음부터 */
public class Warmup extends Ability {
    record Heat(UUID target, int n, long at) {}
    private final Map<UUID, Heat> heat = new HashMap<>();

    public Warmup() {
        super("warmup", "예열", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "같은 적을 이어서 때릴수록 피해가 늘어남\n- 때릴 때마다 +0.75 (최대 +3)\n- 3초 동안 안 때리거나 다른 적을 때리면 처음부터", SAME);
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        long now = System.currentTimeMillis();
        Heat h = heat.get(p.getUniqueId());
        int n = h != null && h.target().equals(e.getEntity().getUniqueId()) && now - h.at() <= 3000 ? h.n() + 1 : 0;
        heat.put(p.getUniqueId(), new Heat(e.getEntity().getUniqueId(), n, now));
        e.setDamage(e.getDamage() + Math.min(3, 0.75 * n));
    }

    @Override
    public void reset(Player p) { heat.remove(p.getUniqueId()); }
}
