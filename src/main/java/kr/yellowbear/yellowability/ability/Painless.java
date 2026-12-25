package kr.yellowbear.yellowability.ability;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

/**
 * 무통증 (S, 1.4.1): 받는 피해 5% 감소, 넉백 저항 100%.
 * 근접·화살·폭발 넉백은 속성(넉백 저항·폭발 넉백 저항)으로, 적의 능력이 밀거나 띄우거나 끌어당기는 것은 Ability.shove 에서 막음.
 * 자기장 밀치기·순간이동·스스로 움직이는 것은 막지 않음.
 */
public class Painless extends Ability {
    static final double CUT = 0.05;
    static final String KB = "painless_knockback", BOOM = "painless_explosion";
    static Painless INSTANCE;

    public Painless() {
        super("painless", "무통증", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "받는 피해 " + (int) (CUT * 100) + "% 감소\n- 넉백 저항 100% (자기장에는 밀림)", SAME);
        INSTANCE = this;
    }

    /** e 가 무통증을 가진 플레이어인지 (흡수로 얻은 것 포함) */
    public static boolean immune(Entity e) {
        return INSTANCE != null && e instanceof Player q && INSTANCE.plugin().abilities().has(q, INSTANCE);
    }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB, 1, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE, BOOM, 1, AttributeModifier.Operation.ADD_NUMBER);
    }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) { e.setDamage(e.getDamage() * (1 - CUT)); }

    @Override
    public void reset(Player p) {
        Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB);
        Attrs.remove(p, Attribute.GENERIC_EXPLOSION_KNOCKBACK_RESISTANCE, BOOM);
    }
}
