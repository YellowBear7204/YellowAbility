package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 가속 (A, 1.6.0): 계속 달릴수록 2초마다 신속 한 단계씩 (최대 IV). 가장 빠를 때 부딪힌 적 피해 4 + 밀려남. 멈추거나 맞으면 처음부터 */
public class Momentum extends Ability {
    private final Map<UUID, Integer> run = new HashMap<>();
    private final Map<UUID, Long> bumped = new HashMap<>();

    public Momentum() {
        super("momentum", "가속", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "계속 달릴수록 점점 빨라짐\n- 2초마다 신속 한 단계씩 (최대 IV)\n- 가장 빠를 때 부딪힌 적: 피해 4 + 밀려남\n- 멈추거나 맞으면 처음부터", SAME);
    }

    int level(Player p) { return Math.min(4, run.getOrDefault(p.getUniqueId(), 0) / 4); }

    void stop(Player p) {
        if (run.remove(p.getUniqueId()) == null) return;
        var e = p.getPotionEffect(PotionEffectType.SPEED);
        if (e != null && e.getDuration() <= 15) p.removePotionEffect(PotionEffectType.SPEED);
    }

    @Override
    public void onGain(Player p) {
        tick(10, q -> {
            if (!q.isSprinting() || !plugin().game().canUseAbility(q)) { stop(q); return; }
            int n = run.merge(q.getUniqueId(), 1, Integer::sum);
            int lv = level(q);
            if (lv > 0) buff(q, PotionEffectType.SPEED, 0.75, lv);
            if (lv < 4) return;
            long now = System.currentTimeMillis();
            for (LivingEntity t : enemies(q, 1.6)) {
                String k = t.getUniqueId().toString();
                if (now - bumped.getOrDefault(t.getUniqueId(), 0L) < 1000) continue;
                bumped.put(t.getUniqueId(), now);
                if (hurt(q, t, 4)) shove(q, t, q.getLocation().getDirection().setY(0).normalize().multiply(1.2).setY(0.4));
                q.getWorld().playSound(q.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1f, 0.8f);
            }
        });
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { stop(p); }

    @Override
    public void reset(Player p) { stop(p); }
}
