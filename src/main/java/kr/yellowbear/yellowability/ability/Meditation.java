package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 명상 (C, 1.6.0): 10초 동안 때리지도 맞지도 않으면 흡수 체력 +2 (최대 +6), 그 뒤로도 10초마다 */
public class Meditation extends Ability {
    static final String KEY = "meditation_cap";
    private final Map<UUID, Long> calm = new HashMap<>();

    public Meditation() {
        super("meditation", "명상", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "가만히 있으면 마음이 차분해짐\n- 10초 동안 때리지도 맞지도 않으면 흡수 체력 +2 (최대 +6)", SAME);
        Fx.onClear(calm::clear);
    }

    @Override
    public void onGain(Player p) {
        calm.put(p.getUniqueId(), System.currentTimeMillis());
        tick(20, q -> {
            if (!plugin().game().canUseAbility(q)) return;
            long since = calm.computeIfAbsent(q.getUniqueId(), k -> System.currentTimeMillis());
            if (System.currentTimeMillis() - since < 10_000) return;
            calm.put(q.getUniqueId(), System.currentTimeMillis());
            PiggyBank.absorb(q, KEY, 2, 6);
            q.getWorld().spawnParticle(Particle.ENCHANT, q.getLocation().add(0, 1.2, 0), 20, 0.4, 0.5, 0.4, 0.5);
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { calm.put(p.getUniqueId(), System.currentTimeMillis()); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { calm.put(p.getUniqueId(), System.currentTimeMillis()); }

    @Override
    public void reset(Player p) { calm.remove(p.getUniqueId()); Attrs.remove(p, Attribute.GENERIC_MAX_ABSORPTION, KEY); }
}
