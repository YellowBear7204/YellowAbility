package kr.yellowbear.yellowability.ability;

import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 선빵 (B, 1.6.0): 체력이 가득 찬 적에게 주는 피해 +5 (근접·화살) */
public class FirstStrike extends Ability {
    public FirstStrike() {
        super("firststrike", "선빵", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "체력이 가득 찬 적에게 주는 피해 +5", SAME);
    }

    static boolean full(org.bukkit.entity.Entity e) {
        if (!(e instanceof LivingEntity t)) return false;
        var a = t.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        return a != null && t.getHealth() >= a.getValue() - 0.01;
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (full(e.getEntity())) e.setDamage(e.getDamage() + 5); }

    @Override
    public void onShotDamage(Player p, Projectile proj, EntityDamageByEntityEvent e) { if (full(e.getEntity())) e.setDamage(e.getDamage() + 5); }
}
