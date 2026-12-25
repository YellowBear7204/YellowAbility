package kr.yellowbear.yellowability.ability;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

/** 거인 (SS): 크고 단단하지만 느림 */
public class Colossus extends Ability {
    public Colossus() {
        super("giant", "거인", Grade.SS, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "몸이 1.3배 커져 단단해지지만 느려짐\n- 최대 체력 +10 (하트 5칸)\n- 근접 피해 20% 증가\n- 넉백 저항 50%\n- 이동 속도 15% 감소", SAME);
    }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_SCALE, "giant_scale", 0.3, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, "giant_health", 10, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "giant_knockback", 0.5, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, "giant_speed", -0.15, AttributeModifier.Operation.ADD_SCALAR);
    }

    @Override
    public void onAttack(Player p, org.bukkit.event.entity.EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() * 1.2); } // 1.3.3: 근접 피해 10% → 20% 증가

    @Override
    public void reset(Player p) {
        Attrs.remove(p, Attribute.GENERIC_SCALE, "giant_scale");
        Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, "giant_health");
        Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "giant_knockback");
        Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, "giant_speed");
    }
}
