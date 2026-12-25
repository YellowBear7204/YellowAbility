package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 수호천사 (A): 잠시 피해를 받지 않음 */
public class GuardianAngel extends Ability {
    public GuardianAngel() {
        super("guardianangel", "수호천사", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 60, 5,
                "5초 동안 모든 피해를 받지 않음\n- 그동안 공격할 수 없음\n- 공허·/kill 피해는 막지 못함", "5초마다 체력 1 회복");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        activate(p, duration());
        repeat(p, 5, duration() * 4, i -> {
            p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 6, 0.5, 0.8, 0.5, 0.01);
            return true;
        });
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.5f);
        return true;
    }

    @Override
    public boolean cannotAttack(Player p) { return active(p); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (active(p) && e.getCause() != EntityDamageEvent.DamageCause.KILL && e.getCause() != EntityDamageEvent.DamageCause.VOID)
            e.setCancelled(true);
    }

    @Override
    public void onSecond(Player p, long sec) { if (sec % 5 == 0) heal(p, 1); }
}
