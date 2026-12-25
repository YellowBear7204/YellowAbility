package kr.yellowbear.yellowability.ability;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;

/** 달리기 선수 (C): 항상 빠름 (1.3.0: 신속 II → 신속 I + 이동 속도 10%) */
public class Runner extends Ability {
    static final double SPEED = 0.10; // 이동 속도 증가 비율

    public Runner() {
        super("runner", "달리기 선수", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0, "항상 신속 I + 이동 속도 10% 증가", SAME);
    }

    @Override
    public Map<PotionEffectType, Integer> constant() { return Map.of(PotionEffectType.SPEED, 1); }

    @Override
    public void onGain(Player p) { Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, "runner_speed", SPEED, AttributeModifier.Operation.ADD_SCALAR); }

    @Override
    public void reset(Player p) { Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, "runner_speed"); }
}
