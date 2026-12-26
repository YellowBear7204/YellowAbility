package kr.yellowbear.yellowability.ability;

import kr.yellowbear.yellowability.GameListener;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 아킬레우스 (L, 1.6.0): 받는 피해 40% 감소. 단, 등 뒤(뒤쪽 120°)에서 맞으면 피해 2배 */
public class Achilles extends Ability {
    public Achilles() {
        super("achilles", "아킬레우스", Grade.L, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "받는 피해 40% 감소\n- 단, 등 뒤에서 맞으면 피해 2배", SAME);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        Entity from = null;
        if (e instanceof EntityDamageByEntityEvent b) {
            from = b.getDamager();
            if (from instanceof Projectile pr && pr.getShooter() instanceof Entity s) from = pr.getLocation().distanceSquared(p.getLocation()) < 9 ? pr : s;
            Player by = GameListener.attacker(b.getDamager());
            if (from == null) from = by;
        }
        if (from != null && from != p && behind(p, from.getLocation())) e.setDamage(e.getDamage() * 2);
        else e.setDamage(e.getDamage() * 0.6);
    }
}
