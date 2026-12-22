package kr.yellowbear.yellowability.ability;

import org.bukkit.potion.PotionEffectType;

import java.util.Map;

/** 달리기 선수 (C): 항상 빠름 */
public class Runner extends Ability {
    public Runner() {
        super("runner", "달리기 선수", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0, "신속 II 상시", SAME);
    }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.SPEED, 2); }
}
