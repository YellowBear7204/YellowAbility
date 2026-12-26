package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

/** 바스테트 (C, 1.6.0): 낙하 피해 없음, 높은 곳(피해를 받을 만한 높이)에서 떨어진 직후 2초 동안 신속 I */
public class Bastet extends Ability {
    public Bastet() {
        super("bastet", "바스테트", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "낙하 피해 없음\n- 높은 곳에서 떨어진 직후 2초 동안 신속 I", SAME);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        e.setCancelled(true);
        buff(p, PotionEffectType.SPEED, 2, 1);
    }
}
