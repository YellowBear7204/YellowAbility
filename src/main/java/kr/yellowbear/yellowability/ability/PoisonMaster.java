package kr.yellowbear.yellowability.ability;

import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;

/** 독술사 (S): 때린 상대를 중독시킴 */
public class PoisonMaster extends Ability {
    public PoisonMaster() {
        super("poison", "독술사", Grade.S, Kind.ACTIVE, Effect.INSTANT, Trigger.HIT, 15, 0,
                "철괴로 때린 상대에게 독 II 5초 + 위더 I 3초", "독과 위더에 걸리지 않음");
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        if (target == null) return false;
        effect(target, PotionEffectType.POISON, 5, 2);
        effect(target, PotionEffectType.WITHER, 3, 1);
        target.getWorld().spawnParticle(Particle.ITEM_SLIME, target.getLocation().add(0, 1, 0), 25, 0.4, 0.7, 0.4, 0);
        target.getWorld().playSound(target.getLocation(), Sound.ENTITY_SPIDER_HURT, 0.8f, 0.7f);
        return true;
    }

    @Override
    public Set<PotionEffectType> immune() { return Set.of(PotionEffectType.POISON, PotionEffectType.WITHER); }
}
