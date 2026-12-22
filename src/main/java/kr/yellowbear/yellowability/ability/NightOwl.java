package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;

/** 올빼미 (F): 어둠 속에서 보고 적을 찾음 */
public class NightOwl extends Ability {
    public NightOwl() {
        super("owl", "올빼미", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 20, 2,
                "야간 투시 상시, 20초마다 주변 15칸 적을 2초 발광 (모두에게 보임)", SAME);
    }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.NIGHT_VISION, 1); }

    @Override
    public void onSecond(Player p, long sec) {
        if (sec % 20 == 0) for (LivingEntity t : enemies(p, 15)) effect(t, PotionEffectType.GLOWING, duration(), 1);
    }
}
