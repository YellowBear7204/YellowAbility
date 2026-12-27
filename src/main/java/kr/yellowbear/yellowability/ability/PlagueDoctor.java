package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 역병 의사 (S, 1.6.0): 패시브: 근접 타격한 적을 감염 (독 I 4초), 감염자 3칸 안의 다른 적 플레이어에게 옮음 (나는 안 옮음).
 * 철괴 우클릭 = 감염된 모든 적에게 피해 4, 감염자 1명당 내 체력 2 회복 (감염자가 없으면 못 씀)
 */
public class PlagueDoctor extends Ability {
    static final long INFECT = 4000;
    /** 의사 → (감염자 → 끝나는 시각) */
    private final Map<UUID, Map<UUID, Long>> sick = new HashMap<>();

    public PlagueDoctor() {
        super("plaguedoctor", "역병 의사", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "감염된 모든 적에게 피해 4, 감염자 1명당 내 체력 2 회복\n- 감염자가 없으면 쓸 수 없음 (쿨타임 안 돎)",
                "근접 타격한 적을 감염시킴 (독 I 4초)\n- 감염자 3칸 안의 다른 적 플레이어에게 옮음 (나는 안 옮음)");
    }

    void infect(Player p, LivingEntity t) {
        sick.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>()).put(t.getUniqueId(), System.currentTimeMillis() + INFECT);
        effect(t, PotionEffectType.POISON, 4, 1);
    }

    List<LivingEntity> infected(Player p) {
        List<LivingEntity> l = new ArrayList<>();
        Map<UUID, Long> m = sick.get(p.getUniqueId());
        if (m == null) return l;
        long now = System.currentTimeMillis();
        m.values().removeIf(v -> v < now);
        for (UUID u : m.keySet()) if (Bukkit.getEntity(u) instanceof LivingEntity t && !t.isDead() && hostile(p, t)) l.add(t);
        return l;
    }

    @Override
    public void onGain(Player p) {
        tick(20, q -> {
            for (LivingEntity s : infected(q)) {
                s.getWorld().spawnParticle(Particle.SNEEZE, s.getLocation().add(0, 1.5, 0), 4, 0.3, 0.3, 0.3, 0.01);
                for (LivingEntity o : enemies(q, s.getLocation(), 3)) if (o instanceof Player && o != s && !sick.get(q.getUniqueId()).containsKey(o.getUniqueId())) infect(q, o);
            }
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (e.getEntity() instanceof LivingEntity t) infect(p, t); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        List<LivingEntity> l = infected(p);
        if (l.isEmpty()) return fail(p, "감염된 적이 없어요");
        int n = 0;
        for (LivingEntity t : l) if (hurt(p, t, 4)) { n++; t.getWorld().spawnParticle(Particle.SNEEZE, t.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.05); }
        heal(p, 2 * n);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WITCH_DRINK, 1.2f, 0.6f);
        return true;
    }

    @Override
    public void reset(Player p) { sick.remove(p.getUniqueId()); }
}
