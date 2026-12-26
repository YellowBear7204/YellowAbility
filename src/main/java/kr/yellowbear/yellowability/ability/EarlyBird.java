package kr.yellowbear.yellowability.ability;

import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

/** 아침형 인간 (C, 1.6.0): 낮에는 신속 I, 밤에는 구속 I */
public class EarlyBird extends Ability {
    public EarlyBird() {
        super("earlybird", "아침형 인간", Grade.C, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "낮에는 신속 I\n- 밤에는 구속 I", SAME);
    }

    @Override
    public void onGain(Player p) {
        tick(20, q -> {
            if (!plugin().game().canUseAbility(q)) return;
            if (night(q.getWorld().getTime())) effect(q, PotionEffectType.SLOWNESS, 1.6, 1);
            else buff(q, PotionEffectType.SPEED, 1.6, 1);
        });
    }
}
