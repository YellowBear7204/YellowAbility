package kr.yellowbear.yellowability.ability;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** 오니 (S, 1.6.0): 철괴 우클릭 = 1초 뒤 쇠몽둥이로 앞쪽(4칸, 60도)을 내려찍음, 피해 10 + 5초 동안 방패를 쓸 수 없음 (검 우클릭 방패 포함) */
public class Oni extends Ability {
    public Oni() {
        super("oni", "오니", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "1초 뒤 쇠몽둥이로 앞쪽을 내려찍음 (4칸, 60도)\n- 피해 10\n- 맞은 적은 5초 동안 방패를 쓸 수 없음",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_RAVAGER_ATTACK, 1.2f, 0.6f);
        Bukkit.getScheduler().runTaskLater(plugin(), () -> {
            if (!p.isOnline() || p.isDead() || !plugin().abilities().has(p, this)) return;
            p.getWorld().spawnParticle(Particle.BLOCK, p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(2)), 40, 1.2, 0.1, 1.2, Material.STONE.createBlockData());
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_DAMAGE, 1.5f, 0.6f);
            for (LivingEntity t : cone(p, 4, 60)) {
                if (!hurt(p, t, 10) || !(t instanceof Player q)) continue;
                q.setCooldown(Material.SHIELD, 100);
            }
        }, 20L);
        return true;
    }
}
