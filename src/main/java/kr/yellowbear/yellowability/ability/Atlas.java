package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 아틀라스 (SS, 1.6.0): 철괴 우클릭 = 땅을 내리쳐 앞쪽 12칸·60도의 땅에 있는 적을 2.5초 동안 이동·공격 불가 + 피해 4. 패시브: 넉백 저항 50% */
public class Atlas extends Ability {
    static final String KB = "atlas_kb";

    public Atlas() {
        super("atlas", "아틀라스", Grade.SS, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 50, 0,
                "땅을 내리쳐 앞쪽의 적을 넘어뜨림 (12칸, 60도)\n- 땅에 있는 적만: 2.5초 동안 이동·공격 불가 + 피해 4",
                "넉백 저항 50%");
    }

    @Override
    public void onGain(Player p) { Attrs.add(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB, 0.5, AttributeModifier.Operation.ADD_NUMBER); }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WARDEN_ATTACK_IMPACT, 1.5f, 0.6f);
        p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation(), 40, 2, 0.1, 2, Material.DIRT.createBlockData());
        for (LivingEntity t : cone(p, 12, 60)) {
            if (!t.isOnGround()) continue;
            if (hurt(p, t, 4)) Fx.hold(t, 2.5, false);
        }
        return true;
    }

    @Override
    public void reset(Player p) { Attrs.remove(p, Attribute.GENERIC_KNOCKBACK_RESISTANCE, KB); }
}
