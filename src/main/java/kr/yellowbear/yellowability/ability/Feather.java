package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;

/** 경량화 (F): 몸이 가벼움 (1.3.0: 낙하 피해 감소 30% → 15%) */
public class Feather extends Ability {
    public Feather() {
        super("lightweight", "경량화", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0, "몸이 가벼워짐\n- 나: 점프 강화 I + 신속 I\n- 낙하 피해 15% 감소", SAME);
    }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.JUMP_BOOST, 1, PotionEffectType.SPEED, 1); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) e.setDamage(e.getDamage() * 0.85); // 1.3.0: 30% → 15% 감소
    }
}
