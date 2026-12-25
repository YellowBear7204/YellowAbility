package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 들이받기 (B): 돌진해서 부딪힌 적을 밀침 */
public class Ram extends Ability {
    public Ram() {
        super("ram", "들이받기", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 40, 0,
                "앞으로 돌진해 처음 부딪힌 적을 멀리 밀침\n- 맞은 적: 피해 4", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 0.01) return fail(p, "앞을 보고 써 주세요");
        dir.normalize();
        p.setVelocity(dir.clone().multiply(1.5).setY(0.25));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GOAT_RAM_IMPACT, 1f, 0.8f);
        repeat(p, 1, 14, i -> {
            for (LivingEntity t : enemies(p, 1.8)) {
                if (!hurt(p, t, 4)) continue;
                shove(p, t, dir.clone().multiply(1.2).setY(0.4));
                p.setVelocity(new Vector(0, 0, 0));
                return false;
            }
            return true;
        });
        return true;
    }
}
