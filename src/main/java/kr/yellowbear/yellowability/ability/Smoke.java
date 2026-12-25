package kr.yellowbear.yellowability.ability;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 연막 (C): 주변 적의 눈을 가림 */
public class Smoke extends Ability {
    public Smoke() {
        super("smokescreen", "연막", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 25, 0,
                "주변 적에게 실명 3초 (6칸 안)\n- 그 자리에 3초 동안 짙은 연기가 생김", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        for (LivingEntity t : enemies(p, 6)) effect(t, PotionEffectType.BLINDNESS, 3, 1);
        Location at = p.getLocation().add(0, 1, 0);
        repeat(p, 5, 12, i -> { at.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, at, 25, 2.5, 0.8, 2.5, 0.005); return true; });
        p.getWorld().playSound(at, Sound.BLOCK_FIRE_EXTINGUISH, 1f, 0.7f);
        return true;
    }
}
