package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 그리폰 (S, 1.6.0): 나보다 3칸 이상 낮은 곳에 있는 적에게 주는 피해 +4 (근접·화살) */
public class Griffin extends Ability {
    public Griffin() {
        super("griffin", "그리폰", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "나보다 3칸 이상 낮은 곳에 있는 적에게 주는 피해 +4\n- 근접·화살 모두 적용", SAME);
    }

    static double extra(Player p, Entity t) { return t.getWorld() == p.getWorld() && p.getLocation().getY() - t.getLocation().getY() >= 3 ? 4 : 0; }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + extra(p, e.getEntity())); }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + extra(p, e.getEntity())); }
}
