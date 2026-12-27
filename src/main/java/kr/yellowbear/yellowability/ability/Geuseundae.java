package kr.yellowbear.yellowability.ability;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 그슨대 (A, 1.6.0): 근접 공격에 맞을 때마다 몸 크기 +4%, 최대 체력 +1 (최대 10번), 경기 끝까지 유지 */
public class Geuseundae extends Ability {
    static final String SCALE = "geuseundae_scale", HP = "geuseundae_hp";
    private final Map<UUID, Integer> grown = new HashMap<>();

    public Geuseundae() {
        super("geuseundae", "그슨대", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "근접 공격에 맞을 때마다 몸이 커짐\n- 맞을 때마다 몸 크기 +4%, 최대 체력 +1 (최대 10번)\n- 커진 몸은 경기 끝까지 유지", SAME);
        Fx.onClear(grown::clear);
    }

    void apply(Player p, int n) {
        Attrs.remove(p, Attribute.GENERIC_SCALE, SCALE); Attrs.remove(p, Attribute.GENERIC_MAX_HEALTH, HP);
        if (n <= 0) return;
        Attrs.add(p, Attribute.GENERIC_SCALE, SCALE, 0.04 * n, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        Attrs.add(p, Attribute.GENERIC_MAX_HEALTH, HP, n, AttributeModifier.Operation.ADD_NUMBER);
    }

    @Override
    public void onGain(Player p) { apply(p, grown.getOrDefault(p.getUniqueId(), 0)); }

    @Override
    public void onDamaged(Player p, EntityDamageEvent e) {
        if (!melee(e) || e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK || !(e instanceof EntityDamageByEntityEvent)) return; // 1.6.5: 능력 기술 피해로는 커지지 않음
        int n = grown.getOrDefault(p.getUniqueId(), 0);
        if (n >= 10) return;
        grown.put(p.getUniqueId(), n + 1);
        apply(p, n + 1);
    }

    @Override
    public void reset(Player p) { grown.remove(p.getUniqueId()); apply(p, 0); }
}
