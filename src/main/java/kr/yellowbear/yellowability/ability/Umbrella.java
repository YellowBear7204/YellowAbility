package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 우산 (C, 1.6.0): 공중에서 웅크리면 우산을 펴 천천히 떨어짐, 편 동안 위에서 날아온 화살을 막음. 낙하 피해 없음 */
public class Umbrella extends Ability {
    public Umbrella() {
        super("umbrella", "우산", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "공중에서 웅크리면 우산을 펴 천천히 떨어짐\n- 편 동안 위에서 날아온 화살을 막음\n- 낙하 피해 없음", SAME);
    }

    @Override
    public String usage() { return "공중에서 웅크리기 (자동)"; }

    static boolean open(Player p) { return p.isSneaking() && !p.isOnGround() && !p.isFlying() && p.getLocation().add(0, -0.4, 0).getBlock().isPassable(); }

    @Override
    public void onGain(Player p) {
        tick(2, q -> {
            if (!open(q) || !plugin().game().canUseAbility(q)) return;
            q.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 6, 0, true, false, false));
            q.getWorld().spawnParticle(Particle.CLOUD, q.getLocation().add(0, 2.3, 0), 2, 0.4, 0, 0.4, 0);
        });
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) { e.setCancelled(true); return; }
        if (e instanceof EntityDamageByEntityEvent d && d.getDamager() instanceof AbstractArrow a && open(p) && a.getVelocity().getY() < -0.2 && a.getLocation().getY() > p.getEyeLocation().getY() - 0.2) {
            e.setCancelled(true);
            a.remove();
        }
    }
}
