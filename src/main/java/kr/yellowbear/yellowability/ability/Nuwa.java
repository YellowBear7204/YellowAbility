package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;

/** 여와 (S, 1.6.0): 철괴 우클릭 = 체력 10 회복 + 나쁜 효과를 모두 없앰 */
public class Nuwa extends Ability {
    public Nuwa() {
        super("nuwa", "여와", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 60, 0,
                "체력 10을 회복하고 나쁜 효과를 모두 없앰", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        heal(p, 10);
        for (PotionEffect e : p.getActivePotionEffects()) if (Fx.bad(e.getType())) p.removePotionEffect(e.getType());
        p.setFireTicks(0);
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 6, 0.4, 0.3, 0.4, 0);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.5f, 1.2f);
        return true;
    }
}
