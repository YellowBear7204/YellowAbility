package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 밴시 (S, 1.6.0): 철괴 우클릭 = 비명, 12칸 안의 적 피해 5 + 구속 II 3초 + 능력 쿨타임 +5초 */
public class Banshee extends Ability {
    public Banshee() {
        super("banshee", "밴시", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 35, 0,
                "비명을 질러 12칸 안의 적을 괴롭힘\n- 피해 5 + 구속 II 3초\n- 적의 능력 쿨타임 +5초",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_GHAST_SCREAM, 2f, 0.6f);
        p.getWorld().spawnParticle(Particle.SONIC_BOOM, p.getLocation().add(0, 1, 0), 1);
        for (LivingEntity t : enemies(p, 12)) {
            if (!hurt(p, t, 5)) continue;
            effect(t, PotionEffectType.SLOWNESS, 3, 2);
            if (t instanceof Player q) plugin().abilities().addCooldown(q, 5);
        }
        return true;
    }
}
