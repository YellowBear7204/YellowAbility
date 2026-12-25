package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

/**
 * 위더 스켈레톤 (S, 1.5.0): 근접 타격(무엇을 들었든)마다 시듦 I 5초. 이미 시듦에 걸린 적에게는 근접 피해 +2.
 * 시듦은 마크에서도 갑옷으로 줄지 않음. 패시브: 시듦에 걸리지 않음
 */
public class WitherSkeleton extends Ability {
    static final double BONUS = 2;

    public WitherSkeleton() {
        super("witherskeleton", "위더 스켈레톤", Grade.S, Kind.PASSIVE, Effect.AUTO, null, 0, 0,
                "때리면 시듦 I 5초\n- 시듦에 걸린 적에게 근접 피해 +2\n- 시듦은 갑옷으로 줄어들지 않음",
                "시듦에 걸리지 않음");
    }

    @Override public String usage() { return "타격 (자동)"; }

    @Override
    public void onAttack(Player p, EntityDamageByEntityEvent e) {
        if (!melee(e) || !(e.getEntity() instanceof LivingEntity t) || !hostile(p, t)) return;
        if (t.hasPotionEffect(PotionEffectType.WITHER)) e.setDamage(e.getDamage() + BONUS);
        org.bukkit.Bukkit.getScheduler().runTask(plugin(), () -> {
            if (!t.isValid() || t.isDead()) return;
            effect(t, PotionEffectType.WITHER, 5, 1);
            t.getWorld().spawnParticle(Particle.SMOKE, t.getLocation().add(0, 1, 0), 8, 0.3, 0.4, 0.3, 0.01);
        });
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.WITHER); }
}
