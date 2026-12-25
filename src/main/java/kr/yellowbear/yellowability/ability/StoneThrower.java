package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.util.Vector;

/** 투석 (F): 돌 던지기 */
public class StoneThrower extends Ability {
    public StoneThrower() {
        super("stonethrow", "투석", Grade.F, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 3, 0, // 1.3.0: 쿨타임 4 → 3초
                "바라보는 방향으로 돌을 던짐\n- 맞은 적: 피해 3 + 살짝 밀려남", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        throwItem(p, Material.COBBLESTONE, 1.6);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 1f, 0.6f);
        return true;
    }

    @Override
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {
        if (!(e.getHitEntity() instanceof LivingEntity t)) return;
        Vector push = proj.getVelocity().setY(0);
        if (hurt(p, t, 3) && push.lengthSquared() > 0.01) shove(p, t, push.normalize().multiply(0.7).setY(0.3));
    }
}
