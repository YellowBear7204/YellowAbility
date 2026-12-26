package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 히드라 (L, 1.6.0): 체력이 6 이하로 떨어지면 새 머리: 체력 6 회복 + 근접 피해 +1 (경기 끝까지). 최대 3번, 20초에 1번 */
public class Hydra extends Ability {
    private final Map<UUID, Integer> heads = new HashMap<>();
    private final Map<UUID, Long> next = new HashMap<>();

    public Hydra() {
        super("hydra", "히드라", Grade.L, Kind.PASSIVE, Effect.AUTO, null, 20, 0,
                "체력이 6 이하로 떨어지면 새 머리가 돋음\n- 체력 6 회복 + 근접 피해 +1 (경기 끝까지)\n- 최대 3번, 20초에 1번\n- 한 번에 죽는 피해를 받으면 돋지 않음", SAME);
        Fx.onClear(heads::clear);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        double left = p.getHealth() - e.getFinalDamage();
        if (left > 6 || left <= 0) return;
        int h = heads.getOrDefault(p.getUniqueId(), 0);
        long now = System.currentTimeMillis();
        if (h >= 3 || next.getOrDefault(p.getUniqueId(), 0L) > now) return;
        heads.put(p.getUniqueId(), h + 1);
        next.put(p.getUniqueId(), now + 20_000);
        Bukkit.getScheduler().runTask(plugin(), () -> {
            if (!p.isValid() || p.isDead()) return;
            heal(p, 6);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1f, 1.6f);
            p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.2);
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { int h = heads.getOrDefault(p.getUniqueId(), 0); if (h > 0) e.setDamage(e.getDamage() + h); }

    @Override
    public void reset(Player p) { next.remove(p.getUniqueId()); }
}
