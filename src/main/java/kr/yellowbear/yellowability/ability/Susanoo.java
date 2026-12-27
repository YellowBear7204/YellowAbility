package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 스사노오 (L, 1.6.0): 철괴 우클릭 = 10초 동안 흡수 체력 +12, 넉백 저항 100%, 근접 거리 +1, 대신 이동 속도 20% 감소 */
public class Susanoo extends Ability {
    static final int SEC = 10;

    public Susanoo() {
        super("susanoo", "스사노오", Grade.L, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 75, SEC,
                "10초 동안 폭풍을 갑옷처럼 두름\n- 흡수 체력 12 (이미 더 많으면 그대로), 넉백 저항 100%, 근접 공격 거리 +1칸\n- 대신 이동 속도 20% 감소",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Fx.attr(p, Attribute.GENERIC_MAX_ABSORPTION, "susanoo_abs", 12, AttributeModifier.Operation.ADD_NUMBER, SEC);
        p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), 12));
        Fx.attr(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, "susanoo_kb", 1, AttributeModifier.Operation.ADD_NUMBER, SEC);
        Fx.attr(p, Attribute.PLAYER_ENTITY_INTERACTION_RANGE, "susanoo_reach", 1, AttributeModifier.Operation.ADD_NUMBER, SEC);
        Fx.attr(p, Attribute.GENERIC_MOVEMENT_SPEED, "susanoo_slow", -0.2, AttributeModifier.Operation.MULTIPLY_SCALAR_1, SEC);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_THUNDER, 1f, 1.2f);
        repeat(p, 5, SEC * 4, i -> {
            if (!p.isValid() || p.isDead()) return false;
            for (int k = 0; k < 6; k++) { double a = i * 0.7 + k * Math.PI / 3; p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(Math.cos(a) * 0.9, 0.3 + (k % 3) * 0.6, Math.sin(a) * 0.9), 1, 0, 0, 0, 0); }
            if (i == SEC * 4 - 1) p.setAbsorptionAmount(Math.min(p.getAbsorptionAmount(), Math.max(0, p.getAttribute(Attribute.GENERIC_MAX_ABSORPTION).getValue() - 12)));
            return true;
        });
        return true;
    }

    @Override
    public void reset(Player p) { for (String k : new String[]{"susanoo_abs", "susanoo_kb", "susanoo_reach", "susanoo_slow"}) Fx.unattr(p, k); }
}
