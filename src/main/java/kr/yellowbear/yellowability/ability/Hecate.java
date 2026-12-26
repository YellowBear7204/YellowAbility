package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 헤카테 (A, 1.6.0): 철괴 우클릭 = 바라보는 적(12칸)에게 6초 동안 저주, 방어구 효과 30% 감소 */
public class Hecate extends Ability {
    public Hecate() {
        super("hecate", "헤카테", Grade.A, Kind.ACTIVE, Effect.LASTING, Trigger.RIGHT_CLICK, 35, 6,
                "바라보는 적에게 저주를 검 (최대 12칸, 6초 동안)\n- 대상의 방어구 효과가 30% 줄어듦",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        LivingEntity t = aim(p, target, 12);
        if (t == null) return fail(p, "바라보는 적이 없어요");
        Fx.armorCut(t, "hecate_curse", 0.3, 6);
        t.getWorld().spawnParticle(Particle.WITCH, t.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0);
        t.getWorld().playSound(t.getLocation(), Sound.ENTITY_WITCH_CELEBRATE, 1f, 0.8f);
        return true;
    }
}
