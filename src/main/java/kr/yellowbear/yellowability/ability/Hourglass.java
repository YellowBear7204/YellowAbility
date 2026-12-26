package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;

/** 모래시계 (B, 1.6.0): 철괴 우클릭 = 내게 걸린 효과의 남은 시간: 나쁜 효과 절반, 좋은 효과 2배 */
public class Hourglass extends Ability {
    public Hourglass() {
        super("hourglass", "모래시계", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 30, 0,
                "내게 걸린 효과의 남은 시간을 바꿈\n- 나쁜 효과: 절반으로\n- 좋은 효과: 2배로",
                null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) {
            if (e.isInfinite() || e.getDuration() < 0) continue;
            int d = Fx.bad(e.getType()) ? e.getDuration() / 2 : e.getDuration() * 2;
            p.removePotionEffect(e.getType());
            if (d > 0) p.addPotionEffect(new PotionEffect(e.getType(), d, e.getAmplifier(), e.isAmbient(), e.hasParticles(), e.hasIcon()));
        }
        p.getWorld().spawnParticle(Particle.FALLING_DUST, p.getLocation().add(0, 2, 0), 20, 0.3, 0.2, 0.3, 0, org.bukkit.Material.SAND.createBlockData());
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_SAND_FALL, 1.5f, 1.2f);
        return true;
    }
}
