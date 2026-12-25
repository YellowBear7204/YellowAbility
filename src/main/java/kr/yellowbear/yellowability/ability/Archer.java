package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.util.Vector;

/** 궁수 (A): 화살 다섯 발을 부채꼴로 */
public class Archer extends Ability {
    public Archer() {
        super("archer", "궁수", Grade.A, Kind.ACTIVE, Effect.INSTANT, Trigger.BOW_SHOOT, 10, 0,
                "활을 쏘면 화살 5발이 부채꼴로 나감\n- 추가 4발도 원래 화살과 같은 피해\n- 추가 화살은 주울 수 없음", null);
    }

    @Override
    public boolean useBow(Player p, EntityShootBowEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow a)) return false;
        Vector v = a.getVelocity();
        for (int deg : new int[]{-16, -8, 8, 16}) {
            Arrow x = track(p, p.launchProjectile(Arrow.class, v.clone().rotateAroundY(Math.toRadians(deg))));
            x.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            x.setDamage(a.getDamage());
            x.setCritical(a.isCritical());
        }
        return true;
    }
}
