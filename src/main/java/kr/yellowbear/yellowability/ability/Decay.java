package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 쇠약 (A, 1.6.0): 철괴 우클릭 = 바라보는 적(15칸)의 최대 체력 -6 (15초), 끝나면 최대 체력만 돌아옴 */
public class Decay extends Ability {
    static final int SEC = 15;

    public Decay() {
        super("decay", "쇠약", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, SEC,
                "바라보는 적의 최대 체력을 6 깎음 (최대 15칸, 15초 동안)\n- 끝나면 최대 체력이 돌아옴 (깎인 체력은 안 돌아옴)",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 15);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        Fx.attr(t, Attribute.GENERIC_MAX_HEALTH, "decay_wither", -6, AttributeModifier.Operation.ADD_NUMBER, SEC);
        var mh = t.getAttribute(Attribute.GENERIC_MAX_HEALTH);
        if (mh != null && t.getHealth() > mh.getValue()) t.setHealth(mh.getValue());
        t.getWorld().spawnParticle(Particle.ASH, t.getLocation().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0);
        t.getWorld().playSound(t.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 0.8f, 1.6f);
        return true;
    }
}
