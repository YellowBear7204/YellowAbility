package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** 거북이 (B, 1.6.0): 웅크리고 있는 동안 받는 피해 40% 감소, 그동안 근접 공격 불가 */
public class Turtle extends Ability {
    public Turtle() {
        super("turtle", "거북이", Grade.B, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "웅크리고 있는 동안 받는 피해 40% 감소\n- 그동안 근접 공격을 할 수 없음", SAME);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { if (p.isSneaking()) e.setDamage(e.getDamage() * 0.6); }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (p.isSneaking()) e.setCancelled(true); }
}
