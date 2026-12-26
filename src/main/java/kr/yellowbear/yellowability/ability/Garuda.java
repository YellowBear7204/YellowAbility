package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 가루다 (S, 1.6.0): 떨어지면서 때리면 떨어진 높이 1칸마다 피해 +1 (최대 +8). 낙하 피해 없음 */
public class Garuda extends Ability {
    public Garuda() {
        super("garuda", "가루다", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "떨어지면서 때리면 피해가 늘어남\n- 떨어진 높이 1칸마다 +1 (최대 +8)\n- 낙하 피해 없음", SAME);
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (p.isOnGround() || p.getVelocity().getY() >= 0) return;
        e.setDamage(e.getDamage() + Math.min(8, Math.floor(p.getFallDistance())));
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setCancelled(true); }
}
