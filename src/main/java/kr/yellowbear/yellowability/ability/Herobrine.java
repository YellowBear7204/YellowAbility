package kr.yellowbear.yellowability.ability;

import org.bukkit.potion.PotionEffectType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 히로빈 (GOD, 1.4.0): 투명·흡수·즉시 치유를 뺀 이로운 효과를 모두 I 단계로 항상 받음 (다른 곳에서 받은 더 높은 단계는 낮추지 않음) */
public class Herobrine extends Ability {
    /** 1.21.1 의 이로운 효과 중 넣는 것 (투명 INVISIBILITY, 흡수 ABSORPTION, 즉시 치유 INSTANT_HEALTH, 1.4.1 느린 낙하 SLOW_FALLING 은 뺌) */
    static final List<PotionEffectType> EFFECTS = List.of(
            PotionEffectType.SPEED, PotionEffectType.HASTE, PotionEffectType.STRENGTH, PotionEffectType.JUMP_BOOST,
            PotionEffectType.REGENERATION, PotionEffectType.RESISTANCE, PotionEffectType.FIRE_RESISTANCE, PotionEffectType.WATER_BREATHING,
            PotionEffectType.NIGHT_VISION, PotionEffectType.HEALTH_BOOST, PotionEffectType.SATURATION, PotionEffectType.LUCK,
            PotionEffectType.CONDUIT_POWER, PotionEffectType.DOLPHINS_GRACE, PotionEffectType.HERO_OF_THE_VILLAGE);
    static final int LEVEL = 1;

    public Herobrine() {
        super("herobrine", "히로빈", Grade.GOD, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "모든 이로운 효과 1을 받음\n- 투명, 흡수, 즉시치유, 느린 낙하 제외", SAME);
    }

    @Override
    public Map<PotionEffectType, Integer> constant() {
        Map<PotionEffectType, Integer> m = new LinkedHashMap<>();
        for (PotionEffectType t : EFFECTS) m.put(t, LEVEL);
        return m;
    }
}
