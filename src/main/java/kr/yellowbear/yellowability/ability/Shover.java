package kr.yellowbear.yellowability.ability;

import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

/** 밀치기 (C, 1.6.0, id shove): 철괴 우클릭 = 바라보는 적(3칸)을 세게 밀침, 피해 없음 */
public class Shover extends Ability {
    public Shover() {
        super("shove", "밀치기", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 10, 0,
                "바라보는 적을 세게 밀침 (3칸 안)\n- 피해 없음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 3);
        if (t == null) return fail(p, "3칸 안에 바라보는 적이 없어요");
        Vector d = t.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
        if (d.lengthSquared() < 0.01) d = p.getLocation().getDirection().setY(0);
        shove(p, t, d.normalize().multiply(2.2).setY(0.45));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.5f, 0.8f);
        return true;
    }
}
