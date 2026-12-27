package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 반전 (SS, 1.6.0): 철괴 우클릭 = 5초 동안 받는 피해가 회복으로 바뀜 (최대 10까지, 공허·/kill 제외) */
public class Inversion extends Ability {
    static final int SEC = 5;
    static final double MAX = 10;
    private final Map<UUID, Double> healed = new HashMap<>();

    public Inversion() {
        super("inversion", "반전", Grade.SS, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, SEC,
                "5초 동안 내가 받는 피해가 회복으로 바뀜\n- 최대 10까지 회복\n- 공허·/kill 피해는 바뀌지 않음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        healed.put(p.getUniqueId(), 0.0);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 0.6f);
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!active(p) || e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        double done = healed.getOrDefault(p.getUniqueId(), 0.0);
        if (done >= MAX || Fx.noHeal(p)) return; // 1.6.5: 회복할 수 없을 때는 막지도 않음 (예전엔 회복 없이 피해만 막았음)
        double h = Math.min(e.getDamage(), MAX - done);
        healed.put(p.getUniqueId(), done + h);
        e.setCancelled(true);
        heal(p, h);
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 2, 0.3, 0.2, 0.3, 0);
    }

    @Override
    public void reset(Player p) { deactivate(p); healed.remove(p.getUniqueId()); }
}
