package kr.yellowbear.yellowability.ability;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.potion.PotionEffectType;

/** 마법사 (B): 마법탄 */
public class Mage extends Ability {
    public Mage() {
        super("mage", "마법사", Grade.B, Kind.ACTIVE, Effect.INSTANT, Trigger.RIGHT_CLICK, 10, 0,
                "마법탄을 쏴서 맞은 적에게 피해 4 + 나약함 I 3초 (블록은 안 부서짐)", null);
    }

    @Override
    public boolean use(Player p, LivingEntity target, EntityDamageByEntityEvent hit) {
        Snowball s = throwItem(p, Material.AMETHYST_SHARD, 2);
        s.setGravity(false);
        repeat(p, 1, 40, i -> {
            if (i > 1 && !s.isValid()) return false;
            s.getWorld().spawnParticle(Particle.WITCH, s.getLocation(), 4, 0.1, 0.1, 0.1, 0);
            if (i == 39) s.remove();
            return true;
        });
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 1f, 1.4f);
        return true;
    }

    @Override
    public void onLand(Player p, Projectile proj, ProjectileHitEvent e) {
        if (e.getHitEntity() instanceof LivingEntity t && hurt(p, t, 4)) effect(t, PotionEffectType.WEAKNESS, 3, 1);
    }
}
