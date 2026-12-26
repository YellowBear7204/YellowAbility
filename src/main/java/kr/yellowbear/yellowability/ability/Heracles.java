package kr.yellowbear.yellowability.ability;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 헤라클레스 (S, 1.6.0): 최대 체력 +4, 근접 피해 +1, 넉백 저항 30% */
public class Heracles extends Ability {
    public Heracles() {
        super("heracles", "헤라클레스", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "최대 체력 +4, 근접 피해 +1\n- 넉백 저항 30%", SAME);
    }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, "heracles_hp", 4, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "heracles_kb", 0.3, AttributeModifier.Operation.ADD_NUMBER);
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) { e.setDamage(e.getDamage() + 1); }

    @Override
    public void reset(Player p) { Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, "heracles_hp"); Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "heracles_kb"); }
}
