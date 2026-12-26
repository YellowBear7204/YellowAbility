package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

/** 미끼 (C, 1.6.0): 철괴 우클릭 = 바라보는 곳(20칸)에 폭죽, 3초 뒤 터짐. 피해 없음, 5칸 안 적 실명 1초 */
public class Bait extends Ability {
    public Bait() {
        super("bait", "미끼", Grade.C, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 20, 0,
                "바라보는 곳에 폭죽을 던짐 (최대 20칸, 3초 뒤 터짐)\n- 피해 없음, 5칸 안의 적 실명 1초",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        var dir = p.getEyeLocation().getDirection();
        var r = p.getWorld().rayTraceBlocks(p.getEyeLocation(), dir, 20, org.bukkit.FluidCollisionMode.NEVER, true);
        Location c = r != null ? r.getHitPosition().toLocation(p.getWorld()).subtract(dir.clone().multiply(0.3)) : p.getEyeLocation().add(dir.clone().multiply(20));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.5f, 1f);
        repeat(p, 5, 12, i -> { c.getWorld().spawnParticle(Particle.FIREWORK, c, 3, 0.1, 0.1, 0.1, 0.01); return true; });
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            c.getWorld().spawnParticle(Particle.FIREWORK, c, 60, 0.3, 0.3, 0.3, 0.25);
            c.getWorld().playSound(c, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 2.5f, 1f);
            if (p.isOnline()) for (LivingEntity t : enemies(p, c, 5)) effect(t, PotionEffectType.BLINDNESS, 1, 1);
        }, 60L);
        return true;
    }
}
