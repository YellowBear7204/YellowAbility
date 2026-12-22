package kr.yellowbear.yellowability.ability;

import org.bukkit.potion.PotionEffectType;

import java.util.Map;

/** 수영 선수 (F): 물속에서 숨 쉬고 빨리 헤엄침 */
public class Swimmer extends Ability {
    public Swimmer() {
        super("swimmer", "수영 선수", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0, "수중 호흡과 돌고래의 가호 항상 적용", SAME);
    }

    @Override
    public Map<PotionEffectType, Integer> constant() {
        return Map.of(PotionEffectType.WATER_BREATHING, 1, PotionEffectType.DOLPHINS_GRACE, 1);
    }
}
