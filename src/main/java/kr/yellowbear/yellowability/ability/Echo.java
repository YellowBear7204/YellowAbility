package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 메아리 (B, 1.6.0): 철괴 우클릭 = 5초 동안 준 근접 피해를 기억, 끝나고 2초 뒤 맞았던 적 각자에게 받은 피해의 40%를 한 번 더 */
public class Echo extends Ability {
    static final int SEC = 5;
    private final Map<UUID, Map<UUID, Double>> heard = new HashMap<>();

    public Echo() {
        super("echo", "메아리", Grade.B, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 25, SEC,
                "5초 동안 준 근접 피해를 기억해 둠\n- 끝나고 2초 뒤, 맞았던 적 각자에게 준 피해의 40%를 한 번 더 줌 (방어구에 한 번 더 줄어듦)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        heard.put(p.getUniqueId(), new HashMap<>());
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 1f, 1.2f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            Map<UUID, Double> m = heard.remove(p.getUniqueId());
            if (m == null || !p.isOnline()) return;
            for (var en : m.entrySet()) {
                if (!(Bukkit.getEntity(en.getKey()) instanceof LivingEntity t) || t.isDead()) continue;
                t.setNoDamageTicks(0);
                hurt(p, t, en.getValue() * 0.4);
                t.getWorld().spawnParticle(Particle.SONIC_BOOM, t.getLocation().add(0, 1, 0), 1);
            }
        }, (SEC + 2) * 20L);
        return true;
    }

    @Override
    public void onDealt(Player p, LivingEntity target, double damage) {
        Map<UUID, Double> m = heard.get(p.getUniqueId());
        if (m == null || !active(p) || dealing()) return;
        m.merge(target.getUniqueId(), damage, Double::sum);
    }

    @Override
    public void reset(Player p) { deactivate(p); heard.remove(p.getUniqueId()); }
}
