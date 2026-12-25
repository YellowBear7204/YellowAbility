package kr.yellowbear.yellowability.ability;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 소인 (A): 작고 빠르지만 약함 (1.1.0) */
public class Dwarf extends Ability {
    /** 바꾸기 쉬운 수치 */
    static final double SCALE = 0.5;          // 몸 크기 배율
    static final double HEALTH = -6;          // 최대 체력 변화 (20 - 6 = 14, 하트 7칸)
    static final double MELEE = 0.7;          // 주는 근접 피해 배율 (30% 감소, 1.3.1)
    static final double GIANT_BONUS = 1.3;    // 1.3.1: 최대 체력이 20을 넘는 적에게는 기본 피해 +30%
    static final double KNOCKBACK_TAKEN = 1.5; // 받는 넉백 배율 (1.5 = 50% 더 멀리)
    static final double SPEED = 0.5;          // 이동 속도 증가 비율

    public Dwarf() {
        super("dwarf", "소인", Grade.A, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "몸이 작고 빨라지지만 약해짐\n- 몸 크기 0.5배, 이동 속도 50% 증가\n- 최대 체력 -6 (하트 7칸)\n- 근접 피해 30% 감소\n- 최대 체력 20 넘는 적에겐 30% 증가\n- 받는 넉백 50% 증가", SAME);
    }

    @Override
    public void onGain(Player p) {
        Attrs.add(p, Attribute.GENERIC_SCALE, "dwarf_scale", SCALE - 1, AttributeModifier.Operation.ADD_NUMBER);
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, "dwarf_health", HEALTH, AttributeModifier.Operation.ADD_NUMBER);
        if (!listening) { org.bukkit.Bukkit.getPluginManager().registerEvents(new Knock(), plugin()); listening = true; }
        Attrs.add(p, Attribute.GENERIC_MOVEMENT_SPEED, "dwarf_speed", SPEED, AttributeModifier.Operation.ADD_SCALAR);
        if (p.getHealth() > maxHealth(p)) p.setHealth(maxHealth(p));
    }

    private static boolean listening;

    /** 소인이 받는 넉백(맞아서 밀리는 것)의 수평 성분을 KNOCKBACK_TAKEN 배로 */
    private final class Knock implements org.bukkit.event.Listener {
        @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.HIGH, ignoreCancelled = true)
        public void on(org.bukkit.event.entity.EntityKnockbackEvent e) {
            if (!(e.getEntity() instanceof Player p) || !plugin().abilities().has(p, Dwarf.this) || !plugin().game().canUseAbility(p)) return;
            org.bukkit.util.Vector k = e.getKnockback(), v = e.getFinalKnockback();
            e.setFinalKnockback(v.add(new org.bukkit.util.Vector(k.getX(), 0, k.getZ()).multiply(KNOCKBACK_TAKEN - 1)));
        }
    }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        boolean big = e.getEntity() instanceof org.bukkit.entity.LivingEntity t && t.getAttribute(Attribute.GENERIC_MAX_HEALTH) != null && t.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue() > 20.0001;
        e.setDamage(e.getDamage() * (big ? GIANT_BONUS : MELEE));
    }

    @Override
    public void reset(Player p) {
        Attrs.remove(p, Attribute.GENERIC_SCALE, "dwarf_scale");
        Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, "dwarf_health");
        Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "dwarf_knockback");
        Attrs.remove(p, Attribute.GENERIC_MOVEMENT_SPEED, "dwarf_speed");
    }
}
