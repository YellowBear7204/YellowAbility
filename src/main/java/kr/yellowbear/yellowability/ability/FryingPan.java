package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 프라이팬 (C, 1.6.0): 등 뒤(뒤쪽 120°)에서 날아온 화살에 피해를 받지 않음 */
public class FryingPan extends Ability {
    public FryingPan() {
        super("fryingpan", "프라이팬", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "등 뒤에서 날아온 화살에 피해를 받지 않음", SAME);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!(e instanceof EntityDamageByEntityEvent d) || !(d.getDamager() instanceof AbstractArrow a)) return;
        Location from = a.getLocation().clone().subtract(a.getVelocity().clone().normalize().multiply(3));
        if (a.getShooter() instanceof Entity s && s.getWorld() == p.getWorld()) from = s.getLocation();
        if (!behind(p, from)) return;
        e.setCancelled(true);
        a.remove();
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.6f, 2f);
    }
}
