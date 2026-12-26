package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

/** 피뢰침 (C, 1.6.0): 번개 피해를 받지 않음, 번개에 맞으면 힘 I 5초 */
public class LightningRod extends Ability {
    public LightningRod() {
        super("lightningrod", "피뢰침", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "번개 피해를 받지 않음\n- 번개에 맞으면 힘 I 5초", SAME);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.LIGHTNING && !lightning()) return;
        e.setCancelled(true);
        p.setFireTicks(0);
        buff(p, PotionEffectType.STRENGTH, 5, 1);
    }
}
