package kr.yellowbear.yellowability.ability;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 잰손 (C, 1.6.0): 공격 대기시간 10% 감소. 공격 딜레이 없음 설정이면 맞은 적의 무적 시간 10% 감소 */
public class QuickHand extends Ability {
    static final String KEY = "quickhand_speed";

    public QuickHand() {
        super("quickhand", "잰손", Grade.F, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "공격 대기시간 10% 감소\n- 공격 딜레이가 없는 설정(기본)에서는 대신 맞은 적의 무적 시간 10% 감소", SAME);
    }

    @Override
    public void onGain(Player p) {
        // 대기시간 10% 감소 = 공격 속도 1/0.9 배
        tick(20, q -> {
            if (Fx.noDelay()) Attrs.remove(q, Attribute.GENERIC_ATTACK_SPEED, KEY);
            else Attrs.add(q, Attribute.GENERIC_ATTACK_SPEED, KEY, 1 / 0.9 - 1, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        });
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { if (Fx.noDelay() && e.getEntity() instanceof LivingEntity t) Fx.quickHit(t, 0.1); }

    @Override
    public void reset(Player p) { Attrs.remove(p, Attribute.GENERIC_ATTACK_SPEED, KEY); }
}
