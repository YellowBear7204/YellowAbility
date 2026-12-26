package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 발두르 (L, 1.6.0): 철괴 우클릭 = 5초 동안 체력이 1 아래로 내려가지 않음 (공허·/kill 제외). 패시브: 화살을 뺀 모든 피해 10% 감소 */
public class Baldur extends Ability {
    static final int SEC = 5;

    public Baldur() {
        super("baldur", "발두르", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 90, SEC,
                "5초 동안 체력이 1 아래로 내려가지 않음\n- 공허·/kill 피해는 막지 못함",
                "화살을 뺀 모든 피해 10% 감소");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.6f);
        repeat(p, 5, SEC * 4, i -> { if (!active(p)) return false; p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 3, 0.4, 0.6, 0.4, 0.01); return true; });
        return true;
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        boolean arrow = e instanceof EntityDamageByEntityEvent b && b.getDamager() instanceof AbstractArrow;
        if (!arrow) e.setDamage(e.getDamage() * 0.9);
    }

    @Override
    public void onFatal(Player p, EntityDamageEvent e) {
        if (e.isCancelled() || !active(p)) return;
        e.setCancelled(true);
        p.setHealth(Math.min(p.getHealth(), 1));
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.1);
    }

    @Override
    public void reset(Player p) { deactivate(p); }
}
